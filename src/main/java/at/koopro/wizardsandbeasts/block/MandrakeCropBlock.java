package at.koopro.wizardsandbeasts.block;

import at.koopro.wizardsandbeasts.mandrake.MandrakeScream;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.registry.ModBlocks;
import at.koopro.wizardsandbeasts.skill.data.PlayerSkillData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

public class MandrakeCropBlock extends CropBlock {

    /** The age the wild patch places a Mandrake at (worldgen/configured_feature/mandrake_patch.json). */
    public static final int WILD_AGE = 3;

    public MandrakeCropBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected ItemLike getBaseSeedId() {
        return ModBlocks.MANDRAKE_SEEDS.get();
    }

    @Override
    public int getMaxAge() {
        return 7;
    }

    /**
     * A wild Mandrake -- one past its seedling stage, as the worldgen patch places them -- roots in plain ground; a
     * seed still wants tilled soil. Without this the wild patch could never exist: a crop survives only on farmland,
     * so every one the feature placed would break at its first neighbour update.
     */
    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (super.canSurvive(state, level, pos)) {
            return true;
        }
        return getAge(state) >= WILD_AGE && level.getBlockState(pos.below()).is(BlockTags.DIRT)
                && (level.getRawBrightness(pos, 0) >= 8 || level.canSeeSky(pos));
    }

    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, ItemStack stack, boolean willHarvest, FluidState fluid) {
        if (!level.isClientSide()) {
            at.koopro.wizardsandbeasts.pose.PlayerGestures.play(player, at.koopro.wizardsandbeasts.pose.PlayerGesture.PULL);
            if (isMaxAge(state)) {
                // Full grown. The cry reaches everything within earshot, the puller included — see
                // MandrakeScream, which owns the radius, the effects and who earmuffs spare.
                MandrakeScream.adult(level, Vec3.atCenterOf(pos), player);
                // The leaf the Animagus ritual holds in the mouth for a month (CANON_ANIMAGUS.md §1.2 step 1).
                if (!player.getAbilities().instabuild) {
                    popResource(level, pos, new net.minecraft.world.item.ItemStack(
                            at.koopro.wizardsandbeasts.animagus.ritual.RitualItems.MANDRAKE_LEAF.get(),
                            1 + level.random.nextInt(2)));
                }
                // Pulling a mature Mandrake is the harvest event that counts toward the Herbology OWL.
                if (player instanceof ServerPlayer serverPlayer) {
                    PlayerSkillData skillData = serverPlayer.getData(ModAttachments.SKILL_DATA.get());
                    skillData.incrementPlantsHarvested();
                }
            } else {
                // A seedling only squeals. Loud enough to be a warning about what a grown one does,
                // and harmless, so clearing a half-grown bed is not a self-inflicted debuff.
                level.playSound(null, pos, SoundEvents.GHAST_SCREAM, SoundSource.BLOCKS, 0.45f,
                        1.6f + level.random.nextFloat() * 0.4f);
            }
        }
        return super.onDestroyedByPlayer(state, level, pos, player, stack, willHarvest, fluid);
    }
}
