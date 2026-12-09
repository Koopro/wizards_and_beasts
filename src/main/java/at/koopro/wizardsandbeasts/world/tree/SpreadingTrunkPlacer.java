package at.koopro.wizardsandbeasts.world.tree;

import at.koopro.wizardsandbeasts.registry.ModTreeParts;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.LevelSimulatedReader;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.configurations.TreeConfiguration;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacer;
import net.minecraft.world.level.levelgen.feature.trunkplacers.TrunkPlacer;
import net.minecraft.world.level.levelgen.feature.trunkplacers.TrunkPlacerType;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * A trunk that throws its limbs out in every direction, which no vanilla placer does: fancy oak's
 * limbs are short and clustered, cherry's only ever go two opposite ways, and mangrove branches from
 * every log including the lowest ones.
 *
 * <p>One placer covers several real growth forms by its numbers alone:
 * <ul>
 *   <li>a tall clear bole with limbs only near the top that climb as they spread (ash);</li>
 *   <li>a short bole with long, nearly level limbs (walnut, the willow's frame under its curtain);</li>
 *   <li>no bole at all, every limb its own stem from the ground beside the root (shrubs with many stems).</li>
 * </ul>
 *
 * <p>Limbs are walked block by block with face contact, as cherry does, so they never read as the
 * diagonal dotted lines fancy oak leaves at a distance. Each limb ends in a foliage attachment; the
 * top of the trunk gets one too when {@code leader} is set.
 */
public class SpreadingTrunkPlacer extends TrunkPlacer {

    /** The limb settings, flat in the JSON beside the trunk's own. */
    public record Limbs(IntProvider count, IntProvider startOffsetFromTop, IntProvider length, IntProvider rise,
                        boolean innerFoliage, boolean arching) {
        static final MapCodec<Limbs> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                IntProvider.codec(0, 8).fieldOf("branch_count").forGetter(Limbs::count),
                IntProvider.codec(-24, 0).fieldOf("branch_start_offset_from_top").forGetter(Limbs::startOffsetFromTop),
                IntProvider.codec(1, 8).fieldOf("branch_length").forGetter(Limbs::length),
                IntProvider.codec(-4, 16).fieldOf("branch_rise").forGetter(Limbs::rise),
                Codec.BOOL.optionalFieldOf("inner_foliage", false).forGetter(Limbs::innerFoliage),
                Codec.BOOL.optionalFieldOf("arching", false).forGetter(Limbs::arching)
        ).apply(instance, Limbs::new));
    }

    public static final MapCodec<SpreadingTrunkPlacer> CODEC = RecordCodecBuilder.mapCodec(instance ->
            trunkPlacerParts(instance).and(instance.group(
                    IntProvider.codec(0, 4).optionalFieldOf("lean", ConstantInt.ZERO).forGetter(p -> p.lean),
                    Codec.BOOL.optionalFieldOf("leader", true).forGetter(p -> p.leader),
                    Limbs.CODEC.forGetter(p -> p.limbs)
            )).apply(instance, SpreadingTrunkPlacer::new));

    private final IntProvider lean;
    private final boolean leader;
    private final Limbs limbs;

    public SpreadingTrunkPlacer(int baseHeight, int heightRandA, int heightRandB, IntProvider lean, boolean leader,
                                Limbs limbs) {
        super(baseHeight, heightRandA, heightRandB);
        this.lean = lean;
        this.leader = leader;
        this.limbs = limbs;
    }

    @Override
    protected TrunkPlacerType<?> type() {
        return ModTreeParts.SPREADING_TRUNK.get();
    }

    @Override
    public List<FoliagePlacer.FoliageAttachment> placeTrunk(LevelSimulatedReader level,
                                                            BiConsumer<BlockPos, BlockState> setter,
                                                            RandomSource random, int height, BlockPos origin,
                                                            TreeConfiguration config) {
        setDirtAt(level, setter, random, origin.below(), config);
        List<FoliagePlacer.FoliageAttachment> attachments = new ArrayList<>();

        int count = limbs.count().sample(random);
        int[] starts = new int[count];
        int highestStart = 0;
        for (int i = 0; i < count; i++) {
            starts[i] = Mth.clamp(height - 1 + limbs.startOffsetFromTop().sample(random), 0, height - 1);
            highestStart = Math.max(highestStart, starts[i]);
        }
        int trunkTop = leader || count == 0 ? height - 1 : highestStart;

        // The bole: straight for its lower half, then drifting `lean` blocks off plumb.
        float leanAngle = random.nextFloat() * Mth.TWO_PI;
        int leanBlocks = lean.sample(random);
        BlockPos top = origin.offset(Math.round(Mth.cos(leanAngle) * leanBlocks), trunkTop,
                Math.round(Mth.sin(leanAngle) * leanBlocks));
        BlockPos[] trunkAt = new BlockPos[trunkTop + 1];
        int straight = trunkTop / 2;
        for (int y = 0; y <= straight; y++) {
            trunkAt[y] = origin.above(y);
            placeLog(level, setter, random, trunkAt[y], config);
        }
        walk(level, setter, random, config, trunkAt[straight], top, trunkAt, origin.getY(), false);
        for (int y = 0; y <= trunkTop; y++) {
            if (trunkAt[y] == null) {
                trunkAt[y] = trunkAt[y - 1];
            }
        }
        if (leader || count == 0) {
            attachments.add(new FoliagePlacer.FoliageAttachment(top.above(), 0, false));
        }

        // The limbs, spaced round the compass with a little jitter so no two trees match.
        float baseAngle = random.nextFloat() * Mth.TWO_PI;
        float slice = Mth.TWO_PI / Math.max(1, count);
        for (int i = 0; i < count; i++) {
            float angle = baseAngle + i * slice + (random.nextFloat() - 0.5F) * slice * 0.6F;
            int length = limbs.length().sample(random);
            BlockPos from = trunkAt[starts[i]];
            int stepX = Math.round(Mth.cos(angle));
            int stepZ = Math.round(Mth.sin(angle));
            if (starts[i] == 0 && !leader && (stepX != 0 || stepZ != 0)) {
                // A stem of its own: it rises from the ground beside the root, not out of the root's side.
                BlockPos foot = from.offset(stepX, 0, stepZ);
                if (placeLog(level, setter, random, foot, config)) {
                    setDirtAt(level, setter, random, foot.below(), config);
                    from = foot;
                }
            }
            BlockPos tip = trunkAt[starts[i]].offset(Math.round(Mth.cos(angle) * length), limbs.rise().sample(random),
                    Math.round(Mth.sin(angle) * length));
            BlockPos end = walk(level, setter, random, config, from, tip, null, 0, limbs.arching());
            attachments.add(new FoliagePlacer.FoliageAttachment(end.above(), 0, false));
            if (limbs.innerFoliage() && length >= 3) {
                BlockPos mid = new BlockPos((from.getX() + end.getX()) / 2, (from.getY() + end.getY()) / 2 + 1,
                        (from.getZ() + end.getZ()) / 2);
                attachments.add(new FoliagePlacer.FoliageAttachment(mid, -1, false));
            }
        }
        return attachments;
    }

    /**
     * Lays logs from {@code from} (exclusive) to {@code to}, one face-adjacent step at a time, choosing
     * a vertical step with the probability the remaining rise bears to the remaining distance. An
     * arching limb weights the rise to come first, so it climbs and then bows outward, as a shrub's
     * stems do, instead of creeping along the ground. Logs lie along the axis of the step that placed
     * them. Returns the last position reached; stops early where something solid is in the way.
     */
    private BlockPos walk(LevelSimulatedReader level, BiConsumer<BlockPos, BlockState> setter, RandomSource random,
                         TreeConfiguration config, BlockPos from, BlockPos to, BlockPos[] trunkAt, int baseY,
                         boolean arching) {
        BlockPos.MutableBlockPos cursor = from.mutable();
        while (!cursor.equals(to)) {
            int dx = to.getX() - cursor.getX();
            int dy = to.getY() - cursor.getY();
            int dz = to.getZ() - cursor.getZ();
            float rise = Math.abs(dy) * (arching ? 4.0F : 1.0F);
            Direction step;
            float roll = random.nextFloat() * (rise + Math.abs(dx) + Math.abs(dz));
            if (roll < rise) {
                step = dy > 0 ? Direction.UP : Direction.DOWN;
            } else if (roll < rise + Math.abs(dx)) {
                step = dx > 0 ? Direction.EAST : Direction.WEST;
            } else {
                step = dz > 0 ? Direction.SOUTH : Direction.NORTH;
            }
            cursor.move(step);
            Direction.Axis axis = step.getAxis();
            if (!placeLog(level, setter, random, cursor, config, s -> s.trySetValue(RotatedPillarBlock.AXIS, axis))
                    && !isFree(level, cursor)) {
                cursor.move(step.getOpposite());
                return cursor.immutable();
            }
            if (trunkAt != null) {
                int index = cursor.getY() - baseY;
                if (index >= 0 && index < trunkAt.length && trunkAt[index] == null) {
                    trunkAt[index] = cursor.immutable();
                }
            }
        }
        return cursor.immutable();
    }
}
