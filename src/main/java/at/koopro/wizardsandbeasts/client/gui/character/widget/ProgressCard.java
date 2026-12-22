package at.koopro.wizardsandbeasts.client.gui.character.widget;

import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.character.SheetIcons;
import at.koopro.wizardsandbeasts.client.gui.character.SheetTab;
import at.koopro.wizardsandbeasts.client.gui.ui.UiSurface;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.NullMarked;

import java.util.List;

/**
 * One road the wizard is walking, on the Identity page: the page's glyph, its name, where it stands in a few words,
 * and either how far along it is or what begins it.
 *
 * <p>Half the page wide since 2026-12-22, so all eight are read at once; they were full-width rows and the last three
 * sat below the fold. The card is a link: clicking it opens the page it summarises, and hovering it says the rest.
 */
@NullMarked
public final class ProgressCard {

    private static final UiSurface S = UiSurface.BOARD;
    public static final int HEIGHT = 34;
    private static final int TEXT_X = SheetIcons.SIZE + 7;

    /**
     * What a card says.
     *
     * @param value     where things stand ("17 spells known"), in {@code valueColour}
     * @param hint      one quiet line for a card with no road yet: what begins it. Not drawn when there is a bar
     * @param fraction  progress along the road, 0..1; negative for a card with no road
     * @param tooltip   the hover card, name first
     */
    public record Content(SheetTab target, Component title, Component value, int valueColour, Component hint,
                          float fraction, List<Component> tooltip) {}

    private ProgressCard() {}

    public static void draw(GuiGraphics g, Font font, int x, int y, int w, Content card, boolean hovered) {
        SheetDraw.card(g, x, y, w, HEIGHT);
        if (hovered) {
            g.fill(x + 1, y + 1, x + w - 1, y + HEIGHT - 1, S.hoverWash());
        }
        SheetIcons.draw(g, card.target(), x + 3, y + (HEIGHT - SheetIcons.SIZE) / 2);

        int tx = x + TEXT_X;
        int room = x + w - 4 - tx;
        UiText.drawFit(g, font, S, card.title(), tx, y + 4, room, S.heading());
        UiText.drawFit(g, font, S, card.value(), tx, y + 14, room, card.valueColour());
        if (card.fraction() >= 0.0f) {
            SheetDraw.bar(g, tx, y + 26, room, card.fraction(), WizardsPalette.BOARD_BRASS);
        } else {
            UiText.drawFit(g, font, S, card.hint(), tx, y + 24, room, S.ink3());
        }
    }
}
