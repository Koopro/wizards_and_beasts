package at.koopro.wizardsandbeasts.client.gui.character.tab;

import at.koopro.wizardsandbeasts.client.career.ClientCareerState;
import at.koopro.wizardsandbeasts.client.gui.WizardsMetrics;
import at.koopro.wizardsandbeasts.client.gui.character.widget.SheetDraw;
import at.koopro.wizardsandbeasts.client.gui.ui.UiSurface;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.client.location.ClientPlaceStandingState;
import at.koopro.wizardsandbeasts.location.PlaceStanding;
import at.koopro.wizardsandbeasts.network.location.PlaceStandingsC2SPayload;
import at.koopro.wizardsandbeasts.career.track.CareerView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.NullMarked;

import java.util.List;

/**
 * The Reputation page's "Known at" block: where the wizard stands in their profession, and at each place that keeps
 * a standing — the bank, the wandmaker, the apothecary, the shops of Knockturn Alley.
 *
 * <p>Every tier and number is the server's ({@code LocationProgression#standings}, {@code CareerView}); places
 * the wizard has never dealt with are counted, not listed: a dozen dimmed rows said nothing a number does not.
 */
@NullMarked
final class PlacesSection {

    private static final UiSurface S = UiSurface.BOARD;
    private static final String KEY = "gui.wizards_and_beasts.character_sheet.record.places.";

    private static final int COLUMN_GAP = 6;
    private static final int CELL_H = 28;

    private PlacesSection() {}

    static void request() {
        if (Minecraft.getInstance().getConnection() != null) {
            ClientPacketDistributor.sendToServer(new PlaceStandingsC2SPayload());
        }
    }

    /** Draws the block and returns the y below it: two places to a row, and how many are still to be met. */
    static int draw(GuiGraphics g, Font font, int x, int y, int w) {
        CareerView career = ClientCareerState.get();
        List<PlaceStanding> places = ClientPlaceStandingState.get();
        List<PlaceStanding> known = places.stream().filter(PlaceStanding::dealtWith).toList();
        int unmet = places.size() - known.size();
        Component note = unmet == 0 ? null
                : Component.translatable(KEY + (unmet == 1 ? "unmet.one" : "unmet"), unmet);
        y = SheetDraw.head(g, font, x, y, w, Component.translatable(KEY + "header"), note, S.ink3());

        int column = (w - COLUMN_GAP) / 2;
        int cells = 0;
        if (career.state() == CareerView.TRACK) {
            cell(g, font, x, y, column, career.profession(), career.rank(),
                    career.nextXp() < 0 ? 1.0f : career.xp() / (float) Math.max(1, career.nextXp()), S.ink());
            cells++;
        } else if (career.state() == CareerView.FLAT_CAREER) {
            cell(g, font, x, y, column, career.profession(), Component.translatable(KEY + "flat"), -1.0f, S.ink());
            cells++;
        }
        for (PlaceStanding place : known) {
            cell(g, font, x + (cells % 2) * (column + COLUMN_GAP), y + (cells / 2) * CELL_H, column, place.name(), place.tier(),
                    place.atTop() ? 1.0f : place.rep() / (float) Math.max(1, place.nextRep()),
                    place.illicit() ? S.warn() : S.ink());
            cells++;
        }
        y += (cells + 1) / 2 * CELL_H;
        if (places.isEmpty()) {
            y = UiText.drawWrapped(g, font, S, UiText.Role.CAPTION, Component.translatable(
                    KEY + (ClientPlaceStandingState.received() ? "none" : "asking")), x, y, w, 3);
        } else if (known.isEmpty()) {
            y = UiText.drawWrapped(g, font, S, UiText.Role.CAPTION, Component.translatable(KEY + "how"), x, y, w, 3);
        }
        return y + WizardsMetrics.SPACE_S;
    }

    /** One place: its name, what the wizard is to it, and how far off the next step is. */
    private static void cell(GuiGraphics g, Font font, int x, int y, int w, Component name, Component tier, float fraction,
                             int colour) {
        UiText.drawFit(g, font, S, name, x, y, w, colour);
        UiText.drawFit(g, font, S, tier, x, y + 10, w, S.ink2());
        if (fraction >= 0.0f) {
            SheetDraw.bar(g, x, y + 20, w, fraction, S.warn());
        }
    }
}
