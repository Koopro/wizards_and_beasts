package at.koopro.wizardsandbeasts.settlement.street;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.diagon.DiagonAlley;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The people in the streets of Diagon Alley and of every Hogsmeade ("...the street was crowded", as both are whenever the
 * books go there). Looked at once a second, and only a street somebody is near.
 *
 * <p>Diagon Alley is always in the same place. A Hogsmeade makes itself known when the chunk its high street starts in is
 * loaded, which asks the chunk and never searches.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class Streets {

    /** The place all of them keep ({@code locations/street.json}). */
    public static final Identifier LOCATION = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "street");
    private static final ResourceKey<Structure> HOGSMEADE = ResourceKey.create(Registries.STRUCTURE,
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "hogsmeade"));
    private static final int LOOK_TICKS = 20;
    /** People come out with a player this near the street, and are gone when nobody is within {@link #LEFT}. */
    private static final double NEAR = 64.0;
    private static final double LEFT = 96.0;

    /** A street this server knows, and its people once somebody has been near. */
    private static final class Site {
        private final StreetPlan plan;
        private @Nullable StreetPeople people;

        private Site(StreetPlan plan) {
            this.plan = plan;
        }
    }

    private static @Nullable Site diagon;
    private static final Map<BlockPos, Site> VILLAGES = new LinkedHashMap<>();

    private Streets() {}

    /** The street somebody standing in {@code level} is in. */
    public static Street in(Level level) {
        return level.dimension() == DiagonAlley.LEVEL ? Street.DIAGON_ALLEY : Street.HOGSMEADE;
    }

    @SubscribeEvent
    static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return;
        }
        Structure village = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOptional(HOGSMEADE).orElse(null);
        StructureStart start = village == null ? null : event.getChunk().getStartForStructure(village);
        // The high street is the piece the village grows from.
        if (start != null && start.isValid() && start.getPieces().getFirst() instanceof PoolElementStructurePiece street) {
            BlockPos origin = street.getPosition();
            VILLAGES.computeIfAbsent(origin, at -> new Site(new StreetPlan(Street.HOGSMEADE, at, street.getRotation(),
                    level.getSeed() ^ at.asLong())));
        }
    }

    /** Whether {@code pos} is in a Hogsmeade. */
    public static boolean inVillage(ServerLevel level, BlockPos pos) {
        Structure village = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOptional(HOGSMEADE).orElse(null);
        return village != null && level.structureManager().getStructureAt(pos, village).isValid();
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        BuskerTunes.tick();
        if (server.getTickCount() % LOOK_TICKS != 0) {
            return;
        }
        long now = Shifts.now(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Interviews.print(player, now);
        }
        boolean open = ModuleManager.isEnabled(Module.SETTLEMENTS);
        ServerLevel pocket = server.getLevel(DiagonAlley.LEVEL);
        if (pocket != null && !pocket.players().isEmpty()) {
            if (diagon == null) {
                diagon = new Site(new StreetPlan(Street.DIAGON_ALLEY, DiagonAlley.ORIGIN, Rotation.NONE,
                        server.overworld().getSeed()));
            }
            look(pocket, diagon, now, open);
            NifflerHunt.look(pocket, now, open);
        } else {
            NifflerHunt.leftAlone();
        }
        if (!server.overworld().players().isEmpty()) {
            VILLAGES.values().forEach(site -> look(server.overworld(), site, now, open));
        }
    }

    private static void look(ServerLevel level, Site site, long now, boolean open) {
        double nearest = nearest(level.players(), site.plan);
        if (!open || nearest > LEFT) {
            if (site.people != null) {
                site.people.close();
                site.people = null;
            }
            return;
        }
        if (nearest > NEAR && site.people == null) {
            return;
        }
        if (site.people == null) {
            site.people = new StreetPeople(level, null, site.plan.street().crowd(false)).withShops();
        }
        ServerLevel overworld = level.getServer().overworld();
        site.people.settle(site.plan.wanted(level, site.plan.visitors(overworld.getSeed(), now), now, overworld.isRaining()));
    }

    /** How far the nearest of {@code players} is from any part of the street they could meet somebody in. */
    private static double nearest(List<ServerPlayer> players, StreetPlan plan) {
        double nearest = Double.MAX_VALUE;
        for (var walk : plan.street().walks()) {
            var ground = net.minecraft.world.phys.AABB.encapsulatingFullBlocks(plan.at(new BlockPos(walk.minX(), walk.minY(), walk.minZ())),
                    plan.at(new BlockPos(walk.maxX(), walk.maxY(), walk.maxZ())));
            for (ServerPlayer player : players) {
                nearest = Math.min(nearest, Math.sqrt(ground.distanceToSqr(player.position())));
            }
        }
        return nearest;
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        if (diagon != null && diagon.people != null) {
            diagon.people.close();
        }
        diagon = null;
        VILLAGES.values().stream().map(site -> site.people).filter(java.util.Objects::nonNull).forEach(StreetPeople::close);
        VILLAGES.clear();
        NifflerHunt.stop();
        BuskerTunes.clear();
    }
}
