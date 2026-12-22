package at.koopro.wizardsandbeasts.client.gui.character.tab;

import at.koopro.wizardsandbeasts.client.gui.WizardsMetrics;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.character.SheetCaches;
import at.koopro.wizardsandbeasts.client.gui.character.SheetTab;
import at.koopro.wizardsandbeasts.client.gui.character.SheetWindow;
import at.koopro.wizardsandbeasts.client.gui.character.widget.SheetDraw;
import at.koopro.wizardsandbeasts.client.gui.ui.FamilyIcons;
import at.koopro.wizardsandbeasts.client.gui.ui.UiSurface;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.client.gui.util.GuiText;
import at.koopro.wizardsandbeasts.client.hud.WandHudSprites;
import at.koopro.wizardsandbeasts.client.spell.gui.SpellMenuScreen;
import at.koopro.wizardsandbeasts.client.spell.state.ClientSpellDataState;
import at.koopro.wizardsandbeasts.client.spell.ui.SpellPowerTooltip;
import at.koopro.wizardsandbeasts.spell.core.Proficiency;
import at.koopro.wizardsandbeasts.spell.core.Spell;
import at.koopro.wizardsandbeasts.spell.core.Spells;
import at.koopro.wizardsandbeasts.spell.data.PlayerSpellData;
import at.koopro.wizardsandbeasts.spell.proficiency.SpellPractice;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The Magic page: how well this wizard knows their spells, the five that are nearest their next tier with how much
 * practice each has had today, and what is on the wand.
 *
 * <p>It used to be the whole spellbook as cards, which the spell menu already is, and better: that is a click away on
 * the page's button, or on a spell here. What this page answers is "what should I practise".
 *
 * <p>Tiers and counts are the server's; the list is derived once per spell sync ({@link SheetCaches#spellbook}).
 */
@NullMarked
public final class SpellsTab extends ScrollingTab {

    private static final UiSurface S = UiSurface.BOARD;
    private static final String KEY = "gui.wizards_and_beasts.character_sheet.magic.";
    private static final int ICON = 16;
    /** Spells listed under "Nearly there". */
    private static final int NEARLY = 5;
    private static final int NEARLY_H = 20;
    /** Room for "40 / 40" at the right of a row. */
    private static final int TODAY_W = 38;
    private static final int TILE_H = 26;
    private static final int GAP = 3;
    private static final String[] SLOTS = {"up", "right", "down", "left"};

    /** The hover card built for one spell, kept while the pointer stays on it and nothing it says has changed. */
    private SheetCaches.@Nullable KnownSpell tooltipFor;
    private @Nullable List<Component> tooltipLines;

    @Override
    public String translationKey() {
        return "gui.wizards_and_beasts.character_sheet.tab.spells";
    }

    @Override
    public void onShown() {
        resetScroll();
    }

    @Override
    protected int drawContent(GuiGraphics g, Font font, int x, int y, int w, int mouseX, int mouseY) {
        SheetCaches.Spellbook book = SheetCaches.spellbook();
        if (book.all().isEmpty()) {
            y = UiText.draw(g, font, S, UiText.Role.BODY, Component.translatable(KEY + "none"), x, y);
            return UiText.drawWrapped(g, font, S, UiText.Role.CAPTION, Component.translatable(KEY + "none.hint"),
                    x, y, w, 6);
        }
        y = tiers(g, font, x, y, w, book);
        y = nearlyThere(g, font, x, y, w, book, mouseX, mouseY);
        y = onTheWand(g, font, x, y, w, mouseX, mouseY);
        return UiText.drawWrapped(g, font, S, UiText.Role.CAPTION, Component.translatable(KEY + "how",
                Proficiency.PROFICIENT.getCastsRequired(), Proficiency.MASTERED.getCastsRequired(),
                SpellPractice.DAILY_PRACTICE), x, y, w, 4);
    }

    /** Three slips, one per tier: its sign, how many spells are there, its name. */
    private static int tiers(GuiGraphics g, Font font, int x, int y, int w, SheetCaches.Spellbook book) {
        Proficiency[] order = {Proficiency.MASTERED, Proficiency.PROFICIENT, Proficiency.NOVICE};
        int tileW = (w - 2 * GAP) / order.length;
        for (int i = 0; i < order.length; i++) {
            int tx = x + i * (tileW + GAP);
            SheetDraw.card(g, tx, y, tileW, TILE_H);
            FamilyIcons.proficiency(g, order[i], tx + 3, y + 5, 1f);
            int textX = tx + 3 + FamilyIcons.SIZE + 3;
            g.drawString(font, Integer.toString(book.count(order[i])), textX, y + 4, S.ink(), false);
            UiText.drawFit(g, font, S, tierName(order[i]), textX, y + 14, tx + tileW - 2 - textX, tierInk(order[i]));
        }
        return y + TILE_H + WizardsMetrics.SPACE_M - 1;
    }

