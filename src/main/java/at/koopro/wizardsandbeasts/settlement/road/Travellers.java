package at.koopro.wizardsandbeasts.settlement.road;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.settlement.npc.NpcRole;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import at.koopro.wizardsandbeasts.settlement.road.Road.Cell;
import at.koopro.wizardsandbeasts.settlement.street.Shifts;
import at.koopro.wizardsandbeasts.settlement.street.StreetPeople;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.SectionPos;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * The people met on the way through the open country, as a wandering trader is. {@link Road} says who crosses which square
 * of the Overworld; here they come into the world, out of sight, once a player is in their square, and leave it again
 * unseen when the shift is over or everybody has gone.
 *
 * <p>They are visitors ({@link StreetPeople}): never saved, and nobody comes or goes near a player. Looked at once a
 * second; the ground is only read where it is loaded and ticking, a few spots at a time, and nothing is ever generated.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class Travellers {

    /** The place all of them keep ({@code locations/travellers.json}). */
    public static final Identifier LOCATION = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "travellers");
    /** The most in a world at once. */
    public static final int MOST = 3;

    private static final int LOOK_TICKS = 20;
    /** How far from the player they come into the world. */
    static final int NEAREST = 40;
    static final int FARTHEST = 80;
    /** Nobody within this of somebody: they are let go, and another spot is found when a player comes back. */
    private static final double LEFT = 160.0;
    /** Spots looked at in a second, for the whole server. */
    private static final int TRIES = 12;
    /** Half the side of the ground they stroll over: its corners are some twelve blocks from the middle. */
    private static final int STROLL = 8;
    /** Above the ground everywhere, where the noise knows the land's biomes and none of the caves'. */
    private static final int SKY = 200;

    private record Walker(String role, long shift, StreetPeople.Wanted wanted, StreetPeople people) {}

    private static final Map<Cell, Walker> WALKERS = new HashMap<>();

    private Travellers() {}

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % Escapee.LOOK_TICKS == 0) {
            Escapee.look(server.overworld(), people());
        }
        // The test server is one square with a hundred scenarios in it; those about travellers ask for them.
        if (server.getTickCount() % LOOK_TICKS == 0 && !(server instanceof GameTestServer)) {
            look(server.overworld(), Shifts.now(server), ModuleManager.isEnabled(Module.SETTLEMENTS));
        }
    }

    /** One look at everybody on the road and at every square with a player in it. */
    public static void look(ServerLevel level, long shift, boolean open) {
        settle(level, shift, open);
        if (!open || WALKERS.size() >= MOST) {
            return;
        }
        List<ServerPlayer> players = level.players().stream().filter(player -> !player.isSpectator()).toList();
        for (ServerPlayer player : players) {
            Cell cell = Cell.of(player.blockPosition());
            String role = WALKERS.containsKey(cell) ? null : due(level, cell, shift);
            // Nobody who has had to do with one meets the next so soon, not even as a shape between the trees.
            if (role == null || role.equals(Road.ESCAPEE) && Escapee.wait(player) > 0) {
                continue;
            }
            for (int i = 0; i < Math.max(1, TRIES / players.size()); i++) {
                BlockPos feet = spot(level, player, cell, role);
                if (feet != null) {
                    come(level, cell, role, shift, feet);
                    break;
                }
            }
            if (WALKERS.size() >= MOST) {
                return;
            }
        }
    }

    private static void settle(ServerLevel level, long shift, boolean open) {
        Iterator<Map.Entry<Cell, Walker>> walkers = WALKERS.entrySet().iterator();
        while (walkers.hasNext()) {
            Map.Entry<Cell, Walker> entry = walkers.next();
            Walker walker = entry.getValue();
            if (!open || level.players().stream().noneMatch(player -> player.blockPosition().closerThan(walker.wanted().feet(), LEFT))) {
                walker.people().close();
                walkers.remove();
                continue;
            }
            boolean stays = walker.shift() == shift && !TravellerData.get(level.getServer()).gone(entry.getKey(), shift);
            walker.people().settle(Collections.singletonList(stays ? walker.wanted() : null));
            if (!stays && walker.people().people().isEmpty()) {
                walker.people().close();
                walkers.remove();
            }
        }
    }

    private static void come(ServerLevel level, Cell cell, String role, long shift, BlockPos feet) {
        BoundingBox ground = cell.within(new BoundingBox(feet.getX() - STROLL, feet.getY() - 3, feet.getZ() - STROLL,
                feet.getX() + STROLL, feet.getY() + 3, feet.getZ() + STROLL));
        StreetPeople.Wanted wanted = new StreetPeople.Wanted(role, feet, level.getRandom().nextFloat() * 360.0f, ground);
        Walker walker = new Walker(role, shift, wanted, new StreetPeople(level, null, 1));
        walker.people().settle(List.of(wanted));
        WALKERS.put(cell, walker);
    }

    // ---- who

    /** Who crosses {@code cell} in this shift and has not been driven off; null for nobody. */
    public static @Nullable String due(ServerLevel level, Cell cell, long shift) {
        return TravellerData.get(level.getServer()).gone(cell, shift) ? null
                : Road.who(level.getSeed(), cell, shift, land(level, cell.middle()), Escapee.about());
    }

    /** Where whoever crosses {@code cell} is now, or null while they are not in the world. */
    public static @Nullable BlockPos whereabouts(Cell cell) {
        Walker walker = WALKERS.get(cell);
        List<SettlementNpcEntity> there = walker == null ? List.of() : walker.people().people();
        return there.isEmpty() ? null : there.getFirst().blockPosition();
    }

    /** Everybody on the road who is in the world now. */
    public static List<SettlementNpcEntity> people() {
        return WALKERS.values().stream().flatMap(walker -> walker.people().people().stream()).toList();
    }

    /** What lies at {@code pos}, read from the noise: the chunk need not be there. */
    static Road.Land land(ServerLevel level, BlockPos pos) {
        Holder<Biome> biome = level.getUncachedNoiseBiome(QuartPos.fromBlock(pos.getX()), QuartPos.fromBlock(SKY),
                QuartPos.fromBlock(pos.getZ()));
        if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER)) {
            return Road.Land.WATER;
        }
        return biome.is(BiomeTags.IS_FOREST) || biome.is(BiomeTags.IS_TAIGA) || biome.is(BiomeTags.IS_MOUNTAIN)
                || biome.is(BiomeTags.IS_HILL) || biome.is(Tags.Biomes.IS_SWAMP) ? Road.Land.WILD : Road.Land.OPEN;
    }

    // ---- where

    /** One spot somewhere about {@code player}, if somebody could come out of the country there. */
    private static @Nullable BlockPos spot(ServerLevel level, ServerPlayer player, Cell cell, String role) {
        RandomSource random = level.getRandom();
        double angle = random.nextDouble() * 2.0 * Math.PI;
        double far = NEAREST + 1 + random.nextInt(FARTHEST - NEAREST - 1);
        BlockPos column = BlockPos.containing(player.getX() + Math.cos(angle) * far, 0, player.getZ() + Math.sin(angle) * far);
        if (!Cell.of(column).equals(cell) || !level.isPositionEntityTicking(column)) {
            return null;
        }
        BlockPos feet = surface(level, column);
        if (Math.abs(feet.getY() - player.getBlockY()) > NEAREST) {
            return null; // the player is down a mine or up a tower, and would never meet them
        }
        boolean hermit = role.equals(Road.HERMIT) || role.equals(Road.ESCAPEE);
        // A hermit lives under the trees, and a hunted man hides there; anybody else is met in the open.
        return level.players().stream().noneMatch(other -> !other.isSpectator() && other.blockPosition().closerThan(feet, NEAREST))
                && (hermit ? land(level, feet) == Road.Land.WILD : level.canSeeSky(feet)) && open(level, feet) ? feet : null;
    }

    private static BlockPos surface(ServerLevel level, BlockPos column) {
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
    }

    /** Dry, level, natural ground that nobody has built on. */
    public static boolean open(ServerLevel level, BlockPos feet) {
        if (!stands(level, feet) || level.isVillage(feet) || level.structureManager().hasAnyStructureAt(feet)
                || !level.getChunk(SectionPos.blockToSectionCoord(feet.getX()), SectionPos.blockToSectionCoord(feet.getZ()))
                        .getBlockEntitiesPos().isEmpty()) {
            return false;
        }
        for (int x = -STROLL; x <= STROLL; x += STROLL / 2) {
            for (int z = -STROLL; z <= STROLL; z += STROLL / 2) {
                BlockPos column = feet.offset(x, 0, z);
                if (!level.isLoaded(column)) {
                    return false;
                }
                BlockPos top = surface(level, column);
                // A trunk is a tree and may stand anywhere but next to them; a wall, a road or a field is somebody's.
                boolean tree = level.getBlockState(top.below()).is(BlockTags.LOGS);
                boolean beside = Math.abs(x) < STROLL && Math.abs(z) < STROLL;
                if (tree ? beside && x * z == 0 : !stands(level, top) || Math.abs(top.getY() - feet.getY()) > (beside ? 2 : 3)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean stands(ServerLevel level, BlockPos feet) {
        BlockState ground = level.getBlockState(feet.below());
        return (ground.is(BlockTags.DIRT) || ground.is(BlockTags.SAND) || ground.is(BlockTags.BASE_STONE_OVERWORLD)
                || ground.is(BlockTags.TERRACOTTA) || ground.is(Blocks.GRAVEL) || ground.is(Blocks.SNOW_BLOCK))
                && free(level, feet) && free(level, feet.above());
    }

    private static boolean free(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getFluidState().isEmpty() && state.getCollisionShape(level, pos).isEmpty();
    }

    // ---- gone

    /** Whether {@code npc} is somebody off the road; other visitors stand in streets and lanes. */
    public static boolean is(SettlementNpcEntity npc) {
        NpcRole role = npc.role();
        return npc.isVisitor() && role != null && role.location().equals(LOCATION);
    }

    /** {@code npc} has been struck and Disapparates: that square's road is empty until their shift is over. */
    public static void struck(ServerLevel level, SettlementNpcEntity npc) {
        for (Map.Entry<Cell, Walker> entry : WALKERS.entrySet()) {
            if (entry.getValue().people().people().contains(npc)) {
                TravellerData.get(level.getServer()).leave(entry.getKey(), entry.getValue().shift());
            }
        }
    }

    /** Lets everybody go, seen or not. */
    public static void clear() {
        WALKERS.values().forEach(walker -> walker.people().close());
        WALKERS.clear();
        Escapee.clear();
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        clear();
    }
}
