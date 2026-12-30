package at.koopro.wizardsandbeasts.ministry.building;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.azkaban.structure.OnePerWorldPlacement;
import at.koopro.wizardsandbeasts.block.floo.FlooGrateBlockEntity;
import at.koopro.wizardsandbeasts.floo.FlooNetworkManager;
import at.koopro.wizardsandbeasts.ministry.building.blueprint.Board;
import at.koopro.wizardsandbeasts.ministry.building.blueprint.MinistryBlueprint;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.network.ministry.MinistryScreenS2CPayload;
import at.koopro.wizardsandbeasts.registry.FurnitureBlocks;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.logging.LogUtils;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The Ministry of Magic: ten levels under London, in a pocket dimension of their own.
 *
 * <p>The pocket ({@code data/wizards_and_beasts/dimension/ministry_of_magic.json}) is a void with no spawns. The building
 * is drawn by {@link MinistryBlueprint} and copied into it once, in a fresh pocket. A saved one stays as it is.
 * Visitors come down in the telephone box or out of the Atrium's first fireplace, and leave the same way.
 * With {@link Module#MINISTRY} off the line is dead and nobody comes by Floo; whoever is inside can still leave.
 */
@NullMarked
public final class MinistryBuilding {

    private static final Logger LOGGER = LogUtils.getLogger();

    public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION,
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "ministry_of_magic"));
    /** Bumped whenever the drawing changes. A saved Ministry is never redrawn by itself, only by {@link #rebuild}. */
    public static final int LAYOUT = 4;
    /** The number for the Ministry, MAGIC on a telephone's keys (OotP ch. 7). */
    public static final String NUMBER = "62442";
    /** The Floo address of the Atrium's arrivals. */
    public static final String ADDRESS = "Ministry of Magic";
    /** Marks the building's own people, with the layout they belong to. */
    public static final String STAFF_TAG = "wizards_and_beasts.ministry_staff.";

    private static final double REACH = 8.0;

    private static @Nullable MinistryBlueprint blueprint;

    private MinistryBuilding() {}

    /** The drawing. Drawn once; it never changes while the game runs. */
    public static synchronized MinistryBlueprint blueprint() {
        if (blueprint == null) {
            blueprint = MinistryBlueprint.draw();
        }
        return blueprint;
    }

    public static BlockPos pos(MinistryBlueprint.Spot spot) {
        return new BlockPos(spot.x(), spot.y(), spot.z());
    }

    /** Whether a visitor's badge is not enough here: everything behind the black door on level nine. */
    public static boolean staffOnly(BlockPos feet) {
        return MinistryBlueprint.inMysteries(feet.getX(), feet.getY(), feet.getZ());
    }

    static void start(ServerLevel pocket) {
        int saved = MinistryBuildingData.get(pocket.getServer()).built();
        if (saved != 0 && saved != LAYOUT) {
            LOGGER.warn("Ministry: this world keeps its layout {}; the current one is {}. Back up the world, then"
                    + " /wandb ministry building rebuild confirm draws it anew.", saved, LAYOUT);
        }
        ensureBuilt(pocket);
    }

    // ---- building it

    static @Nullable BlockPos firstOccupied(java.util.function.Predicate<BlockPos> occupied) {
        for (BlockPos cell : BlockPos.betweenClosed(0, 0, 0, Board.WIDTH - 1, Board.HEIGHT - 1, Board.DEPTH - 1)) {
            if (occupied.test(cell)) return cell.immutable();
        }
        return null;
    }

    /** Install once. Even a world with missing metadata must not lose occupied cells. */
    public static boolean ensureBuilt(ServerLevel pocket) {
        return MinistryBuildingData.get(pocket.getServer()).built() != 0 || build(pocket, false);
    }

    public enum Rebuild { DONE, CURRENT, OCCUPIED, FAILED }

    /** Draws the current layout over an older one, on an operator's word only: whatever stood in the pocket is gone. */
    public static Rebuild rebuild(ServerLevel pocket) {
        int saved = MinistryBuildingData.get(pocket.getServer()).built();
        if (saved == LAYOUT) {
            return Rebuild.CURRENT;
        }
        if (!pocket.players().isEmpty()) {
            return Rebuild.OCCUPIED;
        }
        return build(pocket, saved != 0) ? Rebuild.DONE : Rebuild.FAILED;
    }

    private static boolean build(ServerLevel pocket, boolean over) {
        MinistryBuildingData data = MinistryBuildingData.get(pocket.getServer());
        long start = System.nanoTime();
        Board board = blueprint().board();
        BlockState[] states;
        List<DepartmentWings.Piece> wings;
        try {
            states = states(pocket, board.palette());
            wings = DepartmentWings.plan(pocket, pocket.getSeed());
        } catch (CommandSyntaxException | IllegalStateException e) {
            LOGGER.error("Ministry: invalid drawing or department pool, nothing was built", e);
            return false;
        }
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS
                | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS;
        BlockPos obstruction = over ? null : firstOccupied(cell -> !pocket.getBlockState(cell).isAir());
        if (obstruction != null) {
            LOGGER.warn("Ministry: occupied unversioned pocket at {}. Refusing installation. Back up the entire world.", obstruction);
            return false;
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int placed = 0;
        for (int x = 0; x < Board.WIDTH; x++) {
            for (int z = 0; z < Board.DEPTH; z++) {
                for (int y = 0; y < Board.HEIGHT; y++) {
                    BlockState state = states[board.at(x, y, z)];
                    if (!over && state.isAir()) {
                        continue;
                    }
                    pos.set(x, y, z);
                    if (over && pocket.getBlockState(pos) == state) {
                        continue;
                    }
                    pocket.setBlock(pos, state, flags);
                    placed++;
                }
            }
        }
        DepartmentWings.install(pocket, wings);
        join(pocket, board);
        // Marked first: from here on the people of any other layout are former staff, see isFormerStaff.
        data.markBuilt(LAYOUT);
        staff(pocket);
        DepartmentWings.hangMaps(pocket, wings, STAFF_TAG + LAYOUT);
        hearths(pocket);
        LOGGER.info("Ministry: built layout {} ({} blocks, {} ms)", LAYOUT, placed, (System.nanoTime() - start) / 1_000_000L);
        return true;
    }

    /** The drawing's palette as real states; entry 0, never drawn, is air. */
    static BlockState[] states(ServerLevel level, List<String> palette) throws CommandSyntaxException {
        var blocks = level.registryAccess().lookupOrThrow(Registries.BLOCK);
        BlockState[] states = new BlockState[palette.size()];
        states[0] = Blocks.AIR.defaultBlockState();
        for (int i = 1; i < states.length; i++) {
            states[i] = BlockStateParser.parseForBlock(blocks, palette.get(i), false).blockState();
        }
        return states;
    }

    /** Lets bars, panes, walls, stairs and tables see their neighbours, once everything stands. */
    private static void join(ServerLevel pocket, Board board) {
        boolean[] joins = new boolean[board.palette().size()];
        for (int i = 0; i < joins.length; i++) {
            String name = board.palette().get(i);
            joins[i] = name.contains("_bars") || name.contains("glass_pane") || name.contains("_wall") && !name.contains("facing")
                    || name.contains("fence") || name.contains("stairs") || name.contains("refectory_table");
        }
        for (int x = 0; x < Board.WIDTH; x++) {
            for (int z = 0; z < Board.DEPTH; z++) {
                for (int y = 0; y < Board.HEIGHT; y++) {
                    if (!joins[board.at(x, y, z)]) {
                        continue;
                    }
                    BlockPos pos = new BlockPos(x, y, z);
                    BlockState state = pocket.getBlockState(pos);
                    BlockState joined = Block.updateFromNeighbourShapes(state, pocket, pos);
                    if (joined != state && !joined.isAir()) {
                        pocket.setBlock(pos, joined, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    }
                }
            }
        }
    }

    /** Puts everybody at their place. The people of an older layout go: those loaded now, the rest when they load. */
    private static void staff(ServerLevel pocket) {
        // Collected first: a discarded entity leaves the map that getAllEntities walks.
        List<net.minecraft.world.entity.Entity> former = new java.util.ArrayList<>();
        for (var entity : pocket.getAllEntities()) {
            if (isFormerStaff(pocket, entity)) {
                former.add(entity);
            }
        }
        former.forEach(net.minecraft.world.entity.Entity::discard);
        java.util.Map<String, Integer> people = new java.util.HashMap<>();
        for (MinistryBlueprint.Post post : blueprint().posts()) {
            SettlementNpcEntity npc = SettlementNpcEntity.keeper(pocket, WizardsAndBeastsMod.MODID + ":" + post.role(),
                    pos(post.at()), post.at().yaw(), people.merge(post.role(), 1, Integer::sum) - 1);
            if (npc != null) {
                npc.addTag(STAFF_TAG + LAYOUT);
                pocket.addFreshEntity(npc);
            }
        }
    }

    /** Whether somebody belongs to a layout that no longer stands in this world. */
    static boolean isFormerStaff(ServerLevel pocket, net.minecraft.world.entity.Entity entity) {
        String current = STAFF_TAG + MinistryBuildingData.get(pocket.getServer()).built();
        return entity.getTags().stream().anyMatch(tag -> tag.startsWith(STAFF_TAG) && !tag.equals(current));
    }

    /**
     * The first fireplace answers to the Ministry's address. The others carry it on their plates too, so a pinch thrown
     * into any of them takes a visitor out, but nobody arrives there.
     */
    private static void hearths(ServerLevel pocket) {
        boolean first = true;
        for (MinistryBlueprint.Hearth hearth : blueprint().hearths()) {
            BlockPos grate = new BlockPos(hearth.x(), hearth.y(), hearth.z());
            if (first) {
                first = false;
                FlooNetworkManager network = FlooNetworkManager.get(pocket);
                if (network.findByPos(LEVEL.identifier(), grate) == null) {
                    var result = network.register(ADDRESS, LEVEL.identifier(), grate, true, Optional.empty());
                    if (result != FlooNetworkManager.RegisterResult.REGISTERED) {
                        LOGGER.warn("Ministry: could not put the Atrium on the Floo Network ({})", result);
                    }
                }
            }
            if (pocket.getBlockEntity(grate) instanceof FlooGrateBlockEntity fire) {
                fire.setNetworkAddress(ADDRESS);
                fire.setRegistered(true);
                fire.setEnabled(true);
            }
        }
    }

    // ---- finding it

    /**
     * Where the telephone box stands, as the middle of its chunk at sea level, or {@code null} if the world has none.
     * The box itself is known exactly once its chunk has been loaded ({@link MinistryBuildingEvents}).
     */
    public static @Nullable BlockPos locateBox(MinecraftServer server) {
        GlobalPos known = MinistryBuildingData.get(server).box();
        if (known != null && known.dimension() == Level.OVERWORLD) {
            return known.pos();
        }
        ServerLevel overworld = server.overworld();
        var set = overworld.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET).getOptional(ResourceKey.create(
                Registries.STRUCTURE_SET, Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "telephone_box")));
        if (set.isEmpty() || !(set.get().placement() instanceof OnePerWorldPlacement placement)
                || !server.getWorldData().worldGenOptions().generateStructures()) {
            return null;
        }
        var chunk = placement.target(overworld.getChunkSource().getGeneratorState());
        return new BlockPos(chunk.getMiddleBlockX(), overworld.getSeaLevel(), chunk.getMiddleBlockZ());
    }

    /** How to get to the Ministry, for a letter: the box with its coordinates, or the Floo where there is no box. */
    public static Component directions(MinecraftServer server) {
        if (server.getLevel(LEVEL) == null) {
            return Component.translatable("ministry.wizards_and_beasts.directions.none");
        }
        BlockPos box = locateBox(server);
        return box == null ? Component.translatable("ministry.wizards_and_beasts.directions.floo", ADDRESS)
                : Component.translatable("ministry.wizards_and_beasts.directions.box", box.getX(), box.getZ(), NUMBER, ADDRESS);
    }

    // ---- coming and going

    /** Somebody picked up the telephone in the street. */
    static void liftReceiver(ServerPlayer visitor, BlockPos box) {
        if (!ModuleManager.isEnabled(Module.MINISTRY)) {
            visitor.displayClientMessage(Component.translatable("ministry.wizards_and_beasts.box.dead"), true);
            return;
        }
        MinistryScreenS2CPayload.open(visitor, MinistryScreenS2CPayload.Kind.TELEPHONE, box);
    }

    /** What the client says was dialled; everything about it is checked again here. */
    public static void dial(ServerPlayer visitor, BlockPos box, String digits) {
        ServerLevel street = visitor.level();
        BlockState state = street.isLoaded(box) ? street.getBlockState(box) : Blocks.AIR.defaultBlockState();
        if (!state.is(FurnitureBlocks.TELEPHONE_BOX.get()) || street.dimension() == LEVEL
                || !visitor.position().closerThan(Vec3.atCenterOf(box), REACH) || !ModuleManager.isEnabled(Module.MINISTRY)) {
            return;
        }
        if (!NUMBER.equals(digits)) {
            visitor.displayClientMessage(Component.translatable("ministry.wizards_and_beasts.box.wrong_number"), true);
            street.playSound(null, box, SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), SoundSource.BLOCKS, 0.6f, 0.6f);
            return;
        }
        enter(visitor, box, state.getValue(TelephoneBoxBlock.FACING));
    }

    /** Down in the telephone box, into the Atrium. */
    static boolean enter(ServerPlayer visitor, BlockPos box, Direction facing) {
        MinecraftServer server = visitor.level().getServer();
        ServerLevel pocket = server.getLevel(LEVEL);
        if (pocket == null || !ensureBuilt(pocket)) {
            visitor.displayClientMessage(Component.translatable("ministry.wizards_and_beasts.box.dead"), true);
            return false;
        }
        MinistryBuildingData.get(server).rememberBox(GlobalPos.of(visitor.level().dimension(), box.immutable()), facing);
        visitor.level().playSound(null, box, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.7f, 0.5f);
        MinistryBlueprint.Spot arrival = blueprint().spot("arrival");
        travel(visitor, pocket, pos(arrival), arrival.yaw());
        MinistryDepartures.shield(visitor);
        pocket.playSound(null, pos(arrival), SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.7f, 0.5f);
        visitor.sendSystemMessage(Component.translatable("ministry.wizards_and_beasts.box.welcome", visitor.getDisplayName()));
        return true;
    }

    /** Up in the telephone box, to the street it stands in; to the world's spawn if nobody ever came down that way. */
    static void leave(ServerPlayer visitor) {
        MinecraftServer server = visitor.level().getServer();
        MinistryBuildingData data = MinistryBuildingData.get(server);
        GlobalPos box = data.box();
        ServerLevel street = box == null ? null : server.getLevel(box.dimension());
        if (box != null && street != null) {
            Direction facing = data.boxFacing();
            BlockPos out = box.pos().relative(facing);
            if (clear(street, out)) {
                travel(visitor, street, out, facing.toYRot());
                MinistryDepartures.shield(visitor);
                return;
            }
        }
        ServerLevel overworld = server.overworld();
        BlockPos spawn = overworld.getRespawnData().pos();
        travel(visitor, overworld, overworld.getHeightmapPos(
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spawn), visitor.getYRot());
        MinistryDepartures.shield(visitor);
    }

    private static boolean clear(ServerLevel level, BlockPos feet) {
        return level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
                && level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()
                && !level.getBlockState(feet.below()).getCollisionShape(level, feet.below()).isEmpty();
    }

    static void travel(ServerPlayer visitor, ServerLevel level, BlockPos feet, float yaw) {
        if (!visitor.getPassengers().isEmpty()) {
            visitor.ejectPassengers();
        }
        visitor.stopRiding();
        visitor.teleport(new TeleportTransition(level, Vec3.atBottomCenterOf(feet), Vec3.ZERO, yaw, visitor.getXRot(),
                Set.<Relative>of(), TeleportTransition.DO_NOTHING));
    }
}
