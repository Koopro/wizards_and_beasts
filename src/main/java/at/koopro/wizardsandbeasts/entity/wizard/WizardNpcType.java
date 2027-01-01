package at.koopro.wizardsandbeasts.entity.wizard;

import at.koopro.wizardsandbeasts.equipment.wardrobe.Outfit;
import at.koopro.wizardsandbeasts.item.armor.RobeHood;
import at.koopro.wizardsandbeasts.registry.ModDataComponents;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.NullMarked;

import java.util.List;
import java.util.Optional;

/**
 * One kind of duelling wizard, authored in {@code data/<namespace>/wizard_npcs/<id>.json}: what they wear, whose
 * face they may have, what they cast and how well.
 *
 * <p>The outfit names the mod's own wearables with their livery and rank; nothing is painted on the figure. A
 * wearable that is redrawn is therefore redrawn on every NPC that wears it.
 *
 * @param side         whom they fight for
 * @param outfit       wearables, at most {@link DuellingWizardEntity#MAX_PIECES}
 * @param faces        face sheets this kind may have; empty draws from the common pool
 * @param offhand      an item carried in the other hand
 * @param spells       what they cast, drawn by weight
 * @param health       maximum health
 * @param power        multiplies a spell's base damage
 * @param castInterval ticks from one cast to the next
 * @param shield       chance (0..1) to answer a bolt in flight with a Shield Charm
 * @param scale        body size
 * @param weight       how often this kind is drawn, relative to its side's others; 0 = only when named
 * @param minWanted    lowest {@code WantedLevel} ordinal this kind of Auror is sent against
 * @param callsInferi  raises two Inferi when hurt
 * @param manner       how they move, strike and stand their ground
 */
