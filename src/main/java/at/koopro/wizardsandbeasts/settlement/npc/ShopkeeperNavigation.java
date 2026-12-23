package at.koopro.wizardsandbeasts.settlement.npc;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import org.jspecify.annotations.Nullable;

/**
 * How a settlement's people walk: as anyone does, but indoors they do not climb the furniture. A counter of whole blocks
 * is one jump high to a path, so a shopkeeper strolled straight over it and stopped on top. Under a roof only stairs
 * and slabs lead up; out of doors the ground's own steps are still climbed.
 */
final class ShopkeeperNavigation extends GroundPathNavigation {

    ShopkeeperNavigation(Mob mob, Level level) {
        super(mob, level);
    }

    @Override
    protected PathFinder createPathFinder(int maxVisitedNodes) {
        this.nodeEvaluator = new Evaluator();
        return new PathFinder(this.nodeEvaluator, maxVisitedNodes);
    }

    private static final class Evaluator extends WalkNodeEvaluator {

        @Override
        protected @Nullable Node findAcceptedNode(int x, int y, int z, int jump, double floor, Direction direction,
                                                  PathType from) {
            Node node = super.findAcceptedNode(x, y, z, jump, floor, direction, from);
            return node != null && node.y > y && isFurniture(node) ? null : node;
        }

        private boolean isFurniture(Node node) {
            BlockPos feet = node.asBlockPos();
            BlockState step = this.currentContext.getBlockState(feet.below());
            return !step.is(BlockTags.STAIRS) && !step.is(BlockTags.SLABS)
                    && this.mob.level().getHeight(Heightmap.Types.MOTION_BLOCKING, node.x, node.z) > node.y + 1;
        }
    }
}
