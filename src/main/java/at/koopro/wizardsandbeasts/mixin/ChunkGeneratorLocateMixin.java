package at.koopro.wizardsandbeasts.mixin;

import at.koopro.wizardsandbeasts.azkaban.structure.OnePerWorldStructureLocator;
import at.koopro.wizardsandbeasts.azkaban.structure.OnePerWorldStructureLocator.References;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Set;

@Mixin(ChunkGenerator.class)
public abstract class ChunkGeneratorLocateMixin {

    @Shadow
    private static @Nullable Pair<BlockPos, Holder<Structure>> getStructureGeneratingAt(
            Set<Holder<Structure>> structures, LevelReader level, StructureManager manager, boolean skipKnown,
            StructurePlacement placement, ChunkPos chunk) {
        throw new AssertionError();
    }

    // tryAddReference is several static calls below findNearestMapStructure. Scope the deferral to this search.
    @Unique
    private static final ThreadLocal<References> wizards_and_beasts$references = new ThreadLocal<>();

    @WrapOperation(method = "getStructureGeneratingAt", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/chunk/ChunkGenerator;tryAddReference(Lnet/minecraft/world/level/StructureManager;Lnet/minecraft/world/level/levelgen/structure/StructureStart;)Z"))
    private static boolean wizards_and_beasts$deferReference(StructureManager manager, StructureStart start,
            Operation<Boolean> original, @Local(argsOnly = true) StructurePlacement placement) {
        References pending = wizards_and_beasts$references.get();
        return pending == null ? original.call(manager, start) : pending.consider(placement, start);
    }

    @WrapMethod(method = "findNearestMapStructure")
    private @Nullable Pair<BlockPos, Holder<Structure>> wizards_and_beasts$includeOnePerWorldPlacements(
            ServerLevel level, HolderSet<Structure> structures, BlockPos origin, int radius, boolean skipKnown,
            Operation<Pair<BlockPos, Holder<Structure>>> original) {
        var targets = OnePerWorldStructureLocator.candidates(level, structures, origin);
        References previous = wizards_and_beasts$references.get();
        References pending = skipKnown && !targets.isEmpty() ? new References() : null;
        if (previous == null && pending == null && targets.isEmpty()) {
            return original.call(level, structures, origin, radius, skipKnown);
        }

        wizards_and_beasts$references.set(pending);
        try {
            var nearest = original.call(level, structures, origin, radius, skipKnown);
            for (var target : targets) {
                if (nearest != null && target.distance() >= origin.distSqr(nearest.getFirst())) {
                    break;
                }
                // Use vanilla's presence fast path, start validation and skip-known handling.
                var result = getStructureGeneratingAt(Set.of(target.structure()), level, level.structureManager(),
                        skipKnown, target.placement(), target.chunk());
                if (result != null) {
                    nearest = result;
                    break;
                }
            }
            if (pending != null && nearest != null) {
                StructureStart winner = pending.winner(nearest);
                if (winner != null) {
                    level.structureManager().addReference(winner);
                }
            }
            return nearest;
        } finally {
            if (previous == null) {
                wizards_and_beasts$references.remove();
            } else {
                wizards_and_beasts$references.set(previous);
            }
        }
    }
}
