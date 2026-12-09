package at.koopro.wizardsandbeasts.world.tree;

import at.koopro.wizardsandbeasts.registry.ModTreeParts;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecorator;
import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecoratorType;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Hangs strands of leaves from the rim of a crown: the weeping willow's curtain, which no vanilla
 * foliage placer can draw (cherry's hanging leaves reach two blocks at most).
 *
 * <p>A strand starts under a crown leaf that sits on the outside of its layer and has air below,
 * away from the trunk so the bole stays visible beneath the curtain. It falls a random length and
 * always stops one block short of whatever is below it.
 *
 * <p>Strands are ordinary, decaying leaves. A leaf survives only within six steps of a log, so each
 * strand is cut short where it would reach that limit; the crown needs limbs out to its rim for the
 * curtain to grow long. Nothing is placed persistent, so a felled willow loses its curtain with the
 * rest of its leaves.
 */
public class HangingLeavesDecorator extends TreeDecorator {

    public static final MapCodec<HangingLeavesDecorator> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    BlockStateProvider.CODEC.fieldOf("leaves").forGetter(d -> d.leaves),
                    Codec.floatRange(0.0F, 1.0F).fieldOf("chance").forGetter(d -> d.chance),
                    IntProvider.codec(1, 8).fieldOf("length").forGetter(d -> d.length),
                    Codec.intRange(0, 8).optionalFieldOf("trunk_clearance", 2).forGetter(d -> d.trunkClearance)
            ).apply(instance, HangingLeavesDecorator::new));

    /** Leaves at this distance from a log decay ({@link LeavesBlock#DECAY_DISTANCE}). */
    private static final int MAX_SURVIVING_DISTANCE = LeavesBlock.DECAY_DISTANCE - 1;

    private final BlockStateProvider leaves;
    private final float chance;
    private final IntProvider length;
    private final int trunkClearance;

    public HangingLeavesDecorator(BlockStateProvider leaves, float chance, IntProvider length, int trunkClearance) {
        this.leaves = leaves;
        this.chance = chance;
        this.length = length;
        this.trunkClearance = trunkClearance;
    }

    @Override
    protected TreeDecoratorType<?> type() {
        return ModTreeParts.HANGING_LEAVES.get();
    }

    @Override
    public void place(Context context) {
        List<BlockPos> logs = context.logs();
        List<BlockPos> crown = context.leaves();
        if (logs.isEmpty() || crown.isEmpty()) {
            return;
        }
        Set<BlockPos> crownSet = new HashSet<>(crown);
        Object2IntOpenHashMap<BlockPos> distance = distancesFromLogs(logs, crownSet);
        BlockPos base = logs.getFirst();

        for (BlockPos leaf : crown) {
            int reached = distance.getOrDefault(leaf, LeavesBlock.DECAY_DISTANCE);
            if (reached >= MAX_SURVIVING_DISTANCE || !context.isAir(leaf.below()) || !onRim(leaf, crownSet)) {
                continue;
            }
            int dx = leaf.getX() - base.getX();
            int dz = leaf.getZ() - base.getZ();
            if (dx * dx + dz * dz <= trunkClearance * trunkClearance) {
                continue;
            }
            if (context.random().nextFloat() >= chance) {
                continue;
            }
            int strand = Math.min(length.sample(context.random()), MAX_SURVIVING_DISTANCE - reached);
            BlockPos.MutableBlockPos cursor = leaf.mutable();
            for (int i = 0; i < strand; i++) {
                cursor.move(Direction.DOWN);
                if (!context.isAir(cursor) || !context.isAir(cursor.below())) {
                    break;
                }
                context.setBlock(cursor.immutable(), leaves.getState(context.random(), cursor));
            }
        }
    }

    private static boolean onRim(BlockPos leaf, Set<BlockPos> crown) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (!crown.contains(leaf.relative(side))) {
                return true;
            }
        }
        return false;
    }

    /** How the game will count each crown leaf's distance once the tree is placed: steps through leaves from a log. */
    private static Object2IntOpenHashMap<BlockPos> distancesFromLogs(List<BlockPos> logs, Set<BlockPos> crown) {
        Object2IntOpenHashMap<BlockPos> distance = new Object2IntOpenHashMap<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        for (BlockPos log : logs) {
            distance.put(log, 0);
            queue.add(log);
        }
        while (!queue.isEmpty()) {
            BlockPos at = queue.poll();
            int next = distance.getInt(at) + 1;
            if (next > MAX_SURVIVING_DISTANCE) {
                continue;
            }
            for (Direction side : Direction.values()) {
                BlockPos neighbour = at.relative(side);
                if (crown.contains(neighbour) && !distance.containsKey(neighbour)) {
                    distance.put(neighbour, next);
                    queue.add(neighbour);
                }
            }
        }
        return distance;
    }
}
