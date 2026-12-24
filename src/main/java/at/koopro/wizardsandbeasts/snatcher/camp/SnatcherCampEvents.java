package at.koopro.wizardsandbeasts.snatcher.camp;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.entity.wizard.SnatcherEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.NullMarked;

/** Where the camp and its prisoners meet the game: ticks, hands, blows and deaths. */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class SnatcherCampEvents {

    private SnatcherCampEvents() {}

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        SnatcherCaptives.tick(event.getServer());
        LooseBars.tick(event.getServer());
        FreedBeasts.tick();
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        SnatcherCaptives.clear();
        LooseBars.clear();
        FreedBeasts.clear();
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % CaptureRules.INTERVAL_TICKS == 0) {
            SnatcherCaptives.look(player);
        }
    }

    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && SnatcherCaptives.untouchable(player)
                && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setCanceled(true);
        }
    }

    /** Before anybody else hears of a death that does not happen. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getSource().getEntity() instanceof SnatcherEntity snatcher
                && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && SnatcherCaptives.spareFrom(snatcher, player)) {
            event.setCanceled(true);
        }
    }

    /** One that did happen ends the affair. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDied(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SnatcherCaptives.died(player);
        }
    }

    @SubscribeEvent
    static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ServerLevel from = player.level().getServer().getLevel(event.getFrom());
            if (from != null) {
                SnatcherCaptives.escaped(player, from);
            }
        }
    }

    @SubscribeEvent
    static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() == InteractionHand.MAIN_HAND && event.getEntity() instanceof ServerPlayer player
                && !player.isSpectator()
                && (LooseBars.use(player, event.getPos()) || CampPens.open(player, event.getPos(), false))) {
            event.setCancellationResult(InteractionResult.SUCCESS_SERVER);
            event.setCanceled(true);
        }
    }

    /** Breaking a way out is always heard. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onBreak(BlockEvent.BreakEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player && !event.isCanceled()) {
            SnatcherCamp camp = SnatcherCamp.around(player.level(), event.getPos());
            if (camp != null && camp.ofCage(event.getPos())) {
                SnatcherCaptives.noise(player.level(), camp, event.getPos());
            } else if (camp != null) {
                CampPens.open(player, event.getPos(), true);
            }
        }
    }
}
