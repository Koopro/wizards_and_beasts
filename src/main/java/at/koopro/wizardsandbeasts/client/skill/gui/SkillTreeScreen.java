package at.koopro.wizardsandbeasts.client.skill.gui;

import at.koopro.wizardsandbeasts.client.gui.McStylePanel;
import at.koopro.wizardsandbeasts.client.gui.WizardsAndBeastsUiTokens;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette.GuiSkin;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedButton;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedTextField;
import at.koopro.wizardsandbeasts.client.heritage.state.ClientHeritageDataState;
import at.koopro.wizardsandbeasts.client.skill.state.ClientSkillDataState;
import at.koopro.wizardsandbeasts.client.skill.state.ClientVocationCache;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.network.skill.SkillUnlockC2SPayload;
import at.koopro.wizardsandbeasts.skill.Skill;
import at.koopro.wizardsandbeasts.skill.SkillSystemAPI;
import at.koopro.wizardsandbeasts.skill.SkillTreeId;
import at.koopro.wizardsandbeasts.skill.SkillTrees;
import at.koopro.wizardsandbeasts.skill.build.Archetype;
import at.koopro.wizardsandbeasts.skill.build.BuildProfile;
import at.koopro.wizardsandbeasts.skill.build.BuildRules;
import at.koopro.wizardsandbeasts.skill.build.Builds;
import at.koopro.wizardsandbeasts.skill.data.PlayerSkillData;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The skill web: every path on the left, the chart in the middle, the chosen path's card on the right.
 *
 * <p>The chart is a flat sheet of vellum. A taken star is a full disc of ink and an untaken one an open ring; the
 * chosen path is drawn in gold and its stars carry their names, everything else stays faint until it is looked for.
 * Drag to pan, scroll to zoom toward the cursor, type to find a star by name. Clicking a star sends
 * {@link SkillUnlockC2SPayload} and the server's sync paints the answer.
 *
 * <p>There is no vocation to choose here: it follows the path that leads ({@code skill.vocation.VocationPath}), and
 * the card says what is missing. {@link SkillWebLayout} holds the measures, {@link SkillPathPanel} draws the columns.
 */
public class SkillTreeScreen extends Screen {

    private static final double MIN_ZOOM = 0.25;
    private static final double MAX_ZOOM = 2.0;
    private static final double ZOOM_STEP = 1.25;
    private static final int CULL_PAD = 48;
    /** From this zoom the chosen path's stars carry their names; further out the regions do. */
    private static final double NAMES_FROM = 0.7;
    /** From this zoom every star in view that has room carries its name. */
    private static final double ALL_NAMES_FROM = 1.5;
    /** The zoom a path is framed at, at most: closer would lose the way in. */
    private static final double FRAME_MAX = 1.6;
    private static final int SCROLL_STEP = 14;

    /** Survey rings (world units) centred on Polaris: the wizard web's band boundaries. */
    private static final int[] SURVEY_RINGS = {120, 200, 280};

    private static final GuiSkin SKIN = GuiSkin.STAR_CHART;
    /** The chart's own sheet, a shade under the paper it lies on. */
    private static final int CHART_PAPER = 0xFFC9CFCC;
    private static final int RING_INK = 0xFFB4BBC4;
    private static final int LINE_FAINT = 0xFFAAB1C2;
    private static final int STAR_FAINT = 0xFF8E96B2;
    /** Names of the chosen path's untaken stars: the gold, dark enough to read. */
    private static final int GOLD_TEXT = 0xFF6A4F12;

    private static final String L = "screen.wizards_and_beasts.skill_tree.";

    private SkillTreeId.@Nullable Audience audience;
    /** Regions the player's capability tags seal shut: drawn, never takeable. */
    private final Set<SkillTreeId> sealedTrees = EnumSet.noneOf(SkillTreeId.class);
    private List<Skill> webNodes = List.of();
    /** Region name positions ({x, y} in world units), recomputed only when the node list instance changes. */
    private final Map<SkillTreeId, double[]> labelCentroids = new EnumMap<>(SkillTreeId.class);
    private final Map<SkillTreeId, Component> labelText = new EnumMap<>(SkillTreeId.class);

    private double panX;
    private double panY;
    private double zoom = 1.0;
    private boolean panned; // a drag must not also take the star it ended on

    private SkillWebLayout layout = SkillWebLayout.of(640, 360, 0);
    private int chartX;
    private int chartY;
    private int chartW;
    private int chartH;

    /** The builds whose magic is switched on, in registry order; empty for a web without builds. */
    private List<Archetype> paths = List.of();
    private @Nullable Archetype chosen;
    /** The chosen path's nodes, its capstone and the web's root among them. */
    private Set<String> chosenNodes = Set.of();
    private int cardScroll;
    private int cardHeight;
    /** In a small window the card opens over the chart. */
    private boolean cardOpen;

    private @Nullable ThemedTextField search;
    private String searched = "";
    private List<Skill> found = List.of();
    private int foundAt;

    private @Nullable ThemedButton startOver;
    private @Nullable ThemedButton cardButton;
    private @Nullable Skill hoveredNode;

    /** The start-over question. Owns input while open. */
    private final at.koopro.wizardsandbeasts.client.gui.ui.ConfirmDialog confirm =
            new at.koopro.wizardsandbeasts.client.gui.ui.ConfirmDialog();
    /** Set when the modal took a press, so the matching release is dropped too. */
    private boolean swallowRelease;

    public SkillTreeScreen() {
        super(Component.translatable("screen.wizards_and_beasts.skill_tree.title"));
    }

