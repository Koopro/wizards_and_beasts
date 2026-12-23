package at.koopro.wizardsandbeasts.azkaban.structure;

import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.ChiseledBookShelfBlock;
import net.minecraft.util.ProblemReporter;
import net.minecraft.nbt.ListTag;
import at.koopro.wizardsandbeasts.azkaban.data.AzkabanWorldData;
import at.koopro.wizardsandbeasts.azkaban.structure.blueprint.AzkabanBlueprint;
import at.koopro.wizardsandbeasts.azkaban.structure.blueprint.Canvas;
import at.koopro.wizardsandbeasts.entity.azkaban.DementorEntity;
import at.koopro.wizardsandbeasts.registry.ModEntities;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.logging.LogUtils;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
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
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

import java.util.List;

/**
 * All of Azkaban as one piece: draws the {@link AzkabanBlueprint} of its seed once and copies the part that falls into
 * the chunk being generated.
 *
 * <p>Only the seed and the place are saved. The drawing is kept in memory for the seed last used, because the hundred
 * chunks the island covers ask for the same one in a row.
 */
public final class AzkabanPiece extends StructurePiece {

    private static final Logger LOGGER = LogUtils.getLogger();
    /** Dementors that are there from the start; {@code DementorEntity} brings more while somebody is on the island. */
    private static final int FIRST_DEMENTORS = 8;
    private static final int FLAGS = Block.UPDATE_CLIENTS;

    /** A drawing with its palette turned into real states. */
    private record Drawn(long seed, AzkabanBlueprint blueprint, BlockState[] states) {}

    private static @Nullable Drawn last;

    private static final String WARDEN_ROLE = "wizards_and_beasts:azkaban_warden";

    /** World position of the drawing's (0, 0, 0). */
    private final BlockPos origin;
    private final long seed;

    public AzkabanPiece(@NonNull BlockPos origin, long seed) {
        super(AzkabanStructures.AZKABAN_PIECE.get(), 0, box(origin));
        this.origin = origin;
        this.seed = seed;
    }

    public AzkabanPiece(@NonNull StructurePieceSerializationContext context, @NonNull CompoundTag tag) {
        super(AzkabanStructures.AZKABAN_PIECE.get(), tag);
        this.origin = BlockPos.of(tag.getLongOr("Origin", 0L));
        this.seed = tag.getLongOr("Seed", 0L);
    }

    private static BoundingBox box(BlockPos origin) {
        return BoundingBox.fromCorners(origin.offset(Canvas.MIN, Canvas.MIN_Y, Canvas.MIN),
                origin.offset(Canvas.MAX, Canvas.MAX_Y, Canvas.MAX));
    }

    @Override
    protected void addAdditionalSaveData(@NonNull StructurePieceSerializationContext context, @NonNull CompoundTag tag) {
        tag.putLong("Origin", origin.asLong());
        tag.putLong("Seed", seed);
    }

    private static synchronized Drawn drawn(long seed) {
        if (last == null || last.seed != seed) {
            AzkabanBlueprint blueprint = AzkabanBlueprint.draw(seed);
            last = new Drawn(seed, blueprint, states(blueprint.canvas().palette()));
        }
        return last;
    }

    /** World position of the drawing's (0, 0, 0). */
    public BlockPos origin() {
        return origin;
    }

    /** What this piece draws, drawn again from its seed. */
    public AzkabanBlueprint blueprint() {
        return drawn(seed).blueprint;
    }

