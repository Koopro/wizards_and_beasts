package at.koopro.wizardsandbeasts.world.story;

import at.koopro.wizardsandbeasts.feedback.PlayerFeedback;
import at.koopro.wizardsandbeasts.registry.CanonItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.NullMarked;

/**
 * The sign at the Potters' gate in Godric's Hollow (Deathly Hallows ch. 17): it comes up out of the ground when a
 * wizard stands at the gate, tells what happened here in golden letters, and those who came before have written all
 * over it. Whoever holds a quill may add their name.
 */
@NullMarked
public final class Memorial {

    public static final int MOST_NAMES = 10;
    private static final double COMES_UP = 4.5;
    private static final double GOES_DOWN = 9.0;

    /** The board lies across its facing, a little wider than one block. */
    private static final VoxelShape ACROSS_X = Shapes.box(-0.5, 0.0, 0.35, 1.5, 1.75, 0.65);
    private static final VoxelShape ACROSS_Z = Shapes.box(0.35, 0.0, -0.5, 0.65, 1.75, 1.5);

    private Memorial() {}

    static VoxelShape shape(Direction facing) {
        return facing.getAxis() == Direction.Axis.Z ? ACROSS_X : ACROSS_Z;
    }

    static void look(ServerLevel level, BlockPos pos, BlockState state) {
        boolean up = state.getValue(StoryMarkBlock.SHOWN);
        Vec3 at = Vec3.atCenterOf(pos);
        boolean wanted = level.getNearestPlayer(at.x, at.y, at.z, up ? GOES_DOWN : COMES_UP, EntitySelector.NO_SPECTATORS) != null;
        if (wanted == up) {
            return;
        }
        level.setBlock(pos, state.setValue(StoryMarkBlock.SHOWN, wanted), Block.UPDATE_CLIENTS);
        level.playSound(null, pos, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.BLOCKS, 0.8f, wanted ? 0.7f : 0.5f);
    }

    static InteractionResult sign(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player) {
        if (!state.getValue(StoryMarkBlock.SHOWN) || !(level.getBlockEntity(pos) instanceof StoryMarkBlockEntity mark)
                || mark.kind() != StoryMarkBlockEntity.Kind.MEMORIAL || !stack.is(CanonItemRegistry.QUILL.get())) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer writer) {
            String name = writer.getGameProfile().name();
            if (mark.names().contains(name)) {
                PlayerFeedback.actionBar(writer, Component.translatable("story.wizards_and_beasts.memorial.already"));
            } else {
                mark.addName(name);
                level.playSound(null, pos, SoundEvents.VILLAGER_WORK_CARTOGRAPHER, SoundSource.PLAYERS, 0.8f, 1.2f);
            }
        }
        return InteractionResult.SUCCESS;
    }
}
