package at.koopro.wizardsandbeasts.client.gui.widget;

import at.koopro.wizardsandbeasts.client.gui.McStylePanel;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette.GuiSkin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * A {@code ◀ [ label ] ▶} selector over a fixed list of options.
 *
 * <p>Two arrow buttons step the selection, wrapping at both ends; the centre is a drawn label panel
 * rather than a third button. That is deliberate — a clickable centre with no menu behind it is an
 * affordance that does nothing, and the screens using this already bind arrow keys to the same
 * cycling.
 *
 * <p>The widget owns no selection state. It is handed the current value on construction, reports
 * changes through {@code onChange}, and the owning screen rebuilds. Generic because a screen
 * typically stacks several of these at different types.
 *
 * <p>The arrows and the label panel are both {@code gui/theme/} art. They started as procedural
 * triangles to avoid new art, which was cheap and looked it — a stepped diagonal at 9x13 with no
 * bevel, next to a nine-sliced leather panel.
 */
public final class CyclerWidget<T> {

    /** Arrow hit-box: the art's own size, so the sprite blits 1:1 and never resamples. */
    public static final int ARROW_W = McStylePanel.ARROW_W;
    public static final int ARROW_H = McStylePanel.ARROW_H;
    /** Clear space between an arrow and the label panel. */
    private static final int GAP = 3;

    private final List<T> options;
    private final Function<T, String> labeller;
    private final Consumer<T> onChange;
    /**
     * Which material the label plate is cut from, or {@code null} for the shared leather.
     *
     * <p>Added because the wandmaker's bench put one on a pale wood panel and got a leather plate
     * with leather ink — the same two-styles-on-one-screen mismatch {@link ThemedButton} exists to
     * end, one level down and one widget later. A cycler on a skinned screen must wear that screen's
     * material, and take its ink with it: four of the six materials are light enough that
     * {@link WizardsPalette#TEXT} on them is under 1.5 : 1.
     */
    private @Nullable GuiSkin skin;

    private final ArrowButton left;
    private final ArrowButton right;

    private int index;
    private int x, y, w, h;

    public CyclerWidget(@NonNull List<T> options, @NonNull T current,
                        @NonNull Function<T, String> labeller, @NonNull Consumer<T> onChange) {
        this.options = options;
        this.labeller = labeller;
        this.onChange = onChange;
        int found = options.indexOf(current);
        this.index = found < 0 ? 0 : found;
        this.left = new ArrowButton(false, () -> step(-1));
        this.right = new ArrowButton(true, () -> step(1));
        // A one-option cycler has nowhere to go. Greying the arrows says so without a tooltip.
        boolean navigable = options.size() > 1;
        this.left.active = navigable;
        this.right.active = navigable;
    }

    /** Positions the widget and its arrows. Call from the screen's layout pass. */
    public void setBounds(int x, int y, int w, int h) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        int arrowY = y + (h - ARROW_H) / 2;
        left.setPosition(x, arrowY);
        left.setSize(ARROW_W, ARROW_H);
        right.setPosition(x + w - ARROW_W, arrowY);
        right.setSize(ARROW_W, ARROW_H);
    }

    /** The two arrow buttons, for the screen to register as renderable widgets. */
    public List<AbstractButton> buttons() {
        return List.of(left, right);
    }

    public T selected() {
        return options.get(index);
    }

    private void step(int direction) {
        if (options.size() <= 1) return;
        index = Math.floorMod(index + direction, options.size());
        onChange.accept(options.get(index));
    }

    /** Cuts this cycler from a named material. Chainable, so it reads at the call site. */
    public CyclerWidget<T> skin(@NonNull GuiSkin skin) {
        this.skin = skin;
        return this;
    }

    /**
     * Draws the label panel. The arrows draw themselves as registered widgets, so this only paints
     * what sits between them.
     */
    public void renderLabel(@NonNull GuiGraphics g) {
        Font font = Minecraft.getInstance().font;
        int panelX = x + ARROW_W + GAP;
        int panelW = w - 2 * (ARROW_W + GAP);
        if (panelW <= 0) return;

        // A button face, not a panel: at control height a panel's double rule runs through the
        // label. The face is also the honest reading — the value is something you click through.
        if (skin == null) {
            McStylePanel.drawThemedButton(g, panelX, y, panelW, h, McStylePanel.ControlState.NORMAL);
        } else {
            McStylePanel.drawSkinButton(g, skin, panelX, y, panelW, h, McStylePanel.ControlState.NORMAL);
        }

        String label = trim(font, labeller.apply(options.get(index)), panelW - 6);
        g.drawString(font, label,
                panelX + (panelW - font.width(label)) / 2,
                y + (h - font.lineHeight) / 2,
                skin == null ? WizardsPalette.BOARD_INK : skin.ink(), false);
    }

    private static String trim(Font font, String text, int maxWidth) {
        if (font.width(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "..";
        while (!text.isEmpty() && font.width(text + ellipsis) > maxWidth) {
            text = text.substring(0, text.length() - 1);
        }
        return text + ellipsis;
    }

    /** A procedural triangle arrow. Its own class so it can carry hover state for the tint. */
    private static final class ArrowButton extends AbstractButton {

        private final boolean pointsRight;
        private final Runnable action;

        private ArrowButton(boolean pointsRight, Runnable action) {
            super(0, 0, ARROW_W, ARROW_H, Component.empty());
            this.pointsRight = pointsRight;
            this.action = action;
        }

        @Override
        public void onPress(@NonNull InputWithModifiers input) {
            action.run();
        }

        @Override
        protected void renderContents(@NonNull GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            McStylePanel.drawArrow(g, getX(), getY(), pointsRight,
                    McStylePanel.ControlState.of(active, isHovered() || isFocused()));
        }

        @Override
        protected void renderDefaultLabel(@NonNull ActiveTextCollector collector) {
            // The arrow is the label.
        }

        @Override
        protected void updateWidgetNarration(@NonNull NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
