package at.koopro.wizardsandbeasts.client.wand.gui;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.ui.Ui;
import at.koopro.wizardsandbeasts.client.gui.ui.UiSurface;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedButton;
import at.koopro.wizardsandbeasts.client.wand.WandLookCache;
import at.koopro.wizardsandbeasts.currency.vault.CurrencyHelper;
import at.koopro.wizardsandbeasts.network.wand.ChooseTrialWandPayload;
import at.koopro.wizardsandbeasts.network.wand.SelectTrialWandPayload;
import at.koopro.wizardsandbeasts.wand.WandCastLines;
import at.koopro.wizardsandbeasts.wand.WandLoreNames;
import at.koopro.wizardsandbeasts.wand.gui.OllivanderTrialMenu;
import at.koopro.wizardsandbeasts.wand.ollivander.OllivanderPoolEntry;
import at.koopro.wizardsandbeasts.wand.stat.WandStatsResolver;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * Ollivander's counter: three wands in their narrow boxes, tried one after the other (<i>Philosopher's Stone</i> ch. 5).
 *
 * <p>Taking a wand up is a click on its box, and the wand answers for itself: it lies dead, it is a little warm, or it
 * throws red and gold sparks. What it would do to a spell stands on the card beside it, and only the button takes it.
 * The number behind the answer is not shown; the answer is the score's, by the threshold the server judges with.
 */
public class OllivanderTrialScreen extends AbstractContainerScreen<OllivanderTrialMenu> {

