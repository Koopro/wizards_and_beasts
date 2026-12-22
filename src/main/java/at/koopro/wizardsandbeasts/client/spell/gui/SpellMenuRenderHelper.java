package at.koopro.wizardsandbeasts.client.spell.gui;

import at.koopro.wizardsandbeasts.client.gui.WizardsMetrics;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.character.widget.SheetDraw;
import at.koopro.wizardsandbeasts.client.gui.ui.FamilyIcons;
import at.koopro.wizardsandbeasts.client.gui.ui.Ui;
import at.koopro.wizardsandbeasts.client.gui.ui.Ui.Rect;
import at.koopro.wizardsandbeasts.client.gui.ui.UiSurface;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.client.gui.util.GuiText;
import at.koopro.wizardsandbeasts.client.gui.util.UiContrast;
import at.koopro.wizardsandbeasts.client.hud.WandHudSprites;
import at.koopro.wizardsandbeasts.client.spell.state.ClientSpellDataState;
import at.koopro.wizardsandbeasts.client.spell.ui.SpellPowerTooltip;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.spell.core.Proficiency;
import at.koopro.wizardsandbeasts.spell.core.Spell;
import at.koopro.wizardsandbeasts.spell.core.SpellCategory;
import at.koopro.wizardsandbeasts.spell.core.SpellProperties;
import at.koopro.wizardsandbeasts.spell.core.SpellRequirement;
import at.koopro.wizardsandbeasts.spell.data.PlayerSpellData;
import at.koopro.wizardsandbeasts.spell.proficiency.ProficiencyScaler;
import at.koopro.wizardsandbeasts.spell.proficiency.SpellPractice;
import at.koopro.wizardsandbeasts.spell.proficiency.SpellScalingProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Painting for {@link SpellMenuScreen}: list rows, bound-spell rows and the details card, each into a
 * rectangle the screen took from {@link SpellMenuLayout}. Nothing here decides where anything goes.
 */
public final class SpellMenuRenderHelper {

    private static final UiSurface S = UiSurface.PAGE;

    /** Alpha a placeholder spell's icon is drawn at -- present, legible, obviously not available. */
    private static final float ALPHA_COMING_SOON = 0.35f;
    /** The 16 px menu icons, drawn 1:1; a row is exactly one icon tall. */
    private static final int ICON = 16;
    /** A related spell on the card, one icon tall. */
    private static final int ROW_H = ICON;
    private static final int SECTION_GAP = 5;
    /** Proficiency pips: three 2px squares, so the count reads without colour. */
    private static final int PIP = 2;
    /** Width of the direction word on a bound-spell row ("Right" is the widest in English). */
    private static final int DIRECTION_W = 28;
    /** The index card's red rule under its heading. */
    private static final int CARD_RULE = 0xFFD07A7A;

    private SpellMenuRenderHelper() {}

    /** A spell category as a player reads it. */
    static Component categoryName(SpellCategory category) {
        return Component.translatable("spell_category.wizards_and_beasts." + category.name().toLowerCase(Locale.ROOT));
    }

    /**
     * A category's hue made legible in the parchment well. The hues were picked for a dark ground --
     * utility's green is 1.4 : 1 on paper; clamped, the hue keeps its meaning and gains the depth to be seen.
     */
    static int hue(SpellCategory category) {
        return UiContrast.readableOn(category.getColor(), S.well(), UiContrast.AA_TEXT);
    }

    static int proficiencyPips(String spellId) {
        return switch (Proficiency.fromCastCount(ClientSpellDataState.get().getSuccessfulHits(spellId))) {
            case MASTERED -> 3;
            case PROFICIENT -> 2;
            default -> 1;
        };
    }

