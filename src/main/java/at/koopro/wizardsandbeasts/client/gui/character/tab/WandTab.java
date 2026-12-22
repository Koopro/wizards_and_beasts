package at.koopro.wizardsandbeasts.client.gui.character.tab;

import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.character.SheetWand;
import at.koopro.wizardsandbeasts.client.gui.character.widget.SheetDraw;
import at.koopro.wizardsandbeasts.client.gui.ui.UiSurface;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.client.gui.util.UiContrast;
import at.koopro.wizardsandbeasts.client.wand.WandLookCache;
import at.koopro.wizardsandbeasts.client.wand.gui.WandSilhouette;
import at.koopro.wizardsandbeasts.wand.WandCastLines;
import at.koopro.wizardsandbeasts.wand.WandComponents;
import at.koopro.wizardsandbeasts.wand.WandEligibility;
import at.koopro.wizardsandbeasts.wand.WandLoreNames;
import at.koopro.wizardsandbeasts.wand.allegiance.WandAllegianceRules;
import at.koopro.wizardsandbeasts.wand.allegiance.WandAllegianceService;
import at.koopro.wizardsandbeasts.wand.allegiance.WandBondHistory;
import at.koopro.wizardsandbeasts.wand.allegiance.WandBondState;
import at.koopro.wizardsandbeasts.wand.cast.WandStatsResolver;
import at.koopro.wizardsandbeasts.wand.stat.WandFlexibility;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * The Wand page: the wand this wizard carries, lying on a slip of paper with what it is made of; how it stands with
 * them; what it does to their spells where that is out of the ordinary; and its story.
 *
 * <p>Everything is read from the stack's synced data components and the synced wood/core registries, through the
 * same classes the tooltip and the cast path use ({@link WandEligibility}, {@link WandCastLines} over
 * {@link WandStatsResolver}, {@link WandAllegianceService}) — so this page and the cast cannot disagree. The derived
 * lines are rebuilt only when the wand or its components change.
 */
@NullMarked
public final class WandTab extends ScrollingTab {

    private static final UiSurface S = UiSurface.BOARD;
    private static final String KEY = "gui.wizards_and_beasts.character_sheet.wand.";
    /** Short names for the bond states, for headlines; the tooltip keeps the sentences. */
    static final String STATE = KEY + "state.";

    /**
     * What the page derives from one wand, kept until the wand or any of its components changes — and, for the
     * parts that also read the wizard (a capstone can lift how a wand answers), for {@link #REFRESH_FRAMES} at most.
     */
    private record Derived(Component name, Component wood, Component core, List<WandCastLines.Line> effects,
                           List<Component> character, WandEligibility.Result eligibility, float power,
                           float cooldown, HolderLookup.Provider registries) {}

    private static final int REFRESH_FRAMES = 20;

    private static final int CARD_H = 47;
    private static final int CARD_PAD = 9;
    /** About the longest wand Ollivander sells to anyone of ordinary height; longer ones fill the card too. */
    private static final float LONGEST_INCHES = 14.0f;
    private static final int GAP = 4;
    private static final int LINE_H = 10;
    private static final int COLUMN_GAP = 8;
    private static final int EFFECT_H = 11;
    private static final int STEP_BAR_H = 5;
    private static final int STEP_JOINT = 2;
    /** Where each step of allegiance ends, reluctant to wholly yours. */
    private static final float[] STEP_ENDS = {WandAllegianceRules.RELUCTANT_BELOW, WandAllegianceRules.ACCEPTING_BELOW,
            WandAllegianceRules.LOYAL_BELOW, 1.0f};

    private @Nullable ItemStack derivedFrom;
    private @Nullable Derived derived;
    private int framesSinceDerive;

    @Override
    public String translationKey() {
        return "gui.wizards_and_beasts.character_sheet.tab.wand";
    }

    @Override
    public void onShown() {
        resetScroll();
    }