    @Override
    protected void init() {
        super.init();
        SkillTreeId.Audience previous = audience;
        audience = SkillTreeId.audienceForHeritage(ClientHeritageDataState.get().getSelectedHeritage(),
                ClientHeritageDataState.get().getSelectedHeritageVariant());
        paths = audience == SkillTreeId.Audience.WIZARD
                ? Builds.all().stream().filter(path -> BuildRules.modulesOn(path, ModuleManager::isEnabled)).toList()
                : List.of();

        layout = SkillWebLayout.of(width, height, paths.size());
        chartX = layout.chart().x();
        chartY = layout.chart().y();
        chartW = layout.chart().w();
        chartH = layout.chart().h();

        recomputeSealedRegions();
        refreshWeb();
        if (previous == null) {
            choose(leadingPath());
        }
        addHeader();
        if (!paths.isEmpty() && !layout.cardBeside()) {
            addCardButton();
        }
    }

    // ── Header ──

    /**
     * Zoom and recentre, the search field, and "Start over", in one row over the chart.
     *
     * <p>The buttons exist beside scroll and drag because a player who has panned off the web had no way back short
     * of closing the screen, and a trackpad without a scroll wheel no way to zoom at all.
     */
    private void addHeader() {
        int size = SkillWebLayout.HEADER_H;
        int y = layout.headerY();
        int x = chartX - 1;
        addRenderableWidget(iconControl(x, y, size, SkillTreeChartTextures.ICON_ZOOM_OUT, "zoom_out",
                () -> zoomAboutChartCenter(1.0 / ZOOM_STEP)));
        x += size + 3;
        addRenderableWidget(iconControl(x, y, size, SkillTreeChartTextures.ICON_ZOOM_IN, "zoom_in",
                () -> zoomAboutChartCenter(ZOOM_STEP)));
        x += size + 3;
        addRenderableWidget(iconControl(x, y, size, SkillTreeChartTextures.ICON_RECENTER, "recenter",
                () -> frame(chosen)));
        x += size + 6;

        Component label = Component.translatable(L + "start_over");
        int overW = font.width(label) + 14;
        int overX = chartX + chartW + 1 - overW;
        startOver = addRenderableWidget(ThemedButton.skinned(overX, y, overW, size, label, this::confirmStartOver, SKIN));

        Component hint = Component.translatable(L + "search");
        ThemedTextField field = new ThemedTextField(font, x, y, Math.min(140, overX - 6 - x), size, hint)
                .skin(SKIN).inkHint(hint);
        field.setMaxLength(40);
        field.setValue(searched);
        field.setResponder(this::find);
        search = addRenderableWidget(field);
    }

