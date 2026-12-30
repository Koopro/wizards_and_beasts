package at.koopro.wizardsandbeasts.location;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.entity.goblin.GoblinTellerEntity;
import at.koopro.wizardsandbeasts.registry.DecoBlocks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jspecify.annotations.NullMarked;

/**
 * Sneak-use on a location's host opens that location's board, for every location at once: a goblin teller opens
 * Gringotts' business, a wandmaker Ollivanders'. A plain use keeps doing what the host always did (the vault, the
 * wand trial), so nothing a player already knows changes. Runs ahead of those handlers and cancels them only when
 * it opened a board.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class LocationHostEvents {

    /** Blocks from the scales within which a teller counts as the one behind them. */
    private static final double TELLER_REACH = 2.5;

    private LocationHostEvents() {}

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getEntity().isShiftKeyDown()
                || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        // A courier parcel for this place is handed over first; the board then opens as usual.
        at.koopro.wizardsandbeasts.travel.courier.CourierService.deliverAt(player, event.getTarget());
        if (LocationProgression.openAtHost(player, event.getTarget())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    /** A click on the scales is a click on the goblin behind them: on a Gringotts counter they stand right in front of it. */
    @SubscribeEvent
    public static void onUseScales(PlayerInteractEvent.RightClickBlock event) {
        var block = event.getLevel().getBlockState(event.getPos());
        if (event.getHand() != InteractionHand.MAIN_HAND || !(block.is(DecoBlocks.GRINGOTTS_SCALES.get())
                || block.is(DecoBlocks.GRINGOTTS_SCALES_SILVER.get()))) {
            return;
        }
        var spot = event.getPos().getCenter();
        GoblinTellerEntity teller = event.getLevel().getEntitiesOfClass(GoblinTellerEntity.class,
                        AABB.ofSize(spot, 2 * TELLER_REACH, 4.0, 2 * TELLER_REACH), GoblinTellerEntity::isAlive).stream()
                .min(java.util.Comparator.comparingDouble(goblin -> goblin.distanceToSqr(spot))).orElse(null);
        if (teller == null) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer player) {
            teller.interact(player, InteractionHand.MAIN_HAND);
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }
}
