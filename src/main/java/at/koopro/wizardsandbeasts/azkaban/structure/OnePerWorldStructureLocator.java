package at.koopro.wizardsandbeasts.azkaban.structure;

import com.mojang.datafixers.util.Pair;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The finite set of custom targets can be checked directly, irrespective of vanilla's search radius. */
public final class OnePerWorldStructureLocator {

    private OnePerWorldStructureLocator() {}

    public record Candidate(Holder<Structure> structure, OnePerWorldPlacement placement, ChunkPos chunk, double distance) {}

    public static List<Candidate> candidates(ServerLevel level, HolderSet<Structure> structures, BlockPos origin) {
        if (SharedConstants.DEBUG_DISABLE_FEATURES || SharedConstants.DEBUG_DISABLE_STRUCTURES
                || !level.structureManager().shouldGenerateStructures()) {
            return List.of();
        }

        var state = level.getChunkSource().getGeneratorState();
        List<Candidate> targets = new ArrayList<>();
        for (Holder<Structure> structure : structures) {
            for (StructurePlacement placement : state.getPlacementsForStructure(structure)) {
                if (placement instanceof OnePerWorldPlacement once) {
                    ChunkPos chunk = once.target(state);
                    targets.add(new Candidate(structure, once, chunk, origin.distSqr(once.getLocatePos(chunk))));
                }
            }
        }
        targets.sort(Comparator.comparingDouble(Candidate::distance));
        return targets;
    }

    /**
     * Vanilla tries to reference starts while scanning each placement. For a mixed map query, keep those
     * starts eligible until the winner is known. Locate offsets can move a result outside its start chunk.
     */
    public static final class References {
        private final Map<Pair<BlockPos, Structure>, StructureStart> starts = new HashMap<>();

        public boolean consider(StructurePlacement placement, StructureStart start) {
            if (!start.canBeReferenced()) {
                return false;
            }
            starts.putIfAbsent(Pair.of(placement.getLocatePos(start.getChunkPos()), start.getStructure()), start);
            return true;
        }

        public @Nullable StructureStart winner(Pair<BlockPos, Holder<Structure>> result) {
            return starts.get(Pair.of(result.getFirst(), result.getSecond().value()));
        }
    }
}
