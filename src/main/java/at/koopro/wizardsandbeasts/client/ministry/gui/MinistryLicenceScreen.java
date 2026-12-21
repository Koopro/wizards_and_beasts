package at.koopro.wizardsandbeasts.client.ministry.gui;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.client.gui.McStylePanel;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette.GuiSkin;
import at.koopro.wizardsandbeasts.client.gui.util.GuiScaleHelper;
import at.koopro.wizardsandbeasts.client.gui.util.GuiText;
import at.koopro.wizardsandbeasts.ministry.licence.LicenceUpgrade;
import at.koopro.wizardsandbeasts.ministry.licence.LicenseData;
import at.koopro.wizardsandbeasts.ministry.licence.LicenseType;
import at.koopro.wizardsandbeasts.ministry.licence.MinistryLicences;
import at.koopro.wizardsandbeasts.education.exam.OWLGrade;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * The licence, as the holder reads it: a Ministry document with its seal turning on it.
 *
 * <p>Every value on the page comes off the stack's own {@link LicenseData} component, re-read each
 * frame. Nothing was sent to open this screen but a hand — so the card cannot drift out of step with
 * the tooltip, and a licence revoked while the screen is open turns black under the player's hands
 * rather than lying to them until they close it.
 *
 * <p>The seal is drawn, not textured: two counter-rotating rings of ticks around a sunburst, in
 * Ministry violet. That is what makes the revocation read instantly — a seal whose <em>colour</em>
 * carries the meaning can go black without needing a second piece of art, and a black seal that is
 * still turning is a more unpleasant image than a stamp that simply changed.
 */
public class MinistryLicenceScreen extends Screen {

    private static final int PANEL_W = 300;
    private static final int PANEL_H = 196;

    /** Seal centre, in design space, relative to the panel corner: above the signature, right of the fields. */
    private static final int SEAL_CX = PANEL_W - 54;
    private static final int SEAL_CY = 112;
    private static final int SEAL_OUTER = 22;
    private static final int SEAL_INNER = 13;
    private static final Identifier EMBLEM = Identifier.fromNamespaceAndPath(
            WizardsAndBeastsMod.MODID, "textures/gui/handbook/emblem.png");
    private static final int EMBLEM_SIZE = 24;
    /** The examiner's hand: the filled-in values and the signature, in blue-black ink. */
    private static final int HAND = 0xFF23406E;
    private static final int FIELD_X = 78;
    private static final int FIELD_W = 112;
    /** Ticks around each ring. Twelve reads as a clock face without turning into a solid disc. */
    private static final int SEAL_TICKS = 12;
    /** Seconds per revolution of the outer ring. The inner one runs the other way, slightly faster. */
    private static final float SEAL_PERIOD_SECONDS = 8.0f;

    private static final int REVOKED_SEAL = 0xFF12090F;
    private static final int REVOKED_SEAL_DIM = 0xFF2A1620;

    /** Cream memo stock and the Ministry's purple-black ink: the licence is a Ministry document. */
    private static final GuiSkin SKIN = GuiSkin.MINISTRY_MEMO;
    /** Content inset from the card's edge: clear of its double ink rule, 4 and 6px in. */
    private static final int PAD = 12;

    private final boolean offHand;
    private GuiScaleHelper.Layout layout;
    private int panelX;
    private int panelY;

    public MinistryLicenceScreen(boolean offHand) {
        super(Component.translatable("gui.wizards_and_beasts.licence.title"));
        this.offHand = offHand;
    }

    @Override
    protected void init() {
        super.init();
        layout = GuiScaleHelper.Layout.fit(width, height, PANEL_W, PANEL_H);
        panelX = layout.panelX();
        panelY = layout.panelY();
    }

