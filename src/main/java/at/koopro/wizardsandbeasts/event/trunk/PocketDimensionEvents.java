package at.koopro.wizardsandbeasts.event.trunk;

import org.jspecify.annotations.NullMarked;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.trunk.ExtensionCharmService;
import at.koopro.wizardsandbeasts.trunk.TrunkRecord;
import at.koopro.wizardsandbeasts.trunk.PocketArchetype;
import at.koopro.wizardsandbeasts.trunk.TrunkRegistryData;
import at.koopro.wizardsandbeasts.registry.ModDataComponents;
import at.koopro.wizardsandbeasts.registry.ModDimensions;
import com.mojang.logging.LogUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.slf4j.Logger;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
@NullMarked
public class PocketDimensionEvents {

    private static final Logger LOGGER = LogUtils.getLogger();

    // playerId → ticks remaining before LADDER_STEP plays after entry
    private static final Map<UUID, Integer> pendingLadderSounds = new HashMap<>();

    /** Ticks between per-player unsecured-latch proximity scans. */
    private static final int LATCH_WARNING_SCAN_INTERVAL_TICKS = 10;
    /** Ticks between level-wide unsecured-trunk scans for creature escape. */
    private static final int ESCAPE_SCAN_INTERVAL_TICKS = 20;
    /** 1-in-N escape chance per scan — equals the former 1-in-200 per tick in expectation. */
    private static final int ESCAPE_CHANCE_PER_SCAN = 10;