    /** The palette as block states; index 0 (untouched) stays null. */
    static BlockState[] states(List<String> palette) {
        BlockState[] states = new BlockState[palette.size()];
        for (int i = 1; i < states.length; i++) {
            try {
                states[i] = BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, palette.get(i), false).blockState();
            } catch (CommandSyntaxException e) {
                LOGGER.error("[WizardsAndBeasts] Azkaban's drawing names an unknown block state: {}", palette.get(i));
                states[i] = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
            }
        }
        return states;
    }

    @Override
    public void postProcess(@NonNull WorldGenLevel level, @NonNull StructureManager structureManager,
                            @NonNull ChunkGenerator generator, @NonNull RandomSource random,
                            @NonNull BoundingBox area, @NonNull ChunkPos chunkPos, @NonNull BlockPos pivot) {
        Drawn drawn = drawn(seed);
        Canvas canvas = drawn.blueprint.canvas();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int minX = Math.max(area.minX(), boundingBox.minX());
        int maxX = Math.min(area.maxX(), boundingBox.maxX());
        int minZ = Math.max(area.minZ(), boundingBox.minZ());
        int maxZ = Math.min(area.maxZ(), boundingBox.maxZ());
        int minY = Math.max(area.minY(), boundingBox.minY());
        int maxY = Math.min(area.maxY(), boundingBox.maxY());
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int y = minY; y <= maxY; y++) {
                    int lx = x - origin.getX();
                    int ly = y - origin.getY();
                    int lz = z - origin.getZ();
                    BlockState state = drawn.states[canvas.at(lx, ly, lz)];
                    if (state == null) {
                        continue;
                    }
                    pos.set(x, y, z);
                    if (state.isAir() && level.isEmptyBlock(pos)) {
                        continue;
                    }
                    level.setBlock(pos, state, FLAGS);
                    if (state.getBlock() instanceof ChiseledBookShelfBlock) {
                        putBooks(level, pos, state);
                    }
                    String loot = canvas.lootAt(lx, ly, lz);
                    if (loot != null) {
                        RandomizableContainer.setBlockEntityLootTable(level, random, pos,
                                ResourceKey.create(Registries.LOOT_TABLE, Identifier.parse(loot)));
                    }
                }
            }
        }
        BlockPos center = AzkabanStructure.center(origin);
        if (area.isInside(center)) {
            firstDementors(level, canvas, random);
            remember(level, center);
        }
        BlockPos desk = origin.offset(AzkabanBlueprint.WARDEN[0], AzkabanBlueprint.WARDEN[1], AzkabanBlueprint.WARDEN[2]);
        if (area.isInside(desk)) {
            SettlementNpcEntity warden = SettlementNpcEntity.keeper(level, WARDEN_ROLE, desk, AzkabanBlueprint.WARDEN_YAW);
            if (warden != null) {
                level.addFreshEntityWithPassengers(warden);
            }
        }
    }

    /** Puts a book wherever the state shows one, so that what is drawn can also be taken. */
    private static void putBooks(WorldGenLevel level, BlockPos pos, BlockState state) {
        BlockEntity shelf = level.getBlockEntity(pos);
        if (shelf == null) {
            return;
        }
        ListTag books = new ListTag();
        for (int slot = 0; slot < ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES.size(); slot++) {
            if (state.getValue(ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES.get(slot))) {
                CompoundTag book = new CompoundTag();
                book.putByte("Slot", (byte) slot);
                book.putString("id", "minecraft:book");
                book.putInt("count", 1);
                books.add(book);
            }
        }
        CompoundTag tag = new CompoundTag();
        tag.put("Items", books);
        shelf.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
    }

    /** Hangs the first Dementors in the shaft, each in air wide enough for it. */
    private void firstDementors(WorldGenLevel level, Canvas canvas, RandomSource random) {
        int placed = 0;
        for (int attempt = 0; attempt < 200 && placed < FIRST_DEMENTORS; attempt++) {
            int x = AzkabanBlueprint.CENTER_X + random.nextInt(9) - 4;
            int z = AzkabanBlueprint.CENTER_Z + random.nextInt(9) - 4;
            int y = Canvas.FLOOR + 10 + placed * 9 + random.nextInt(5);
            if (!canvas.clear(x, y, z, 1, 3)) {
                continue;
            }
            DementorEntity dementor = new DementorEntity(ModEntities.DEMENTOR.get(), level.getLevel());
            dementor.snapTo(origin.getX() + x + 0.5, origin.getY() + y, origin.getZ() + z + 0.5,
                    random.nextFloat() * 360.0f, 0.0f);
            level.addFreshEntityWithPassengers(dementor);
            placed++;
        }
    }

    /** Chunks are generated off the main thread; the world's own record is written on it. */
    private static void remember(WorldGenLevel level, BlockPos center) {
        ServerLevel server = level.getLevel();
        server.getServer().execute(() -> {
            AzkabanWorldData data = AzkabanWorldData.get(server);
            if (!data.isGenerated()) {
                data.setFortressCenter(center);
            }
        });
    }
}
