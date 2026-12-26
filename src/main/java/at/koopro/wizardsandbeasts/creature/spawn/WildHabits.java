package at.koopro.wizardsandbeasts.creature.spawn;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import static at.koopro.wizardsandbeasts.creature.spawn.WildHabits.Place.*;
import static at.koopro.wizardsandbeasts.creature.spawn.WildHabits.Rarity.*;

/**
 * Where, when and how rarely each beast turns up on its own.
 *
 * <p>The biomes, the weight and the group size are data ({@code neoforge/biome_modifier/spawn_<id>.json}). This table
 * holds what a biome modifier cannot say: the kind of place and hour, how rare the beast is, and how much room one
 * needs. Where each habitat comes from is recorded in {@code documentation/design/creatures/WILD_SPAWNS.md}.
 *
 * <p>Plain data on purpose, so the unit tests can hold it against the shipped files. {@link WildSpawnRules} asks the
 * world.
 */
public final class WildHabits {

    /** The kind of spot a beast appears on, and at what hour. */
    public enum Place {
        /** Open ground by daylight. */
        DAY("solid_ground", "open_sky", "light_day"),
        /** Open ground after dark. */
        NIGHT("solid_ground", "open_sky", "light_night"),
        /** Open ground at any hour. */
        ANY("solid_ground", "open_sky"),
        /** Solid ground the sky never reaches, in the dark. */
        UNDERGROUND("solid_ground", "underground_dark"),
        /** Dressed wizarding stone after dark: the Map's landmark blocks. */
        STONEWORK("wizarding_stonework", "light_night"),
        /** Beside a fire or lava. */
        FIRESIDE("solid_ground", "by_the_fire"),
        /** Just under the surface of open water. */
        WATER_TOP("near_the_surface"),
        /** Under the surface, with plenty of water below. */
        DEEP_WATER("near_the_surface", "deep_water_below"),
        /** On the bottom, under water. */
        WATER_BED("on_the_bed");

        private final List<String> conditions;

        Place(String... conditions) {
            this.conditions = List.of(conditions);
        }

        public boolean inWater() {
            return this == WATER_TOP || this == DEEP_WATER || this == WATER_BED;
        }

        /** What the place demands, as {@code spawn_condition} lang keys for the Creature Lab. */
        public List<String> conditions() {
            return conditions;
        }
    }

    /**
     * How often a beast that was drawn for a spot actually comes: one time in {@link #oneIn}.
     *
     * <p>The biome weights alone cannot say this. They only split the draws of one biome, so the lone dragon of a bare
     * peak would come as often as everything in a forest put together.
     */
    public enum Rarity {
        COMMON(5), UNCOMMON(8), RARE(14), VERY_RARE(32);

        private final int oneIn;

        Rarity(int oneIn) {
            this.oneIn = oneIn;
        }

        public int oneIn() {
            return oneIn;
        }

        public String condition() {
            return "rarity_" + name().toLowerCase(Locale.ROOT);
        }

        /**
         * Whether the beast comes this time. The same answer for everyone of one kind in one stretch of land
         * ({@link #REGION} blocks) in the same tick: the game asks once per member of a group, and a dice roll per
         * member would tear every herd apart.
         */
        public boolean comes(long seed, long gameTime, String id, int blockX, int blockZ) {
            long mix = seed;
            mix = scramble(mix ^ gameTime);
            mix = scramble(mix ^ id.hashCode());
            mix = scramble(mix ^ Math.floorDiv(blockX, REGION));
            mix = scramble(mix ^ Math.floorDiv(blockZ, REGION));
            return Long.remainderUnsigned(mix, oneIn) == 0;
        }

        /** SplitMix64's step, so neighbouring inputs give unrelated answers. */
        private static long scramble(long value) {
            long z = value + 0x9E3779B97F4A7C15L;
            z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
            z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
            return z ^ (z >>> 31);
        }
    }

    /** The stretch of land that shares one answer from {@link Rarity#comes}. */
    public static final int REGION = 64;

    /**
     * One beast's habits.
     *
     * @param together how many of its kind may be within {@code apart} blocks, the newcomer included
     * @param far      how far from the world's spawn point it keeps, in blocks; 0 when it does not care
     */
    public record Habit(String id, Place place, Rarity rarity, int together, int apart, int far) {}

