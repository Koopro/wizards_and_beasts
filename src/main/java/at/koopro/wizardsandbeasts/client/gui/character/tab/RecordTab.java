package at.koopro.wizardsandbeasts.client.gui.character.tab;

import at.koopro.wizardsandbeasts.azkaban.prison.SentenceRules;
import at.koopro.wizardsandbeasts.client.gui.character.widget.SheetDraw;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.util.UiContrast;
import at.koopro.wizardsandbeasts.career.track.CareerView;
import at.koopro.wizardsandbeasts.client.career.ClientCareerState;
import at.koopro.wizardsandbeasts.client.ministry.state.ClientMinistryRecordState;
import at.koopro.wizardsandbeasts.client.standing.state.ClientStandingState;
import at.koopro.wizardsandbeasts.currency.vault.CurrencyHelper;
import at.koopro.wizardsandbeasts.ministry.data.MinistryRank;
import at.koopro.wizardsandbeasts.ministry.data.PlayerMinistryRecord;
import at.koopro.wizardsandbeasts.ministry.law.MagicalOffence;
import at.koopro.wizardsandbeasts.ministry.law.WantedLevel;
import at.koopro.wizardsandbeasts.registry.ModAttributes;
import at.koopro.wizardsandbeasts.standing.StandingAxis;
import at.koopro.wizardsandbeasts.standing.StandingBand;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import org.jspecify.annotations.NullMarked;

import java.util.Locale;
import java.util.Map;

/**
 * Reputation page: where this wizard stands with each part of magical society and what that does for them, the places
 * that know them, and — where the Ministry is watching at all — what it has on them.
 *
 * <p>An axis is a name, the band it is in, a meter filled from the centre and one line saying what the band is worth
 * in play. A number without that line was the page's old fault: five meters and no reason to care about any.
 *
 * <p>With the Ministry switched off its axis and its file are left out: nothing can move them, and a page that says
 * "no offences" where none could be recorded says something untrue.
 *
 * <p>Reads only this player's own record. The band, the heat and the debt arrive already decided by the server.
 */
@NullMarked
public final class RecordTab extends ScrollingTab {

    private static final String KEY = "gui.wizards_and_beasts.character_sheet.";

    private static final int COLOR_LABEL   = WizardsPalette.BOARD_INK_2;
    private static final int COLOR_VALUE   = WizardsPalette.BOARD_INK;
    private static final int COLOR_MUTED   = WizardsPalette.BOARD_INK_3;
    private static final int COLOR_FINE    = WizardsPalette.BOARD_BRASS;
    private static final int COLOR_BAR_TRACK = WizardsPalette.BOARD_SHADE;
    private static final int COLOR_BAR_FILL  = WizardsPalette.BOARD_BRASS;

    private static final int ROW_H = 9;
    private static final int BAR_H = 4;
    /** Bipolar meter: taller than the notoriety bar, because it carries a centre mark and a fill either way. */
    private static final int AXIS_BAR_H = 4;
    /** One axis: name, meter, poles, what it does. */
    private static final int AXIS_ROW_H = 41;
    /** Centre tick: where an axis reads as genuinely uncommitted. */
    private static final int COLOR_AXIS_CENTRE = WizardsPalette.BOARD_INK_2;

    /** Points a Patronus loses per point of corruption ({@code ExpectoPatronum#patronusPower}). */
    private static final float PATRONUS_LOSS = 0.3f;

    @Override
    public String translationKey() {
        return KEY + "tab.record";
    }

    @Override
    protected int drawContent(GuiGraphics g, Font font, int x, int y, int w, int mouseX, int mouseY) {
        y = axes(g, font, x, y, w);
        // Where the wizard is known beyond the Ministry: their profession and the places that keep a standing.
        y = PlacesSection.draw(g, font, x, y, w);
        return ClientMinistryRecordState.traceActive()
                ? file(g, font, x, y, w, ClientMinistryRecordState.get()) : y;
    }

