package at.koopro.wizardsandbeasts.client.gui.character.tab;

import at.koopro.wizardsandbeasts.apparition.ApparitionPoint;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.character.widget.SheetDraw;
import at.koopro.wizardsandbeasts.client.gui.ui.UiSurface;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedTextField;
import at.koopro.wizardsandbeasts.client.travel.ClientTravelProfileState;
import at.koopro.wizardsandbeasts.network.travel.TravelProfileC2SPayload;
import at.koopro.wizardsandbeasts.travel.profile.TravelProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * Travel page: how this wizard gets about, one card per way of doing it — their brooms, their Apparition with every
 * place they have memorised, their Floo address book — and the flying work in hand.
 *
 * <p>Worded by the server ({@code TravelProfiles}); this page draws it and turns a line's actions into buttons.
 * Pressing one sends the action back and the server answers with a fresh profile, so the page never edits its own
 * copy and never shows a state the server did not confirm. Memorising a place and naming one ask for the name first,
 * written on the line itself: Enter keeps it, Escape leaves things as they were.
 */
@NullMarked
public final class TravelTab extends ScrollingTab {

    private static final UiSurface S = UiSurface.BOARD;
    private static final String KEY = "gui.wizards_and_beasts.travel_tab.";
    /** Frame-counted like the Heritage page: a few requests a minute at most, throttled again by the server. */
    private static final int REFRESH_FRAMES = 120;

    private static final int PAD = 6;
    private static final int LINE_H = 10;
    /** A line with buttons on it. */
    private static final int BUTTON_ROW_H = 14;
    private static final int CARD_GAP = 5;
    private static final int GAP = 4;

    private int framesSinceRequest = REFRESH_FRAMES;

    /** The action waiting for a name, and the field it is being written in. */
    private TravelProfile.@Nullable Action naming;
    private @Nullable ThemedTextField field;
    private boolean fieldDrawn;

    @Override
    public String translationKey() {
        return "gui.wizards_and_beasts.character_sheet.tab.travel";
    }

    @Override
    public void onShown() {
        stopNaming();
        send(TravelProfileC2SPayload.refresh());
    }

    private void send(TravelProfileC2SPayload payload) {
        framesSinceRequest = 0;
        if (Minecraft.getInstance().getConnection() != null) {
            ClientPacketDistributor.sendToServer(payload);
        }
    }

    @Override
    protected int drawContent(GuiGraphics g, Font font, int x, int y, int w, int mouseX, int mouseY) {
        if (++framesSinceRequest >= REFRESH_FRAMES) {
            send(TravelProfileC2SPayload.refresh());
        }
        TravelProfile profile = ClientTravelProfileState.get();
        if (profile.isEmpty()) {
            return UiText.drawWrapped(g, font, S, UiText.Role.CAPTION,
                    Component.translatable(ClientTravelProfileState.received() ? KEY + "none" : KEY + "loading"), x, y, w, 3);
        }
        fieldDrawn = false;
        for (TravelProfile.Section section : TravelProfile.Section.values()) {
            List<TravelProfile.Line> lines = profile.section(section);
            if (!lines.isEmpty()) {
                y = card(g, font, x, y, w, section, lines, mouseX, mouseY) + CARD_GAP;
            }
        }
        if (!fieldDrawn) {
            stopNaming(); // its line is gone from the profile: a field nobody sees must not keep the keyboard
        }
        return y;
    }

    private int card(GuiGraphics g, Font font, int x, int y, int w, TravelProfile.Section section,
                     List<TravelProfile.Line> lines, int mouseX, int mouseY) {
        int tx = x + PAD;
        int tw = w - 2 * PAD;
        int h = PAD + LINE_H + 2;
        for (TravelProfile.Line line : lines) {
            h += height(font, line, tw);
        }
        h += PAD - 3;
        SheetDraw.card(g, x, y, w, h);
        int ty = y + PAD;
        UiText.draw(g, font, S, Component.translatable(section.translationKey()), tx, ty, S.heading());
        for (TravelProfile.Line line : lines) {
            if (line.isHead()) {
                UiText.drawRight(g, font, S, line.note(), tx + tw, ty, colour(line.tone()));
            }
        }
        ty += LINE_H + 2;
        for (TravelProfile.Line line : lines) {
            if (!line.isHead()) {
                line(g, font, tx, ty, tw, line, mouseX, mouseY);
                ty += height(font, line, tw);
            }
        }
        return y + h;
    }

    private static int height(Font font, TravelProfile.Line line, int w) {
        if (line.isHead()) {
            return 0;
        }
        int h = line.actions().isEmpty() ? LINE_H + 1 : BUTTON_ROW_H;
        if (line.bar() >= 0.0f) {
            h += line.slots() > 0 ? LINE_H : SheetDraw.BAR_H + 3;
        }
        if (!line.detail().getString().isEmpty()) {
            h += Math.min(3, UiText.lineCount(font, line.detail(), w)) * LINE_H;
        }
        return h;
    }