    /** The category heading inside the list: its name in its hue over a hairline of the same hue. */
    static void renderHeader(GuiGraphics g, Font font, SpellCategory category, Rect r) {
        int hue = hue(category);
        // The category's engraved icon (UI renaissance P4), then its name beside it.
        FamilyIcons.spellCategory(g, category, r.x() + 1, r.y());
        g.drawString(font, categoryName(category), r.x() + 1 + FamilyIcons.SIZE + 3,
                r.y() + 5, hue, S.shadow());
        g.fill(r.x(), r.bottom() - 2, r.right(), r.bottom() - 1, (0x70 << 24) | (hue & 0xFFFFFF));
    }

    /**
     * One spell row. Right to left: proficiency pips (or a "Soon" chip), the chevron of the socket it is
     * bound to, its recharge time; the name gets what is left and ends in an ellipsis rather than
     * running under them. Returns whether the name had to be shortened, so the screen can tooltip it.
     *
     * @param boundSlot the first socket holding this spell, or -1
     * @param note      said in the tier sign's place ("6 to go"), or null for the sign
     */
    static boolean renderRow(GuiGraphics g, Font font, Spell spell, Rect r,
                             boolean hovered, boolean selected, boolean dragSource, int boundSlot,
                             @Nullable Component note) {
        if (selected || dragSource) {
            g.fill(r.x(), r.y(), r.right(), r.bottom(), S.selectWash());
            g.fill(r.x(), r.y(), r.x() + 2, r.bottom(), WizardsPalette.GILT_DARK);
        } else if (hovered) {
            g.fill(r.x(), r.y(), r.right(), r.bottom(), S.hoverWash());
        }

        boolean comingSoon = !spell.isImplemented();
        g.blitSprite(RenderPipelines.GUI_TEXTURED, WandHudSprites.menuIcon(spell.getId()),
                r.x() + 4, r.y() + (r.h() - ICON) / 2, ICON, ICON, comingSoon ? ALPHA_COMING_SOON : 1.0f);

        int textY = r.y() + (r.h() - font.lineHeight) / 2 + 1;
        int right = r.right() - 3;
        if (comingSoon) {
            Component soon = Component.translatable("gui.wizards_and_beasts.spell.coming_soon_short");
            right -= Ui.chipWidth(font, soon);
            Ui.chip(g, font, S, right, r.y() + (r.h() - Ui.CHIP_H) / 2, soon, Ui.Tone.MUTED);
        } else {
            if (note != null) {
                right -= font.width(note);
                g.drawString(font, note, right, textY, S.ink2(), S.shadow());
            } else {
                // The tier as its progression icon (UI renaissance P4): sprout, bloom, crown. Most known spells are
                // novice, so the sprout is drawn at half strength and the two earned tiers stand out from it.
                Proficiency tier = Proficiency.fromCastCount(ClientSpellDataState.get().getSuccessfulHits(spell.getId()));
                right -= FamilyIcons.SIZE;
                FamilyIcons.proficiency(g, tier, right,
                        r.y() + (r.h() - FamilyIcons.SIZE) / 2,
                        tier == Proficiency.NOVICE ? 0.5f : 1f);
            }
            if (boundSlot >= 0) {
                right -= Ui.ARROW + 3;
                Ui.arrow(g, boundSlot, right, r.y() + (r.h() - Ui.ARROW) / 2, S.ink2());
            }
            String cooldown = cooldownSeconds(spell);
            if (cooldown != null) {
                right -= font.width(cooldown) + 3;
                g.drawString(font, cooldown, right, textY, S.warn(), S.shadow());
            }
        }

        int nameX = r.x() + 4 + ICON + 4;
        int colour = comingSoon ? S.ink3() : S.ink();
        return UiText.drawFit(g, font, S, Component.literal(GuiText.resolve(spell.getDisplayName())),
                nameX, textY, right - 4 - nameX, colour);
    }