@NullMarked
public record WizardNpcType(Side side, List<Piece> outfit, List<String> faces, Optional<Identifier> offhand,
                            List<SpellChoice> spells, float health, float power, int castInterval, float shield,
                            float scale, int weight, int minWanted, boolean callsInferi,
                            Manner manner) {

    public enum Side implements StringRepresentable {
        AUROR("auror"),
        DARK("dark"),
        SNATCHER("snatcher"),
        POACHER("poacher"),
        /** Fights whoever asked for it and nobody else (Knockturn Alley's warlock). */
        DUELLIST("duellist");

        public static final Codec<Side> CODEC = StringRepresentable.fromEnum(Side::values);

        private final String name;

        Side(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }

        /**
         * Whether these two leave each other alone: neither goes for the other, and a stray spell starts nothing.
         * Snatchers work for the Death Eaters' Ministry and buy from poachers.
         */
        public boolean atPeaceWith(Side other) {
            return this == other || this == SNATCHER && (other == DARK || other == POACHER)
                    || other == SNATCHER && (this == DARK || this == POACHER);
        }
    }

    /** When a wizard turns and runs from whoever they face. */
    public enum Nerve implements StringRepresentable {
        /** Stands and duels. */
        STEADY("steady"),
        /** Duels as long as somebody of their side stands near. */
        IN_COMPANY("in_company"),
        /** Runs from the start, and throws spells over the shoulder. */
        NEVER("never");

        public static final Codec<Nerve> CODEC = StringRepresentable.fromEnum(Nerve::values);

        private final String name;

        Nerve(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    /** How a wizard carries a duel. */
    public enum Style implements StringRepresentable {
        /** Keeps casting distance and circles. */
        DUELLIST("duellist", 6.0, 15.0, 0.45f),
        /** Comes on, and gives no room. */
        PRESSING("pressing", 3.5, 9.0, 0.5f),
        /** Shields before the spell comes, and covers whoever stands beside them. */
        WARDING("warding", 7.0, 14.0, 0.35f),
        /** Casts from as far as they can, and steps behind something until the next spell is ready. */
        LURKING("lurking", 9.0, 18.0, 0.45f);

        public static final Codec<Style> CODEC = StringRepresentable.fromEnum(Style::values);

        private final String name;
        private final double near;
        private final double far;
        private final float stride;

        Style(String name, double near, double far, float stride) {
            this.name = name;
            this.near = near;
            this.far = far;
            this.stride = stride;
        }

        /** Nearer than this they give ground. */
        public double near() {
            return near;
        }

        /** Farther than this they follow. */
        public double far() {
            return far;
        }

        /** How briskly they circle. */
        public float stride() {
            return stride;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    /**
     * How a kind moves and fights besides casting.
     *
     * @param speed       walking speed
     * @param followRange how far they notice somebody and keep after them
     * @param melee       damage of a blow at arm's length; above 0 they walk up to whoever they fight
     * @param nerve       when they run
     * @param style       how they carry a duel
     * @param wits        chance (0..1) to answer a hex with its counter-spell, to wake a stunned friend, or to step
     *                    out of a bolt's way
     */
    public record Manner(float speed, float followRange, float melee, Nerve nerve, Style style, float wits) {

        public static final Manner USUAL = new Manner(0.3f, 28.0f, 0.0f, Nerve.STEADY, Style.DUELLIST, 0.3f);

        public static final Codec<Manner> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.floatRange(0.1f, 1.0f).optionalFieldOf("speed", USUAL.speed).forGetter(Manner::speed),
                Codec.floatRange(4.0f, 64.0f).optionalFieldOf("follow_range", USUAL.followRange)
                        .forGetter(Manner::followRange),
                Codec.floatRange(0.0f, 40.0f).optionalFieldOf("melee", USUAL.melee).forGetter(Manner::melee),
                Nerve.CODEC.optionalFieldOf("nerve", USUAL.nerve).forGetter(Manner::nerve),
                Style.CODEC.optionalFieldOf("style", USUAL.style).forGetter(Manner::style),
                Codec.floatRange(0.0f, 1.0f).optionalFieldOf("wits", USUAL.wits).forGetter(Manner::wits)
        ).apply(i, Manner::new));
    }

    /** A wearable as this kind wears it. */
    public record Piece(Identifier item, Optional<Identifier> livery, int rank, boolean hood, Outfit.Fit fit) {

        public static final Codec<Piece> CODEC = RecordCodecBuilder.create(i -> i.group(
                Identifier.CODEC.fieldOf("item").forGetter(Piece::item),
                Identifier.CODEC.optionalFieldOf("livery").forGetter(Piece::livery),
                Codec.intRange(0, Outfit.MAX_RANK).optionalFieldOf("rank", 0).forGetter(Piece::rank),
                Codec.BOOL.optionalFieldOf("hood", false).forGetter(Piece::hood),
                Outfit.Fit.CODEC.optionalFieldOf("fit", Outfit.Fit.TROUSERS).forGetter(Piece::fit)
        ).apply(i, Piece::new));

        /** The stack that is drawn, or an empty one when the item is not registered. */
        public ItemStack stack() {
            Item wearable = BuiltInRegistries.ITEM.getOptional(item).orElse(null);
            if (wearable == null) {
                return ItemStack.EMPTY;
            }
            ItemStack stack = new ItemStack(wearable);
            stack.set(ModDataComponents.OUTFIT.get(), new Outfit(livery, rank, fit));
            if (hood && RobeHood.hasHood(stack)) {
                RobeHood.setUp(stack, true);
            }
            return stack;
        }
    }

    /** A spell and how often it is chosen. */
    public record SpellChoice(String spell, int weight) {

        public static final Codec<SpellChoice> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("spell").forGetter(SpellChoice::spell),
                Codec.intRange(1, 1000).optionalFieldOf("weight", 10).forGetter(SpellChoice::weight)
        ).apply(i, SpellChoice::new));
    }

    public static final Codec<WizardNpcType> CODEC = RecordCodecBuilder.create(i -> i.group(
            Side.CODEC.fieldOf("side").forGetter(WizardNpcType::side),
            Piece.CODEC.listOf(0, DuellingWizardEntity.MAX_PIECES).fieldOf("outfit").forGetter(WizardNpcType::outfit),
            Codec.STRING.listOf().optionalFieldOf("faces", List.of()).forGetter(WizardNpcType::faces),
            Identifier.CODEC.optionalFieldOf("offhand").forGetter(WizardNpcType::offhand),
            SpellChoice.CODEC.listOf(1, 16).fieldOf("spells").forGetter(WizardNpcType::spells),
            Codec.floatRange(1.0f, 1024.0f).optionalFieldOf("health", 24.0f).forGetter(WizardNpcType::health),
            Codec.floatRange(0.0f, 10.0f).optionalFieldOf("power", 0.8f).forGetter(WizardNpcType::power),
            Codec.intRange(10, 1200).optionalFieldOf("cast_interval", 45).forGetter(WizardNpcType::castInterval),
            Codec.floatRange(0.0f, 1.0f).optionalFieldOf("shield", 0.3f).forGetter(WizardNpcType::shield),
            Codec.floatRange(0.5f, 1.5f).optionalFieldOf("scale", 1.0f).forGetter(WizardNpcType::scale),
            Codec.intRange(0, 1000).optionalFieldOf("weight", 10).forGetter(WizardNpcType::weight),
            Codec.intRange(0, 4).optionalFieldOf("min_wanted", 0).forGetter(WizardNpcType::minWanted),
            Codec.BOOL.optionalFieldOf("calls_inferi", false).forGetter(WizardNpcType::callsInferi),
            Manner.CODEC.optionalFieldOf("manner", Manner.USUAL).forGetter(WizardNpcType::manner)
    ).apply(i, WizardNpcType::new));
}
