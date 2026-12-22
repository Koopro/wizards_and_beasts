package at.koopro.wizardsandbeasts.client.apparition.gui;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.apparition.ApparitionPoint;
import at.koopro.wizardsandbeasts.apparition.ApparitionTier;
import at.koopro.wizardsandbeasts.client.apparition.state.ClientApparitionPointsState;
import at.koopro.wizardsandbeasts.client.gui.ui.Ui;
import at.koopro.wizardsandbeasts.client.gui.ui.UiSurface;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.client.gui.ui.UiTooltips;
import at.koopro.wizardsandbeasts.client.gui.widget.ScrollList;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedButton;
import at.koopro.wizardsandbeasts.ministry.trace.NpcCaseRules;
import at.koopro.wizardsandbeasts.network.apparition.ApparitionTravelC2SPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Locale;

/**
 * Where to? The places a wizard knows on the left, with how far and which way; on the right the three Ds of the
 * Ministry's course (<i>Half-Blood Prince</i> ch. 18) and what is wrong with the wizard right now, so a splinch is
 * never a surprise.
 *
 * <p>The screen only shows: it sends an index, and the server re-reads the destination from its own copy of the list
 * and re-runs every Apparition gate. What works against the player comes from the server too, by the same rules the
 * release is judged on.
 */
@NullMarked
public final class ApparitionSelectorScreen extends Screen {

    private static final String KEY = "gui." + WizardsAndBeastsMod.MODID + ".apparition_selector.";
    private static final String RISK = "apparition.wizards_and_beasts.risk.";
    private static final String BEARING = "ministry.wizards_and_beasts.casework.bearing.";
    private static final String UNLICENSED = "unlicensed";

    private static final int PANEL_W = 316;
    private static final int PANEL_H = 214;
    private static final int LEFT = 12;
    private static final int RIGHT = PANEL_W - 12;
    private static final int CONTENT_Y = 28;
    private static final int LIST_W = 172;
    private static final int ROW_H = 25;
    private static final int ROWS = 6;
    private static final int SIDE_X = 194;
    private static final int SIDE_W = RIGHT - SIDE_X;
    private static final int BUTTON_Y = 184;
    /** Nearer than this and the wizard is already there. */
    private static final double HERE = 3.0;

    private static final UiSurface S = UiSurface.PAGE;

    private final List<String> dangers;
    private final int margin;
    private final ScrollList list = new ScrollList(ROW_H);
    private int selected;
    private int px;
    private int py;
    private @Nullable ThemedButton go;