    // Forward-compat entity tag for mod creatures (inert until creatures are added and tagged).
    private static final TagKey<EntityType<?>> MAGICAL_CREATURE_TAG =
            TagKey.create(Registries.ENTITY_TYPE,
                    Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "magical_creature"));

    private PocketDimensionEvents() {}

    public static void scheduleLadderSound(UUID playerId, int delayTicks) {
        pendingLadderSounds.put(playerId, delayTicks);
    }

    public static void cancelLadderSound(UUID playerId) {
        pendingLadderSounds.remove(playerId);
    }

    // -------------------------------------------------------------------------
    // Monster suppression + latch-open detection on item spawn
    // -------------------------------------------------------------------------

    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        // Block monsters from spawning inside the extension realm.
        if (event.getLevel() instanceof ServerLevel sl && sl.dimension().equals(ModDimensions.EXTENSION_REALM)
                && event.getEntity() instanceof Mob mob
                && mob.getType().getCategory() == MobCategory.MONSTER) {
            event.setCanceled(true);
            return;
        }

        // Mark trunk items as latch-unsecured when dropped into the world.
        if (!ModuleManager.isEnabled(Module.POCKET_DIMENSIONS)) return;
        if (!(event.getEntity() instanceof ItemEntity itemEntity)) return;
        ItemStack stack = itemEntity.getItem();
        if (!stack.has(ModDataComponents.POCKET_CASE_ID.get())) return;

        stack.set(ModDataComponents.POCKET_LATCH_SECURED.get(), false);
    }

    // -------------------------------------------------------------------------
    // Per-player tick: void fall safety + delayed ladder sound + latch warning
    // -------------------------------------------------------------------------

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!(player.level() instanceof ServerLevel serverLevel)) return;

        // Void fall safety net — external lock does NOT prevent this escape.
        if (serverLevel.dimension().equals(ModDimensions.EXTENSION_REALM) && player.getY() < 50.0) {
            ExtensionCharmService.exitPocket(player);
            return;
        }

        // Delayed ladder creak 2 ticks after trapdoor-open on entry.
        UUID id = player.getUUID();
        if (pendingLadderSounds.containsKey(id)) {
            int remaining = pendingLadderSounds.get(id) - 1;
            if (remaining <= 0) {
                pendingLadderSounds.remove(id);
                if (serverLevel.dimension().equals(ModDimensions.EXTENSION_REALM)) {
                    serverLevel.playSound(null, player.blockPosition(),
                            SoundEvents.LADDER_STEP, SoundSource.BLOCKS, 1.0f, 1.0f);
                }
            } else {
                pendingLadderSounds.put(id, remaining);
            }
        }

        // Latch warning: warn player if they are within 4 blocks of an unsecured trunk on the ground.
        // Scanned every 10 ticks — the overlay message persists ~60 ticks, so the warning
        // stays continuously visible while saving 90% of the entity scans.
        if (!ModuleManager.isEnabled(Module.POCKET_DIMENSIONS)) return;
        if (player.tickCount % LATCH_WARNING_SCAN_INTERVAL_TICKS != 0) return;
        List<ItemEntity> nearby = serverLevel.getEntitiesOfClass(
                ItemEntity.class,
                player.getBoundingBox().inflate(4.0),
                ie -> ie.getItem().has(ModDataComponents.POCKET_CASE_ID.get())
                        && !ie.getItem().getOrDefault(ModDataComponents.POCKET_LATCH_SECURED.get(), true));
        if (!nearby.isEmpty()) {
            player.displayClientMessage(
                    Component.literal("A latch on the suitcase is open.").withStyle(ChatFormatting.YELLOW), true);
        }
    }

    // -------------------------------------------------------------------------
    // Per-level tick: creature escape risk check
    // -------------------------------------------------------------------------

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (!ModuleManager.isEnabled(Module.POCKET_DIMENSIONS)) return;
        // Creature escape is suppressed in PREVIEW mode (requires actual creature entities).
        if (ModuleManager.isPreview(Module.POCKET_DIMENSIONS)) return;

        // Level-wide ItemEntity scan is expensive: run it every 20 ticks and roll a
        // compensated 1-in-10 escape chance (same expected rate as 1-in-200 per tick).
        if (level.getGameTime() % ESCAPE_SCAN_INTERVAL_TICKS != 0) return;

        // Every loaded ItemEntity in the level, read straight off the entity lookup. This was a spatial query over
        // a world-border-sized box, and a spatial query walks the section index once per chunk column in range
        // whether or not anything is there: about 3.75 million sorted-set iterations per level per second, which
        // was 81% of the server thread in the perf scenario (documentation/audits/2026-09_PERFORMANCE_AUDIT.md). The border and
        // height bounds the box expressed are kept as a predicate, so the same entities qualify.
        var border = level.getWorldBorder();
        List<? extends ItemEntity> unsecured = level.getEntities(
                net.minecraft.world.level.entity.EntityTypeTest.forClass(ItemEntity.class),
                ie -> ie.getY() >= -64 && ie.getY() <= 320 && border.isWithinBounds(ie.blockPosition())
                        && ie.getItem().has(ModDataComponents.POCKET_CASE_ID.get())
                        && !ie.getItem().getOrDefault(ModDataComponents.POCKET_LATCH_SECURED.get(), true));
        if (unsecured.isEmpty()) return;

        TrunkRegistryData data = TrunkRegistryData.get(level);
        for (ItemEntity trunkEntity : unsecured) {
            UUID caseId = trunkEntity.getItem().get(ModDataComponents.POCKET_CASE_ID.get());
            if (caseId == null) continue;

            TrunkRecord record = data.getCasePocket(caseId).orElse(null);
            if (record == null) continue;

            if (level.random.nextInt(ESCAPE_CHANCE_PER_SCAN) != 0) continue;

            List<Entity> creatures = level.getEntitiesOfClass(
                    Entity.class,
                    trunkEntity.getBoundingBox().inflate(3.0),
                    e -> e.getType().is(MAGICAL_CREATURE_TAG));

            if (creatures.isEmpty()) continue;

            Entity creature = creatures.get(0);
            slipIntoTrunk(level, trunkEntity, record, creature);
        }
    }

    /** A curious magical creature slips through the unsecured latch into the trunk's pocket. */
    private static void slipIntoTrunk(ServerLevel level, ItemEntity trunkEntity, TrunkRecord record, Entity creature) {
        Entity moved = ExtensionCharmService.teleportCreatureIntoPocket(level, creature, record);
        if (moved == null) return;

        level.playSound(null, trunkEntity.blockPosition(), SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.8f, 1.2f);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF,
                trunkEntity.getX(), trunkEntity.getY() + 0.4, trunkEntity.getZ(), 8, 0.2, 0.2, 0.2, 0.02);
        LOGGER.debug("Creature {} slipped into unsecured trunk pocket {}",
                creature.getName().getString(), record.pocketId());
    }

    // -------------------------------------------------------------------------
    // Right-click block: exit via ceiling trapdoor or exit door
    // -------------------------------------------------------------------------

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!(player.level() instanceof ServerLevel serverLevel)) return;
        if (!serverLevel.dimension().equals(ModDimensions.EXTENSION_REALM)) return;

        BlockPos clickedPos = event.getPos();
        TrunkRegistryData data = TrunkRegistryData.get(serverLevel);
        TrunkRecord record = data.getPocketAtPos(clickedPos).orElse(null);
        if (record == null) return;

        BlockPos center  = record.spawnPos();
        int wallTop      = center.getY() + 8;

        // SCAMANDER: exit via shed roof trapdoor (cy+5) or shed south door (cy, cz+2)
        final BlockPos ceilingHatch;
        final BlockPos doorLower;
        if (record.archetype() == PocketArchetype.SCAMANDER_SANCTUARY) {
            ceilingHatch = new BlockPos(center.getX(), center.getY() + 5, center.getZ());
            doorLower    = new BlockPos(center.getX(), center.getY(), center.getZ() + 2);
        } else {
            ceilingHatch = new BlockPos(center.getX(), wallTop, center.getZ());
            doorLower    = new BlockPos(center.getX(), center.getY() - 1, center.getZ() - 1);
        }
        boolean isCeilingExit = clickedPos.equals(ceilingHatch)
                && serverLevel.getBlockState(clickedPos).is(Blocks.IRON_TRAPDOOR);

        boolean isDoorExit = (clickedPos.equals(doorLower) || clickedPos.equals(doorLower.above()))
                && serverLevel.getBlockState(clickedPos).is(Blocks.SPRUCE_DOOR);

        if (isCeilingExit || isDoorExit) {
            event.setCanceled(true);
            // Priority 3: external lock blocks hatch/door exit (void fall safety net bypasses this).
            if (record.lockedExternally()) {
                player.displayClientMessage(
                        Component.literal("The case has been locked from outside.").withStyle(ChatFormatting.RED), true);
                return;
            }
            ExtensionCharmService.exitPocket(player);
        }
    }

    // -------------------------------------------------------------------------
    // Right-click entity: re-secure an unsecured trunk item on the ground
    // -------------------------------------------------------------------------

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (!ModuleManager.isEnabled(Module.POCKET_DIMENSIONS)) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!(event.getTarget() instanceof ItemEntity itemEntity)) return;

        ItemStack stack = itemEntity.getItem();
        if (!stack.has(ModDataComponents.POCKET_CASE_ID.get())) return;
        if (stack.getOrDefault(ModDataComponents.POCKET_LATCH_SECURED.get(), true)) return; // already secured

        event.setCanceled(true);
        stack.set(ModDataComponents.POCKET_LATCH_SECURED.get(), true);

        if (player.level() instanceof ServerLevel sl) {
            sl.playSound(null, player.blockPosition(),
                    SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1.0f, 1.0f);
        }
        player.displayClientMessage(
                Component.literal("Latch secured.").withStyle(ChatFormatting.GREEN), true);
    }
}
