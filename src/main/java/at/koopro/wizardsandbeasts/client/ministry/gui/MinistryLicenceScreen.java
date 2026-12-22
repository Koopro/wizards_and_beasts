package at.koopro.wizardsandbeasts.client.ministry.gui;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.client.gui.McStylePanel;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.ui.Ui;
import at.koopro.wizardsandbeasts.client.gui.ui.UiSurface;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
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
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * The licence, as the holder reads it: a Ministry document with the examiner's stamp on it.
 *
 * <p>Every value on the page comes off the stack's own {@link LicenseData} component, re-read each
 * frame. Nothing was sent to open this screen but a hand — so the card cannot drift out of step with
 * the tooltip, and a licence revoked while the screen is open turns black under the player's hands
 * rather than lying to them until they close it.
 *
 * <p>The stamp is one white texture inked at draw time: Ministry violet on a licence in force, black on a
 * revoked one. It lies still and a little crooked, as a hand stamp does, and a form that was never issued
 * carries none.
 */
public class MinistryLicenceScreen extends Screen {

    private static final int PANEL_W = 300;
    private static final int PANEL_H = 196;
    /** The printed border round it, whose ornaments repeat every eight pixels. */
    private static final int FRAME = 10;
    private static final int FORM_W = PANEL_W + 2 * FRAME;
    private static final int FORM_H = PANEL_H + 2 * FRAME;

    /** Seal centre, in design space, relative to the panel corner: above the signature, right of the fields. */
    private static final int SEAL_CX = PANEL_W - 54;
    private static final int SEAL_CY = 112;
    private static final int SEAL_OUTER = 22;
    private static final int STAMP_SIZE = 48;
    private static final Identifier STAMP = Identifier.fromNamespaceAndPath(
            WizardsAndBeastsMod.MODID, "textures/gui/ministry/stamp.png");
    private static final Identifier EMBLEM = Identifier.fromNamespaceAndPath(
            WizardsAndBeastsMod.MODID, "textures/gui/handbook/emblem.png");
    private static final int EMBLEM_SIZE = 24;
    /** The examiner's hand: the filled-in values and the signature, in blue-black ink. */
    private static final int HAND = 0xFF23406E;
    private static final int FIELD_X = 78;
    private static final int FIELD_W = 112;
    private static final int REVOKED_SEAL = 0xFF12090F;

    /** Content inset from the card's edge. */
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
        layout = GuiScaleHelper.Layout.fit(width, height, FORM_W, FORM_H);
        panelX = layout.panelX() + FRAME;
        panelY = layout.panelY() + FRAME;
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

        if (data == null) {
            // A blank form carries no stamp, so its text has the whole card.
            int left = panelX + PAD;
            int right = panelX + PANEL_W - PAD;
            Ui.emptyState(graphics, font,
                    UiSurface.PAGE,
                    new Ui.Rect(left, panelY + 50, right - left, PANEL_H - 50 - PAD),
                    Component.translatable("gui.wizards_and_beasts.licence.blank"),
                    Component.translatable("gui.wizards_and_beasts.licence.blank_hint"));
            graphics.pose().popMatrix();
            super.render(graphics, mouseX, mouseY, partialTick);
            return;
        }

        drawStamp(graphics, revoked);
        drawFields(graphics, data, revoked);

        graphics.pose().popMatrix();
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    /**
     * The card: a printed Ministry form with the emblem, the department that issues this kind of licence, a double
     * rule, and the licence's name as its headline. A revoked licence's lettering goes black with its seal.
     */
    private void drawCard(GuiGraphics graphics, @Nullable LicenseData data, boolean revoked) {
        McStylePanel.drawPaperForm(graphics, panelX - FRAME, panelY - FRAME, FORM_W, FORM_H);
        int ink = revoked ? REVOKED_SEAL : WizardsPalette.PAGE_INK;
        graphics.blit(RenderPipelines.GUI_TEXTURED, EMBLEM, panelX + PAD + 2, panelY + 13, 0, 0,
                EMBLEM_SIZE, EMBLEM_SIZE, EMBLEM_SIZE, EMBLEM_SIZE);
        int tx = panelX + PAD + EMBLEM_SIZE + 8;
        UiText.heading(graphics, font, Component.translatable("gui.wizards_and_beasts.licence.ministry"), tx, panelY + 16,
                PANEL_W - PAD - (tx - panelX), ink);
        Component dept = data == null ? Component.translatable("gui.wizards_and_beasts.licence.blank_form")
                : Component.translatable("gui.wizards_and_beasts.licence.department." + data.type().getSerializedName());
        GuiText.drawFitted(graphics, font, dept.getString(), tx, panelY + 26, PANEL_W - PAD - (tx - panelX), WizardsPalette.PAGE_INK_2);
        graphics.fill(panelX + PAD + 2, panelY + 40, panelX + PANEL_W - PAD - 2, panelY + 42, ink);
        graphics.fill(panelX + PAD + 2, panelY + 43, panelX + PANEL_W - PAD - 2, panelY + 44, ink);
        if (data == null) {
            return;
        }
        UiText.headline(graphics, font, Component.translatable("gui.wizards_and_beasts.licence.title_of", data.type().displayName()),
                panelX + PANEL_W / 2, panelY + 59, PANEL_W - 2 * PAD, ink);
        int cy = panelY + 73;
        for (FormattedCharSequence seq : font.split(Component.translatable("gui.wizards_and_beasts.licence.certify"),
                PANEL_W - 2 * PAD - 16)) {
            graphics.drawString(font, seq, panelX + (PANEL_W - font.width(seq)) / 2, cy, WizardsPalette.PAGE_INK_2, false);
            cy += 10;
        }
    }

    private void drawStamp(GuiGraphics graphics, boolean revoked) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, STAMP,
                panelX + SEAL_CX - STAMP_SIZE / 2, panelY + SEAL_CY - STAMP_SIZE / 2, 0, 0,
                STAMP_SIZE, STAMP_SIZE, STAMP_SIZE, STAMP_SIZE,
                revoked ? REVOKED_SEAL : WizardsPalette.MINISTRY_LIGHT);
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
        graphics.fill(sx, sy + 3, sx + 64, sy + 4, WizardsPalette.PAGE_INK_2);
        Component forMinister = Component.translatable("gui.wizards_and_beasts.licence.for_minister");
        graphics.drawString(font, forMinister, sx + 32 - font.width(forMinister) / 2, sy + 6, WizardsPalette.PAGE_INK_2, false);
        String number = String.format(Locale.ROOT, "No. %04d-%s",
                Math.floorMod(data.issuedTo().hashCode() * 31 + data.type().ordinal(), 10_000),
                data.type().getSerializedName().substring(0, 2).toUpperCase(Locale.ROOT));
        graphics.drawString(font, number, panelX + (PANEL_W - font.width(number)) / 2, panelY + PANEL_H - 20, WizardsPalette.PAGE_INK_2, false);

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
            graphics.drawString(font, seq, x, y, WizardsPalette.PAGE_INK_2, false);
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
        graphics.drawString(font, Component.translatable(labelKey), x, y, WizardsPalette.PAGE_INK_2, false);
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
