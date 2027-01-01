package at.koopro.wizardsandbeasts.client.gui.character.tab;

import at.koopro.wizardsandbeasts.career.track.CareerView;
import at.koopro.wizardsandbeasts.client.career.ClientCareerState;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.character.SheetIcons;
import at.koopro.wizardsandbeasts.client.gui.character.SheetTab;
import at.koopro.wizardsandbeasts.client.gui.character.widget.SheetDraw;
import at.koopro.wizardsandbeasts.client.gui.ui.UiSurface;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.currency.vault.CurrencyHelper;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.network.career.CareerActionC2SPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.List;

/**
 * The Profession page: the career held with its rank and wage on a slip, what the next rank asks for as a list to
 * tick off, the contracts in hand and what the owls brought today.
 *
 * <p>A readout plus buttons. Everything drawn comes from {@link ClientCareerState}, which holds the view the
 * server built; the buttons send an intent ({@link CareerActionC2SPayload}) and the server answers with a
 * fresh view. Opening the page asks for one, so delivery counts reflect what is in the pockets now.
 */
@NullMarked
public final class CareerTab extends ScrollingTab {

    private static final UiSurface S = UiSurface.BOARD;
    private static final String KEY = "gui.wizards_and_beasts.character_sheet.career.";

    private static final int CARD_H = 30;
    private static final int GOAL_STEP = 13;
    private static final int LINE = 12;
    private static final int OFFER_STEP = 15;

    @Override
    public String translationKey() {
        return "gui.wizards_and_beasts.character_sheet.tab.career";
    }

    @Override
    public void onShown() {
        resetScroll();
        send(CareerActionC2SPayload.Action.VIEW, "");
    }

    @Override
    protected int drawContent(GuiGraphics g, Font font, int x, int y, int w, int mouseX, int mouseY) {
        CareerView view = ClientCareerState.get();
        if (!ModuleManager.isEnabled(Module.OWLS)) {
            return UiText.drawWrapped(g, font, S, UiText.Role.CAPTION, Component.translatable(KEY + "off"), x, y, w, 3);
        }
        if (view.state() == CareerView.NO_CAREER) {
            y = UiText.drawWrapped(g, font, S, UiText.Role.BODY, Component.translatable(KEY + "none"), x, y, w, 2);
            return UiText.drawWrapped(g, font, S, UiText.Role.CAPTION, Component.translatable(KEY + "none_hint"), x, y, w, 4);
        }
        y = slip(g, font, x, y, w, view) + 8;
        if (view.state() == CareerView.FLAT_CAREER) {
            return UiText.drawWrapped(g, font, S, UiText.Role.CAPTION, Component.translatable(KEY + "flat"), x, y, w, 4);
        }
        y = workplace(g, font, x, y, w, view);
        y = nextRank(g, font, x, y, w, view) + 5;
        y = inHand(g, font, x, y, w, view, mouseX, mouseY) + 5;
        return offers(g, font, x, y, w, view, mouseX, mouseY);
    }

    private static int slip(GuiGraphics g, Font font, int x, int y, int w, CareerView view) {
        SheetDraw.card(g, x, y, w, CARD_H);
        SheetIcons.draw(g, SheetTab.PROFESSION, x + 5, y + 7);
        boolean ranked = view.state() == CareerView.TRACK;
        Component rank = ranked ? Component.translatable(KEY + "rank", view.rankIndex() + 1, view.rankCount()) : Component.empty();
        Component wage = view.coinPaid() ? Component.translatable(KEY + "wage", CurrencyHelper.formatFromKnuts(view.wageKnuts()))
                : Component.translatable(KEY + "no_vault");
        int right = x + w - 6;
        int left = x + 26;
        UiText.drawRight(g, font, S, rank, right, y + 5, S.ink2());
        UiText.drawRight(g, font, S, wage, right, y + 16, view.coinPaid() ? S.good() : S.ink3());
        UiText.drawFit(g, font, S, view.profession(), left, y + 5, right - left - font.width(rank) - 6, S.heading());
        UiText.drawFit(g, font, S, view.rank(), left, y + 16, right - left - font.width(wage) - 6, S.ink());
        return y + CARD_H;
    }

