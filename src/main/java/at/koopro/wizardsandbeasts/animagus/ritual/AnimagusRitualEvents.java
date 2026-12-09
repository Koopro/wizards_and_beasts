package at.koopro.wizardsandbeasts.animagus.ritual;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.registry.BrewIngredientRegistry;
import at.koopro.wizardsandbeasts.util.WandHelper;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.NullMarked;

import java.util.Map;
import java.util.UUID;

/** Where the world touches the Animagus ritual; every decision is {@link AnimagusRitualService}'s. */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class AnimagusRitualEvents {

    /** How often the moon, the sun on the phial and the storm are looked at, per player. */
    private static final int CLOCK_TICKS = 100;
    /** How often feet are checked against dew spots. */
    private static final int FEET_TICKS = 10;
    /** "Pupae are often found when potatoes are dug up": one in twenty grown plants. */
    private static final float CHRYSALIS_CHANCE = 0.05f;
    /** Looking down at the chest: the wand at the heart. */
    private static final float HEART_PITCH = 50.0f;

    private AnimagusRitualEvents() {}

    /** Eating or drinking anything swallows the leaf. */
    @SubscribeEvent
    public static void onUseFinished(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ItemStack used = event.getItem();
        ItemUseAnimation anim = used.getUseAnimation();
        if (anim == ItemUseAnimation.EAT || anim == ItemUseAnimation.DRINK) {
            AnimagusRitualService.ateOrDrank(player);
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            AnimagusVision.stop(player.getUUID());
            AnimagusRitualService.died(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.tickCount % CLOCK_TICKS == 0) {
            AnimagusRitualService.tick(player);
        }
        if (player.tickCount % 20 == 0) {
            AnimagusSummary.pushIfChanged(player);
        }
    }

    @SubscribeEvent
    public static void onLogout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        AnimagusSummary.forget(event.getEntity().getUUID());
    }

    /** Human feet on a dew spot start its seven days over. */
    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        AnimagusVision.tick(server);
        if (server.getTickCount() % FEET_TICKS != 0) return;
        Map<GlobalPos, UUID> spots = AnimagusRitualService.dewSpots(server);
        if (spots.isEmpty()) return;
        for (ServerPlayer walker : server.getPlayerList().getPlayers()) {
            if (!walker.onGround() || walker.isSpectator()) continue;
            UUID owner = spots.get(GlobalPos.of(walker.level().dimension(), walker.getOnPos()));
            if (owner == null) continue;
            ServerPlayer ownerPlayer = server.getPlayerList().getPlayer(owner);
            if (ownerPlayer != null) {
                AnimagusRitualService.dewTrodden(ownerPlayer);
            }
        }
    }

    /** Wand to the heart (crouching, looking down at the chest): the recital. Crystal phial crouched: a stand. */
    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!player.isShiftKeyDown() || player.getXRot() < HEART_PITCH) return;
        if (!WandHelper.isWand(event.getItemStack())) return;
        if (AnimagusRitualService.recite(player)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isShiftKeyDown()) return;
        ItemStack stack = event.getItemStack();
        if (!stack.is(BrewIngredientRegistry.CRYSTAL_PHIAL.get())) return;
        if (event.getFace() != null
                && AnimagusRitualService.placePhial(player, event.getPos(), event.getFace(), stack)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        BlockState state = event.getState();
        if (state.is(RitualItems.RITUAL_PHIAL.get())) {
            AnimagusRitualService.phialBroken(level.getServer(), GlobalPos.of(level.dimension(), event.getPos()));
            return;
        }
        if (state.is(Blocks.POTATOES) && state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state)
                && !event.getPlayer().getAbilities().instabuild
                && level.random.nextFloat() < CHRYSALIS_CHANCE) {
            Block.popResource(level, event.getPos(), new ItemStack(RitualItems.DEATHS_HEAD_CHRYSALIS.get()));
        }
    }
}
