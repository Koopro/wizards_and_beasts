package at.koopro.wizardsandbeasts.azkaban.structure;

import net.minecraft.core.Holder;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.Nullable;

public final class AzkabanStructures {

    public static final DeferredRegister<StructureType<?>> STRUCTURE_TYPES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE, WizardsAndBeastsMod.MODID);

    public static final DeferredRegister<StructurePieceType> STRUCTURE_PIECE_TYPES =
            DeferredRegister.create(Registries.STRUCTURE_PIECE, WizardsAndBeastsMod.MODID);

    public static final DeferredRegister<StructurePlacementType<?>> STRUCTURE_PLACEMENT_TYPES =
            DeferredRegister.create(Registries.STRUCTURE_PLACEMENT, WizardsAndBeastsMod.MODID);

    public static final DeferredHolder<StructureType<?>, StructureType<AzkabanStructure>>
            AZKABAN_FORTRESS = STRUCTURE_TYPES.register(
                    "azkaban_fortress", () -> () -> AzkabanStructure.CODEC);

    /** Exactly one instance per world, pinned to an ocean (stronghold-style). */
    public static final DeferredHolder<StructurePlacementType<?>, StructurePlacementType<OnePerWorldPlacement>>
            ONE_PER_WORLD_PLACEMENT = STRUCTURE_PLACEMENT_TYPES.register(
                    "one_per_world", () -> () -> OnePerWorldPlacement.CODEC);

    /** Island, tower and what lies below, copied chunk by chunk from one drawing. */
    public static final DeferredHolder<StructurePieceType, StructurePieceType>
            AZKABAN_PIECE = STRUCTURE_PIECE_TYPES.register(
                    "azkaban", () -> AzkabanPiece::new);

    public static final ResourceKey<Structure> AZKABAN_FORTRESS_KEY = ResourceKey.create(
            Registries.STRUCTURE,
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "azkaban_fortress"));

    private AzkabanStructures() {}

    /**
     * Returns true if the given world position is within {@code margin} blocks of the Azkaban area.
     */
    public static boolean isInsideAzkabanArea(ServerLevel level, double worldX, double worldZ, int margin) {
        BlockPos center = getCenter(level);
        if (center == null) return false;
        int range = 80 + margin;
        return Math.abs(worldX - center.getX()) <= range
                && Math.abs(worldZ - center.getZ()) <= range;
    }

    /** The recorded centre for the spawner and nearby-area checks, or null until the fortress has generated. */
    public static @Nullable BlockPos getCenter(@Nullable ServerLevel level) {
        // Only the world's own record: a copy in memory would outlive the world and point into the next one.
        return level == null ? null : at.koopro.wizardsandbeasts.azkaban.data.AzkabanWorldData.get(level).getCenter();
    }

    /**
     * The start of the one Azkaban of this world, found without generating it, or null while the module is off or no
     * sea suits it. The shared locate hook supplements vanilla's search for this placement type.
     */
    public static @Nullable StructureStart findStart(ServerLevel level) {
        Holder.Reference<Structure> holder = level.registryAccess()
                .lookupOrThrow(Registries.STRUCTURE)
                .getOrThrow(AZKABAN_FORTRESS_KEY);
        ChunkGeneratorStructureState state = level.getChunkSource().getGeneratorState();
        for (StructurePlacement placement : state.getPlacementsForStructure(holder)) {
            if (placement instanceof OnePerWorldPlacement once) {
                ChunkPos chunk = once.target(state);
                StructureStart start = level.getChunk(chunk.x, chunk.z, ChunkStatus.STRUCTURE_STARTS)
                        .getStartForStructure(holder.value());
                return start != null && start.isValid() ? start : null;
            }
        }
        return null;
    }
}