    private void line(GuiGraphics g, Font font, int x, int y, int w, TravelProfile.Line line, int mouseX, int mouseY) {
        int right = x + w;
        boolean buttons = !line.actions().isEmpty();
        int textY = buttons ? y + 2 : y;

        TravelProfile.Action open = naming;
        ThemedTextField writing = field;
        if (open != null && writing != null && line.actions().stream().anyMatch(a -> same(a, open))) {
            Component keep = Component.translatable(KEY + "action.keep");
            int keepX = button(g, font, right, y, keep, mouseX, mouseY, this::finishNaming);
            writing.setX(x);
            writing.setY(y - 1);
            writing.setWidth(keepX - GAP - x);
            writing.render(g, mouseX, mouseY, 0.0f);
            fieldDrawn = true;
        } else {
            for (int i = line.actions().size() - 1; i >= 0; i--) {
                TravelProfile.Action action = line.actions().get(i);
                right = button(g, font, right, y, action.label(), mouseX, mouseY, () -> press(action)) - GAP;
            }
            int noteW = font.width(line.note());
            if (noteW > 0) {
                UiText.drawRight(g, font, S, line.note(), right, textY, colour(line.tone()));
                right -= noteW + GAP;
            }
            UiText.drawFit(g, font, S, line.text(), x, textY, right - x, S.ink());
        }
        y += buttons ? BUTTON_ROW_H : LINE_H + 1;

        if (line.bar() >= 0.0f) {
            if (line.slots() > 0) {
                Component speed = Component.translatable(KEY + "broom.speed");
                Component fittings = Component.translatable(KEY + "broom.fittings");
                int pipsW = line.slots() * SheetDraw.PIP_STEP;
                int pipsX = x + w - pipsW;
                int fittingsX = pipsX - GAP - font.width(fittings);
                int barX = x + font.width(speed) + GAP;
                UiText.draw(g, font, S, speed, x, y, S.ink3());
                SheetDraw.bar(g, barX, y + 3, Math.max(10, fittingsX - 2 * GAP - barX), line.bar(), WizardsPalette.BOARD_BRASS);
                UiText.draw(g, font, S, fittings, fittingsX, y, S.ink3());
                SheetDraw.pips(g, pipsX, y + 1, line.filled(), line.slots());
                y += LINE_H;
            } else {
                SheetDraw.bar(g, x, y, w, line.bar(), WizardsPalette.BOARD_BRASS);
                y += SheetDraw.BAR_H + 3;
            }
        }
        if (!line.detail().getString().isEmpty()) {
            for (var row : font.split(line.detail(), w).stream().limit(3).toList()) {
                g.drawString(font, row, x, y, S.ink3(), false);
                y += LINE_H;
            }
        }
    }

    /** Draws a button ending at {@code right} and returns its left edge. */
    private int button(GuiGraphics g, Font font, int right, int y, Component label, int mouseX, int mouseY, Runnable action) {
        int bw = SheetDraw.buttonWidth(font, label);
        int bx = right - bw;
        SheetDraw.button(g, font, right, y, SheetDraw.BUTTON_H, label, hovered(bx, y, bw, SheetDraw.BUTTON_H, mouseX, mouseY));
        clickable(bx, y, bw, SheetDraw.BUTTON_H, action);
        return bx;
    }

    private void press(TravelProfile.Action action) {
        if (!action.kind().wantsName()) {
            stopNaming();
            send(new TravelProfileC2SPayload(action.kind().ordinal(), action.arg()));
            return;
        }
        ThemedTextField next = new ThemedTextField(Minecraft.getInstance().font, 0, 0, 100, 13,
                Component.translatable(KEY + "naming")).inkHint(Component.translatable(KEY + "naming"));
        next.setMaxLength(ApparitionPoint.MAX_NAME_LENGTH);
        next.setValue(action.arg());
        next.setFocused(true);
        field = next;
        naming = action;
    }

    private void finishNaming() {
        TravelProfile.Action action = naming;
        ThemedTextField writing = field;
        stopNaming();
        if (action == null || writing == null) {
            return;
        }
        String name = ApparitionPoint.sanitize(writing.getValue());
        if (action.kind() == TravelProfile.ActionKind.MARK_HERE) {
            send(new TravelProfileC2SPayload(action.kind().ordinal(), name));
        } else if (!name.isEmpty() && !name.equals(action.arg())) {
            send(new TravelProfileC2SPayload(action.kind().ordinal(), TravelProfile.renameArg(action.arg(), name)));
        }
    }

    private void stopNaming() {
        naming = null;
        field = null;
    }

    private static boolean same(TravelProfile.Action a, TravelProfile.Action b) {
        return a.kind() == b.kind() && a.arg().equals(b.arg());
    }

    /** While a name is being written every key belongs to it, so typing an "e" does not close the sheet. */
    @Override
    public boolean keyPressed(KeyEvent event) {
        ThemedTextField writing = field;
        if (writing == null) {
            return false;
        }
        switch (event.key()) {
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> finishNaming();
            case GLFW.GLFW_KEY_ESCAPE -> stopNaming();
            default -> writing.keyPressed(event);
        }
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        ThemedTextField writing = field;
        return writing != null && writing.charTyped(event);
    }

    private static int colour(TravelProfile.Tone tone) {
        return switch (tone) {
            case GOOD -> S.good();
            case BAD -> S.bad();
            case MIXED -> S.warn();
            case NEUTRAL -> S.ink3();
        };
    }
}