    /**
     * The line the not-yet-castable spells are folded under: a sign that says which way a click turns it, and how
     * many there are. Drawn quieter than a spell row, since nothing under it can go on a wand.
     */
    static void renderFold(GuiGraphics g, Font font, Rect r, int count, boolean open, boolean hovered) {
        if (hovered) {
            g.fill(r.x(), r.y(), r.right(), r.bottom(), S.hoverWash());
        }
        g.fill(r.x(), r.y() + 1, r.right(), r.y() + 2, S.edge());
        int textY = r.y() + (r.h() - font.lineHeight) / 2 + 1;
        String sign = open ? "−" : "+";
        g.drawString(font, sign, r.x() + 4, textY, S.ink2(), S.shadow());
        UiText.drawFit(g, font, S, Component.translatable(open ? "gui.wizards_and_beasts.spell_menu.unwritten_open"
                        : "gui.wizards_and_beasts.spell_menu.unwritten", count),
                r.x() + 4 + ICON + 4, textY, r.w() - ICON - 12, S.ink2());
    }

    /** Three pips in a row, the first {@code filled} lit gilt. */
    static void pips(GuiGraphics g, int x, int y, int filled) {
        for (int i = 0; i < 3; i++) {
            int px = x + i * (PIP + 1);
            g.fill(px, y, px + PIP, y + PIP, i < filled ? WizardsPalette.GILT_DARK : WizardsPalette.PAGE_DEEP);
        }
    }

    /**
     * A socket's row under the wand: chevron, direction word, the bound spell's name or "Empty". It is a
     * second, larger target for the same socket (the layout hit-tests it as one), and the place a
     * socket's spell can be read in full.
     */
    static void renderBinding(GuiGraphics g, Font font, int slot, Rect r, @Nullable Spell spell,
                              boolean hovered, boolean dropTarget) {
        if (dropTarget) {
            g.fill(r.x(), r.y(), r.right(), r.bottom(), S.selectWash());
        } else if (hovered) {
            g.fill(r.x(), r.y(), r.right(), r.bottom(), S.hoverWash());
        }
        Ui.arrow(g, slot, r.x() + 2, r.y() + (r.h() - Ui.ARROW) / 2, S.ink2());
        int textY = r.y() + (r.h() - font.lineHeight) / 2 + 1;
        int x = r.x() + 2 + Ui.ARROW + 2;
        g.drawString(font, Component.translatable("gui.wizards_and_beasts.spell_menu.slot." + SpellMenuScreen.SLOT_KEYS[slot]),
                x, textY, S.ink3(), S.shadow());
        x += DIRECTION_W;
        Component name = spell == null
                ? Component.translatable("gui.wizards_and_beasts.spell_menu.slot_empty")
                : Component.literal(GuiText.resolve(spell.getDisplayName()));
        UiText.drawFit(g, font, S, name, x, textY, r.right() - 2 - x,
                spell == null ? S.ink3() : hue(spell.getCategory()));
    }

    /** Remaining recharge as "3.2s", or null when the spell is ready. */
    static @Nullable String cooldownSeconds(Spell spell) {
        Minecraft mc = Minecraft.getInstance();
        PlayerSpellData data = ClientSpellDataState.get();
        if (mc.level == null || !data.isOnCooldown(spell.getId(), mc.level.getGameTime())) {
            return null;
        }
        float sec = Math.max(0f, (data.getCooldownExpiry(spell.getId()) - mc.level.getGameTime()) / 20f);
        return String.format(Locale.ROOT, "%.1fs", sec);
    }

    /** A related spell named on the card, and where: a click there opens it. */
    record Link(Rect at, String spellId) {}