    /** What the Ministry has on this wizard: the band, the heat behind it, the debt and the file. */
    private static int file(GuiGraphics g, Font font, int x, int y, int w, PlayerMinistryRecord record) {
        // ── The Ministry in particular: the band, then the heat behind it ──
        y = head(g, font, x, y, w, "record.ministry");

        String statusLabel = Component.translatable(KEY + "record.status").getString();
        g.drawString(font, statusLabel + ":", x, y, COLOR_LABEL, false);
        WantedLevel band = record.wantedLevel();
        g.drawString(font, band.displayName().getString(),
                x + font.width(statusLabel + ": "), y, bandColor(band), false);
        y += ROW_H;

        drawKV(g, font, x, y, w, "record.notoriety",
                String.format(Locale.ROOT, "%.1f / %.0f",
                        record.notoriety(), PlayerMinistryRecord.MAX_NOTORIETY));
        y += ROW_H;

        drawBar(g, x, y, w, record.notoriety() / PlayerMinistryRecord.MAX_NOTORIETY);
        y += BAR_H + 4;

        if (record.rank() != MinistryRank.NONE) {
            drawKV(g, font, x, y, w, "record.rank", record.rank().displayName().getString());
            y += ROW_H;
        }
        // The Trace and the case: what the Ministry is doing about this wizard right now, in words.
        if (ClientMinistryRecordState.underage()) {
            g.drawString(font, Component.translatable(KEY + "record.underage").getString(),
                    x, y, COLOR_FINE, false);
            y += ROW_H;
        }
        if (!ClientMinistryRecordState.caseStage().isEmpty()) {
            drawKV(g, font, x, y, w, "record.case",
                    Component.translatable(KEY + "record.case." + ClientMinistryRecordState.caseStage()).getString(),
                    COLOR_FINE);
            y += ROW_H;
        }
        if (ClientMinistryRecordState.wandHeld()) {
            g.drawString(font, Component.translatable(KEY + "record.wand_held").getString(),
                    x, y, WizardsPalette.BOARD_BAD, false);
            y += ROW_H;
        }
        if (record.isServingSentence()) {
            drawKV(g, font, x, y, w, "record.sentence", SentenceRules.clock(record.sentenceTicks()), COLOR_FINE);
            y += ROW_H;
        }
        if (record.fugitive()) {
            g.drawString(font, Component.translatable(KEY + "record.fugitive").getString(),
                    x, y, WizardsPalette.BOARD_BAD, false);
            y += ROW_H;
        }
        y += 4;

        // ── Outstanding fine ──
        y = head(g, font, x, y, w, "record.fines");
        if (record.owesFine()) {
            drawKV(g, font, x, y, w, "record.outstanding",
                    CurrencyHelper.formatFromKnuts(record.outstandingFineKnuts()), COLOR_FINE);
            y += ROW_H;
            g.drawString(font, Component.translatable(KEY + "record.fine_frozen").getString(),
                    x, y, COLOR_MUTED, false);
            y += ROW_H;
        } else if (!ClientMinistryRecordState.finesActive()) {
            g.drawString(font, Component.translatable(KEY + "record.fines_off").getString(),
                    x, y, COLOR_MUTED, false);
            y += ROW_H;
        } else {
            g.drawString(font, Component.translatable(KEY + "record.no_fines").getString(),
                    x, y, COLOR_MUTED, false);
            y += ROW_H;
        }
        y += 4;

        // ── The file, which never decays ──
        y = head(g, font, x, y, w, "record.file");
        Map<MagicalOffence, Integer> offences = record.offencesByWeight();
        if (offences.isEmpty()) {
            g.drawString(font, Component.translatable(KEY + "record.clean").getString(),
                    x, y, COLOR_MUTED, false);
            y += ROW_H;
        } else {
            for (Map.Entry<MagicalOffence, Integer> entry : offences.entrySet()) {
                String name = entry.getKey().displayName().getString();
                String count = "×" + entry.getValue();
                g.drawString(font, UiText.fit(font, name, w - font.width(count) - 4),
                        x, y, COLOR_VALUE, false);
                g.drawString(font, count, x + w - font.width(count), y, COLOR_LABEL, false);
                y += ROW_H;
            }
        }
        return y;
    }

    /** Places only reach the client on request; the career view the profession row reads is asked for too. */
    @Override
    public void onShown() {
        PlacesSection.request();
        if (Minecraft.getInstance().getConnection() != null) {
            net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(
                    new at.koopro.wizardsandbeasts.network.career.CareerActionC2SPayload(
                            at.koopro.wizardsandbeasts.network.career.CareerActionC2SPayload.Action.VIEW, ""));
        }
    }

    // ── the axes ──────────────────────────────────────────────────────────

    private static int axes(GuiGraphics g, Font font, int x, int y, int w) {
        if (!ClientStandingState.hasData()) {
            // Never sent is not the same as all zeroes, and the honest line for it is not "neutral".
            g.drawString(font, Component.translatable(KEY + "record.standing_unknown"), x, y, COLOR_MUTED, false);
            return y + ROW_H + 4;
        }
        for (StandingAxis axis : StandingAxis.values()) {
            if (axis == StandingAxis.MINISTRY && !ClientMinistryRecordState.traceActive()) {
                continue;
            }
            StandingBand band = ClientStandingState.bandOf(axis);
            int ink = UiContrast.readableOn(axis.color(), WizardsPalette.BOARD);
            String bandName = axis.bandName(band).getString();
            g.drawString(font, UiText.fit(font, axis.displayName().getString(), w - font.width(bandName) - 6),
                    x, y, COLOR_VALUE, false);
            g.drawString(font, bandName, x + w - font.width(bandName), y, ink, false);
            axisMeter(g, x, y + 11, w, ClientStandingState.fractionOf(axis), ink);
            // Filled from the centre: these are positions between two named ends, not quantities.
            Component positive = axis.positivePole();
            g.drawString(font, axis.negativePole(), x, y + 18, COLOR_MUTED, false);
            g.drawString(font, positive, x + w - font.width(positive), y + 18, COLOR_MUTED, false);
            g.drawString(font, UiText.fit(font, effect(axis, band).getString(), w), x, y + 28, COLOR_LABEL, false);
            y += AXIS_ROW_H;
        }
        return y + 1;
    }

