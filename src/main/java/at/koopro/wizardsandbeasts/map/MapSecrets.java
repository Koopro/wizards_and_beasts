package at.koopro.wizardsandbeasts.map;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Places the Marauders never found.
 *
 * <p>The map shows what its makers knew. The Chamber of Secrets is not on it, and in <i>Chamber of Secrets</i> nobody
 * who went down there would have been either: the map draws no line of it, and a name that goes in goes out.
 */
public final class MapSecrets {

    public static final TagKey<Structure> OFF_THE_MAP = TagKey.create(Registries.STRUCTURE,
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "off_the_marauders_map"));

    private MapSecrets() {
    }

    public static boolean hides(ServerLevel level, BlockPos pos) {
        return level.structureManager().hasAnyStructureAt(pos)
                && level.structureManager().getStructureWithPieceAt(pos, OFF_THE_MAP).isValid();
    }
}
