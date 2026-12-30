package at.koopro.wizardsandbeasts.client.azkaban;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * The door a prisoner is locked behind stays shut on their own screen. A client opens a door as soon as it is used and
 * takes that back when the server says no, so every stroke on the hinge made it swing. The click still goes out.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class ClientCellDoor {

    private static @Nullable BlockPos door;

    private ClientCellDoor() {}

    public static void lockedBehind(@Nullable BlockPos lower) {
        door = lower;
    }

    @SubscribeEvent
    public static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (door != null && event.getLevel().isClientSide()
                && (event.getPos().equals(door) || event.getPos().equals(door.above()))) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        door = null;
    }
}
