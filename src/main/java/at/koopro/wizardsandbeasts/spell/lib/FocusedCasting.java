package at.koopro.wizardsandbeasts.spell.lib;

import at.koopro.wizardsandbeasts.block.brew.PotionBurnerBlock;
import at.koopro.wizardsandbeasts.block.brew.WizardingCauldronBlock;
import at.koopro.wizardsandbeasts.brew.CauldronHeat;
import at.koopro.wizardsandbeasts.brew.process.HeatLevel;
import at.koopro.wizardsandbeasts.feedback.PlayerFeedback;
import at.koopro.wizardsandbeasts.spell.core.Spell;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CandleCakeBlock;
import net.minecraft.world.phys.HitResult;

/** Crouch casting is deliberately precise. A missed utility cast never falls back to spreading fire. */
public final class FocusedCasting {
    private FocusedCasting() {}

    public static boolean kindle(ServerLevel level, ServerPlayer player, Spell spell, float range) {
        var eye = player.getEyePosition();
        var hit = SpellHelper.raycastFromCaster(level, player, eye, eye.add(player.getLookAngle().scale(range)),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE);
        if (hit.getType() == HitResult.Type.BLOCK && light(level, player, hit.getBlockPos())) {
            SpellHelper.playSpellImpact(level, hit.getLocation(), spell.getColor());
            return true;
        }
        PlayerFeedback.actionBar(player, Component.translatable("spell.wizards_and_beasts.focus.kindle"));
        return false;
    }

    private static boolean light(ServerLevel level, ServerPlayer player, BlockPos pos) {
        if (!player.mayBuild() || !level.mayInteract(player, pos)) return false;
        var state = level.getBlockState(pos);
        if (CandleBlock.canLight(state) || CandleCakeBlock.canLight(state)) {
            return level.setBlockAndUpdate(pos, state.setValue(AbstractCandleBlock.LIT, true));
        }
        if (WizardingCauldronBlock.isCauldron(state.getBlock()) && !level.mayInteract(player, pos.below())) return false;
        return CauldronHeat.light(level, pos);
    }

    /** A direct hit on a burner turns it off. A hit on the cauldron itself still fills the pot. */
    public static boolean douse(ServerLevel level, ServerPlayer player, BlockPos pos) {
        if (!player.mayBuild() || !level.mayInteract(player, pos)) return false;
        var state = level.getBlockState(pos);
        if (state.getBlock() instanceof AbstractCandleBlock && state.getValue(AbstractCandleBlock.LIT)) {
            AbstractCandleBlock.extinguish(player, state, level, pos);
            return true;
        }
        if (state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE)) {
            level.removeBlock(pos, false);
        } else if (state.getBlock() instanceof CampfireBlock && state.getValue(CampfireBlock.LIT)) {
            CampfireBlock.dowse(player, level, pos, state);
            level.setBlockAndUpdate(pos, state.setValue(CampfireBlock.LIT, false));
        } else if (state.getBlock() instanceof PotionBurnerBlock && state.getValue(PotionBurnerBlock.HEAT).isOn()) {
            level.setBlockAndUpdate(pos, state.setValue(PotionBurnerBlock.HEAT, HeatLevel.OFF));
        } else {
            return false;
        }
        level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, .5f, 1.15f);
        return true;
    }
}