    /** Where the work is taken and handed in, and the way there. */
    private static int workplace(GuiGraphics g, Font font, int x, int y, int w, CareerView view) {
        if (view.workplace().getString().isEmpty()) {
            return y;
        }
        y = SheetDraw.head(g, font, x, y, w, Component.translatable(KEY + "workplace"));
        y = UiText.drawWrapped(g, font, S, UiText.Role.BODY, view.workplace(), x, y, w, 2);
        if (!view.way().getString().isEmpty()) {
            y = UiText.drawWrapped(g, font, S, UiText.Role.CAPTION, view.way(), x, y, w, 3);
        }
        return y + 5;
    }

    // ── the next rank ─────────────────────────────────────────────────────

    private static int nextRank(GuiGraphics g, Font font, int x, int y, int w, CareerView view) {
        if (view.nextXp() < 0) {
            g.drawString(font, Component.translatable(KEY + "max"), x, y, S.good(), false);
            return y + LINE;
        }
        // Experience is one more thing asked for, so it stands in the same list.
        List<CareerView.GoalLine> asked = new ArrayList<>(view.goals());
        asked.add(new CareerView.GoalLine(Component.translatable(KEY + "xp"), view.xp(), view.nextXp(), true));
        long done = asked.stream().filter(CareerView.GoalLine::met).count();
        y = SheetDraw.head(g, font, x, y, w, Component.translatable(KEY + "next", view.nextRank()),
                Component.translatable(KEY + "done", done, asked.size()), S.ink2());
        for (CareerView.GoalLine goal : asked) {
            boolean met = goal.met();
            SheetDraw.tick(g, x, y - 1, met);
            // A thing done once is ticked or not; only what is counted shows a count.
            Component count = !goal.counted() || goal.target() <= 1 ? Component.empty()
                    : Component.translatable(KEY + "count", Math.min(goal.progress(), goal.target()), goal.target());
            UiText.drawRight(g, font, S, count, x + w, y, met ? S.ink3() : S.ink2());
            y = asked(g, font, goal.text(), x + 13, y, w - 13 - font.width(count) - 6, met ? S.ink3() : S.ink())
                    + GOAL_STEP - LINE;
        }
        return y;
    }

    /** What is asked for, on up to three lines where one cuts off which brew or creature it is. Returns the y below it. */
    private static int asked(GuiGraphics g, Font font, Component text, int x, int y, int w, int ink) {
        List<FormattedCharSequence> lines = font.split(text, w);
        if (lines.size() > 3) {
            UiText.drawFit(g, font, S, text, x, y, w, ink);
            return y + LINE;
        }
        for (FormattedCharSequence line : lines) {
            g.drawString(font, line, x, y, ink, S.shadow());
            y += LINE;
        }
        return y;
    }

    // ── contracts ─────────────────────────────────────────────────────────

    private int inHand(GuiGraphics g, Font font, int x, int y, int w, CareerView view, int mouseX, int mouseY) {
        y = SheetDraw.head(g, font, x, y, w, Component.translatable(KEY + "active"),
                Component.translatable(KEY + "count", view.active().size(), view.maxActive()), S.ink2());
        if (view.active().isEmpty()) {
            return UiText.drawWrapped(g, font, S, UiText.Role.CAPTION, Component.translatable(KEY + "none_active"), x, y, w, 2);
        }
        for (CareerView.ContractLine line : view.active()) {
            y = held(g, font, x, y, w, line, view, mouseX, mouseY);
        }
        return y;
    }

    private int held(GuiGraphics g, Font font, int x, int y, int w, CareerView.ContractLine line, CareerView view,
                     int mouseX, int mouseY) {
        if (hovered(x, y, w, 2 * LINE, mouseX, mouseY)) {
            tooltip(more(line, view));
        }
        UiText.drawFit(g, font, S, line.title(), x, y, w, S.ink());
        y += LINE;
        Component count = Component.translatable(KEY + "count", Math.min(line.progress(), line.target()), line.target());
        UiText.drawRight(g, font, S, count, x + w, y, line.ready() ? S.good() : S.ink2());
        y = asked(g, font, line.objective(), x, y, w - font.width(count) - 6, S.ink2()) + 1;
        SheetDraw.bar(g, x, y, w, line.progress() / (float) Math.max(1, line.target()),
                line.ready() ? S.good() : WizardsPalette.BOARD_BRASS);
        y += 6;
        int left = button(g, font, x + w, y, Component.translatable(KEY + "abandon"),
                CareerActionC2SPayload.Action.ABANDON, line.id(), mouseX, mouseY);
        if (line.ready() && view.atWork()) {
            left = button(g, font, left - 4, y, Component.translatable(KEY + "turn_in"),
                    CareerActionC2SPayload.Action.TURN_IN, line.id(), mouseX, mouseY);
        }
        Component days = line.daysLeft() <= 1 ? Component.translatable(KEY + "last_day")
                : Component.translatable(KEY + "days_left", line.daysLeft());
        UiText.drawFit(g, font, S, Component.translatable(KEY + "terms", days, pay(line, view)), x, y + 2,
                left - x - 6, line.daysLeft() <= 1 ? S.bad() : S.ink3());
        return y + SheetDraw.BUTTON_H + 6;
    }

