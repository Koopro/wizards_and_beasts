package at.koopro.wizardsandbeasts.animagus.ritual;

import at.koopro.wizardsandbeasts.heritage.werewolf.WerewolfRules;
import org.jspecify.annotations.NullMarked;

/**
 * Every clock question the Animagus ritual asks, answered without a world (CANON_ANIMAGUS.md §1).
 *
 * <p>Rowling's steps (Pottermore Presents; Wizarding World "How do you become an Animagus?"): a Mandrake leaf in the
 * mouth from one full moon to the next; the leaf into a crystal phial that takes the full moon's rays (a cloudy night
 * means a new leaf and a full restart); a hair, a silver teaspoon of dew untouched by sun or feet for seven days, a
 * Death's-head Hawk-moth chrysalis; the phial then dark and undisturbed until a lightning storm; the incantation at
 * every sunrise and sundown with the wand to the heart until a second heartbeat comes.
 *
 * <p>The moon is vanilla's: day count mod 8, full at 0 ({@link WerewolfRules#moonPhase}), so "a month" is eight
 * Minecraft days. Times are world {@code dayTime}.
 */
@NullMarked
public final class AnimagusRitualRules {

    /** One lunar cycle in vanilla days: full moon to full moon. */
    public static final int LUNAR_DAYS = 8;
    /** The dew's seven full days, in ticks. */
    public static final long DEW_TICKS = 7L * 24000L;
    /** Recitals before the second heartbeat: three days of sunrise and sundown. Canon names no count. */
    public static final int RECITALS_FOR_HEARTBEAT = 6;

    private static final long DAY = 24000L;
    private static final long DAWN_START = 23000L;
    private static final long DAWN_END = 1000L;
    private static final long DUSK_START = 12000L;
    private static final long DUSK_END = 13500L;

    private AnimagusRitualRules() {}

    public static long day(long dayTime) {
        return Math.floorDiv(dayTime, DAY);
    }

    /** The full moon is up: the night of a day whose phase is full. */
    public static boolean fullMoonNight(long dayTime) {
        return WerewolfRules.isNight(dayTime) && WerewolfRules.moonPhase(dayTime) == WerewolfRules.FULL_MOON;
    }

    /** The leaf has been held a whole cycle and tonight is the next full moon: time for the phial. */
    public static boolean leafReady(long leafDay, long dayTime) {
        return fullMoonNight(dayTime) && day(dayTime) >= leafDay + LUNAR_DAYS;
    }

    /**
     * The full-moon night the leaf was held for has passed with the leaf still in the mouth. The rite is tied to
     * that moon, so the leaf is spent: start again.
     */
    public static boolean leafOverdue(long leafDay, long dayTime) {
        return day(dayTime) > leafDay + LUNAR_DAYS;
    }

    /** Days the leaf still has to be held (0 on the night it goes into the phial). */
    public static long leafDaysLeft(long leafDay, long dayTime) {
        return Math.max(0L, leafDay + LUNAR_DAYS - day(dayTime));
    }

    /**
     * The sealed phial has met the day. The moon's rays fell on it the night it was sealed; from the next morning it
     * must sit in the dark. Rain or not, a phial under open sky by day has had sunlight.
     */
    public static boolean daylightSpoils(long sealedDay, long dayTime, boolean openSky) {
        return openSky && !WerewolfRules.isNight(dayTime) && day(dayTime) > sealedDay;
    }

    /**
     * Which sunrise or sundown this is, as a number that is the same for the whole window and different for every
     * other one; {@code -1} outside both. Dawn straddles midnight's day boundary, so its late half belongs to the
     * next day's number.
     */
    public static long recitalWindow(long dayTime) {
        long tod = Math.floorMod(dayTime, DAY);
        long day = day(dayTime);
        if (tod >= DAWN_START) {
            return (day + 1) * 2;
        }
        if (tod < DAWN_END) {
            return day * 2;
        }
        if (tod >= DUSK_START && tod < DUSK_END) {
            return day * 2 + 1;
        }
        return -1L;
    }

    public static boolean heartbeat(int recitals) {
        return recitals >= RECITALS_FOR_HEARTBEAT;
    }

    public static boolean dewReady(long since, long dayTime) {
        return dayTime - since >= DEW_TICKS;
    }

    /** Whole days of dew still to wait, rounded up. */
    public static long dewDaysLeft(long since, long dayTime) {
        long left = DEW_TICKS - (dayTime - since);
        return left <= 0 ? 0 : (left + DAY - 1) / DAY;
    }
}