    private int nearlyThere(GuiGraphics g, Font font, int x, int y, int w, SheetCaches.Spellbook book,
                            int mouseX, int mouseY) {
        y = SheetDraw.head(g, font, x, y, w, Component.translatable(KEY + "nearly"),
                Component.translatable(KEY + "practice_today"), S.ink3());
        List<SheetCaches.KnownSpell> nearly = book.nearlyThere();
        if (nearly.isEmpty()) {
            return UiText.drawWrapped(g, font, S, UiText.Role.BODY, Component.translatable(KEY + "all_mastered"),
                    x, y, w, 3) + WizardsMetrics.SPACE_S;
        }
        for (int i = 0; i < Math.min(NEARLY, nearly.size()); i++) {
            SheetCaches.KnownSpell spell = nearly.get(i);
            if (hovered(x, y - 2, w, NEARLY_H, mouseX, mouseY)) {
                g.fill(x, y - 2, x + w, y + NEARLY_H - 2, S.hoverWash());
                tooltip(cardTooltip(spell));
            }
            icon(g, spell.spell(), x + 1, y);
            int tx = x + ICON + 5;
            int today = ClientSpellDataState.practiceToday(spell.spell().getId());
            boolean spent = !SpellPractice.counts(today);
            UiText.drawRight(g, font, S, Component.literal(today + "/" + SpellPractice.DAILY_PRACTICE), x + w, y,
                    spent ? S.heading() : S.ink2());
            Component left = Component.translatable(KEY + "left", spell.left(), tierName(spell.nextTier()));
            int leftX = x + w - TODAY_W - font.width(left);
            g.drawString(font, left, leftX, y, S.ink2(), false);
            UiText.drawFit(g, font, S, Component.literal(spell.name()), tx, y, leftX - 5 - tx, S.ink());
            SheetDraw.bar(g, tx, y + 11, x + w - tx, spell.tierProgress(), WizardsPalette.BOARD_BRASS);
            opensMenu(x, y - 2, w, NEARLY_H, spell.spell().getId());
            y += NEARLY_H;
        }
        return y + GAP;
    }

    /** The wand's four places, as the diamond on the screen lays them out: up, right, down, left. */
    private int onTheWand(GuiGraphics g, Font font, int x, int y, int w, int mouseX, int mouseY) {
        y = SheetDraw.head(g, font, x, y, w, Component.translatable(KEY + "on_wand"));
        PlayerSpellData data = ClientSpellDataState.get();
        int tileW = (w - 3 * GAP) / PlayerSpellData.LOADOUT_SIZE;
        for (int i = 0; i < PlayerSpellData.LOADOUT_SIZE; i++) {
            int tx = x + i * (tileW + GAP);
            SheetDraw.card(g, tx, y, tileW, TILE_H - 2);
            Component place = Component.translatable("gui.wizards_and_beasts.spell_menu.slot." + SLOTS[i]);
            String id = data.getLoadoutSpell(i);
            Spell spell = id == null ? null : Spells.byId(id);
            int textX = tx + 3 + ICON + 3;
            UiText.drawFit(g, font, S, place, textX, y + 4, tx + tileW - 2 - textX, spell == null ? S.ink3() : S.ink2());
            boolean over = hovered(tx, y, tileW, TILE_H - 2, mouseX, mouseY);
            if (spell == null) {
                if (over) {
                    tooltip(List.of(place, Component.translatable("gui.wizards_and_beasts.spell_menu.slot_empty")));
                }
            } else {
                icon(g, spell, tx + 3, y + 4);
                Proficiency tier = Proficiency.fromCastCount(data.getSuccessfulHits(id));
                for (int p = 0; p < Proficiency.values().length; p++) {
                    int px = textX + p * 6;
                    g.fill(px, y + 15, px + 4, y + 18,
                            p <= tier.ordinal() ? WizardsPalette.BOARD_BRASS : WizardsPalette.BOARD_SHADE);
                }
                if (over) {
                    tooltip(List.of(Component.literal(GuiText.resolve(spell.getDisplayName())), tierName(tier)));
                }
            }
            opensMenu(tx, y, tileW, TILE_H - 2, id);
        }
        return y + TILE_H + WizardsMetrics.SPACE_XS;
    }

    /** A click here opens the spell menu on this spell, for a wizard who has one to open. */
    private void opensMenu(int x, int y, int w, int h, @Nullable String spellId) {
        if (SheetWindow.of(SheetTab.MAGIC) != null) {
            clickable(x, y, w, h, () -> Minecraft.getInstance().setScreen(new SpellMenuScreen(spellId)));
        }
    }

    private static void icon(GuiGraphics g, Spell spell, int x, int y) {
        g.blitSprite(RenderPipelines.GUI_TEXTURED, WandHudSprites.menuIcon(spell.getId()), x, y, ICON, ICON);
    }

    /** Name, family, tier, how far to the next, and what the spell hits for now. */
    private List<Component> cardTooltip(SheetCaches.KnownSpell spell) {
        List<Component> cached = tooltipLines;
        if (cached != null && spell.equals(tooltipFor)) {
            return cached;
        }
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal(spell.name()));
        lines.add(Component.translatable("spell.wizards_and_beasts.category." + spell.spell().getCategory().getSerializedName())
                .append(" · ").append(tierName(spell.proficiency())));
        lines.add(Component.translatable(KEY + "tip.next", spell.left(), tierName(spell.nextTier())));
        lines.addAll(SpellPowerTooltip.lines(spell.spell()));
        tooltipFor = spell;
        tooltipLines = lines;
        return lines;
    }

    static Component tierName(Proficiency tier) {
        return Component.translatable(KEY + "tier." + tier.name().toLowerCase(Locale.ROOT));
    }

    /** A tier's label ink beside its icon: the earned tiers in the page's good and gilt inks, novice quiet. */
    private static int tierInk(Proficiency tier) {
        return switch (tier) {
            case MASTERED -> WizardsPalette.BOARD_BRASS_LIGHT;
            case PROFICIENT -> WizardsPalette.BOARD_GOOD;
            case NOVICE -> WizardsPalette.BOARD_INK_2;
        };
    }
}