    private static final Map<String, Habit> ALL = table(
            habit("bowtruckle", DAY, COMMON, 4, 48),
            habit("cornish_pixie", DAY, COMMON, 6, 48),
            habit("augurey", DAY, UNCOMMON, 3, 64),
            habit("phoenix", DAY, VERY_RARE, 1, 256),
            habit("streeler", DAY, UNCOMMON, 4, 64),
            habit("runespoor", DAY, RARE, 1, 96),
            habit("mooncalf", NIGHT, COMMON, 6, 64),
            habit("thestral", NIGHT, UNCOMMON, 6, 64),
            habit("hidebehind", NIGHT, RARE, 1, 96, 200),
            habit("golden_snidget", DAY, VERY_RARE, 1, 128),
            habit("granian", DAY, RARE, 4, 96),
            habit("yeti", ANY, RARE, 1, 128, 200),
            habit("horned_serpent", WATER_TOP, RARE, 1, 128),
            habit("lobalug", WATER_BED, UNCOMMON, 3, 64),
            habit("ghoul", NIGHT, UNCOMMON, 1, 64),
            habit("pukwudgie", NIGHT, UNCOMMON, 3, 64),
            habit("rougarou", NIGHT, UNCOMMON, 1, 96),
            habit("matagot", STONEWORK, COMMON, 2, 64),
            habit("household_elf", STONEWORK, COMMON, 3, 48),
            habit("peeves", STONEWORK, COMMON, 1, 128),
            habit("ghost", STONEWORK, COMMON, 2, 64),
            habit("bundimun", NIGHT, UNCOMMON, 3, 64),
            habit("unicorn", DAY, RARE, 2, 128),
            habit("common_welsh_green", ANY, VERY_RARE, 1, 256, 400),
            habit("demiguise", DAY, RARE, 1, 96),
            habit("hippogriff", DAY, UNCOMMON, 6, 96),
            habit("occamy", DAY, VERY_RARE, 1, 128),
            habit("acromantula", NIGHT, UNCOMMON, 8, 48, 200),
            habit("kelpie", WATER_TOP, UNCOMMON, 1, 96),
            habit("giant_squid", DEEP_WATER, VERY_RARE, 1, 192),
            habit("three_headed_dog", NIGHT, VERY_RARE, 1, 256, 400),
            habit("werewolf", NIGHT, UNCOMMON, 2, 96),
            habit("niffler", NIGHT, UNCOMMON, 3, 64),
            habit("abraxan", DAY, RARE, 4, 128),
            habit("aethonan", DAY, RARE, 4, 128),
            habit("antipodean_opaleye", ANY, VERY_RARE, 1, 256, 400),
            habit("chinese_fireball", ANY, VERY_RARE, 1, 256, 400),
            habit("hebridean_black", ANY, VERY_RARE, 1, 256, 400),
            habit("hungarian_horntail", ANY, VERY_RARE, 1, 256, 400),
            habit("norwegian_ridgeback", ANY, VERY_RARE, 1, 256, 400),
            habit("peruvian_vipertooth", ANY, VERY_RARE, 1, 256, 400),
            habit("romanian_longhorn", ANY, VERY_RARE, 1, 256, 400),
            habit("swedish_short_snout", ANY, VERY_RARE, 1, 256, 400),
            habit("ukrainian_ironbelly", ANY, VERY_RARE, 1, 256, 400),
            habit("ashwinder", FIRESIDE, RARE, 2, 64),
            habit("salamander", FIRESIDE, UNCOMMON, 4, 48),
            habit("billywig", DAY, UNCOMMON, 4, 64),
            habit("centaur", DAY, RARE, 4, 128),
            habit("chimaera", ANY, VERY_RARE, 1, 256, 400),
            habit("manticore", ANY, VERY_RARE, 1, 256, 400),
            habit("chizpurfle", ANY, UNCOMMON, 4, 64),
            habit("clabbert", DAY, UNCOMMON, 3, 64),
            habit("crup", DAY, RARE, 3, 96),
            habit("kneazle", ANY, RARE, 3, 96),
            habit("diricawl", DAY, UNCOMMON, 4, 64),
            habit("doxy", NIGHT, COMMON, 6, 64),
            habit("dugbog", ANY, UNCOMMON, 3, 64),
            habit("erkling", NIGHT, RARE, 1, 96, 200),
            habit("erumpent", DAY, RARE, 1, 128),
            habit("fairy", ANY, COMMON, 8, 48),
            habit("fire_crab", DAY, UNCOMMON, 4, 64),
            habit("flobberworm", ANY, COMMON, 6, 48),
            habit("fwooper", DAY, UNCOMMON, 4, 64),
            habit("giant", ANY, VERY_RARE, 1, 256, 400),
            habit("glumbumble", DAY, UNCOMMON, 4, 64),
            habit("gnome", ANY, COMMON, 6, 64),
            habit("graphorn", DAY, RARE, 2, 128, 200),
            habit("griffin", DAY, RARE, 1, 128),
            habit("grindylow", WATER_BED, COMMON, 5, 64),
            habit("hippocampus", WATER_TOP, RARE, 4, 128),
            habit("hodag", NIGHT, RARE, 1, 96),
            habit("horklump", ANY, COMMON, 5, 48),
            habit("imp", ANY, UNCOMMON, 4, 64),
            habit("jarvey", DAY, UNCOMMON, 2, 64),
            habit("jobberknoll", DAY, COMMON, 5, 64),
            habit("kappa", WATER_TOP, RARE, 1, 96, 200),
            habit("knarl", ANY, UNCOMMON, 3, 64),
            habit("leprechaun", DAY, RARE, 4, 96),
            habit("lethifold", NIGHT, VERY_RARE, 1, 256, 400),
            habit("mackled_malaclaw", ANY, UNCOMMON, 3, 64),
            habit("merperson", WATER_BED, RARE, 4, 128),
            habit("moke", ANY, UNCOMMON, 3, 64),
            habit("murtlap", ANY, UNCOMMON, 4, 64),
            habit("nogtail", NIGHT, UNCOMMON, 3, 64),
            habit("nundu", ANY, VERY_RARE, 1, 256, 800),
            habit("owl", NIGHT, UNCOMMON, 3, 64),
            habit("plimpy", WATER_BED, COMMON, 6, 64),
            habit("pogrebin", NIGHT, UNCOMMON, 2, 96),
            habit("porlock", DAY, UNCOMMON, 3, 64),
            habit("puffskein", ANY, COMMON, 5, 64),
            habit("qilin", DAY, VERY_RARE, 1, 256),
            habit("quintaped", ANY, VERY_RARE, 3, 256, 800),
            habit("ramora", WATER_TOP, UNCOMMON, 4, 64),
            habit("red_cap", UNDERGROUND, RARE, 2, 96),
            habit("reem", DAY, VERY_RARE, 2, 192),
            habit("sea_serpent", DEEP_WATER, VERY_RARE, 1, 256),
            habit("shrake", WATER_TOP, UNCOMMON, 5, 64),
            habit("snallygaster", DAY, RARE, 1, 128, 200),
            habit("sphinx", ANY, RARE, 1, 192, 200),
            habit("swooping_evil", NIGHT, RARE, 1, 128, 200),
            habit("tebo", DAY, RARE, 2, 128, 200),
            habit("thunderbird", DAY, RARE, 1, 192, 200),
            habit("toad", ANY, COMMON, 5, 48),
            habit("troll", ANY, RARE, 1, 128, 200),
            habit("wampus_cat", ANY, RARE, 1, 128, 300),
            habit("zouwu", ANY, VERY_RARE, 1, 256)
    );

