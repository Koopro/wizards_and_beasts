package at.koopro.wizardsandbeasts.ministry.building;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.block.floo.FlooGrateBlock;
import at.koopro.wizardsandbeasts.ministry.building.blueprint.Board;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.NullMarked;

/**
 * The world's side of the Ministry: it is built when the server starts, nobody but a creative player changes a block of
 * it or puts its fires out, and whoever slips through a wall (an Apparition gone wrong, a pearl) is set back in the Atrium.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class MinistryBuildingEvents {

    static final ResourceKey<Structure> CORNER = ResourceKey.create(Registries.STRUCTURE,
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "telephone_box"));
    /** The telephone box in the corner's template, facing south, out into the street. */
    static final BlockPos BOX = new BlockPos(4, 1, 1);

    private MinistryBuildingEvents() {}

    @SubscribeEvent
    static void onServerStarted(ServerStartedEvent event) {
        ServerLevel pocket = event.getServer().getLevel(MinistryBuilding.LEVEL);
        if (pocket != null) {
            MinistryBuilding.start(pocket);
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        MinistryDepartures.clear();
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinistryLifts.tick(event.getServer());
        MinistryDepartures.tick(event.getServer());
        if (event.getServer().getTickCount() % 100 == 0) {
            // The module may be switched while the server runs; the Atrium's fire opens and closes with it.
            var network = at.koopro.wizardsandbeasts.floo.FlooNetworkManager.get(event.getServer().overworld());
            var entry = network.getEntry(MinistryBuilding.ADDRESS);
            boolean open = at.koopro.wizardsandbeasts.module.ModuleManager.isEnabled(
                    at.koopro.wizardsandbeasts.module.Module.MINISTRY);
            if (entry != null && entry.isEnabled() != open) {
                network.setEnabled(MinistryBuilding.ADDRESS, open);
            }
        }
    }

    /** The street corner's telephone box is remembered when its chunk first loads, so letters can say where it is. */
    @SubscribeEvent
    static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return;
        }
        Structure corner = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOptional(CORNER).orElse(null);
        StructureStart start = corner == null ? null : event.getChunk().getStartForStructure(corner);
        if (start == null || !start.isValid()) {
            return;
        }
        for (StructurePiece piece : start.getPieces()) {
            if (piece instanceof PoolElementStructurePiece element) {
                MinistryBuildingData data = MinistryBuildingData.get(level.getServer());
                if (data.box() == null) {
                    BlockPos box = element.getPosition().offset(
                            StructureTemplate.transform(BOX, Mirror.NONE, element.getRotation(), BlockPos.ZERO));
                    data.rememberBox(GlobalPos.of(level.dimension(), box), element.getRotation().rotate(Direction.SOUTH));
                }
                return;
            }
        }
    }

    @SubscribeEvent
    static void onBreak(BlockEvent.BreakEvent event) {
        if (inside(event.getLevel()) && !event.getPlayer().isCreative()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (inside(event.getLevel()) && !(event.getEntity() instanceof Player player && player.isCreative())) {
            event.setCanceled(true);
        }
    }

    /** The Atrium's fires are the Ministry's: a crouched hand does not douse them. */
    @SubscribeEvent
    static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (inside(event.getLevel()) && event.getEntity().isShiftKeyDown() && !event.getEntity().isCreative()
                && event.getLevel().getBlockState(event.getPos()).getBlock() instanceof FlooGrateBlock) {
            event.setCanceled(true);
        }
    }

    /** Somebody from an older layout who was not loaded when the building was redrawn. */
    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel level && inside(level)
                && MinistryBuilding.isFormerStaff(level, event.getEntity())) {
            event.setCanceled(true);
        }
    }

    /** Nothing harms a rider of the box before they see where they are; the command and the void answer to nobody. */
    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && MinistryDepartures.riding(player)
                && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator() || player.isCreative()
                || !inside(player.level()) || player.tickCount % 10 != 0) {
            return;
        }
        var feet = player.blockPosition();
        boolean out = feet.getY() < 2 || !Board.inside(feet.getX(), feet.getY(), feet.getZ())
                || (MinistryBuilding.blueprint().board().at(feet.getX(), feet.getY(), feet.getZ()) == Board.UNTOUCHED
                && !(player.level() instanceof ServerLevel pocket && DepartmentWings.contains(pocket, feet)));
        if (out && player.level() instanceof ServerLevel level) {
            player.setDeltaMovement(Vec3.ZERO);
            player.fallDistance = 0;
            var arrival = MinistryBuilding.blueprint().spot("arrival");
            MinistryBuilding.travel(player, level, MinistryBuilding.pos(arrival), arrival.yaw());
        }
    }

    static boolean inside(LevelAccessor level) {
        return level instanceof Level real && real.dimension() == MinistryBuilding.LEVEL;
    }
}