    /** The scroll this screen was opened on, re-read every frame rather than captured. */
    private @Nullable LicenseData document() {
        var player = Minecraft.getInstance().player;
        if (player == null) {
            return null;
        }
        ItemStack held = offHand ? player.getOffhandItem() : player.getMainHandItem();
        return MinistryLicences.read(held);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderMenuBackground(graphics);
        layout.applyScale(graphics);

        LicenseData data = document();
        boolean revoked = data != null && data.revoked();

        drawCard(graphics, data, revoked);
        drawSeal(graphics, revoked);

        if (data == null) {
            // In the space beside the seal, not across the middle of the card: centred on the card,
            // the sentence ran straight through the seal's well.
            int left = panelX + PAD;
            int right = panelX + SEAL_CX - SEAL_OUTER - 2 - PAD;
            at.koopro.wizardsandbeasts.client.gui.ui.Ui.emptyState(graphics, font,
                    at.koopro.wizardsandbeasts.client.gui.ui.UiSurface.of(SKIN),
                    new at.koopro.wizardsandbeasts.client.gui.ui.Ui.Rect(left, panelY + 50, right - left, PANEL_H - 50 - PAD),
                    Component.translatable("gui.wizards_and_beasts.licence.blank"),
                    Component.translatable("gui.wizards_and_beasts.licence.blank_hint"));
            graphics.pose().popMatrix();
            super.render(graphics, mouseX, mouseY, partialTick);
            return;
        }

        drawFields(graphics, data, revoked);

        graphics.pose().popMatrix();
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    /**
     * The card (GUI redesign C, 2026-12-15): a Ministry document rather than a memo. A dotted rule inside the
     * frame, the Ministry's emblem with the department that issues this kind of licence, a rule, and the
     * licence's name written large. A revoked licence's lettering goes black with its seal.
     */
    private void drawCard(GuiGraphics graphics, @Nullable LicenseData data, boolean revoked) {
        McStylePanel.drawSkinPanel(graphics, SKIN, panelX, panelY, PANEL_W, PANEL_H);
        int ink = revoked ? REVOKED_SEAL : WizardsPalette.MINISTRY;
        for (int x = panelX + 10; x < panelX + PANEL_W - 10; x += 6) {
            graphics.fill(x, panelY + 8, x + 1, panelY + 9, WizardsPalette.MINISTRY_LIGHT);
            graphics.fill(x + 3, panelY + PANEL_H - 9, x + 4, panelY + PANEL_H - 8, WizardsPalette.MINISTRY_LIGHT);
        }
        graphics.blit(RenderPipelines.GUI_TEXTURED, EMBLEM, panelX + PAD + 2, panelY + 13, 0, 0,
                EMBLEM_SIZE, EMBLEM_SIZE, EMBLEM_SIZE, EMBLEM_SIZE);
        int tx = panelX + PAD + EMBLEM_SIZE + 8;
        graphics.drawString(font, Component.translatable("gui.wizards_and_beasts.licence.ministry"), tx, panelY + 15, ink, false);
        Component dept = data == null ? Component.translatable("gui.wizards_and_beasts.licence.blank_form")
                : Component.translatable("gui.wizards_and_beasts.licence.department." + data.type().getSerializedName());
        GuiText.drawFitted(graphics, font, dept.getString(), tx, panelY + 26, PANEL_W - PAD - (tx - panelX), SKIN.muted());
        graphics.fill(panelX + PAD + 2, panelY + 42, panelX + PANEL_W - PAD - 2, panelY + 43, ink);
        if (data == null) {
            return;
        }
        // The licence's name, twice the size where it fits.
        String name = Component.translatable("gui.wizards_and_beasts.licence.title_of", data.type().displayName())
                .getString().toUpperCase(Locale.ROOT);
        int big = font.width(name) * 2 <= PANEL_W - 2 * PAD ? 2 : 1;
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(panelX + PANEL_W / 2f - font.width(name) * big / 2f, panelY + 49);
        pose.scale(big, big);
        graphics.drawString(font, name, 0, 0, revoked ? REVOKED_SEAL : SKIN.ink(), false);
        pose.popMatrix();
        int cy = panelY + 49 + 8 * big + 4;
        for (FormattedCharSequence seq : font.split(Component.translatable("gui.wizards_and_beasts.licence.certify"),
                PANEL_W - 2 * PAD - 16)) {
            graphics.drawString(font, seq, panelX + (PANEL_W - font.width(seq)) / 2, cy, SKIN.muted(), false);
            cy += 10;
        }
    }

    /**
     * Two counter-rotating rings of ticks around a sunburst.
     *
     * <p>Wall clock rather than game time: this is a render-rate animation and quantising it to 20 Hz
     * would make a slow turn visibly step. It also keeps turning while the game is paused, which is
     * the right behaviour for a hologram and the wrong one for anything that models the world.
     */
    private void drawSeal(GuiGraphics graphics, boolean revoked) {
        int cx = panelX + SEAL_CX;
        int cy = panelY + SEAL_CY;
        float seconds = (System.currentTimeMillis() % 600_000L) / 1000.0f;
        float phase = (seconds / SEAL_PERIOD_SECONDS) * Mth.TWO_PI;

        int bright = revoked ? REVOKED_SEAL : WizardsPalette.MINISTRY_LIGHT;
        int dim = revoked ? REVOKED_SEAL_DIM : WizardsPalette.MINISTRY;

        drawRing(graphics, cx, cy, SEAL_OUTER, phase, bright);
        drawRing(graphics, cx, cy, SEAL_INNER, -phase * 1.4f, dim);

        // Sunburst: four spokes on the diagonal, so the two rings never line up with it at once.
        for (int spoke = 0; spoke < 4; spoke++) {
            double angle = phase * 0.5 + spoke * (Math.PI / 2.0) + Math.PI / 4.0;
            for (int step = 3; step <= 7; step++) {
                int px = cx + (int) Math.round(Math.cos(angle) * step);
                int py = cy + (int) Math.round(Math.sin(angle) * step);
                graphics.fill(px, py, px + 1, py + 1, bright);
            }
        }
        graphics.fill(cx - 2, cy - 2, cx + 2, cy + 2, bright);
    }

    private static void drawRing(GuiGraphics graphics, int cx, int cy, int radius, float phase, int colour) {
        for (int i = 0; i < SEAL_TICKS; i++) {
            double angle = phase + (Mth.TWO_PI * i) / SEAL_TICKS;
            int px = cx + (int) Math.round(Math.cos(angle) * radius);
            int py = cy + (int) Math.round(Math.sin(angle) * radius);
            // Every third tick is a longer mark, which is what stops a ring of identical dots from
            // looking motionless when it is turning slowly.
            int size = (i % 3 == 0) ? 3 : 2;
            graphics.fill(px - size / 2, py - size / 2, px - size / 2 + size, py - size / 2 + size, colour);
        }
    }

    private void drawFields(GuiGraphics graphics, LicenseData data, boolean revoked) {
        var player = Minecraft.getInstance().player;
        int x = panelX + PAD + 8;
        int y = panelY + 98;
        int line = 14;

        line(graphics, x, y, "gui.wizards_and_beasts.licence.field.holder",
                Component.literal(player == null ? "—" : player.getGameProfile().name()));
        y += line;
        line(graphics, x, y, "gui.wizards_and_beasts.licence.field.rank",
                Component.translatable("gui.wizards_and_beasts.licence.rank_of", roman(data.rank()), roman(LicenseType.MAX_RANK)));
        y += line;
        line(graphics, x, y, "gui.wizards_and_beasts.licence.field.examined",
                Component.translatable(data.type().examinedSubject().translationKey()));
        y += line;
        line(graphics, x, y, "gui.wizards_and_beasts.licence.field.expiry", expiry(data));
        y += line + 2;

        // The examiner's signature and the licence number, under the seal.
        int sx = panelX + SEAL_CX - 32;
        int sy = panelY + SEAL_CY + SEAL_OUTER + 12;
        int[] sig = {0, -6, 2, -8, -2, -5};
        for (int i = 0; i + 1 < sig.length; i++) {
            int x0 = sx + 4 + i * 10;
            int y0 = sy + sig[i];
            int y1 = sy + sig[i + 1];
            for (int k = 0; k <= 10; k++) {
                int py = y0 + (y1 - y0) * k / 10;
                graphics.fill(x0 + k, py, x0 + k + 1, py + 1, revoked ? REVOKED_SEAL : HAND);
            }
        }
        graphics.fill(sx, sy + 3, sx + 64, sy + 4, SKIN.muted());
        Component forMinister = Component.translatable("gui.wizards_and_beasts.licence.for_minister");
        graphics.drawString(font, forMinister, sx + 32 - font.width(forMinister) / 2, sy + 6, SKIN.muted(), false);
        String number = String.format(Locale.ROOT, "No. %04d-%s",
                Math.floorMod(data.issuedTo().hashCode() * 31 + data.type().ordinal(), 10_000),
                data.type().getSerializedName().substring(0, 2).toUpperCase(Locale.ROOT));
        graphics.drawString(font, number, panelX + (PANEL_W - font.width(number)) / 2, panelY + PANEL_H - 20, SKIN.muted(), false);

        if (revoked) {
            // Stamped on the card in red ink, boxed to the words, under the fields.
            Component banner = Component.translatable("ministry.wizards_and_beasts.licence.revoked_banner")
                    .withStyle(ChatFormatting.BOLD);
            graphics.renderOutline(x - 3, y - 3, font.width(banner) + 6, 15, WizardsPalette.PAGE_BAD);
            graphics.drawString(font, banner, x, y + 1, WizardsPalette.PAGE_BAD, false);
            return;
        }

        OWLGrade required = LicenceUpgrade.requirementFor(data.rank() + 1);
        Component next = required == null
                ? Component.translatable("gui.wizards_and_beasts.licence.fully_endorsed")
                : Component.translatable("gui.wizards_and_beasts.licence.next_rank",
                        Component.translatable(required.translationKey()),
                        Component.translatable(data.type().examinedSubject().translationKey()));
        // Kept to the fields' column: the signature's "for the Minister" overhangs the seal column to its left.
        int signatureLeft = sx + 32 - font.width(Component.translatable("gui.wizards_and_beasts.licence.for_minister")) / 2;
        for (FormattedCharSequence seq : font.split(next, Math.min(sx, signatureLeft) - 8 - x)) {
            graphics.drawString(font, seq, x, y, SKIN.muted(), false);
            y += 10;
        }
    }

    /** "Indefinite", or the days left from the world's clock: the raw tick it used to print meant nothing to a reader. */
    private static Component expiry(LicenseData data) {
        if (data.isPermanent()) {
            return Component.translatable("gui.wizards_and_beasts.licence.permanent");
        }
        var level = Minecraft.getInstance().level;
        long now = level == null ? 0L : level.getGameTime();
        long days = Math.max(0L, (data.expiryTick() - now + 23_999L) / 24_000L);
        return days == 0 ? Component.translatable("gui.wizards_and_beasts.licence.lapsed")
                : Component.translatable("gui.wizards_and_beasts.licence.days_left", days);
    }

    private static String roman(int n) {
        return switch (n) {
            case 0 -> "0";
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            case 5 -> "V";
            default -> String.valueOf(n);
        };
    }

    /** A field on the form: its label in the sheet's thin ink, the value in the examiner's hand on a dotted line. */
    private void line(GuiGraphics graphics, int x, int y, String labelKey, Component value) {
        graphics.drawString(font, Component.translatable(labelKey), x, y, SKIN.muted(), false);
        for (int dx = x + FIELD_X - 2; dx < x + FIELD_X + FIELD_W; dx += 3) {
            graphics.fill(dx, y + 8, dx + 1, y + 9, WizardsPalette.MINISTRY_LIGHT);
        }
        GuiText.drawFitted(graphics, font, value.getString(), x + FIELD_X, y - 1, FIELD_W, HAND);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
