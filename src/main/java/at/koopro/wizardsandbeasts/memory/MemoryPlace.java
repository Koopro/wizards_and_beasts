package at.koopro.wizardsandbeasts.memory;

import at.koopro.wizardsandbeasts.diagon.DiagonAlley;
import at.koopro.wizardsandbeasts.map.discovery.MapDiscoveryRule;
import at.koopro.wizardsandbeasts.map.discovery.MapDiscoveryRules;
import at.koopro.wizardsandbeasts.ministry.licence.MinistryArea;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Where a memory happened, as a translation key: a place the Marauder's Map would name if the wizard stands in it,
 * otherwise the country round about. Worked out once, when the memory forms.
 */
final class MemoryPlace {

    private static final String DIAGON_ALLEY = "map.wizards_and_beasts.landmark.diagon_alley";

    private MemoryPlace() {}

    static String keyFor(ServerPlayer player) {
        ServerLevel level = player.level();
        if (level.dimension().equals(DiagonAlley.LEVEL)) {
            return DIAGON_ALLEY;
        }
        if (level.dimension().equals(at.koopro.wizardsandbeasts.ministry.building.MinistryBuilding.LEVEL)) {
            return "map.wizards_and_beasts.landmark.ministry";
        }
        for (MapDiscoveryRule.FromStructure rule : MapDiscoveryRules.structures()) {
            boolean inside = level.structureManager().getStructureWithPieceAt(player.blockPosition(),
                    holder -> rule.structure().filter(holder::is).isPresent()
                            || rule.structureTag().filter(holder::is).isPresent()).isValid();
            if (inside) {
                return rule.label();
            }
        }
        for (MapDiscoveryRule.FromBlocks rule : MapDiscoveryRules.blocks()) {
            if (MinistryArea.isInside(level, player.blockPosition(), rule.blocks())) {
                return rule.label();
            }
        }
        return level.getBiome(player.blockPosition()).unwrapKey()
                .map(key -> key.identifier().toLanguageKey("biome")).orElse("");
    }
}
