package at.koopro.wizardsandbeasts.travel.knightbus;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** Where the Knight Bus goes: places a rider has been to, their bed, and the world's spawn. */
@NullMarked
public enum BusStop {

    LEAKY_CAULDRON("leaky_cauldron"),
    HOGSMEADE("hogsmeade"),
    TELEPHONE_BOX("telephone_box"),
    HAMLET("wizarding_hamlet"),
    BED(null),
    SPAWN(null);

    private final @Nullable ResourceKey<Structure> structure;

    BusStop(@Nullable String structure) {
        this.structure = structure == null ? null : ResourceKey.create(Registries.STRUCTURE,
                Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, structure));
    }

    /** The structure that is this stop, or null for a stop of the rider's own. */
    public @Nullable ResourceKey<Structure> structure() {
        return structure;
    }

    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
