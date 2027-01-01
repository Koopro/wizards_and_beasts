package at.koopro.wizardsandbeasts.mixin;

import at.koopro.wizardsandbeasts.artefact.portrait.Sitter;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.painting.Painting;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.gamerules.GameRules;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A portrait taken off the wall is still that portrait: vanilla drops and picks a blank painting, which hangs as
 * anybody. There is no event for what a hanging entity drops.
 */
@Mixin(Painting.class)
abstract class PaintingMixin {

    @Inject(method = "dropItem", at = @At("HEAD"), cancellable = true)
    private void wizardsandbeasts$dropPortrait(ServerLevel level, @Nullable Entity by, CallbackInfo ci) {
        Painting painting = (Painting) (Object) this;
        if (Sitter.of(painting) == null) {
            return;
        }
        ci.cancel();
        if (level.getGameRules().get(GameRules.ENTITY_DROPS)) {
            painting.playSound(SoundEvents.PAINTING_BREAK, 1.0f, 1.0f);
            if (!(by instanceof Player player && player.hasInfiniteMaterials())) {
                painting.spawnAtLocation(level, wizardsandbeasts$asItem(painting));
            }
        }
    }

    @Inject(method = "getPickResult", at = @At("HEAD"), cancellable = true)
    private void wizardsandbeasts$pickPortrait(CallbackInfoReturnable<ItemStack> cir) {
        Painting painting = (Painting) (Object) this;
        if (Sitter.of(painting) != null) {
            cir.setReturnValue(wizardsandbeasts$asItem(painting));
        }
    }

    @Unique
    private static ItemStack wizardsandbeasts$asItem(Painting painting) {
        ItemStack stack = new ItemStack(Items.PAINTING);
        stack.set(DataComponents.PAINTING_VARIANT, painting.getVariant());
        return stack;
    }
}
