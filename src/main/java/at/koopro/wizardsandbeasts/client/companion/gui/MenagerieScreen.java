package at.koopro.wizardsandbeasts.client.companion.gui;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.client.companion.ClientCompanionState;
import at.koopro.wizardsandbeasts.client.gui.McStylePanel;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.ui.ConfirmDialog;
import at.koopro.wizardsandbeasts.client.gui.ui.Ui;
import at.koopro.wizardsandbeasts.client.gui.ui.UiSurface;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.client.gui.ui.UiTooltips;
import at.koopro.wizardsandbeasts.client.gui.util.Whereabouts;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedTextField;
import at.koopro.wizardsandbeasts.creature.companion.CompanionCommand;
import at.koopro.wizardsandbeasts.creature.companion.CompanionRoster;
import at.koopro.wizardsandbeasts.creature.companion.CompanionRules;
import at.koopro.wizardsandbeasts.creature.companion.CompanionStage;
import at.koopro.wizardsandbeasts.creature.companion.PersonalityTrait;
import at.koopro.wizardsandbeasts.network.companion.CompanionActionC2SPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The companions screen: a keeper's cork pinboard in a walnut frame. Each companion is a card pinned to the cork with
 * its portrait, name and stage; the chosen one has the sheet on the right, with what it likes, how it is, where it was
 * last seen, what comes next between you, and the orders it takes today.
 *
 * <p>A front end on the roster the server syncs ({@link ClientCompanionState}) and on
 * {@link CompanionActionC2SPayload}: the server checks every order, name and release. Letting one go asks first, with
 * the kit's danger dialog (a click, never Enter).
 */
@NullMarked
public final class MenagerieScreen extends Screen {

    private static final String SHEET_KEY = "gui.wizards_and_beasts.character_sheet.beasts.";
    private static final String KEY = "gui.wizards_and_beasts.menagerie.";
    private static final UiSurface S = UiSurface.PAGE;

    static final int W = 320;
    static final int H = 220;
    private static final int BORDER = 8;
    private static final int CARD_X = 16;
    private static final int CARD_W = 100;
    private static final int CARD_H = 36;
    private static final int CARD_STEP = 42;
    private static final int TOP_Y = 22;
    private static final int CARD_PORTRAIT = 28;
    private static final int SHEET_X = 126;
    private static final int SHEET_W = 176;
    private static final int SHEET_H = 180;
    private static final int PAD = 6;
    private static final int PORTRAIT = 56;
    /** Where the values of the sheet's rows start, from its text edge. */
    private static final int VALUE_X = 48;
    private static final int ROW = 11;
    private static final int BUTTON_H = 12;
    /** How much of its frame a creature's hitbox fills; models outgrow it a little. */
    private static final float PORTRAIT_FILL = 0.75f;