    /**
     * The details card's contents for {@code spell}, from {@code top} down, inside {@code area}'s width: what it does,
     * how well this wizard knows it, what the next tier will give, and the spells it goes with. Only what the spell
     * has: no damage row for a spell that deals none. Returns the y below the last thing drawn, so the screen can
     * scroll it.
     *
     * @param bound the sockets this spell sits in, in loadout order
     * @param related the spells it goes with ({@link SpellRelations})
     * @param links filled with the related spells drawn, for the screen's hit test
     */
    static int renderDetail(GuiGraphics g, Font font, Spell spell, Rect area, int top, List<Integer> bound,
                            List<Spell> related, List<Link> links, int mouseX, int mouseY) {
        PlayerSpellData data = ClientSpellDataState.get();
        int x = area.x();
        int w = area.w();
        int y = heading(g, font, spell, area, top);
        y = chips(g, font, spell, x, y, w, bound) + WizardsMetrics.SPACE_S;

        String descKey = descriptionKey(spell);
        if (I18n.exists(descKey)) {
            y = UiText.drawWrapped(g, font, S, UiText.Role.BODY, Component.translatable(descKey), x, y, w,
                    Integer.MAX_VALUE) + WizardsMetrics.SPACE_S;
        }
        if (spell.isImplemented()) {
            y = Ui.statRow(g, font, S, x, y, w, text("stat.cooldown"),
                    text("value.seconds", decimal(spell.getBaseCooldownTicks() / 20.0f)));
            if (spell.getBaseDamage() > 0) {
                y = Ui.statRow(g, font, S, x, y, w, text("stat.damage"),
                        Component.literal(decimal(spell.getBaseDamage())));
            }
            SpellProperties props = spell.getProperties();
            if (props != null && props.getRange() > 0) {
                y = Ui.statRow(g, font, S, x, y, w, text("stat.range"),
                        text("value.blocks", Math.round(props.getRange())));
            }
        }
        y = requirement(g, font, spell, data, x, y, w) + SECTION_GAP;

        if (spell.isImplemented()) {
            y = howWellKnown(g, font, spell, data, x, y, w) + SECTION_GAP;
            y = nextTier(g, font, spell, data, x, y, w);
        }
        y = related(g, font, related, data, x, y, w, links, mouseX, mouseY);

        // What the spell will actually hit for, from the class the server casts with -- the damage row
        // above is the number in the JSON; this is the one the player gets.
        for (Component line : SpellPowerTooltip.lines(spell)) {
            y = UiText.drawWrapped(g, font, S, UiText.Role.CAPTION, line, x, y, w, 4);
        }
        return y;
    }

    /** The index card's heading: the icon and the name written large when it fits, then the card's red rule. */
    private static int heading(GuiGraphics g, Font font, Spell spell, Rect area, int y) {
        int x = area.x();
        int hue = hue(spell.getCategory());
        icon(g, spell, x, y);
        String name = GuiText.resolve(spell.getDisplayName());
        int nameX = x + ICON + 4;
        if (font.width(name) * 2 <= area.right() - nameX) {
            var pose = g.pose();
            pose.pushMatrix();
            pose.translate(nameX, y);
            pose.scale(2f, 2f);
            g.drawString(font, name, 0, 0, hue, false);
            pose.popMatrix();
        } else {
            UiText.drawFit(g, font, S, Component.literal(name), nameX, y + 4, area.right() - nameX, hue);
        }
        y += 19;
        g.fill(area.x() - 3, y, area.right() + 3, y + 1, CARD_RULE);
        return y + 5;
    }