    private static final UiSurface S = UiSurface.PAGE;
    private static final String KEY = "wandcraft.trial.";
    private static final Identifier COUNTER = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID,
            "textures/gui/artefact/ollivander/counter.png");

    /** How many wands Ollivander lays out. Fixed by {@link OllivanderTrialMenu}. */
    private static final int TRIALS = 3;
    private static final int GUI_W = 318;
    private static final int GUI_H = 200;

    private static final int BOX_X = 10;
    private static final int BOX_Y = 30;
    private static final int BOX_W = 160;
    private static final int BOX_H = 46;
    private static final int BOX_STEP = 54;
    private static final int ROD_L = 128;
    private static final int GRIP_L = 24;

    private static final int CARD_X = 178;
    private static final int CARD_Y = 8;
    private static final int CARD_W = 130;
    private static final int CARD_H = 158;
    private static final int CARD_PAD = 10;
    private static final int BUTTON_Y = 172;

    private static final int BOX_LID = 0xFF5A1E22;
    private static final int BOX_RIM = 0xFF3A1216;
    private static final int BOX_LINING = 0xFFC9BEA6;
    private static final int BOX_SHADE = 0xFFA99E86;
    private static final int SPARK_RED = 0xFFC83A28;
    private static final int SPARK_GOLD = 0xFFE8A020;

    /** How a wand answers the hand that lifts it. */
    private enum Answer {
        DEAD, WARM, SPARKS;

        /** Warm from this share of the needed score upwards. */
        private static final float WARM_FROM = 0.6f;

        static Answer of(float score, float needed) {
            return score >= needed ? SPARKS : score >= needed * WARM_FROM ? WARM : DEAD;
        }

        String key() {
            return KEY + "answer." + name().toLowerCase(Locale.ROOT);
        }
    }

    private final boolean[] tried = new boolean[TRIALS];
    private @Nullable ThemedButton take;

    public OllivanderTrialScreen(OllivanderTrialMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = GUI_W;
        this.imageHeight = GUI_H;
    }

    @Override
    protected void init() {
        super.init();
        take = addRenderableWidget(new ThemedButton(leftPos + CARD_X, topPos + BUTTON_Y, CARD_W, 18,
                Component.translatable("wandcraft.gui.choose_wand"), this::takeSelected));
        refresh();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        refresh();
    }

    /** The server owns the selection and the scores and can change both between frames. */
    private void refresh() {
        int index = menu.getSelectedIndex();
        if (index >= 0 && index < TRIALS) {
            tried[index] = true;
        }
        if (take != null) {
            take.active = answers(index);
        }
    }

    private boolean answers(int index) {
        return index >= 0 && index < TRIALS && answer(index) == Answer.SPARKS;
    }

    private Answer answer(int index) {
        return Answer.of(menu.getResonanceScore(index), menu.getMatchThreshold());
    }

    private void takeSelected() {
        int index = menu.getSelectedIndex();
        if (answers(index)) {
            ClientPacketDistributor.sendToServer(new ChooseTrialWandPayload(menu.containerId, index));
        }
    }

    // ── painting ─────────────────────────────────────────────────────────────

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.blit(RenderPipelines.GUI_TEXTURED, COUNTER, leftPos, topPos, 0f, 0f, GUI_W, GUI_H, GUI_W, GUI_H);
        UiText.drawFit(g, font, S, title, leftPos + 14, topPos + 11, 126, WizardsPalette.PAGE_INK);
        for (int i = 0; i < TRIALS; i++) {
            renderBox(g, i, boxAt(mouseX, mouseY) == i);
        }
        Ui.panel(g, S, leftPos + CARD_X, topPos + CARD_Y, CARD_W, CARD_H);
        renderCard(g);
    }

    private void renderBox(GuiGraphics g, int index, boolean hovered) {
        int x = leftPos + BOX_X;
        int y = topPos + BOX_Y + index * BOX_STEP;
        boolean selected = menu.getSelectedIndex() == index;
        if (selected || hovered) {
            g.renderOutline(x - 2, y - 2, BOX_W + 4, BOX_H + 4, selected ? WizardsPalette.GILT_LIGHT : WizardsPalette.GILT_DARK);
        }
        g.fill(x, y, x + BOX_W, y + BOX_H, BOX_LID);
        g.fill(x + 2, y + 2, x + BOX_W - 2, y + 26, BOX_RIM);
        g.fill(x + 4, y + 4, x + BOX_W - 4, y + 24, BOX_LINING);
        g.fill(x + 4, y + 4, x + BOX_W - 4, y + 6, BOX_SHADE);
        int tint = WandLookCache.look(registries(), menu.createTrialStack(index, false)).tint();
        // A wand taken up lies a pixel higher in its box.
        renderRod(g, x + 14, y + (selected ? 13 : 14), tint);

        g.fill(x + 2, y + 28, x + BOX_W - 2, y + BOX_H - 2, WizardsPalette.PAGE);
        OllivanderPoolEntry entry = menu.getTrials().get(index);
        Component wood = WandLoreNames.wood(registries(), entry.woodKey());
        int answerW = 0;
        if (tried[index]) {
            Answer answer = answer(index);
            Component words = Component.translatable(answer.key());
            answerW = font.width(words) + 6;
            UiText.drawRight(g, font, S, words, x + BOX_W - 6, y + 32, answer == Answer.SPARKS ? S.good() : S.ink2());
            if (answer == Answer.SPARKS && selected) {
                renderSparks(g, x + 14 + ROD_L, y + 13);
            }
        }
        UiText.drawFit(g, font, S, wood, x + 6, y + 32, BOX_W - 12 - answerW, S.ink());
    }

    /** The wand from the side in its wood's colour: a turned grip with a ring, then a shaft that thins to the point. */
    private static void renderRod(GuiGraphics g, int x, int y, int tint) {
        int light = shade(tint, 1.25f);
        int mid = shade(tint, 1.0f);
        int dark = shade(tint, 0.65f);
        section(g, x, y, GRIP_L, 3, light, mid, dark);
        section(g, x, y, 2, 4, light, mid, dark);
        section(g, x + GRIP_L, y, 2, 4, light, mid, dark);
        section(g, x + GRIP_L + 2, y, 56, 2, light, mid, dark);
        section(g, x + GRIP_L + 58, y, ROD_L - GRIP_L - 58, 1, light, mid, dark);
    }

    private static void section(GuiGraphics g, int x, int y, int length, int half, int light, int mid, int dark) {
        g.fill(x, y - half, x + length, y + half, mid);
        g.fill(x, y - half, x + length, y - half + 1, light);
        g.fill(x, y + half - 1, x + length, y + half, dark);
    }

    private static int shade(int argb, float by) {
        int r = Math.min(255, Math.round(((argb >> 16) & 0xFF) * by));
        int gr = Math.min(255, Math.round(((argb >> 8) & 0xFF) * by));
        int b = Math.min(255, Math.round((argb & 0xFF) * by));
        return 0xFF000000 | r << 16 | gr << 8 | b;
    }

    /** "A stream of red and gold sparks shot from the end like a firework": a few, falling from the point. */
    private static void renderSparks(GuiGraphics g, int x, int y) {
        long now = Util.getMillis();
        for (int i = 0; i < 9; i++) {
            float t = ((now + i * 137L) % 1000L) / 1000f;
            int sx = x + Math.round((i % 5 - 1) * 4 * t);
            int sy = y + Math.round((i % 3 - 1) * 5 * t + 9 * t * t - 3 * t);
            int size = t < 0.5f ? 2 : 1;
            g.fill(sx, sy, sx + size, sy + 1, (i & 1) == 0 ? SPARK_RED : SPARK_GOLD);
        }
    }

    /** The wand in the hand: what it is made of, what Ollivander says, and what it does to a spell. */
    private void renderCard(GuiGraphics g) {
        int x = leftPos + CARD_X + CARD_PAD;
        int y = topPos + CARD_Y + CARD_PAD;
        int w = CARD_W - 2 * CARD_PAD;
        int index = menu.getSelectedIndex();
        if (index < 0 || index >= TRIALS) {
            UiText.drawWrapped(g, font, S, UiText.Role.BODY, Component.translatable("wandcraft.gui.trial_pick_one"), x, y, w, 6);
            return;
        }
        HolderLookup.@Nullable Provider registries = registries();
        OllivanderPoolEntry entry = menu.getTrials().get(index);
        UiText.drawFit(g, font, S, WandLoreNames.wood(registries, entry.woodKey()), x, y, w, S.heading());
        UiText.drawFit(g, font, S, WandLoreNames.core(registries, entry.coreKey()), x, y + 11, w, S.ink2());
        UiText.drawFit(g, font, S, Component.translatable("wandcraft.flexibility." + entry.flexibility().toLowerCase(Locale.ROOT)),
                x, y + 21, w, S.ink2());
        Ui.hairline(g, S, x, y + 32, w);
        y += 36;
        for (var line : font.split(Component.translatable(KEY + "says." + answer(index).name().toLowerCase(Locale.ROOT)), w)
                .stream().limit(3).toList()) {
            g.drawString(font, line, x, y, S.ink(), false);
            y += 10;
        }
        y += 3;

        int foot = topPos + CARD_Y + CARD_H - CARD_PAD - font.lineHeight;
        int price = menu.getPriceKnuts();
        UiText.drawFit(g, font, S, price <= 0 ? Component.translatable(KEY + "price.free")
                : Component.translatable(KEY + "price.costs", CurrencyHelper.formatFromKnuts(price)), x, foot, w, S.ink3());

        // The same resolve() the cast path makes, on the same stack the score came from.
        List<WandCastLines.Line> cast = WandCastLines.lines(
                WandStatsResolver.resolve(menu.createTrialStack(index, false), registries));
        UiText.drawFit(g, font, S, Component.translatable(cast.isEmpty() ? "wandcraft.gui.trial_cast_plain"
                : "wandcraft.gui.trial_cast_header"), x, y, w, cast.isEmpty() ? S.ink2() : S.heading());
        y += 11;
        int room = Math.max(0, (foot - 2 - y) / 10);
        for (int i = 0; i < cast.size() && i < room; i++) {
            if (i == room - 1 && cast.size() > room) {
                UiText.drawFit(g, font, S, Component.translatable(KEY + "more", cast.size() - i), x, y, w, S.ink3());
                return;
            }
            WandCastLines.Line line = cast.get(i);
            UiText.drawFit(g, font, S, line.text(), x, y, w, line.beneficial() ? S.good() : S.bad());
            y += 10;
        }
    }

    // ── input ────────────────────────────────────────────────────────────────

    private int boxAt(double mouseX, double mouseY) {
        double x = mouseX - leftPos - BOX_X;
        double y = mouseY - topPos - BOX_Y;
        if (x < 0 || x >= BOX_W || y < 0) {
            return -1;
        }
        int index = (int) (y / BOX_STEP);
        return index < TRIALS && y - index * BOX_STEP < BOX_H ? index : -1;
    }

    private HolderLookup.@Nullable Provider registries() {
        return minecraft == null || minecraft.level == null ? null : minecraft.level.registryAccess();
    }

    /** No slots and no player inventory, so vanilla's two labels have nothing to name. */
    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        int index = event.button() == 0 ? boxAt(event.x(), event.y()) : -1;
        if (index >= 0) {
            // Trying is all a box does. Taking the wand is the button.
            ClientPacketDistributor.sendToServer(new SelectTrialWandPayload(menu.containerId, index));
            return true;
        }
        return super.mouseClicked(event, isDoubleClick);
    }
}