    private static final Identifier FRAME = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID,
            "textures/gui/container/wardrobe/frame.png");
    private static final Identifier CORK = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID,
            "textures/gui/menagerie/cork.png");
    private static final Identifier PIN = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID,
            "textures/gui/menagerie/pin.png");
    private static final int BRASS = 0xFFD4A84A;
    private static final int BRASS_DARK = 0xFF7A5418;

    private record Hit(int x, int y, int w, int h, Runnable action) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private final List<Hit> hits = new ArrayList<>();
    private final Map<Identifier, @Nullable LivingEntity> models = new HashMap<>();
    private final ConfirmDialog confirm = new ConfirmDialog();
    private @Nullable UUID selected;
    /** The companion being named, while the name field is open. */
    private @Nullable UUID naming;
    private @Nullable ThemedTextField nameField;
    private int scroll;
    private int left;
    private int top;

    public MenagerieScreen() {
        super(Component.translatable(KEY + "title"));
    }

    @Override
    protected void init() {
        String typed = nameField == null ? "" : nameField.getValue();
        nameField = null;
        left = (width - W) / 2;
        top = (height - H) / 2;
        // Ask for a fresh roster, as the sheet does: positions and health move while the screen is shut.
        ClientPacketDistributor.sendToServer(new CompanionActionC2SPayload(new UUID(0, 0),
                CompanionActionC2SPayload.Action.REFRESH, CompanionCommand.FOLLOW));
        if (naming != null) {
            openNameField(naming, typed); // resized while writing
        }
    }

    @Override
    public void render(GuiGraphics g, int realMouseX, int realMouseY, float partialTick) {
        int mouseX = confirm.isOpen() ? -1 : realMouseX;
        int mouseY = confirm.isOpen() ? -1 : realMouseY;
        hits.clear();
        drawBoard(g);
        CompanionRoster roster = ClientCompanionState.get();
        List<UUID> ids = new ArrayList<>(roster.entries().keySet());
        if (naming != null && !roster.entries().containsKey(naming)) {
            closeNameField();
        }
        if (ids.isEmpty()) {
            paper(g, left + SHEET_X, top + TOP_Y, SHEET_W, SHEET_H);
            Ui.emptyState(g, font, S, new Ui.Rect(left + SHEET_X + PAD, top + TOP_Y + PAD, SHEET_W - 2 * PAD,
                    SHEET_H - 2 * PAD), Component.translatable(SHEET_KEY + "none"),
                    Component.translatable(SHEET_KEY + "none_hint"));
        } else {
            if (selected == null || !roster.entries().containsKey(selected)) {
                selected = ids.getFirst();
            }
            drawCards(g, roster, ids, mouseX, mouseY);
            CompanionRoster.Entry entry = roster.entries().get(selected);
            if (entry != null) {
                drawSheet(g, selected, entry, mouseX, mouseY);
            }
        }
        // the name field lies on the sheet, so the widgets come after it
        super.render(g, mouseX, mouseY, partialTick);
        confirm.render(g, font, width, height, realMouseX, realMouseY);
    }

    private void drawBoard(GuiGraphics g) {
        McStylePanel.drawNineSliceTiled(g, FRAME, left, top, W, H, 32, BORDER);
        McStylePanel.drawNineSliceTiled(g, CORK, left + BORDER, top + BORDER, W - 2 * BORDER, H - 2 * BORDER, 32, 0);
        // inner shadow where the cork meets the frame
        g.fill(left + BORDER, top + BORDER, left + W - BORDER, top + BORDER + 2, 0x50000000);
        g.fill(left + BORDER, top + BORDER, left + BORDER + 2, top + H - BORDER, 0x50000000);
        int plateW = font.width(title) + 10;
        int px = left + (W - plateW) / 2;
        g.fill(px, top + 1, px + plateW, top + 11, BRASS_DARK);
        g.fill(px + 1, top + 2, px + plateW - 1, top + 10, BRASS);
        g.drawString(font, title, px + 5, top + 2, 0xFF3A2808, false);
    }

    /** A sheet of paper pinned to the cork. */
    private static void paper(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x + 2, y + 2, x + w + 2, y + h + 2, 0x40000000);
        McStylePanel.drawThemedSlip(g, x, y, w, h);
        g.blit(RenderPipelines.GUI_TEXTURED, PIN, x + w / 2 - 3, y - 3, 0f, 0f, 7, 7, 7, 7);
    }

    private static int visibleCards() {
        return (H - TOP_Y - BORDER) / CARD_STEP;
    }

    private void drawCards(GuiGraphics g, CompanionRoster roster, List<UUID> ids, int mouseX, int mouseY) {
        int rows = visibleCards();
        scroll = Mth.clamp(scroll, 0, Math.max(0, ids.size() - rows));
        for (int r = 0; r < rows && scroll + r < ids.size(); r++) {
            UUID id = ids.get(scroll + r);
            CompanionRoster.Entry e = roster.entries().get(id);
            if (e == null) {
                continue;
            }
            int x = left + CARD_X;
            int y = top + TOP_Y + r * CARD_STEP;
            boolean chosen = id.equals(selected);
            Ui.Rect card = new Ui.Rect(x, y, CARD_W, CARD_H);
            paper(g, x, y, CARD_W, CARD_H);
            if (chosen) {
                g.renderOutline(x, y, CARD_W, CARD_H, WizardsPalette.PAGE_RUBRIC);
            } else if (card.contains(mouseX, mouseY)) {
                g.fill(x + 1, y + 1, x + CARD_W - 1, y + CARD_H - 1, S.hoverWash());
            }
            portrait(g, new Ui.Rect(x + 4, y + 4, CARD_PORTRAIT, CARD_PORTRAIT), e, mouseX, mouseY);
            int tx = x + CARD_PORTRAIT + 9;
            int tw = CARD_W - CARD_PORTRAIT - 14;
            boolean named = !e.name().isEmpty();
            Component name = named ? Component.literal(e.name()) : Component.translatable(KEY + "unnamed");
            boolean cut = UiText.drawFit(g, font, S, name, tx, y + 5, tw, named && e.alive() ? S.ink() : S.ink3());
            UiTooltips.ifTruncated(g, font, cut && named, name, card, mouseX, mouseY);
            UiText.drawFit(g, font, S, stageOf(e), tx, y + 16, tw, stageColour(e));
            if (e.alive()) {
                bar(g, tx, y + 28, tw, e.bond() / (float) Math.max(1, e.maxBond()), WizardsPalette.PAGE_RUBRIC);
            }
            hits.add(new Hit(x, y, CARD_W, CARD_H, () -> choose(id)));
        }
        if (ids.size() > rows) {
            String more = (scroll + 1) + "-" + (scroll + rows) + " / " + ids.size();
            g.drawString(font, more, left + CARD_X + CARD_W - font.width(more), top + H - 24, 0xFFF0E0C0, true);
        }
    }

    private void choose(UUID id) {
        closeNameField();
        selected = id;
    }

    private void drawSheet(GuiGraphics g, UUID id, CompanionRoster.Entry e, int mouseX, int mouseY) {
        paper(g, left + SHEET_X, top + TOP_Y, SHEET_W, SHEET_H);
        int x = left + SHEET_X + PAD;
        int y = top + TOP_Y + 8;
        int w = SHEET_W - 2 * PAD;
        portrait(g, new Ui.Rect(x, y, PORTRAIT, PORTRAIT), e, mouseX, mouseY);
        int sx = x + PORTRAIT + 6;
        int sw = w - PORTRAIT - 6;
        drawTitle(g, id, e, sx, y, sw, mouseX, mouseY);
        if (e.alive()) {
            Ui.statRow(g, font, S, sx, y + 15, sw, Component.translatable(SHEET_KEY + "bond"),
                    Component.literal(Integer.toString(e.bond())));
            bar(g, sx, y + 25, sw, e.bond() / (float) Math.max(1, e.maxBond()), WizardsPalette.PAGE_RUBRIC);
            int goal = Math.max(1, e.stage().atLeast(CompanionStage.TRAINED) ? e.masteredAt() : e.trainedAt());
            Ui.statRow(g, font, S, sx, y + 32, sw, Component.translatable(SHEET_KEY + "training"),
                    Component.literal(Integer.toString(e.training())));
            bar(g, sx, y + 42, sw, e.training() / (float) goal, WizardsPalette.GILT_DARK);
            UiText.drawFit(g, font, S, Component.translatable(KEY + "health", Mth.ceil(e.health()),
                    Mth.ceil(e.maxHealth())), sx, y + 49, sw, S.ink2());
        } else {
            UiText.drawFit(g, font, S, stageOf(e), sx, y + 15, sw, S.ink3());
        }

        y += PORTRAIT + 5;
        if (!e.name().isEmpty()) {
            y = row(g, x, y, w, Component.translatable(KEY + "kind"), speciesOf(e), mouseX, mouseY);
        }
        if (e.alive() && !e.likes().isEmpty()) {
            y = row(g, x, y, w, Component.translatable(KEY + "likes"), likes(e), mouseX, mouseY);
        }
        if (!e.traits().isEmpty()) {
            String traits = String.join(", ", e.traits().stream()
                    .map(t -> Component.translatable(PersonalityTrait.key(t)).getString().toLowerCase(Locale.ROOT)).toList());
            y = row(g, x, y, w, Component.translatable(KEY + "nature"), Component.literal(traits), mouseX, mouseY);
        }
        y = row(g, x, y, w, Component.translatable(KEY + (e.alive() ? "where" : "rests")), whereabouts(e), mouseX, mouseY);
        if (!e.alive()) {
            return;
        }
        Optional<CompanionRules.NextStep> next = CompanionRules.nextStep(e.stage(), e.marks(), e.trainedAt(),
                e.masteredAt(), e.bond(), e.training());
        if (next.isPresent()) {
            CompanionRules.NextStep step = next.get();
            Component label = step.training() > 0 || step.bond() == 0 ? Component.translatable(KEY + "next.training")
                    : Component.translatable(KEY + "next.bond", step.bond());
            y = row(g, x, y, w, label, nextText(step), mouseX, mouseY);
        }
        Ui.hairline(g, S, x, y + 1, w);
        drawOrders(g, id, e, x, y + 5, w, mouseX, mouseY);
    }

    /** The name with its button, or the field a new name is being written in. */
    private void drawTitle(GuiGraphics g, UUID id, CompanionRoster.Entry e, int x, int y, int w, int mouseX, int mouseY) {
        boolean writing = id.equals(naming);
        int titleW = w;
        if (e.alive()) {
            Component label = Component.translatable(KEY + (writing ? "name_save" : e.name().isEmpty() ? "name_it" : "rename"));
            int bw = font.width(label) + 6;
            button(g, x + w - bw, y - 1, bw, label, false, mouseX, mouseY,
                    writing ? this::saveName : () -> openNameField(id, e.name()));
            titleW = w - bw - 4;
        }
        if (writing && nameField != null) {
            nameField.setPosition(x, y - 1);
            nameField.setWidth(titleW);
            return;
        }
        Component title = nameOf(e);
        boolean cut = UiText.drawFit(g, font, S, title, x, y + 1, titleW, S.heading());
        UiTooltips.ifTruncated(g, font, cut, title, new Ui.Rect(x, y, titleW, ROW), mouseX, mouseY);
    }

    private void drawOrders(GuiGraphics g, UUID id, CompanionRoster.Entry e, int x, int y, int w, int mouseX, int mouseY) {
        Component heading = Component.translatable(SHEET_KEY + "orders");
        g.drawString(font, heading, x, y, S.heading(), false);
        Component now = e.told() ? Component.translatable(KEY + "now", lower(Component.translatable(e.mode().key())))
                : Component.translatable(KEY + "now.free");
        if (!e.usable().isEmpty()) {
            UiText.drawRight(g, font, S, now, x + w, y, S.ink2());
        }
        y += 10;
        // Letting it go keeps the bottom line to itself; the orders flow above it.
        int bottom = top + TOP_Y + SHEET_H - BUTTON_H - 4;
        int bx = x;
        for (CompanionCommand command : e.usable()) {
            Component label = Component.translatable(command.key());
            int bw = font.width(label) + 6;
            if (bx + bw > x + w) {
                bx = x;
                y += BUTTON_H + 1;
            }
            button(g, bx, y, bw, label, e.told() && command == e.mode(), mouseX, mouseY,
                    () -> send(id, CompanionActionC2SPayload.Action.COMMAND, command));
            bx += bw + 3;
        }
        Component release = Component.translatable(KEY + "release");
        int rw = font.width(release) + 6;
        int rx = x + w - rw;
        boolean over = new Ui.Rect(rx, bottom, rw, BUTTON_H).contains(mouseX, mouseY);
        if (over) {
            g.fill(rx, bottom, rx + rw, bottom + BUTTON_H, S.hoverWash());
        }
        g.renderOutline(rx, bottom, rw, BUTTON_H, WizardsPalette.PAGE_BAD);
        g.drawString(font, release, rx + 3, bottom + 2, WizardsPalette.PAGE_BAD, false);
        hits.add(new Hit(rx, bottom, rw, BUTTON_H, () -> confirm.open(
                Component.translatable(KEY + "release.title", nameOf(e)), Component.translatable(KEY + "release.body"),
                release, Component.translatable("gui.cancel"), McStylePanel.ButtonTone.DANGER,
                () -> send(id, CompanionActionC2SPayload.Action.RELEASE, CompanionCommand.FOLLOW))));

        List<String> locked = e.commands().stream().filter(c -> !e.usable().contains(c))
                .map(c -> lower(Component.translatable(c.key()))).toList();
        if (e.usable().isEmpty()) {
            UiText.drawFit(g, font, S, Component.translatable(KEY + "no_orders"), x, y + 2, w, S.ink3());
        }
        if (!locked.isEmpty()) {
            Component later = Component.translatable(KEY + "later", String.join(", ", locked));
            int lw = rx - x - 4;
            boolean cut = UiText.drawFit(g, font, S, later, x, bottom + 2, lw, S.ink3());
            UiTooltips.ifTruncated(g, font, cut, later, new Ui.Rect(x, bottom, lw, BUTTON_H), mouseX, mouseY);
        }
    }

    private int row(GuiGraphics g, int x, int y, int w, Component label, Component value, int mouseX, int mouseY) {
        UiText.drawFit(g, font, S, label, x, y, VALUE_X - 3, S.ink3());
        boolean cut = UiText.drawFit(g, font, S, value, x + VALUE_X, y, w - VALUE_X, S.ink());
        UiTooltips.ifTruncated(g, font, cut, value, new Ui.Rect(x, y, w, ROW), mouseX, mouseY);
        return y + ROW;
    }

    private static Component nextText(CompanionRules.NextStep step) {
        return switch (step.step()) {
            case TAKES_ORDERS -> Component.translatable(KEY + "next.takes_orders");
            case FOLLOWS -> Component.translatable(KEY + "next.follows");
            case TRAINED -> Component.translatable(KEY + "next.trained", step.training());
            case MASTERED -> step.bond() == 0 ? Component.translatable(KEY + "next.mastered", step.training())
                    : step.training() == 0 ? Component.translatable(KEY + "next.mastered_bond")
                    : Component.translatable(KEY + "next.mastered_both", step.training(), step.bond());
        };
    }

    private static Component likes(CompanionRoster.Entry e) {
        List<String> names = new ArrayList<>();
        for (String id : e.likes()) {
            Identifier item = Identifier.tryParse(id);
            if (item != null && BuiltInRegistries.ITEM.containsKey(item)) {
                names.add(lower(Component.translatable(BuiltInRegistries.ITEM.getValue(item).getDescriptionId())));
            }
        }
        return Component.literal(String.join(", ", names));
    }

    /** Distance and direction in this world; elsewhere, the name of the world it is in. */
    private Component whereabouts(CompanionRoster.Entry e) {
        if (minecraft != null && minecraft.player != null
                && minecraft.player.level().dimension().identifier().toString().equals(e.dimension())) {
            return Whereabouts.of(minecraft.player.position(), new Vec3(e.x() + 0.5, e.y(), e.z() + 0.5));
        }
        String path = e.dimension().substring(e.dimension().indexOf(':') + 1);
        return Component.literal(path.replace('_', ' ').replace('/', ' '));
    }

    private static String lower(Component text) {
        return text.getString().toLowerCase(Locale.ROOT);
    }

    private void openNameField(UUID id, String current) {
        closeNameField();
        Component narration = Component.translatable(KEY + "name_it");
        ThemedTextField field = new ThemedTextField(font, left + SHEET_X, top + TOP_Y, 78, BUTTON_H + 1, narration);
        field.setMaxLength(CompanionRules.MAX_NAME_LENGTH);
        field.setValue(current);
        naming = id;
        nameField = addRenderableWidget(field);
        setFocused(field);
    }

    private void closeNameField() {
        if (nameField != null) {
            removeWidget(nameField);
        }
        nameField = null;
        naming = null;
    }

    private void saveName() {
        if (naming != null && nameField != null) {
            ClientPacketDistributor.sendToServer(CompanionActionC2SPayload.named(naming, nameField.getValue()));
        }
        closeNameField();
    }

    private void button(GuiGraphics g, int x, int y, int w, Component label, boolean chosen, int mouseX, int mouseY,
                        Runnable action) {
        boolean over = new Ui.Rect(x, y, w, BUTTON_H).contains(mouseX, mouseY);
        McStylePanel.drawThemedButton(g, x, y, w, BUTTON_H,
                chosen ? McStylePanel.ButtonTone.SELECT : McStylePanel.ButtonTone.NEUTRAL,
                McStylePanel.ControlState.of(true, over));
        g.drawString(font, label, x + (w - font.width(label)) / 2, y + 2, S.ink(), false);
        hits.add(new Hit(x, y, w, BUTTON_H, action));
    }

    private static void bar(GuiGraphics g, int x, int y, int w, float f, int colour) {
        g.fill(x, y, x + w, y + 3, WizardsPalette.PAGE_SHADE);
        g.fill(x, y, x + Math.round(Mth.clamp(f, 0f, 1f) * w), y + 3, colour);
    }

    /** The creature in its frame, as large as the frame allows; an empty frame for one that is gone. */
    private void portrait(GuiGraphics g, Ui.Rect frame, CompanionRoster.Entry e, int mouseX, int mouseY) {
        Ui.inset(g, S, frame.x(), frame.y(), frame.w(), frame.h());
        LivingEntity model = e.alive() ? model(e.species()) : null;
        if (model == null) {
            return;
        }
        int x = frame.x() + 1;
        int y = frame.y() + 1;
        int size = frame.w() - 2;
        float reach = Math.max(0.5f, Math.max(model.getBbHeight(), model.getBbWidth()));
        g.enableScissor(x, y, x + size, y + size);
        InventoryScreen.renderEntityInInventoryFollowsMouse(g, x, y, x + size, y + size,
                Math.max(4, Math.round(PORTRAIT_FILL * size / reach)), 0.0625f, mouseX, mouseY, model);
        g.disableScissor();
    }

    private @Nullable LivingEntity model(Identifier species) {
        return models.computeIfAbsent(species, id -> {
            if (minecraft == null || minecraft.level == null) {
                return null;
            }
            Entity entity = BuiltInRegistries.ENTITY_TYPE.getValue(id).create(minecraft.level, EntitySpawnReason.LOAD);
            return entity instanceof LivingEntity living ? living : null;
        });
    }

    private static Component speciesOf(CompanionRoster.Entry e) {
        return Component.translatable(BuiltInRegistries.ENTITY_TYPE.getValue(e.species()).getDescriptionId());
    }

    private static Component nameOf(CompanionRoster.Entry e) {
        return e.name().isEmpty() ? speciesOf(e) : Component.literal(e.name());
    }

    private static Component stageOf(CompanionRoster.Entry e) {
        return Component.translatable(e.alive() ? e.stage().key() : "companion.wizards_and_beasts.memorial");
    }

    private static int stageColour(CompanionRoster.Entry e) {
        if (!e.alive()) {
            return S.ink3();
        }
        return switch (e.stage()) {
            case WILD, CURIOUS -> S.ink3();
            case TRUSTING, BONDED -> S.ink2();
            case TRAINED, MASTERED -> WizardsPalette.PAGE_GOOD;
        };
    }

    private static void send(UUID id, CompanionActionC2SPayload.Action action, CompanionCommand command) {
        ClientPacketDistributor.sendToServer(new CompanionActionC2SPayload(id, action, command));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (confirm.mouseClicked(event.x(), event.y())) {
            return true;
        }
        for (Hit hit : List.copyOf(hits)) {
            if (hit.contains(event.x(), event.y())) {
                hit.action().run();
                if (minecraft != null) {
                    minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
                }
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (confirm.keyPressed(event.key())) {
            return true;
        }
        if (nameField != null) {
            if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
                closeNameField();
                return true;
            }
            if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER) {
                saveName();
                return true;
            }
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!confirm.isOpen()) {
            scroll -= (int) Math.signum(scrollY);
        }
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void removed() {
        models.clear();
        super.removed();
    }
}
