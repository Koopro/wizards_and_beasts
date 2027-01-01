package at.koopro.wizardsandbeasts.client.artefact.staircase;

import at.koopro.wizardsandbeasts.artefact.staircase.Flight;
import at.koopro.wizardsandbeasts.artefact.staircase.TurningStaircase;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Draws the blocks of a staircase on its way round, each with its neighbours on the flight, so that hidden faces stay
 * hidden and the corners keep their shade: it looks in motion as it did at rest.
 */
@NullMarked
public final class TurningStaircaseRenderer extends EntityRenderer<TurningStaircase, TurningStaircaseRenderer.State> {

    public static final class State extends EntityRenderState {
        final List<Piece> pieces = new ArrayList<>();
        float angle;
    }

    private static final class Piece extends MovingBlockRenderState {
        private final Map<BlockPos, BlockState> flight;
        private final BlockPos offset;
        private final double angle;

        private Piece(Map<BlockPos, BlockState> flight, BlockPos offset, double angle) {
            this.flight = flight;
            this.offset = offset;
            this.angle = angle;
        }

        /** Walls facing east are darker than those facing north; in between, a side has the shade in between. */
        @Override
        public float getShade(Direction side, boolean shaded) {
            if (side.getAxis().isVertical()) {
                return super.getShade(side, shaded);
            }
            double turned = Math.sin(angle) * Math.sin(angle);
            return (float) (super.getShade(side, shaded) * (1 - turned) + super.getShade(side.getClockWise(), shaded) * turned);
        }

        @Override
        public BlockState getBlockState(BlockPos pos) {
            return flight.getOrDefault(pos, Blocks.AIR.defaultBlockState());
        }
    }

    public TurningStaircaseRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected AABB getBoundingBoxForCulling(TurningStaircase staircase) {
        return staircase.getBoundingBox().inflate(Flight.LONGEST + 4);
    }

    @Override
    public void extractRenderState(TurningStaircase staircase, State state, float partialTick) {
        super.extractRenderState(staircase, state, partialTick);
        state.pieces.clear();
        Flight flight = staircase.flight();
        float time = staircase.level().getGameTime() + partialTick;
        if (flight == null || !staircase.isDrawn()) {
            return;
        }
        double angle = staircase.angle(time);
        state.angle = (float) Math.toDegrees(angle);
        Map<BlockPos, BlockState> blocks = flight.byPlace(staircase.pivot());
        for (Flight.Cell cell : flight.cells()) {
            Piece piece = new Piece(blocks, cell.offset(), angle);
            piece.blockPos = staircase.pivot().offset(cell.offset());
            piece.randomSeedPos = piece.blockPos;
            piece.blockState = cell.state();
            piece.biome = staircase.level().getBiome(piece.blockPos);
            piece.level = staircase.level();
            state.pieces.add(piece);
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-state.angle));
        for (Piece piece : state.pieces) {
            pose.pushPose();
            pose.translate(piece.offset.getX() - 0.5f, piece.offset.getY() - 1f, piece.offset.getZ() - 0.5f);
            collector.submitMovingBlock(pose, piece);
            pose.popPose();
        }
        pose.popPose();
        super.submit(state, pose, collector, camera);
    }
}
