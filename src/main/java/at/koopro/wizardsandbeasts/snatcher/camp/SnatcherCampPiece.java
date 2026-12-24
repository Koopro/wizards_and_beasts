package at.koopro.wizardsandbeasts.snatcher.camp;

import at.koopro.wizardsandbeasts.entity.wizard.DuellingWizardEntity;
import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.registry.ModEntities;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import at.koopro.wizardsandbeasts.snatcher.camp.blueprint.CampBlueprint;
import at.koopro.wizardsandbeasts.snatcher.camp.blueprint.CampRoster;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The whole camp as one piece: the {@link CampBlueprint} of its seed, copied chunk by chunk, with its people and the
 * beasts in the pens. They come with the chunk they stand in and never again: a camp somebody cleared stays cleared.
 *
 * <p>The piece's box begins at the first block above the ground, not at the ground: terrain adaptation takes a box's
 * lowest layer for the height to stand on. The ground itself, and what is filled in below it, are written regardless.
 */
@NullMarked
public final class SnatcherCampPiece extends StructurePiece {

    private static final int FLAGS = Block.UPDATE_CLIENTS;
    /** How far down the ground is filled in where the land falls away under it. */
    private static final int FOOTING = 10;
    /** Trees are taken down to their tops, and leaves hold on to a trunk this many steps away, as in the game. */
    private static final int TREE_HEIGHT = 40;
    private static final int LEAF_REACH = 6;

    /** World position of the drawing's (0, 0, 0). */
    private final BlockPos origin;
    private final long seed;

    public SnatcherCampPiece(BlockPos origin, long seed) {
        super(SnatcherCamps.CAMP_PIECE.get(), 0, BoundingBox.fromCorners(origin.above(),
                origin.offset(CampBlueprint.SIZE - 1, CampBlueprint.HEIGHT - 1, CampBlueprint.SIZE - 1)));
        this.origin = origin.immutable();
        this.seed = seed;
    }

    public SnatcherCampPiece(StructurePieceSerializationContext context, CompoundTag tag) {
        super(SnatcherCamps.CAMP_PIECE.get(), tag);
        this.origin = BlockPos.of(tag.getLongOr("Origin", 0L));
        this.seed = tag.getLongOr("Seed", 0L);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putLong("Origin", origin.asLong());
        tag.putLong("Seed", seed);
    }