    /**
     * Status chips: what the spell is, where it is, whether it can be cast now. Each says it in words; the tone only
     * repeats it.
     */
    private static int chips(GuiGraphics g, Font font, Spell spell, int x, int y, int w, List<Integer> bound) {
        List<Component> chips = new ArrayList<>();
        List<Ui.Tone> tones = new ArrayList<>();
        chips.add(categoryName(spell.getCategory()));
        tones.add(Ui.Tone.NEUTRAL);
        if (!spell.isImplemented()) {
            chips.add(Component.translatable("gui.wizards_and_beasts.spell.coming_soon_short"));
            tones.add(Ui.Tone.MUTED);
        } else if (bound.isEmpty()) {
            chips.add(text("unbound"));
            tones.add(Ui.Tone.MUTED);
        } else {
            MutableComponent where = Component.empty();
            for (int i = 0; i < bound.size(); i++) {
                if (i > 0) {
                    where.append(", ");
                }
                where.append(text("slot." + SpellMenuScreen.SLOT_KEYS[bound.get(i)]));
            }
            chips.add(text("bound", where));
            tones.add(Ui.Tone.GOOD);
        }
        String recharge = cooldownSeconds(spell);
        if (recharge != null) {
            chips.add(text("recharging_chip", recharge));
            tones.add(Ui.Tone.WARN);
        }
        int cx = x;
        for (int i = 0; i < chips.size(); i++) {
            int cw = Ui.chipWidth(font, chips.get(i));
            if (cx > x && cx + cw > x + w) {
                cx = x;
                y += Ui.CHIP_H + 2;
            }
            cx += Ui.chip(g, font, S, cx, y, chips.get(i), tones.get(i)) + 3;
        }
        return y + Ui.CHIP_H + WizardsMetrics.SPACE_XS;
    }

    private static int requirement(GuiGraphics g, Font font, Spell spell, PlayerSpellData data, int x, int y, int w) {
        SpellRequirement req = spell.getRequirement();
        if (req == SpellRequirement.NONE) {
            return y;
        }
        boolean met = req.isMet(data);
        UiText.draw(g, font, S, UiText.Role.LABEL, text(met ? "stat.requires" : "stat.requires.unmet"), x, y);
        y += WizardsMetrics.LINE_BODY;
        // The glyph says met or not; the colour only repeats it.
        for (FormattedCharSequence line : font.split(Component.literal(met ? "✔ " : "✕ ").append(req.describe()), w)) {
            g.drawString(font, line, x, y, met ? S.good() : S.bad(), S.shadow());
            y += WizardsMetrics.LINE_BODY;
        }
        return y;
    }

    /** The tier with its sign, the good casts on their way to the next, and how much of today's practice is spent. */
    private static int howWellKnown(GuiGraphics g, Font font, Spell spell, PlayerSpellData data, int x, int y, int w) {
        y = SheetDraw.head(g, font, x, y, w, text("known.title"));
        int casts = data.getSuccessfulHits(spell.getId());
        Proficiency tier = Proficiency.fromCastCount(casts);
        Proficiency next = next(tier);
        FamilyIcons.proficiency(g, tier, x, y - 1, 1f);
        int tx = x + FamilyIcons.SIZE + 4;
        Component count = next == null ? text("known.casts", casts) : text("known.count", casts, next.getCastsRequired());
        Ui.statRow(g, font, S, tx, y, x + w - tx, tierName(tier), count);
        float fraction = next == null ? 1.0f
                : (casts - tier.getCastsRequired()) / (float) (next.getCastsRequired() - tier.getCastsRequired());
        SheetDraw.bar(g, tx, y + 11, x + w - tx, fraction, WizardsPalette.GILT_DARK);
        y += FamilyIcons.SIZE + WizardsMetrics.SPACE_S;
        if (next == null) {
            return y;
        }
        y = Ui.statRow(g, font, S, x, y, w, text("known.until", tierName(next)),
                text("known.until_value", next.getCastsRequired() - casts));
        int today = ClientSpellDataState.practiceToday(spell.getId());
        boolean spent = !SpellPractice.counts(today);
        return Ui.statRow(g, font, S, x, y, w, text("known.today"),
                text(spent ? "known.today_spent" : "known.today_value", today, SpellPractice.DAILY_PRACTICE),
                spent ? S.heading() : S.ink());
    }