    /**
     * @param dangers what works against the player as they stand, as risk factor ids
     * @param margin  ticks of slack on the release, negative when no release lands clean
     */
    public ApparitionSelectorScreen(List<String> dangers, int margin) {
        super(Component.translatable("screen." + WizardsAndBeastsMod.MODID + ".apparition_selector"));
        this.dangers = List.copyOf(dangers);
        this.margin = margin;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private List<ApparitionPoint> points() {
        return ClientApparitionPointsState.points();
    }

    /** True when the point is in this dimension — the one rule the client can honestly evaluate itself. */
    private boolean reachable(ApparitionPoint point) {
        return this.minecraft != null && this.minecraft.level != null
                && this.minecraft.level.dimension().equals(point.dimension());
    }

    private @Nullable ApparitionPoint chosen() {
        List<ApparitionPoint> points = points();
        return selected >= 0 && selected < points.size() ? points.get(selected) : null;
    }

    @Override
    protected void init() {
        super.init();
        px = (this.width - PANEL_W) / 2;
        py = (this.height - PANEL_H) / 2;
        list.setBounds(px + LEFT, py + CONTENT_Y, LIST_W, ROWS * ROW_H);
        go = addRenderableWidget(new ThemedButton(px + LEFT, py + BUTTON_Y, LIST_W, 18,
                Component.translatable(KEY + "go"), () -> apparate(selected)));
        addRenderableWidget(new ThemedButton(px + SIDE_X, py + BUTTON_Y, SIDE_W, 18,
                Component.translatable(KEY + "stay"), this::onClose));
        refresh();
    }

    /** The list can change under the screen: the server syncs it whenever a place is learnt or forgotten. */
    private void refresh() {
        int count = points().size();
        list.setItemCount(count);
        selected = count == 0 ? 0 : Mth.clamp(selected, 0, count - 1);
        if (go != null) {
            ApparitionPoint point = chosen();
            go.active = point != null && reachable(point);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        refresh();
        this.renderMenuBackground(g);
        Ui.panel(g, S, px, py, PANEL_W, PANEL_H);
        UiText.draw(g, font, S, this.title, px + LEFT, py + 11, S.heading());
        if (dangers.contains(UNLICENSED)) {
            UiText.drawRight(g, font, S, Component.translatable(KEY + "no_licence"), px + RIGHT, py + 11, S.warn());
        }
        Ui.hairline(g, S, px + LEFT, py + 22, RIGHT - LEFT);
        g.fill(px + SIDE_X - 7, py + CONTENT_Y, px + SIDE_X - 6, py + CONTENT_Y + ROWS * ROW_H,
                (0x80 << 24) | (S.edge() & 0xFFFFFF));

        renderPlaces(g, mouseX, mouseY);
        renderThreeDs(g);
        renderCondition(g);
        super.render(g, mouseX, mouseY, partialTick);
    }

    private void renderPlaces(GuiGraphics g, int mouseX, int mouseY) {
        List<ApparitionPoint> points = points();
        if (points.isEmpty()) {
            Ui.emptyState(g, font, S, new Ui.Rect(px + LEFT, py + CONTENT_Y, LIST_W, ROWS * ROW_H),
                    Component.translatable(KEY + "empty"), null);
            return;
        }
        Integer hover = list.indexAt(mouseX, mouseY);
        Vec3 self = this.minecraft != null && this.minecraft.player != null
                ? this.minecraft.player.position() : Vec3.ZERO;
        int rowW = list.rowWidth() - 3;
        for (int i = list.firstVisible(); i < list.lastVisibleExclusive(); i++) {
            ApparitionPoint point = points.get(i);
            int x = list.rowLeft();
            int y = list.rowTop(i);
            boolean ok = reachable(point);
            if (i == selected) {
                g.fill(x, y, x + rowW, y + ROW_H - 2, S.selectWash());
                g.fill(x, y, x + 2, y + ROW_H - 2, S.heading());
            } else if (hover != null && hover == i) {
                g.fill(x, y, x + rowW, y + ROW_H - 2, S.hoverWash());
            }
            Component name = Component.literal(point.name());
            boolean cut = UiText.drawFit(g, font, S, name, x + 5, y + 2, rowW - 8, ok ? S.ink() : S.disabled());
            UiText.drawFit(g, font, S, ok ? whereabouts(self, point.position()) : Component.translatable(KEY + "other_world"),
                    x + 5, y + 12, rowW - 8, ok ? S.ink2() : S.bad());
            if (cut && hover != null && hover == i) {
                UiTooltips.ifTruncated(g, font, true, name, new Ui.Rect(x, y, rowW, ROW_H), mouseX, mouseY);
            }
        }
        if (list.scrollable()) {
            list.renderScrollbar(g, S);
        }
    }

    /** "47 blocks, south-east", or "here". */
    private static Component whereabouts(Vec3 self, Vec3 place) {
        double distance = self.distanceTo(place);
        int dx = Mth.floor(place.x) - Mth.floor(self.x);
        int dz = Mth.floor(place.z) - Mth.floor(self.z);
        if (distance < HERE) {
            return Component.translatable(BEARING + "here");
        }
        if (dx == 0 && dz == 0) {
            return Component.translatable(KEY + (place.y > self.y ? "above" : "below"), Mth.floor(distance));
        }
        return Component.translatable(KEY + "away", Mth.floor(distance),
                Component.translatable(BEARING + NpcCaseRules.bearing(dx, dz)));
    }

    private void renderThreeDs(GuiGraphics g) {
        int x = px + SIDE_X;
        int y = py + CONTENT_Y;
        UiText.drawFit(g, font, S, Component.translatable(KEY + "three_ds"), x, y, SIDE_W, S.heading());
        ApparitionPoint point = chosen();
        boolean ok = point != null && reachable(point);
        String destination = point == null ? "destination.none" : ok ? "destination.known" : "destination.other_world";
        y = renderD(g, x, y + 12, "destination", Component.translatable(KEY + destination), ok ? S.ink2() : S.bad());
        String seconds = String.format(Locale.ROOT, "%.1f", ApparitionTier.ANCHORED.chargeDurationTicks() / 20.0);
        y = renderD(g, x, y, "determination", Component.translatable(KEY + "determination.how", seconds), S.ink2());
        renderD(g, x, y, "deliberation", Component.translatable(KEY + "deliberation.how"), S.ink2());
    }

    private int renderD(GuiGraphics g, int x, int y, String name, Component how, int colour) {
        UiText.drawFit(g, font, S, Component.translatable(KEY + name), x, y, SIDE_W, S.ink());
        UiText.drawFit(g, font, S, how, x, y + 10, SIDE_W, colour);
        return y + 24;
    }

    /** What is wrong right now and what would put it right. The licence stands in the header, it is no quick fix. */
    private void renderCondition(GuiGraphics g) {
        int x = px + SIDE_X;
        int y = py + 113;
        Ui.hairline(g, S, x, y, SIDE_W);
        UiText.drawFit(g, font, S, Component.translatable(KEY + "you_are_now"), x, y + 5, SIDE_W, S.heading());
        y += 17;
        boolean fit = true;
        for (String danger : dangers) {
            if (danger.equals(UNLICENSED)) {
                continue;
            }
            fit = false;
            Component remedy = Component.translatable(RISK + "remedy." + danger);
            int remedyW = font.width(remedy);
            UiText.drawFit(g, font, S, Component.translatable(RISK + "factor." + danger), x, y,
                    SIDE_W - remedyW - 4, S.bad());
            UiText.drawRight(g, font, S, remedy, x + SIDE_W, y, S.ink3());
            y += 11;
        }
        if (fit) {
            UiText.drawFit(g, font, S, Component.translatable(KEY + "steady"), x, y, SIDE_W, S.good());
            y += 11;
        }
        if (margin < 0) {
            UiText.drawFit(g, font, S, Component.translatable(KEY + "will_splinch"), x, y + 2, SIDE_W, S.bad());
        } else if (!dangers.isEmpty()) {
            UiText.drawFit(g, font, S, Component.translatable(KEY + "little_room"), x, y + 2, SIDE_W, S.warn());
        }
    }

    private void apparate(int index) {
        List<ApparitionPoint> points = points();
        if (index < 0 || index >= points.size() || !reachable(points.get(index))) {
            return;
        }
        ClientPacketDistributor.sendToServer(new ApparitionTravelC2SPayload(index));
        onClose();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        if (event.button() == 0) {
            Integer index = list.indexAt(event.x(), event.y());
            if (index != null) {
                boolean again = index == selected;
                selected = index;
                if (isDoubleClick && again) {
                    apparate(index);
                }
                return true;
            }
        }
        return super.mouseClicked(event, isDoubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return list.mouseScrolled(scrollY) || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int count = points().size();
        switch (event.key()) {
            case GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_W -> {
                moveSelection(-1, count);
                return true;
            }
            case GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_S -> {
                moveSelection(1, count);
                return true;
            }
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_SPACE -> {
                // A button reached with Tab keeps its own Enter: "Stay here" must not travel.
                if (getFocused() instanceof ThemedButton) {
                    return super.keyPressed(event);
                }
                apparate(selected);
                return true;
            }
            default -> {
                return super.keyPressed(event);
            }
        }
    }

    private void moveSelection(int by, int count) {
        if (count == 0) {
            return;
        }
        selected = Math.floorMod(selected + by, count);
        list.scrollTo(selected);
    }
}