    public BlockPos origin() {
        return origin;
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
                            RandomSource random, BoundingBox area, ChunkPos chunkPos, BlockPos pivot) {
        CampBlueprint plan = SnatcherCamp.drawing(seed);
        fellTrees(level, plan, area);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = 0; x < CampBlueprint.SIZE; x++) {
            for (int z = 0; z < CampBlueprint.SIZE; z++) {
                int wx = origin.getX() + x;
                int wz = origin.getZ() + z;
                if (wx < area.minX() || wx > area.maxX() || wz < area.minZ() || wz > area.maxZ()) {
                    continue;
                }
                if (!plan.state(x, 0, z).isEmpty()) {
                    footing(level, pos.set(wx, origin.getY() - 1, wz));
                }
                // Downwards: a plant whose lower half goes first would drop what is left of it.
                for (int y = CampBlueprint.HEIGHT - 1; y >= 0; y--) {
                    String text = plan.state(x, y, z);
                    if (text.isEmpty()) {
                        continue;
                    }
                    pos.set(wx, origin.getY() + y, wz);
                    BlockState state = SnatcherCamp.state(text);
                    if (!state.isAir() || !level.isEmptyBlock(pos)) {
                        level.setBlock(pos, state, FLAGS);
                    }
                }
            }
        }
        people(level, plan, area);
        beasts(level, plan, area, random);
        if (area.isInside(origin.offset(CampBlueprint.SIZE / 2, 1, CampBlueprint.SIZE / 2))) {
            // Chunks are generated off the main thread; the level's own record is written on it.
            ServerLevel server = level.getLevel();
            server.getServer().execute(() -> SnatcherCampData.get(server).remember(origin, seed));
        }
    }

    private static void footing(WorldGenLevel level, BlockPos.MutableBlockPos pos) {
        for (int i = 0; i < FOOTING && !level.getBlockState(pos).isFaceSturdy(level, pos, Direction.UP); i++) {
            level.setBlock(pos, Blocks.DIRT.defaultBlockState(), FLAGS);
            pos.move(Direction.DOWN);
        }
    }

    // ---- trees

    private static boolean isTrunk(BlockState state) {
        return state.is(BlockTags.LOGS) || state.is(Blocks.MUSHROOM_STEM) || state.is(Blocks.BEE_NEST);
    }

    private static boolean isCrown(BlockState state) {
        return state.is(BlockTags.LEAVES) || state.is(Blocks.RED_MUSHROOM_BLOCK) || state.is(Blocks.BROWN_MUSHROOM_BLOCK)
                || state.is(Blocks.VINE);
    }

    /**
     * Takes away every trunk that stands in the clearing, at any height, and the leaves that no trunk holds any more.
     * A tree that reaches in from outside keeps its branches.
     *
     * <p>Works past the chunk's own edge: the trees of a chunk generated after its neighbour still drop their crowns
     * into that neighbour, whose own part of the camp was already drawn.
     */
    private void fellTrees(WorldGenLevel level, CampBlueprint plan, BoundingBox area) {
        int past = 8;
        int minX = Math.max(area.minX() - past, origin.getX() - LEAF_REACH);
        int maxX = Math.min(area.maxX() + past, origin.getX() + CampBlueprint.SIZE - 1 + LEAF_REACH);
        int minZ = Math.max(area.minZ() - past, origin.getZ() - LEAF_REACH);
        int maxZ = Math.min(area.maxZ() + past, origin.getZ() + CampBlueprint.SIZE - 1 + LEAF_REACH);
        int minY = origin.getY() - LEAF_REACH;
        int maxY = origin.getY() + TREE_HEIGHT;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        Map<BlockPos, Integer> held = new HashMap<>();
        ArrayDeque<BlockPos> next = new ArrayDeque<>();
        java.util.Set<BlockPos> crowns = new java.util.LinkedHashSet<>();
        // The trunks just outside hold leaves inside, so they are looked for a little farther out.
        for (int x = minX - LEAF_REACH; x <= maxX + LEAF_REACH; x++) {
            for (int z = minZ - LEAF_REACH; z <= maxZ + LEAF_REACH; z++) {
                boolean clearing = cleared(plan, x, z);
                boolean within = x >= minX && x <= maxX && z >= minZ && z <= maxZ;
                for (int y = minY; y <= maxY; y++) {
                    BlockState state = level.getBlockState(pos.set(x, y, z));
                    if (state.isAir()) {
                        continue;
                    }
                    if (isTrunk(state)) {
                        if (clearing && within && y > origin.getY()) {
                            if (!drawn(plan, x, y, z)) {
                                level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
                            }
                        } else if (!drawn(plan, x, y, z)) {
                            held.put(pos.immutable(), 0);
                            next.add(pos.immutable());
                        }
                    } else if (isCrown(state)) {
                        crowns.add(pos.immutable());
                    }
                }
            }
        }
        while (!next.isEmpty()) {
            BlockPos at = next.poll();
            int steps = held.get(at) + 1;
            for (Direction side : Direction.values()) {
                BlockPos beside = at.relative(side);
                if (steps <= LEAF_REACH && crowns.contains(beside) && held.putIfAbsent(beside, steps) == null) {
                    next.add(beside);
                }
            }
        }
        for (BlockPos crown : crowns) {
            if (!held.containsKey(crown) && crown.getX() >= minX && crown.getX() <= maxX && crown.getZ() >= minZ
                    && crown.getZ() <= maxZ) {
                level.setBlock(crown, Blocks.AIR.defaultBlockState(), FLAGS);
            }
        }
    }

    private boolean cleared(CampBlueprint plan, int x, int z) {
        return !plan.state(x - origin.getX(), 1, z - origin.getZ()).isEmpty();
    }

    /** Whether the camp itself has something here, as opposed to nothing or cleared air. */
    private boolean drawn(CampBlueprint plan, int x, int y, int z) {
        String text = plan.state(x - origin.getX(), y - origin.getY(), z - origin.getZ());
        return !text.isEmpty() && !text.equals(CampBlueprint.AIR);
    }

    // ---- who lives here

    private void people(WorldGenLevel level, CampBlueprint plan, BoundingBox area) {
        outlaw(level, area, ModEntities.SNATCHER.get(), CampRoster.CHIEF, plan.chief());
        List<String> guards = CampRoster.guards(seed, plan.guards().size());
        for (int i = 0; i < guards.size(); i++) {
            outlaw(level, area, ModEntities.SNATCHER.get(), guards.get(i), plan.guards().get(i));
        }
        List<String> poachers = CampRoster.poachers(seed, plan.poachers().size());
        for (int i = 0; i < poachers.size(); i++) {
            outlaw(level, area, ModEntities.POACHER.get(), poachers.get(i), plan.poachers().get(i));
        }
        trader(level, area, "poacher_smuggler", plan.smuggler());
        trader(level, area, "poacher_patron", plan.patron());
    }

    private void outlaw(WorldGenLevel level, BoundingBox area, EntityType<? extends DuellingWizardEntity> type, String kind,
                        CampBlueprint.Spot spot) {
        BlockPos feet = origin.offset(spot.x(), spot.y(), spot.z());
        if (!area.isInside(feet)) {
            return;
        }
        DuellingWizardEntity wizard = type.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
        if (wizard == null) {
            return;
        }
        wizard.snapTo(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, spot.yaw(), 0.0f);
        wizard.setYHeadRot(spot.yaw());
        wizard.setYBodyRot(spot.yaw());
        wizard.become(Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, kind));
        wizard.setPersistenceRequired();
        wizard.joinCamp(origin, feet);
        level.addFreshEntityWithPassengers(wizard);
    }

    private void trader(WorldGenLevel level, BoundingBox area, String role, CampBlueprint.Spot spot) {
        BlockPos feet = origin.offset(spot.x(), spot.y(), spot.z());
        if (area.isInside(feet)) {
            SettlementNpcEntity trader = SettlementNpcEntity.keeper(level, WizardsAndBeastsMod.MODID + ":" + role, feet,
                    spot.yaw());
            if (trader != null) {
                level.addFreshEntityWithPassengers(trader);
            }
        }
    }

    private void beasts(WorldGenLevel level, CampBlueprint plan, BoundingBox area, RandomSource random) {
        for (CampBlueprint.Pen pen : plan.pens()) {
            BlockPos feet = origin.offset(pen.beast().x(), pen.beast().y(), pen.beast().z());
            if (!area.isInside(feet)) {
                continue;
            }
            EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getRandomElementOf(SnatcherCamps.POACHED_BEASTS, random)
                    .map(Holder::value).orElse(null);
            if (type != null && type.create(level.getLevel(), EntitySpawnReason.STRUCTURE) instanceof Mob beast) {
                beast.snapTo(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, pen.beast().yaw(), 0.0f);
                beast.finalizeSpawn(level, level.getCurrentDifficultyAt(feet), EntitySpawnReason.STRUCTURE, null);
                CampPens.lockUp(beast);
                level.addFreshEntityWithPassengers(beast);
            }
        }
    }
}
