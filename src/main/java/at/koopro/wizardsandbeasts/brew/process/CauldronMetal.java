package at.koopro.wizardsandbeasts.brew.process;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * What a pot is made of, and how that changes a brew (owner 2026-12-01: each metal behaves differently).
 *
 * <p>No book gives a metal a brewing effect (documentation/lore/BREWING_CANON.md §A). The hooks are: Pottermore's
 * brewing game (pewter slowest, brass middle, copper about a quarter faster), Neville melting pewter pots (PS8, GF14),
 * Percy's thin imported cauldron bottoms that leak (GF5), the Diagon Alley sign (copper, brass, pewter, silver,
 * self-stirring, collapsible; PS5) and Harry wanting a solid gold one (PS5). Everything past those hooks is ours.
 *
 * @param timeFactor         simmer and maturing take this share of the written time (game: copper ~0.75)
 * @param settleTicks        after the heat changes, how long before the pot holds the new heat and simmering counts
 * @param overbrewTolerance  a simmer left on the heat longer than this many times its length is overbrewed
 * @param meltChance         chance a hot blunder (adding while it should be off the fire) melts the pot
 * @param leakChancePerDay   chance per game day the pot loses a dose (thin import)
 * @param coolGraceTicks     a simmer survives the heat dropping out for this long
 * @param autoStir           stirs itself (Gaspard Shingleton's self-stirring cauldron, PS16)
 * @param pureBonus          accuracy for a "pure" brew (healing, calming); negative values tarnish
 * @param darkBonus          accuracy for a "dark" brew
 * @param anyBonus           accuracy for every brew
 */
public enum CauldronMetal implements StringRepresentable {
    PEWTER(1.0f, 60, 2.0f, 0.25f, 0f, 100, false, 0, 0, 0),
    BRASS(0.85f, 40, 2.0f, 0f, 0f, 100, false, 0, 0, 0),
    COPPER(0.75f, 0, 1.4f, 0f, 0f, 100, false, 0, 0, 0),
    SILVER(0.85f, 40, 2.0f, 0f, 0f, 100, false, 10, -10, 0),
    GOLD(0.85f, 20, 2.0f, 0f, 0f, 600, false, 0, 0, 5),
    THIN_IMPORT(1.0f, 60, 2.0f, 0.35f, 0.1f, 100, false, 0, 0, 0),
    SELF_STIRRING(0.85f, 40, 2.0f, 0f, 0f, 100, true, 0, 0, 0),
    COLLAPSIBLE(1.0f, 60, 2.0f, 0.25f, 0f, 100, false, 0, 0, 0);

    public static final Codec<CauldronMetal> CODEC = StringRepresentable.fromEnum(CauldronMetal::values);

    /** Accuracy a self-stirring pot costs on each stir step it does itself: it stirs, but not as well as a hand. */
    public static final int AUTO_STIR_COST = 3;
    /** Ticks a self-stirring pot takes per stir. */
    public static final int AUTO_STIR_TICKS = 40;

    private final float timeFactor;
    private final int settleTicks;
    private final float overbrewTolerance;
    private final float meltChance;
    private final float leakChancePerDay;
    private final int coolGraceTicks;
    private final boolean autoStir;
    private final int pureBonus;
    private final int darkBonus;
    private final int anyBonus;

    CauldronMetal(float timeFactor, int settleTicks, float overbrewTolerance, float meltChance,
                  float leakChancePerDay, int coolGraceTicks, boolean autoStir, int pureBonus, int darkBonus,
                  int anyBonus) {
        this.timeFactor = timeFactor;
        this.settleTicks = settleTicks;
        this.overbrewTolerance = overbrewTolerance;
        this.meltChance = meltChance;
        this.leakChancePerDay = leakChancePerDay;
        this.coolGraceTicks = coolGraceTicks;
        this.autoStir = autoStir;
        this.pureBonus = pureBonus;
        this.darkBonus = darkBonus;
        this.anyBonus = anyBonus;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The written time scaled for this pot, never under one tick. */
    public long scaled(long ticks) {
        return Math.max(1L, Math.round(ticks * (double) timeFactor));
    }

    public float timeFactor() {
        return timeFactor;
    }

    public int settleTicks() {
        return settleTicks;
    }

    public float overbrewTolerance() {
        return overbrewTolerance;
    }

    public float meltChance() {
        return meltChance;
    }

    public float leakChancePerDay() {
        return leakChancePerDay;
    }

    public int coolGraceTicks() {
        return coolGraceTicks;
    }

    public boolean autoStir() {
        return autoStir;
    }

    /** Accuracy this metal adds to a finished brew of the given family. */
    public int bonusFor(BrewProcedure.Family family) {
        return anyBonus + switch (family) {
            case PURE -> pureBonus;
            case DARK -> darkBonus;
            case PLAIN -> 0;
        };
    }
}
