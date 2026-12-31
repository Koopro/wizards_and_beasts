package at.koopro.wizardsandbeasts.mixin;

import at.koopro.wizardsandbeasts.registry.ModDimensions;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A level counts its own sleepers and wakes them when all of them have slept long enough. The extension realm has no
 * night to pass, so it would wake a tent's guests at once while somebody outside is still up. They are counted where
 * their tent stands, by {@link at.koopro.wizardsandbeasts.tent.TentSleep}.
 */
@Mixin(ServerLevel.class)
abstract class ServerLevelSleepMixin {

    @Inject(method = "updateSleepingPlayerList", at = @At("HEAD"), cancellable = true)
    private void wizardsandbeasts$tentsCountOutside(CallbackInfo ci) {
        if (((ServerLevel) (Object) this).dimension().equals(ModDimensions.EXTENSION_REALM)) {
            ci.cancel();
        }
    }
}