    /** What standing where they do is worth to this wizard right now, on one line. */
    private static Component effect(StandingAxis axis, StandingBand band) {
        String key = KEY + "record.effect." + axis.getSerializedName() + ".";
        return switch (axis) {
            case TRADITION -> Component.translatable(key + band.getSerializedName());
            case ALIGNMENT -> {
                LocalPlayer player = Minecraft.getInstance().player;
                AttributeInstance corruption = player == null ? null : player.getAttribute(ModAttributes.DARK_CORRUPTION);
                int loss = corruption == null ? 0 : (int) Math.round(corruption.getValue() * PATRONUS_LOSS);
                yield loss > 0 ? Component.translatable(key + "weighed", loss) : Component.translatable(key + "clear");
            }
            case MINISTRY -> Component.translatable(key + (band.isPositive() ? "trusted" : "plain"));
            case PUBLIC -> Component.translatable(key + (band == StandingBand.STRONG_NEGATIVE ? "unheard" : "heard"));
            case PROFESSION -> professionEffect(key);
        };
    }

    /** What the next rank asks of a wizard's name among their colleagues, read off the career's own goals. */
    private static Component professionEffect(String key) {
        CareerView career = ClientCareerState.get();
        if (career.state() == CareerView.NO_CAREER) {
            return Component.translatable(key + "none");
        }
        String axisKey = keyOf(StandingAxis.PROFESSION.displayName());
        for (CareerView.GoalLine goal : career.goals()) {
            if (goal.text().getContents() instanceof TranslatableContents words && words.getArgs().length == 2
                    && words.getArgs()[0] instanceof Component axis && axisKey.equals(keyOf(axis))
                    && words.getArgs()[1] instanceof Component wanted) {
                return Component.translatable(key + (goal.met() ? "met" : "wanted"), wanted);
            }
        }
        return Component.translatable(key + "free");
    }

    private static String keyOf(Component text) {
        return text.getContents() instanceof TranslatableContents words ? words.getKey() : "";
    }

    /** A track with a centre tick, filled from the middle toward the pole {@code fraction} points at. */
    private static void axisMeter(GuiGraphics g, int x, int y, int w, float fraction, int color) {
        g.fill(x, y, x + w, y + AXIS_BAR_H, COLOR_BAR_TRACK);
        int centre = x + w / 2;
        int extent = Math.round(Math.abs(Mth.clamp(fraction, -1.0f, 1.0f)) * (w / 2.0f));
        if (extent > 0) {
            if (fraction > 0.0f) {
                g.fill(centre, y, Math.min(x + w, centre + extent), y + AXIS_BAR_H, color);
            } else {
                g.fill(Math.max(x, centre - extent), y, centre, y + AXIS_BAR_H, color);
            }
        }
        // Drawn last so the tick stays visible through a fill that reaches it.
        g.fill(centre, y - 1, centre + 1, y + AXIS_BAR_H + 1, COLOR_AXIS_CENTRE);
    }

    // ── private helpers ───────────────────────────────────────────────────

    private static int head(GuiGraphics g, Font font, int x, int y, int w, String id) {
        return SheetDraw.head(g, font, x, y, w, Component.translatable(KEY + "section." + id));
    }

    private static void drawKV(GuiGraphics g, Font font, int x, int y, int w,
                               String labelId, String value) {
        drawKV(g, font, x, y, w, labelId, value, COLOR_VALUE);
    }

    private static void drawKV(GuiGraphics g, Font font, int x, int y, int w,
                               String labelId, String value, int valueColor) {
        String label = Component.translatable(KEY + labelId).getString();
        g.drawString(font, label + ":", x, y, COLOR_LABEL, false);
        int lw = font.width(label + ": ");
        g.drawString(font, UiText.fit(font, value, w - lw), x + lw, y, valueColor, false);
    }

    private static void drawBar(GuiGraphics g, int x, int y, int w, float fraction) {
        g.fill(x, y, x + w, y + BAR_H, COLOR_BAR_TRACK);
        int filled = Math.round(Mth.clamp(fraction, 0f, 1f) * w);
        if (filled > 0) {
            g.fill(x, y, x + filled, y + BAR_H, COLOR_BAR_FILL);
        }
    }

    /**
     * The band's own colour, restated as ink. {@link WantedLevel#color()} is picked for chat on black and
     * is not tuned to the board, so the tones are restated here: the same hue ladder, green through
     * ochre to red, each clearing AA on the sheet.
     */
    static int bandColor(WantedLevel level) {
        return switch (level) {
            case CLEAR -> WizardsPalette.BOARD_GOOD;
            case OF_INTEREST -> 0xFFE0BC74;
            case WANTED -> 0xFFE59A5C;
            case DANGEROUS -> 0xFFE8845A;
            case UNDESIRABLE -> WizardsPalette.BOARD_BAD;
        };
    }
}
