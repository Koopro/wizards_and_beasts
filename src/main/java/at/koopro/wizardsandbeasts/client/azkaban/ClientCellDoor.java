package at.koopro.wizardsandbeasts.client.azkaban;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.InputEvent;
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

    /** A held key counts as let go when it has not been heard of for this long. */
    private static final int HELD_TICKS = 10;

    private static @Nullable BlockPos door;
    private static long lastStroke = Long.MIN_VALUE;

    private ClientCellDoor() {}

    public static void lockedBehind(@Nullable BlockPos lower) {
        door = lower;
    }

    @SubscribeEvent
    public static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (door != null && event.getLevel().isClientSide()
                && (event.getPos().equals(door) || event.getPos().equals(door.above()))) {
            lastStroke = event.getLevel().getGameTime();
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    /** The door gives way under a key that is still held down: that must not go on to open the letter in the hand. */
    @SubscribeEvent
    public static void onUse(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!event.isUseItem() || minecraft.level == null || lastStroke == Long.MIN_VALUE
                || minecraft.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                && (hit.getBlockPos().equals(door) || hit.getBlockPos().below().equals(door))) {
            return;
        }
        long now = minecraft.level.getGameTime();
        if (now - lastStroke <= HELD_TICKS) {
            lastStroke = now;
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        door = null;
        lastStroke = Long.MIN_VALUE;
    }
}