    /**
     * What reaching the next tier changes against how the spell casts today, read off the curve the server casts with
     * ({@link ProficiencyScaler}). Nothing for a mastered spell, or while practice does not count on this server.
     */
    private static int nextTier(GuiGraphics g, Font font, Spell spell, PlayerSpellData data, int x, int y, int w) {
        int casts = data.getSuccessfulHits(spell.getId());
        Proficiency next = next(Proficiency.fromCastCount(casts));
        if (next == null || !ModuleManager.isEnabled(Module.PROFICIENCY)) {
            return y;
        }
        float now = SpellPractice.effective(data.getSpellProficiency(spell.getId()), casts);
        float then = Math.max(now, SpellPractice.curve(next.getCastsRequired()));
        SpellScalingProfile from = ProficiencyScaler.computeProfile(now);
        SpellScalingProfile to = ProficiencyScaler.computeProfile(then);
        y = SheetDraw.head(g, font, x, y, w, text("next.title", tierName(next)));
        y = UiText.drawWrapped(g, font, S, UiText.Role.LABEL,
                text("next." + next.name().toLowerCase(Locale.ROOT)), x, y, w, 3);
        if (spell.getBaseDamage() > 0) {
            y = change(g, font, x, y, w, "next.damage", from.damageMult(), to.damageMult());
        }
        y = change(g, font, x, y, w, "next.cooldown", from.cooldownMult(), to.cooldownMult());
        y = change(g, font, x, y, w, "next.lasts", from.durationMult(), to.durationMult());
        return y + SECTION_GAP;
    }

    /** One line of what changes, in percent of today; left out when it would say nothing. */
    private static int change(GuiGraphics g, Font font, int x, int y, int w, String key, float from, float to) {
        int percent = Math.round((to / from - 1.0f) * 100.0f);
        if (percent == 0) {
            return y;
        }
        return Ui.statRow(g, font, S, x, y, w, text(key),
                text("next.percent", (percent > 0 ? "+" : "") + percent), S.good());
    }

    /** The spells this one belongs with ({@link SpellRelations}), each a way to its own card. */
    private static int related(GuiGraphics g, Font font, List<Spell> spells, PlayerSpellData data, int x, int y, int w,
                               List<Link> links, int mouseX, int mouseY) {
        if (spells.isEmpty()) {
            return y;
        }
        y = SheetDraw.head(g, font, x, y, w, text("related.title"));
        for (Spell other : spells) {
            Rect at = new Rect(x, y, w, ROW_H);
            if (at.contains(mouseX, mouseY)) {
                g.fill(at.x(), at.y(), at.right(), at.bottom(), S.hoverWash());
            }
            icon(g, other, x, y);
            boolean known = data.knowsSpell(other.getId());
            Component name = Component.literal(GuiText.resolve(other.getDisplayName()));
            UiText.drawFit(g, font, S, known ? name : text("related.unknown", name), x + ICON + 4, y + 4,
                    w - ICON - 4, known ? S.ink() : S.ink3());
            links.add(new Link(at, other.getId()));
            y += ROW_H + 1;
        }
        return y + SECTION_GAP;
    }

    private static void icon(GuiGraphics g, Spell spell, int x, int y) {
        g.blitSprite(RenderPipelines.GUI_TEXTURED, WandHudSprites.menuIcon(spell.getId()), x, y, ICON, ICON,
                spell.isImplemented() ? 1.0f : ALPHA_COMING_SOON);
    }

    /**
     * The language key of a spell's one-line description. Keys are written without a namespace; a datapack spell's id
     * carries one, and with it in the key the card never found a single description.
     */
    private static String descriptionKey(Spell spell) {
        return "spell.wizards_and_beasts." + ProficiencyScaler.spellKey(spell.getId()).getPath() + ".description";
    }

    private static @Nullable Proficiency next(Proficiency tier) {
        return switch (tier) {
            case NOVICE -> Proficiency.PROFICIENT;
            case PROFICIENT -> Proficiency.MASTERED;
            case MASTERED -> null;
        };
    }

    private static Component tierName(Proficiency tier) {
        return text("prof." + tier.name().toLowerCase(Locale.ROOT));
    }

    private static String decimal(float value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("gui.wizards_and_beasts.spell_menu." + key, args);
    }
}
