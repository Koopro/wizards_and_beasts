package at.koopro.wizardsandbeasts.snatcher.camp;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.NullMarked;

/** What the Snatchers' camp registers. */
@NullMarked
public final class SnatcherCamps {

    public static final DeferredRegister<StructureType<?>> STRUCTURE_TYPES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE, WizardsAndBeastsMod.MODID);
    public static final DeferredRegister<StructurePieceType> STRUCTURE_PIECE_TYPES =
            DeferredRegister.create(Registries.STRUCTURE_PIECE, WizardsAndBeastsMod.MODID);

    public static final DeferredHolder<StructureType<?>, StructureType<SnatcherCampStructure>> CAMP =
            STRUCTURE_TYPES.register("snatcher_camp", () -> () -> SnatcherCampStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> CAMP_PIECE =
            STRUCTURE_PIECE_TYPES.register("snatcher_camp", () -> SnatcherCampPiece::new);

    public static final ResourceKey<Structure> CAMP_KEY = ResourceKey.create(Registries.STRUCTURE, id("snatcher_camp"));
    /** Beasts a poacher would sell that fit into a pen of one block and stay in it. */
    public static final TagKey<EntityType<?>> POACHED_BEASTS = TagKey.create(Registries.ENTITY_TYPE, id("poached_beasts"));

    private SnatcherCamps() {}

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, path);
    }
}