    /**
     * An icon-only control. The label is empty, so the name lives in the tooltip — which is also
     * what the narrator reads, and a button announced as "" is a button a screen reader cannot use.
     */
    private ThemedButton iconControl(int x, int y, int size, Identifier icon, String key, Runnable action) {
        ThemedButton button = ThemedButton.skinned(x, y, size, size, Component.empty(), action, SKIN,
                icon, SkillTreeChartTextures.ICON_SIZE);
        button.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable(L + "control." + key)));
        return button;
    }

    /** In a small window the card has no column, so a button under the paths opens it over the chart. */
    private void addCardButton() {
        SkillWebLayout.Rect column = layout.paths();
        cardButton = addRenderableWidget(ThemedButton.skinned(column.x(), column.bottom() - SkillWebLayout.CARD_BUTTON_H,
                column.w(), SkillWebLayout.CARD_BUTTON_H, Component.empty(), () -> showCard(!cardOpen), SKIN));
        showCard(cardOpen);
    }

    private void showCard(boolean open) {
        cardOpen = open;
        if (cardButton != null) {
            cardButton.setMessage(Component.translatable(L + (open ? "path.back" : "path.about")));
        }
    }

    /**
     * "Start over": the full respec, behind a confirmation that says exactly what it costs. It used to exist only as
     * {@code /wandb skill respec}, a command a player had to read about, type and pay for before learning the price.
     */
    private void confirmStartOver() {
        if (minecraft == null) {
            return;
        }
        PlayerSkillData data = ClientSkillDataState.get();
        int refund = 0;
        for (var entry : data.getUnlockedSkills().entrySet()) {
            Skill node = SkillTrees.clientById(entry.getKey());
            if (node != null) {
                refund += node.getPointCost() * entry.getValue();
            }
        }
        if (refund == 0) {
            return;
        }
        var terms = ClientSkillDataState.respecTerms();
        Component fee = terms.respecFeeKnuts() > 0
                ? Component.literal(at.koopro.wizardsandbeasts.currency.vault.CurrencyHelper.formatFromKnuts(terms.respecFeeKnuts()))
                : Component.translatable(terms.freeRespecAvailable() && terms.respecCapKnuts() > 0
                        ? "skill.wizards_and_beasts.respec.fee.first_free"
                        : "skill.wizards_and_beasts.respec.fee.free");
        // The kit's modal, over the chart, rather than vanilla's grey stone screen in place of it: the chart stays
        // visible behind the scrim, and a destructive confirm takes a click, never Enter.
        confirm.open(Component.translatable("screen.wizards_and_beasts.skill_tree.start_over.title"),
                Component.translatable("screen.wizards_and_beasts.skill_tree.start_over.body", refund, fee),
                Component.translatable("screen.wizards_and_beasts.skill_tree.start_over"),
                Component.translatable("gui.cancel"),
                McStylePanel.ButtonTone.DANGER,
                () -> ClientPacketDistributor.sendToServer(
                        at.koopro.wizardsandbeasts.network.skill.SkillRespecC2SPayload.startOver()));
    }

    // ── Paths ──

    /** The path the screen opens on: the player's own, else the first in the list. */
    private @Nullable Archetype leadingPath() {
        if (paths.isEmpty()) {
            return null;
        }
        BuildProfile profile = Builds.clientProfile(ClientSkillDataState.get().getUnlockedSkills(),
                ClientVocationCache.primary());
        if (profile.current() != null) {
            return profile.current();
        }
        return profile.pathways().isEmpty() ? paths.get(0) : profile.pathways().get(0).archetype();
    }

    /** Turns to a path: gold on the chart, its card open, the view framed around it. */
    private void choose(@Nullable Archetype path) {
        chosen = path;
        cardScroll = 0;
        Set<String> nodes = new HashSet<>();
        if (path != null) {
            nodes.addAll(path.pathway().early());
            nodes.addAll(path.pathway().mid());
            nodes.addAll(path.pathway().advanced());
            nodes.add(path.capstone());
            for (Skill node : webNodes) {
                if (node.isRoot()) {
                    nodes.add(node.getId());
                }
            }
        }
        chosenNodes = nodes;
        frame(path);
    }

    /** Frames a path, or the whole web when there is none. */
    private void frame(@Nullable Archetype path) {
        double minX = Double.MAX_VALUE, maxX = -Double.MAX_VALUE;
        double minY = Double.MAX_VALUE, maxY = -Double.MAX_VALUE;
        for (Skill node : webNodes) {
            if (path != null && !chosenNodes.contains(node.getId())) {
                continue;
            }
            minX = Math.min(minX, node.getX());
            maxX = Math.max(maxX, node.getX());
            minY = Math.min(minY, node.getY());
            maxY = Math.max(maxY, node.getY());
        }
        if (minX > maxX) {
            panX = 0;
            panY = 0;
            zoom = 1.0;
            return;
        }
        panX = (minX + maxX) / 2.0;
        panY = (minY + maxY) / 2.0;
        // Room for the names, which stand a little outside the stars they belong to.
        double fit = Math.min((chartW - 70) / Math.max(1.0, maxX - minX), (chartH - 50) / Math.max(1.0, maxY - minY));
        zoom = path == null ? Math.clamp(fit, MIN_ZOOM, 1.0) : Math.clamp(fit, NAMES_FROM, FRAME_MAX);
    }

    // ── Search ──

    /** Finds every star whose name holds the text, and turns the chart to the first. */
    private void find(String text) {
        String wanted = text.strip().toLowerCase(Locale.ROOT);
        searched = text;
        foundAt = 0;
        found = wanted.isEmpty() ? List.of() : webNodes.stream()
                .filter(node -> nameOf(node).toLowerCase(Locale.ROOT).contains(wanted))
                // A name that starts with the text is what the player is typing; the rest merely contain it.
                .sorted(Comparator.comparing((Skill node) -> !nameOf(node).toLowerCase(Locale.ROOT).startsWith(wanted))
                        .thenComparing(SkillTreeScreen::nameOf))
                .toList();
        showFound();
    }

    private void nextFound() {
        if (!found.isEmpty()) {
            foundAt = (foundAt + 1) % found.size();
            showFound();
        }
    }

    private void showFound() {
        if (found.isEmpty()) {
            return;
        }
        Skill node = found.get(foundAt);
        panX = node.getX();
        panY = node.getY();
        zoom = Math.max(zoom, 1.0);
        showCard(false); // the star would lie under the card
    }

    private static String nameOf(Skill node) {
        return SkillTreeRenderHelper.resolveDisplayName(node.getDisplayName());
    }

    // ── The web ──

    /** Seals every region in this audience whose capability requirement the player doesn't meet. */
    private void recomputeSealedRegions() {
        sealedTrees.clear();
        for (SkillTreeId tree : SkillTreeId.values()) {
            if (tree.getAudience() == audience
                    && !SkillTreeId.meetsRequirement(tree.getRequirement(), ClientHeritageDataState.get())) {
                sealedTrees.add(tree);
            }
        }
    }

    /** Re-reads the synced cache; recomputes the region names only when the list instance changed. */
    private void refreshWeb() {
        List<Skill> latest = SkillTrees.clientWebNodes(audience);
        if (latest == webNodes) {
            return;
        }
        webNodes = latest;
        labelCentroids.clear();
        labelText.clear();
        Map<SkillTreeId, double[]> sums = new EnumMap<>(SkillTreeId.class);
        for (Skill node : webNodes) {
            double[] sum = sums.computeIfAbsent(node.getTree(), k -> new double[3]);
            sum[0] += node.getX();
            sum[1] += node.getY();
            sum[2]++;
        }
        sums.forEach((tree, sum) -> {
            if (sum[2] > 0) {
                labelCentroids.put(tree, new double[]{sum[0] / sum[2], sum[1] / sum[2]});
                labelText.put(tree, Component.translatable("skilltree.region." + tree.getId() + ".constellation")
                        .withStyle(ChatFormatting.ITALIC));
            }
        });
    }

    // ── World ↔ screen transform: screen = (world − pan) × zoom + chartCenter ──

    private double toScreenX(double worldX) {
        return (worldX - panX) * zoom + chartX + chartW / 2.0;
    }

    private double toScreenY(double worldY) {
        return (worldY - panY) * zoom + chartY + chartH / 2.0;
    }

    private double toWorldX(double screenX) {
        return (screenX - chartX - chartW / 2.0) / zoom + panX;
    }

    private double toWorldY(double screenY) {
        return (screenY - chartY - chartH / 2.0) / zoom + panY;
    }

    /** A star's diameter (px) before zoom. The chosen path's stand out from the rest. */
    private static int diameter(Skill node, boolean onPath) {
        return switch (node.getSize()) {
            case SMALL -> onPath ? 10 : 7;
            case NOTABLE -> onPath ? 12 : 9;
            case KEYSTONE -> onPath ? 18 : 13;
        };
    }

    private int drawnDiameter(Skill node) {
        if (isPolaris(node)) {
            return Math.max(12, (int) Math.round(28 * zoom));
        }
        return Math.max(5, (int) Math.round(diameter(node, chosenNodes.contains(node.getId())) * Math.min(zoom, 1.4)));
    }

    private boolean isPolaris(Skill node) {
        return node.isRoot() && node.getTree().getAudience() == SkillTreeId.Audience.WIZARD;
    }

    // ── Input ──

    @Override
    public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
        if (confirm.isOpen()) {
            return true;
        }
        if (event.button() == 0 && overChart(event.x(), event.y())) {
            panX -= dragX / zoom;
            panY -= dragY / zoom;
            panned = true;
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (confirm.isOpen()) {
            return true;
        }
        if (cardShown() && layout.card().contains(mouseX, mouseY)) {
            cardScroll = Math.clamp(cardScroll - (int) Math.round(scrollY * SCROLL_STEP), 0,
                    Math.max(0, cardHeight - cardBox().h()));
            return true;
        }
        if (!overChart(mouseX, mouseY)) {
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }
        zoomAbout(mouseX, mouseY, scrollY > 0 ? 1.15 : 1.0 / 1.15);
        return true;
    }

    /** Zoom keeping the world point under {@code (anchorX, anchorY)} pinned there. */
    private void zoomAbout(double anchorX, double anchorY, double factor) {
        double worldX = toWorldX(anchorX);
        double worldY = toWorldY(anchorY);
        zoom = Math.clamp(zoom * factor, MIN_ZOOM, MAX_ZOOM);
        panX = worldX - (anchorX - chartX - chartW / 2.0) / zoom;
        panY = worldY - (anchorY - chartY - chartH / 2.0) / zoom;
    }

    private void zoomAboutChartCenter(double factor) {
        zoomAbout(chartX + chartW / 2.0, chartY + chartH / 2.0, factor);
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        if (confirm.mouseClicked(event.x(), event.y())) {
            // The press closed or stayed in the modal; its release must not land on a node under it.
            swallowRelease = true;
            return true;
        }
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        setFocused(null); // a click on the sheet leaves the search field
        if (event.button() == 0) {
            for (int i = 0; i < paths.size(); i++) {
                if (layout.row(i).contains(event.x(), event.y())) {
                    choose(paths.get(i));
                    minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                            net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0f));
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
        if (confirm.isOpen() || swallowRelease) {
            swallowRelease = false;
            return true;
        }
        // Right-click unlearns one level. The server quotes, charges and re-checks connectivity; the card has
        // already told the player the price, and a refusal comes back as a toast naming what would be cut off.
        if (event.button() == 1 && hoveredNode != null && !panned
                && ClientSkillDataState.get().getSkillLevel(hoveredNode.getId()) > 0) {
            ClientPacketDistributor.sendToServer(
                    at.koopro.wizardsandbeasts.network.skill.SkillRespecC2SPayload.unlearn(hoveredNode.getId()));
            return true;
        }
        if (event.button() == 0) {
            boolean wasPan = panned;
            panned = false;
            if (!wasPan && hoveredNode != null) {
                tryAllocate(hoveredNode);
                return true;
            }
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (confirm.keyPressed(event.key())) {
            return true;
        }
        if (search != null && search.isFocused()
                && (event.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER || event.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER)) {
            nextFound();
            return true;
        }
        return super.keyPressed(event);
    }

    /**
     * Client-side pre-check is cosmetic UX only — the server re-validates everything
     * (adjacency, cap, affordability, audience) in {@code SkillSystemAPI.evaluateUnlock}.
     */
    private void tryAllocate(Skill node) {
        if (sealedTrees.contains(node.getTree())) {
            return; // sealed region: the server would refuse anyway
        }
        if (ClientSkillDataState.get().getSkillLevel(node.getId()) >= node.getMaxLevel()) {
            return;
        }
        ClientPacketDistributor.sendToServer(new SkillUnlockC2SPayload(node.getId()));
    }

    private boolean cardShown() {
        return chosen != null && (layout.cardBeside() || cardOpen);
    }

    /** The chart, unless a small window's card lies over it. */
    private boolean overChart(double mouseX, double mouseY) {
        return layout.chart().contains(mouseX, mouseY) && (layout.cardBeside() || !cardShown());
    }

    private boolean onCanvas(double screenX, double screenY) {
        return screenX >= chartX - CULL_PAD && screenX <= chartX + chartW + CULL_PAD
                && screenY >= chartY - CULL_PAD && screenY <= chartY + chartH + CULL_PAD;
    }

    // ── Render ──

    @Override
    public void render(GuiGraphics graphics, int realMouseX, int realMouseY, float partialTick) {
        // While the modal is up nothing under it may light up or open a card.
        int mouseX = confirm.isOpen() ? -1 : realMouseX;
        int mouseY = confirm.isOpen() ? -1 : realMouseY;
        this.renderMenuBackground(graphics);
        refreshWeb(); // hot-swap: a /reload definition resync replaces the cached list instance
        PlayerSkillData data = ClientSkillDataState.get();
        if (startOver != null) {
            startOver.active = !data.getUnlockedSkills().isEmpty();
        }

        drawSheet(graphics);
        drawColumn(graphics, data, mouseX, mouseY);
        if (layout.cardBeside() || !cardShown()) {
            drawChart(graphics, data, mouseX, mouseY);
        } else {
            hoveredNode = null;
        }
        drawHint(graphics);
        if (chosen != null && cardShown()) {
            cardScroll = Math.clamp(cardScroll, 0, Math.max(0, cardHeight - cardBox().h()));
            cardHeight = SkillPathPanel.renderCard(graphics, font, cardBox(), cardScroll, chosen,
                    data.getUnlockedSkills(), ClientVocationCache.primary());
        }

        super.render(graphics, mouseX, mouseY, partialTick);

        if (hoveredNode != null) {
            SkillTreeRenderHelper.renderTooltipCard(graphics, font, hoveredNode, mouseX, mouseY,
                    data.getSkillLevel(hoveredNode.getId()), data.getSkillPoints(),
                    hoveredNode.isRoot() || hasAllocatedNeighbor(data, hoveredNode),
                    sealedTrees.contains(hoveredNode.getTree()),
                    prerequisiteNames(hoveredNode), unallocatedNeighbourNames(hoveredNode, data),
                    buildNotes(hoveredNode, data));
        }
        confirm.render(graphics, font, width, height, realMouseX, realMouseY);
    }

    /** The card's own column, or the chart's sheet with a margin when it lies over the chart. */
    private SkillWebLayout.Rect cardBox() {
        SkillWebLayout.Rect card = layout.card();
        return layout.cardBeside() ? card
                : new SkillWebLayout.Rect(card.x() + 6, card.y() + 4, card.w() - 16, card.h() - 8);
    }

    /** One flat sheet of vellum with a double border, and the chart's frame on it. */
    private void drawSheet(GuiGraphics g) {
        SkillWebLayout.Rect p = layout.panel();
        g.fill(p.x(), p.y(), p.right(), p.bottom(), SKIN.ink());
        g.fill(p.x() + 1, p.y() + 1, p.right() - 1, p.bottom() - 1, SKIN.base());
        McStylePanel.drawBorder(g, p.x() + 2, p.y() + 2, p.w() - 4, p.h() - 4, SKIN.ink(), SKIN.ink());
        McStylePanel.drawBorder(g, chartX - 1, chartY - 1, chartW + 2, chartH + 2, SKIN.ink(), SKIN.ink());
    }

    /** The paths, and under them what there is to spend. */
    private void drawColumn(GuiGraphics g, PlayerSkillData data, int mouseX, int mouseY) {
        SkillWebLayout.Rect column = layout.paths();
        g.drawString(font, Component.translatable(L + (paths.isEmpty() ? "title" : "paths")), column.x(),
                layout.headerY() + 4, SKIN.ink(), false);
        g.fill(column.x(), layout.headerY() + SkillWebLayout.HEADER_H, column.right(),
                layout.headerY() + SkillWebLayout.HEADER_H + 1, SKIN.ink());
        SkillPathPanel.renderList(g, font, layout, paths, chosen, data.getUnlockedSkills(), mouseX, mouseY);

        int y = layout.pointsY();
        if (!paths.isEmpty()) {
            g.fill(column.x(), y - 3, column.right(), y - 2, SKIN.ink());
        }
        int points = data.getSkillPoints();
        Component spend = points == 1 ? Component.translatable(L + "points.one") : Component.translatable(L + "points.spend", points);
        for (FormattedCharSequence line : font.split(spend, column.w())) {
            g.drawString(font, line, column.x(), y + 2, points > 0 ? WizardsPalette.PAGE_GOOD : SKIN.muted(), false);
            y += 10;
        }
        int cap = SkillSystemAPI.pointCapFor(audience == null ? SkillTreeId.Audience.WIZARD : audience);
        g.drawString(font, Component.translatable(L + "points.earned", data.getTotalPointsEarned(), cap),
                column.x(), y + 3, SKIN.muted(), false);
    }

    /** Under the chart: what a click does, or how the search is going. */
    private void drawHint(GuiGraphics g) {
        Component hint;
        if (searched.isBlank()) {
            hint = Component.translatable(L + "hint.take");
            if (font.width(hint) > chartW) {
                hint = Component.translatable(L + "hint.take_short");
            }
        } else {
            hint = found.isEmpty() ? Component.translatable(L + "search.none")
                    : found.size() == 1 ? Component.translatable(L + "search.one")
                    : Component.translatable(L + "search.many", foundAt + 1, found.size());
        }
        g.drawString(font, SkillPathPanel.fitted(font, hint.getString(), chartW), chartX, layout.hintY(), SKIN.muted(), false);
    }

    private void drawChart(GuiGraphics g, PlayerSkillData data, int mouseX, int mouseY) {
        g.enableScissor(chartX, chartY, chartX + chartW, chartY + chartH);
        g.fill(chartX, chartY, chartX + chartW, chartY + chartH, CHART_PAPER);
        drawSurveyRings(g);
        drawEdges(g, data);
        hoveredNode = drawNodes(g, data, mouseX, mouseY);
        drawNames(g, data);
        g.disableScissor();
    }

    /** Faint concentric survey rings centred on Polaris, one stretched sprite each. */
    private void drawSurveyRings(GuiGraphics graphics) {
        int cx = (int) Math.round(toScreenX(0));
        int cy = (int) Math.round(toScreenY(0));
        for (int worldR : SURVEY_RINGS) {
            int diameter = (int) Math.round(worldR * 2 * zoom);
            if (diameter >= 8) {
                McStylePanel.drawTintedCentered(graphics, SkillTreeChartTextures.SURVEY_RING, cx, cy, diameter, RING_INK);
            }
        }
    }

    /** A line is heavy ink once both its stars are taken, gold along the chosen path, and faint everywhere else. */
    private void drawEdges(GuiGraphics graphics, PlayerSkillData data) {
        for (int pass = 0; pass < 3; pass++) {
            for (Skill node : webNodes) {
                double ax = toScreenX(node.getX());
                double ay = toScreenY(node.getY());
                for (String neighborId : SkillTrees.clientNeighbors(node.getId())) {
                    if (neighborId.compareTo(node.getId()) <= 0) {
                        continue; // draw each symmetric edge once
                    }
                    Skill neighbor = SkillTrees.clientById(neighborId);
                    if (neighbor == null) {
                        continue;
                    }
                    boolean taken = data.getSkillLevel(node.getId()) >= 1 && data.getSkillLevel(neighborId) >= 1;
                    boolean gold = chosenNodes.contains(node.getId()) && chosenNodes.contains(neighborId);
                    if (pass != (taken ? 2 : gold ? 1 : 0)) {
                        continue; // faint first, so what matters lies on top
                    }
                    double bx = toScreenX(neighbor.getX());
                    double by = toScreenY(neighbor.getY());
                    if (!onCanvas(ax, ay) && !onCanvas(bx, by)) {
                        continue;
                    }
                    drawLine(graphics, ax, ay, bx, by, taken ? 2 : 1,
                            taken ? SKIN.ink() : gold ? SkillPathPanel.GOLD : LINE_FAINT);
                }
            }
        }
    }

    private static void drawLine(GuiGraphics graphics, double ax, double ay, double bx, double by,
                                 int stroke, int color) {
        McStylePanel.drawTexturedSegment(graphics, SkillTreeChartTextures.LEY_LINE, ax, ay, bx, by, stroke,
                SkillTreeChartTextures.LEY_LINE_W, SkillTreeChartTextures.LEY_LINE_H, color);
    }

    private @Nullable Skill drawNodes(GuiGraphics g, PlayerSkillData data, int mouseX, int mouseY) {
        Skill hovered = null;
        for (Skill node : webNodes) {
            int cx = (int) Math.round(toScreenX(node.getX()));
            int cy = (int) Math.round(toScreenY(node.getY()));
            if (!onCanvas(cx, cy)) {
                continue;
            }
            int size = drawnDiameter(node);
            int level = data.getSkillLevel(node.getId());
            boolean taken = level >= 1;
            boolean onPath = chosenNodes.contains(node.getId());
            boolean takeable = !sealedTrees.contains(node.getTree()) && level < node.getMaxLevel()
                    && (taken || node.isRoot() || hasAllocatedNeighbor(data, node));
            boolean hit = hovered == null && overChart(mouseX, mouseY) && within(cx, cy, size, mouseX, mouseY);
            if (hit) {
                hovered = node;
            }

            if (hit || found.contains(node)) {
                // A second ring around the star: thin ink under the cursor, red for what the search found.
                int ring = found.contains(node) ? WizardsPalette.PAGE_RUBRIC : SKIN.ink();
                disc(g, cx, cy, size + 7, ring);
                disc(g, cx, cy, size + 5, CHART_PAPER);
            }
            if (isPolaris(node)) {
                disc(g, cx, cy, size * 3 / 4, SKIN.base());
                McStylePanel.drawTintedCentered(g, SkillTreeChartTextures.STAR_POLARIS, cx, cy, size,
                        taken ? SKIN.ink() : SKIN.muted());
            } else if (taken) {
                disc(g, cx, cy, size, SKIN.ink());
            } else {
                // Weight says whether it can be taken now, so a colour-blind reader has it too.
                disc(g, cx, cy, size, onPath ? SkillPathPanel.GOLD : takeable ? SKIN.muted() : STAR_FAINT);
                disc(g, cx, cy, size - (takeable && size >= 8 ? 4 : 2), SKIN.base());
            }
            if (node.getMaxLevel() > 1 && zoom >= 0.5) {
                drawStarPips(g, cx, cy + size / 2 + WizardsAndBeastsUiTokens.SkillTree.PIP_GAP, level, node.getMaxLevel());
            }
        }
        return hovered;
    }

    /** A flat disc {@code diameter} px across. The sprite's disc fills three quarters of its square. */
    private static void disc(GuiGraphics g, int cx, int cy, int diameter, int colour) {
        Skill.Size sprite = diameter <= 14 ? Skill.Size.SMALL : diameter <= 21 ? Skill.Size.NOTABLE : Skill.Size.KEYSTONE;
        McStylePanel.drawTintedCentered(g, SkillTreeChartTextures.core(sprite), cx, cy,
                Math.max(2, Math.round(diameter * 4 / 3f)), colour);
    }

    private static boolean within(int cx, int cy, int size, int mouseX, int mouseY) {
        int r = Math.max(6, size / 2 + 2);
        double dx = mouseX - cx;
        double dy = mouseY - cy;
        return dx * dx + dy * dy <= (double) r * r;
    }

    /** Level pips as a row of tiny inked stars up to {@code level}, faint open circles for the rest. */
    private static void drawStarPips(GuiGraphics graphics, int cx, int y, int level, int maxLevel) {
        int pip = WizardsAndBeastsUiTokens.SkillTree.PIP_DRAW_SIZE;
        int spacing = WizardsAndBeastsUiTokens.SkillTree.PIP_SPACING;
        int startX = cx - ((maxLevel - 1) * spacing) / 2;
        for (int i = 0; i < maxLevel; i++) {
            boolean lit = i < level;
            McStylePanel.drawTintedCentered(graphics,
                    lit ? SkillTreeChartTextures.PIP_ON : SkillTreeChartTextures.PIP_OFF,
                    startX + i * spacing, y + pip / 2, pip,
                    lit ? SkillTreeChartTextures.CHART_INK
                            : SkillTreeChartTextures.CHART_INK_FAINT);
        }
    }

    /**
     * The stars' names: what the search found, then the chosen path, then — close in, or on a web without paths —
     * whatever else has room. Far out the regions are named instead.
     */
    private void drawNames(GuiGraphics g, PlayerSkillData data) {
        if (zoom < NAMES_FROM) {
            drawRegionNames(g);
        }
        List<Skill> named = new ArrayList<>(found);
        if (zoom >= NAMES_FROM) {
            for (Skill node : webNodes) {
                if (chosenNodes.contains(node.getId()) && !found.contains(node)) {
                    named.add(node);
                }
            }
            if (zoom >= ALL_NAMES_FROM || paths.isEmpty()) {
                for (Skill node : webNodes) {
                    if (!chosenNodes.contains(node.getId()) && !found.contains(node)) {
                        named.add(node);
                    }
                }
            }
        }
        NodeLabels labels = new NodeLabels(chartX, chartY, chartW, chartH);
        named.removeIf(node -> !layout.chart().contains(toScreenX(node.getX()), toScreenY(node.getY())));
        for (Skill node : named) {
            labels.keepClear((int) Math.round(toScreenX(node.getX())), (int) Math.round(toScreenY(node.getY())),
                    drawnDiameter(node) / 2);
        }
        for (Skill node : named) {
            String name = nameOf(node);
            NodeLabels.Spot spot = labels.place((int) Math.round(toScreenX(node.getX())),
                    (int) Math.round(toScreenY(node.getY())), drawnDiameter(node) / 2, font.width(name));
            if (spot == null) {
                continue;
            }
            int ink = found.contains(node) ? WizardsPalette.PAGE_RUBRIC
                    : data.getSkillLevel(node.getId()) >= 1 ? SKIN.ink()
                    : chosenNodes.contains(node.getId()) ? GOLD_TEXT : SKIN.muted();
            // Paper under the name, so a line never runs through it.
            g.fill(spot.x() - 1, spot.y() - 1, spot.x() + spot.w() + 1, spot.y() + 9, CHART_PAPER);
            g.drawString(font, name, spot.x(), spot.y(), ink, false);
        }
    }

    /** Each region's constellation, glyph and name, at the middle of its stars. */
    private void drawRegionNames(GuiGraphics graphics) {
        int glyph = WizardsAndBeastsUiTokens.SkillTree.LABEL_GLYPH_SIZE;
        int gap = WizardsAndBeastsUiTokens.SkillTree.LABEL_GLYPH_GAP;
        for (Map.Entry<SkillTreeId, double[]> entry : labelCentroids.entrySet()) {
            Component text = labelText.get(entry.getKey());
            if (text == null) {
                continue;
            }
            int cx = (int) Math.round(toScreenX(entry.getValue()[0]));
            int cy = (int) Math.round(toScreenY(entry.getValue()[1]));
            if (!onCanvas(cx, cy)) {
                continue;
            }
            int groupW = glyph + gap + font.width(text);
            // Slid inside the chart rather than cut by its edge.
            int margin = 4;
            int x = Math.max(chartX + margin, Math.min(cx - groupW / 2, chartX + chartW - margin - groupW));
            cy = Math.max(chartY + margin + glyph / 2, Math.min(cy, chartY + chartH - margin - glyph / 2));
            graphics.fill(x - 2, cy - glyph / 2 - 1, x + groupW + 2, cy + glyph / 2 + 1, CHART_PAPER);
            McStylePanel.drawTintedCentered(graphics, SkillTreeChartTextures.regionGlyph(entry.getKey()),
                    x + glyph / 2, cy, glyph, SkillTreeChartTextures.regionTint(entry.getKey()));
            graphics.drawString(font, text, x + glyph + gap, cy - font.lineHeight / 2,
                    SkillTreeChartTextures.regionTextInk(entry.getKey()), false);
        }
    }

    /**
     * The build layer's lines on a node card: which builds the node is part of (and at what depth), what a closed
     * capstone still needs, and what unlearning it would cost or cut off.
     */
    private List<SkillTreeRenderHelper.Note> buildNotes(Skill node, PlayerSkillData data) {
        List<SkillTreeRenderHelper.Note> notes = new java.util.ArrayList<>();
        var tags = at.koopro.wizardsandbeasts.skill.build.Builds.tagsOf(node.getId());
        if (!tags.isEmpty()) {
            net.minecraft.network.chat.MutableComponent line = Component.empty();
            for (int i = 0; i < tags.size(); i++) {
                if (i > 0) {
                    line.append(", ");
                }
                line.append(Component.translatable("skill.wizards_and_beasts.build.tag",
                        Component.translatable(tags.get(i).getKey().nameKey()),
                        Component.translatable(tags.get(i).getValue().translationKey())));
            }
            notes.add(new SkillTreeRenderHelper.Note(line, at.koopro.wizardsandbeasts.client.gui.WizardsPalette.PAGE_RUBRIC));
        }

        var archetypes = at.koopro.wizardsandbeasts.skill.build.Builds.all();
        String refusal = at.koopro.wizardsandbeasts.skill.build.BuildRules.capstoneRefusal(node.getId(),
                data.getUnlockedSkills(), archetypes, at.koopro.wizardsandbeasts.module.ModuleManager::isEnabled);
        if (refusal != null) {
            var owner = at.koopro.wizardsandbeasts.skill.build.BuildRules.capstoneOwner(node.getId(), archetypes);
            Component detail = switch (refusal) {
                case at.koopro.wizardsandbeasts.skill.build.BuildRules.CAPSTONE_SHALLOW -> Component.translatable(
                        "skill.wizards_and_beasts.build.capstone.shallow",
                        owner.map(a -> a.pathway().capstoneDepth()
                                - at.koopro.wizardsandbeasts.skill.build.BuildRules.allocatedIn(a,
                                at.koopro.wizardsandbeasts.skill.build.BuildTier.ADVANCED, data.getUnlockedSkills()))
                                .orElse(1));
                case at.koopro.wizardsandbeasts.skill.build.BuildRules.CAPSTONE_TAKEN -> Component.translatable(
                        "skill.wizards_and_beasts.build.capstone.taken",
                        at.koopro.wizardsandbeasts.skill.build.BuildRules.heldCapstone(data.getUnlockedSkills(), archetypes)
                                .map(a -> (Component) Component.translatable(a.nameKey())).orElse(Component.empty()));
                default -> Component.translatable("skill.wizards_and_beasts.build.capstone.sealed");
            };
            notes.add(new SkillTreeRenderHelper.Note(detail, at.koopro.wizardsandbeasts.client.gui.WizardsPalette.PAGE_BAD));
        } else if (at.koopro.wizardsandbeasts.skill.build.BuildRules.capstoneOwner(node.getId(), archetypes).isPresent()
                && data.getSkillLevel(node.getId()) <= 0) {
            notes.add(new SkillTreeRenderHelper.Note(
                    Component.translatable("skill.wizards_and_beasts.build.capstone.one_mastery"),
                    at.koopro.wizardsandbeasts.client.gui.WizardsPalette.PAGE_RUBRIC));
        }

        if (data.getSkillLevel(node.getId()) > 0) {
            var stranded = at.koopro.wizardsandbeasts.skill.build.Builds.clientStrandedBy(node.getId(), data.getUnlockedSkills());
            if (!stranded.isEmpty()) {
                notes.add(new SkillTreeRenderHelper.Note(Component.translatable(
                        "skill.wizards_and_beasts.respec.hint.stranded", stranded.size()),
                        GuiSkin.STAR_CHART.muted()));
            } else {
                var terms = ClientSkillDataState.respecTerms();
                long fee = at.koopro.wizardsandbeasts.skill.build.RespecPricing.unlearnFee(node.getPointCost(),
                        terms.unlearnPerPointKnuts(), terms.respecCapKnuts(), terms.unlearnPerPointKnuts() > 0);
                Component price = fee > 0
                        ? Component.literal(at.koopro.wizardsandbeasts.currency.vault.CurrencyHelper.formatFromKnuts(fee))
                        : Component.translatable("skill.wizards_and_beasts.respec.fee.free");
                notes.add(new SkillTreeRenderHelper.Note(Component.translatable(
                        "skill.wizards_and_beasts.respec.hint.unlearn", node.getPointCost(), price),
                        GuiSkin.STAR_CHART.muted()));
            }
        }
        return notes;
    }

    /**
     * The neighbours that would open this node, by display name.
     *
     * <p>Allocation needs any one edge-neighbour at level 1 or more, so the answer is a list and the
     * tooltip says "any of". Empty for a root node, which needs nothing.
     */
    private List<Component> prerequisiteNames(Skill node) {
        if (node.isRoot()) {
            return List.of();
        }
        List<Component> names = new java.util.ArrayList<>();
        for (String neighborId : SkillTrees.clientNeighbors(node.getId())) {
            Skill neighbor = SkillTrees.clientById(neighborId);
            if (neighbor != null) {
                names.add(Component.literal(
                        SkillTreeRenderHelper.resolveDisplayName(neighbor.getDisplayName())));
            }
        }
        return names;
    }

    /**
     * What taking this node would open next: its neighbours the player has not taken yet.
     *
     * <p>The same edge list the prerequisites come from, read the other way round. A web has no direction, so
     * "leads to" and "requires" are the same neighbours seen from either side of the point you are standing on
     * — which is exactly why the card only prints this for a node the player has not allocated.
     */
    private List<Component> unallocatedNeighbourNames(Skill node, PlayerSkillData data) {
        List<Component> names = new java.util.ArrayList<>();
        for (String neighborId : SkillTrees.clientNeighbors(node.getId())) {
            if (data.getSkillLevel(neighborId) >= 1) {
                continue;
            }
            Skill neighbor = SkillTrees.clientById(neighborId);
            if (neighbor != null) {
                names.add(Component.literal(
                        SkillTreeRenderHelper.resolveDisplayName(neighbor.getDisplayName())));
            }
        }
        return names;
    }

    private static boolean hasAllocatedNeighbor(PlayerSkillData data, Skill node) {
        for (String neighborId : SkillTrees.clientNeighbors(node.getId())) {
            if (data.getSkillLevel(neighborId) >= 1) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