    private int offers(GuiGraphics g, Font font, int x, int y, int w, CareerView view, int mouseX, int mouseY) {
        y = SheetDraw.head(g, font, x, y, w, Component.translatable(KEY + "offers"));
        if (view.offers().isEmpty()) {
            return UiText.drawWrapped(g, font, S, UiText.Role.CAPTION, Component.translatable(KEY + "none_offered"), x, y, w, 2);
        }
        boolean room = view.active().size() < view.maxActive();
        boolean takes = room && view.atWork();
        for (CareerView.ContractLine line : view.offers()) {
            if (hovered(x, y, w, SheetDraw.BUTTON_H, mouseX, mouseY)) {
                List<Component> more = more(line, view);
                if (!room) {
                    more.add(Component.translatable(KEY + "hands_full"));
                } else if (!view.atWork()) {
                    more.add(Component.translatable(KEY + "at_work", view.workplace()));
                }
                tooltip(more);
            }
            // With both hands full, or away from work, there is nothing to press; the card says why.
            int left = x + w;
            if (takes) {
                left = button(g, font, x + w, y, Component.translatable(KEY + "accept"),
                        CareerActionC2SPayload.Action.ACCEPT, line.id(), mouseX, mouseY) - 5;
            }
            Component pay = payShort(line, view);
            UiText.drawRight(g, font, S, pay, left, y + 2, S.ink2());
            UiText.drawFit(g, font, S, line.title(), x, y + 2, left - font.width(pay) - 6 - x, room ? S.ink() : S.ink3());
            y += OFFER_STEP;
        }
        return y;
    }

    /** The hover card of a contract: the letter, and all it asks and pays. */
    private static List<Component> more(CareerView.ContractLine line, CareerView view) {
        List<Component> out = new ArrayList<>();
        out.add(line.title());
        for (String part : wrap(line.brief().getString())) {
            out.add(Component.literal(part));
        }
        out.add(Component.translatable(KEY + "asks", line.objective(), line.target()));
        out.add(Component.translatable(KEY + "terms", line.daysLeft() == 1 ? Component.translatable(KEY + "one_day")
                : Component.translatable(KEY + "days", line.daysLeft()), pay(line, view)));
        return out;
    }

    /** A tooltip line does not wrap by itself. */
    private static List<String> wrap(String text) {
        List<String> out = new ArrayList<>();
        Minecraft.getInstance().font.getSplitter().splitLines(text, 200, net.minecraft.network.chat.Style.EMPTY)
                .forEach(part -> out.add(part.getString()));
        return out;
    }

    private static Component pay(CareerView.ContractLine line, CareerView view) {
        return line.knuts() > 0 && view.coinPaid()
                ? Component.translatable(KEY + "pays", CurrencyHelper.formatFromKnuts(line.knuts()), line.xp())
                : Component.translatable(KEY + "pays_xp", line.xp());
    }

    private static Component payShort(CareerView.ContractLine line, CareerView view) {
        return line.knuts() > 0 && view.coinPaid() ? Component.literal(CurrencyHelper.formatFromKnuts(line.knuts()))
                : Component.translatable(KEY + "xp_short", line.xp());
    }

    /** Draws a small button ending at {@code right} and takes its clicks; returns its left edge. */
    private int button(GuiGraphics g, Font font, int right, int y, Component label, CareerActionC2SPayload.Action action,
                       String id, int mouseX, int mouseY) {
        int w = SheetDraw.buttonWidth(font, label);
        int x = SheetDraw.button(g, font, right, y, SheetDraw.BUTTON_H, label,
                hovered(right - w, y, w, SheetDraw.BUTTON_H, mouseX, mouseY));
        clickable(x, y, w, SheetDraw.BUTTON_H, () -> send(action, id));
        return x;
    }

    private static void send(CareerActionC2SPayload.Action action, String id) {
        if (Minecraft.getInstance().getConnection() != null) {
            ClientPacketDistributor.sendToServer(new CareerActionC2SPayload(action, id));
        }
    }
}
