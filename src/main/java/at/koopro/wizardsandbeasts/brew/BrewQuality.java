package at.koopro.wizardsandbeasts.brew;

import at.koopro.wizardsandbeasts.education.exam.OWLGrade;
import at.koopro.wizardsandbeasts.education.exam.OWLSubject;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.registry.ModDataComponents;
import at.koopro.wizardsandbeasts.skill.SkillSystemAPI;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * How well a bottle was brewed: a percentage stored on the bottle ({@link ModDataComponents#BREW_QUALITY}) and
 * applied to every duration the brew gives when drunk. Amplifiers are never touched.
 *
 * <p>User decision (2026-10-22): quality is the <em>brewer's</em>, set when the brew starts and kept by the bottle,
 * so a Felix brewed by a master is worth more than one brewed by a first-year and it stays that way in a chest, in
 * a trade, in somebody else's hand. Before this the drinker's skill scaled every potion, which made who brewed it
 * irrelevant.
 *
 * <p>The band is {@value #MIN}..{@value #MAX}%: an untrained brewer's work is a little thin, {@code potion_potency}
 * adds {@value #PER_POTENCY_LEVEL} points a level (three levels count), and the Potions O.W.L. adds up to
 * {@value #GRADE_O} more for an Outstanding. A bottle without the component -- bought, looted, from an old save --
 * is plain {@value #PLAIN}%.
 */
@NullMarked
public final class BrewQuality {

    public static final int MIN = 85;
    public static final int MAX = 130;
    public static final int PLAIN = 100;
    public static final int PER_POTENCY_LEVEL = 10;
    public static final int MAX_POTENCY_LEVELS = 3;
    public static final int GRADE_O = 15;
    /** The least a bottle can be: a sloppy but bottled brew (brewing remake: quality follows how it was brewed). */
    public static final int FLOOR = 40;
    /** The most: a master's brew done the Prince's way. */
    public static final int CEILING = 160;

    /**
     * What an advanced brew loses to a brewer without the grade for it ({@code qualification_gates}). Nothing stops
     * them brewing it: Hermione made Polyjuice in her second year (<i>Chamber of Secrets</i> ch. 12).
     */
    public static final int UNSCHOOLED = 25;

    private BrewQuality() {}

    /** Pure: the quality a brewer with this skill level and Potions O.W.L. grade (null: none) puts in a bottle. */
    public static int percent(int potencyLevel, @Nullable OWLGrade potionsGrade) {
        int levels = Math.min(Math.max(potencyLevel, 0), MAX_POTENCY_LEVELS);
        int grade = potionsGrade == null ? 0 : switch (potionsGrade) {
            case O -> GRADE_O;
            case E -> 10;
            case A -> 5;
            case P, D, T -> 0;
        };
        return Math.min(MAX, Math.max(MIN, MIN + PER_POTENCY_LEVEL * levels + grade));
    }

    /** The quality this brewer puts in a bottle now. A Healer's never falls below their floor (B5). */
    public static int of(ServerPlayer brewer) {
        int made = percent(SkillSystemAPI.getSkillData(brewer).getSkillLevel(BrewPotency.SKILL_ID),
                brewer.getData(ModAttachments.OWL_DATA.get()).grades().get(OWLSubject.POTIONS));
        return withHealersFloor(made, at.koopro.wizardsandbeasts.skill.vocation.VocationHelper.hasGrantedAbility(
                brewer, at.koopro.wizardsandbeasts.skill.vocation.HealersWard.BREW));
    }

    /** Pure: the brewer's own percentage on a brew they may ({@code schooled}) or may not have the grade for. */
    public static int schooled(int percent, boolean schooled) {
        return schooled ? percent : percent - UNSCHOOLED;
    }

    /** Pure: a Healer's bottle is at least {@code HealersWard.BREW_FLOOR}%. */
    public static int withHealersFloor(int percent, boolean healer) {
        return healer ? Math.max(percent, at.koopro.wizardsandbeasts.skill.vocation.HealersWard.BREW_FLOOR) : percent;
    }

    /**
     * Pure: a bottle's quality from the brewer's own ({@link #of(ServerPlayer)}) and how well the pot was brewed
     * (the procedure's accuracy, 100 for the textbook done right, more for the Prince's way). Clamped to
     * {@value #FLOOR}..{@value #CEILING}.
     */
    public static int forBottle(int brewerPercent, int accuracy) {
        long q = Math.round(brewerPercent * (accuracy / 100.0));
        return (int) Math.min(CEILING, Math.max(FLOOR, q));
    }

    /** The bottle's quality, {@value #PLAIN} when it carries none. */
    public static int of(ItemStack bottle) {
        Integer stored = bottle.get(ModDataComponents.BREW_QUALITY.get());
        return stored == null ? PLAIN : clamp(stored);
    }

    /** The duration multiplier a drink of this bottle gets. */
    public static float multiplier(ItemStack bottle) {
        return of(bottle) / 100f;
    }

    /** Writes {@code percent} onto the bottle and returns it. */
    public static ItemStack stamp(ItemStack bottle, int percent) {
        bottle.set(ModDataComponents.BREW_QUALITY.get(), clamp(percent));
        return bottle;
    }

    /** Stored bottle qualities range over everything a pot can make; a brewer's own stays in MIN..MAX. */
    private static int clamp(int percent) {
        return Math.min(CEILING, Math.max(FLOOR, percent));
    }
}