    @Override
    protected int drawContent(GuiGraphics g, Font font, int x, int y, int w, int mouseX, int mouseY) {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.player instanceof LocalPlayer player)) {
            return y;
        }
        SheetWand.Found found = SheetWand.find(player);
        if (!found.present()) {
            y = UiText.draw(g, font, S, UiText.Role.BODY, Component.translatable(KEY + "none"), x, y);
            return UiText.drawWrapped(g, font, S, UiText.Role.CAPTION, Component.translatable(KEY + "none.hint"),
                    x, y, w, 6);
        }
        ItemStack stack = found.stack();
        HolderLookup.Provider registries = player.level().registryAccess();
        Derived d = derive(player, stack, registries);

        y = wandCard(g, font, x, y, w, stack, d) + GAP;
        y = bond(g, font, x, y, w, player, stack, mouseX, mouseY) + GAP;
        y = effects(g, font, x, y, w, stack, d) + GAP;
        return story(g, font, x, y, w, player, stack, d);
    }

    /** The wand itself, lying on a slip of paper: what it is made of and how it measures. */
    private static int wandCard(GuiGraphics g, Font font, int x, int y, int w, ItemStack stack, Derived d) {
        SheetDraw.card(g, x, y, w, CARD_H);
        int tint = WandLookCache.look(d.registries(), stack).tint();
        // Its real length sets how long it lies: a long wand crosses the card, a short one does not.
        Float inches = WandComponents.getLength(stack);
        int full = w - 2 * CARD_PAD;
        int length = inches == null ? full * 4 / 5
                : Math.round(full * Math.clamp(inches / LONGEST_INCHES, 0.55f, 1.0f));
        WandSilhouette.draw(g, x + (w - length) / 2, y + 12, length, tint);

        int cx = x + w / 2;
        Component made = Component.translatable(KEY + "made", d.wood(), d.core());
        UiText.drawCentered(g, font, S, Component.literal(UiText.fit(font, made.getString(), w - 8)), cx, y + 23, S.ink());
        WandFlexibility flex = WandComponents.getFlexibility(stack);
        if (inches != null && flex != null) {
            UiText.drawCentered(g, font, S, Component.translatable(KEY + "measure",
                    String.format(Locale.ROOT, "%.1f", inches), flex.label()), cx, y + 34, S.ink2());
        }
        return y + CARD_H;
    }

    /** How it stands with the wizard: a bar with a joint at every step of allegiance, and what moves it. */
    private int bond(GuiGraphics g, Font font, int x, int y, int w, LocalPlayer player, ItemStack stack,
                     int mouseX, int mouseY) {
        int top = y;
        boolean chosen = WandAllegianceService.answersToSomeone(stack);
        WandBondState state = WandAllegianceService.stateFor(player.getUUID(), stack);
        boolean mine = chosen && state.isMaster();
        float score = mine ? WandComponents.getAllegianceScore(stack) : 0.0f;
        y = SheetDraw.head(g, font, x, y, w, Component.translatable(KEY + "section.bond"),
                mine ? Component.translatable(KEY + "bond.score", Math.round(score * 100.0f)) : null, S.ink2());
        if (!chosen) {
            y = UiText.draw(g, font, S, UiText.Role.BODY, Component.translatable(STATE + "unchosen"), x, y);
            return UiText.drawWrapped(g, font, S, UiText.Role.CAPTION, Component.translatable(KEY + "bond.unchosen"), x, y, w, 3);
        }
        steps(g, x, y, w, score);
        y += STEP_BAR_H + 4;
        UiText.draw(g, font, S, stateName(state), x, y, UiContrast.readableOn(stateColour(state), S.field()));
        WandBondState next = next(state);
        if (next != null) {
            UiText.drawRight(g, font, S, Component.translatable(KEY + "bond.next", stateName(next)), x + w, y, S.ink2());
        }
        y += 11;
        y = UiText.drawWrapped(g, font, S, UiText.Role.CAPTION,
                Component.translatable(KEY + (mine ? "bond.how" : "bond.foreign")), x, y, w, 3);
        if (hovered(x, top, w, y - top, mouseX, mouseY)) {
            List<Component> tip = new ArrayList<>();
            tip.add(bondSentence(state));
            for (WandBondState s : WandBondState.values()) {
                Component name = stateName(s);
                tip.add(s == state ? Component.literal("▶ ").append(name) : Component.literal("   ").append(name));
            }
            tooltip(tip);
        }
        return y;
    }

    /** The bond as one length per step, each filling before the next begins. */
    private static void steps(GuiGraphics g, int x, int y, int w, float score) {
        int n = STEP_ENDS.length;
        int each = (w - (n - 1) * STEP_JOINT) / n;
        float from = 0.0f;
        for (int i = 0; i < n; i++) {
            int sx = x + i * (each + STEP_JOINT);
            float part = Math.clamp((score - from) / (STEP_ENDS[i] - from), 0.0f, 1.0f);
            g.fill(sx, y, sx + each, y + STEP_BAR_H, WizardsPalette.BOARD_SHADE);
            g.fill(sx, y, sx + Math.round(each * part), y + STEP_BAR_H, WizardsPalette.BOARD_BRASS);
            from = STEP_ENDS[i];
        }
    }

    private static @Nullable WandBondState next(WandBondState state) {
        return switch (state) {
            case UNFAMILIAR, MASTERED -> null;
            case RELUCTANT -> WandBondState.ACCEPTING;
            case ACCEPTING -> WandBondState.LOYAL;
            case LOYAL -> WandBondState.MASTERED;
        };
    }

    /** Only what is out of the ordinary, two to a row: what the wand is made of, then what its allegiance adds. */
    private static int effects(GuiGraphics g, Font font, int x, int y, int w, ItemStack stack, Derived d) {
        y = SheetDraw.head(g, font, x, y, w, Component.translatable(KEY + "section.effects"));
        List<WandCastLines.Line> lines = new ArrayList<>(d.effects());
        if (WandAllegianceService.answersToSomeone(stack)) {
            if (Math.abs(d.power() - 1.0f) > 1.0e-3f) {
                lines.add(allegiance("bond.power", d.power(), d.power() > 1.0f));
            }
            if (Math.abs(d.cooldown() - 1.0f) > 1.0e-3f) {
                lines.add(allegiance("bond.cooldown", d.cooldown(), d.cooldown() < 1.0f));
            }
        }
        if (lines.isEmpty()) {
            return UiText.draw(g, font, S, UiText.Role.CAPTION, Component.translatable(KEY + "effects.neutral"), x, y);
        }
        int column = (w - COLUMN_GAP) / 2;
        for (int i = 0; i < lines.size(); i++) {
            WandCastLines.Line line = lines.get(i);
            int lx = x + (i % 2) * (column + COLUMN_GAP);
            int ly = y + (i / 2) * EFFECT_H;
            int amountW = font.width(line.amount());
            UiText.drawFit(g, font, S, line.name(), lx, ly, column - amountW - 4, S.ink());
            g.drawString(font, line.amount(), lx + column - amountW, ly,
                    UiContrast.readableOn(line.beneficial() ? S.good() : S.bad(), S.field()), false);
        }
        return y + (lines.size() + 1) / 2 * EFFECT_H;
    }

    private static WandCastLines.Line allegiance(String key, float multiplier, boolean good) {
        Component name = Component.translatable(KEY + key);
        return new WandCastLines.Line(name, good, name, signed(multiplier));
    }

    /** Whom it chose, what it has done, its temper, and anything wrong with it: sentences, not a table. */
    private static int story(GuiGraphics g, Font font, int x, int y, int w, LocalPlayer player, ItemStack stack, Derived d) {
        y = SheetDraw.head(g, font, x, y, w, Component.translatable(KEY + "section.story"));
        WandBondHistory history = WandComponents.getBondHistory(stack);
        UUID self = player.getUUID();
        Component origin;
        if (history.firstMaster() == null) {
            origin = Component.translatable(KEY + "story.nobody");
        } else if (history.formerMaster() != null) {
            origin = Component.translatable(KEY + "story.won", who(history.firstMaster(), self), who(history.formerMaster(), self));
        } else {
            origin = history.firstMaster().equals(self) ? Component.translatable(KEY + "story.yours")
                    : Component.translatable(KEY + "story.theirs", who(history.firstMaster(), self));
        }
        y = sentence(g, font, x, y, w, origin, S.ink2());
        int casts = WandComponents.getCastCount(stack);
        y = sentence(g, font, x, y, w, Component.translatable(KEY + (casts == 1 ? "story.cast" : "story.casts"),
                String.format(Locale.ROOT, "%,d", casts)), S.ink2());
        if (history.challenger() != null && history.challengerWins() > 0) {
            y = sentence(g, font, x, y, w, Component.translatable(KEY + "challenged", who(history.challenger(), self),
                    history.challengerWins()), S.warn());
        }
        for (Component line : d.character()) {
            y = sentence(g, font, x, y, w, line, S.ink3());
        }
        // Its condition is only news when there is something wrong with it.
        float integrity = WandComponents.getIntegrity(stack);
        WandAllegianceRules.Condition condition = WandAllegianceRules.condition(integrity);
        if (condition != WandAllegianceRules.Condition.SOUND) {
            y = sentence(g, font, x, y, w, Component.translatable(KEY + "story.condition",
                    Component.translatable("wandcraft.tooltip.condition." + condition.name().toLowerCase(Locale.ROOT)),
                    Math.round(integrity * 100.0f)), S.bad());
        }
        Component corruption = WandEligibility.corruptionLine(stack);
        if (corruption != null) {
            y = sentence(g, font, x, y, w, Component.literal(corruption.getString().strip()), S.bad());
        }
        WandEligibility.Result result = d.eligibility();
        if (result.reason() != null && WandAllegianceService.answersToSomeone(stack)) {
            y = sentence(g, font, x, y, w, result.reason(), S.bad());
        }
        return y;
    }

    private static int sentence(GuiGraphics g, Font font, int x, int y, int w, Component text, int colour) {
        for (var row : font.split(text, w)) {
            g.drawString(font, row, x, y, colour, false);
            y += LINE_H;
        }
        return y;
    }

    /** "You", a name from the player list, or "another wizard" — never a raw UUID. */
    private static Component who(@Nullable UUID id, UUID self) {
        if (id == null) {
            return Component.translatable(KEY + "nobody");
        }
        if (id.equals(self)) {
            return Component.translatable(KEY + "you");
        }
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        PlayerInfo info = connection == null ? null : connection.getPlayerInfo(id);
        return info == null ? Component.translatable(KEY + "someone") : Component.literal(info.getProfile().name());
    }

    private Derived derive(LocalPlayer player, ItemStack stack, HolderLookup.Provider registries) {
        ItemStack from = derivedFrom;
        Derived cached = derived;
        if (cached != null && from != null && ++framesSinceDerive < REFRESH_FRAMES
                && ItemStack.isSameItemSameComponents(from, stack)) {
            return cached;
        }
        framesSinceDerive = 0;
        List<Component> character = new ArrayList<>();
        for (Component line : WandEligibility.characterLines(stack, registries)) {
            // The tooltip's lines carry an indent and grey italics for a dark card; the page sets its own ink.
            character.add(Component.literal(line.getString().strip()));
        }
        cached = new Derived(stack.getHoverName(), WandLoreNames.wood(registries, WandComponents.getWood(stack)),
                WandLoreNames.core(registries, WandComponents.getCore(stack)),
                WandCastLines.lines(WandStatsResolver.resolve(stack, registries),
                        at.koopro.wizardsandbeasts.wand.cast.WandCastContribution.stability(stack, player.level().registryAccess())), character,
                WandEligibility.evaluate(player, stack), WandAllegianceService.powerMultiplier(player, stack, registries),
                WandAllegianceService.cooldownMultiplier(player, stack, registries), registries);
        derived = cached;
        derivedFrom = stack.copy();
        return cached;
    }

    // ── shared with the Identity page's wand card ─────────────────────────

    static Component stateName(WandBondState state) {
        return Component.translatable(STATE + state.name().toLowerCase(Locale.ROOT));
    }

    static Component bondSentence(WandBondState state) {
        return Component.translatable("wandcraft.tooltip.bond." + state.name().toLowerCase(Locale.ROOT));
    }

    static int stateColour(WandBondState state) {
        return switch (state) {
            case UNFAMILIAR -> S.bad();
            case RELUCTANT -> S.warn();
            case ACCEPTING -> S.ink();
            case LOYAL, MASTERED -> S.good();
        };
    }

    /** {@code 1.05f} renders as {@code +5%}; an ASCII hyphen for the minus, as {@link WandCastLines} explains. */
    private static String signed(float multiplier) {
        int percent = Math.round((multiplier - 1.0f) * 100.0f);
        return (percent >= 0 ? "+" : "-") + Math.abs(percent) + "%";
    }
}