    /** Beasts that never turn up in the wild, and why. Each has another way into the world, or belongs to nobody's fields. */
    public static final Map<String, String> NEVER_WILD = Map.of(
            "basilisk", "hatched by a Dark wizard, never wild: it wakes in the Chamber of Secrets or from the breeding ritual",
            "boggart", "a shape-shifter that lives shut in: it comes out of chests",
            "dementor", "bound to Azkaban and to the Ministry's leash",
            "obscurus", "a suppressed child's magic, not a species",
            "maledictus", "a woman under a blood curse, not a species",
            "blast_ended_skrewt", "Hagrid's own crossbreed, never seen outside Hogwarts' grounds",
            "pygmy_puff", "bred by the Weasley twins for their shop");

    /** Beasts whose rule is written out by hand elsewhere: the Inferius is a corpse in black water, not an animal. */
    public static final Map<String, String> OWN_RULE = Map.of(
            "inferius", "BeastSpawnHandler.placeInferi");

    private WildHabits() {}

    public static Collection<Habit> all() {
        return ALL.values();
    }

    public static Optional<Habit> of(String creatureId) {
        return Optional.ofNullable(ALL.get(creatureId));
    }

    private static Habit habit(String id, Place place, Rarity rarity, int together, int apart) {
        return habit(id, place, rarity, together, apart, 0);
    }

    private static Habit habit(String id, Place place, Rarity rarity, int together, int apart, int far) {
        return new Habit(id, place, rarity, together, apart, far);
    }

    private static Map<String, Habit> table(Habit... habits) {
        Map<String, Habit> out = new LinkedHashMap<>();
        for (Habit habit : habits) {
            if (out.put(habit.id(), habit) != null) {
                throw new IllegalStateException("two habits for " + habit.id());
            }
        }
        return java.util.Collections.unmodifiableMap(out);
    }
}
