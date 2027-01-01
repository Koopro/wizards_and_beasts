package at.koopro.wizardsandbeasts.world.story;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElementType;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.NullMarked;

import java.util.Optional;

/**
 * A template with rooms under the ground. Vanilla takes a template's second layer for the surface, sets it there and
 * levels the land to it; with a cellar that would put the house on stilts of nothing in a pit. {@code ground} is the
 * first layer above the ground instead.
 */
@NullMarked
public final class CellarPoolElement extends SinglePoolElement {

    public static final MapCodec<CellarPoolElement> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            templateCodec(), processorsCodec(), projectionCodec(), overrideLiquidSettingsCodec(),
            Codec.intRange(1, 32).fieldOf("ground").forGetter(CellarPoolElement::getGroundLevelDelta)
    ).apply(i, CellarPoolElement::new));

    public static final DeferredRegister<StructurePoolElementType<?>> TYPES =
            DeferredRegister.create(Registries.STRUCTURE_POOL_ELEMENT, WizardsAndBeastsMod.MODID);
    public static final DeferredHolder<StructurePoolElementType<?>, StructurePoolElementType<CellarPoolElement>> TYPE =
            TYPES.register("cellar_pool_element", () -> () -> CODEC);

    private final int ground;

    private CellarPoolElement(Either<Identifier, StructureTemplate> template, Holder<StructureProcessorList> processors,
                              StructureTemplatePool.Projection projection, Optional<LiquidSettings> liquids, int ground) {
        super(template, processors, projection, liquids);
        this.ground = ground;
    }

    @Override
    public int getGroundLevelDelta() {
        return ground;
    }

    @Override
    public StructurePoolElementType<?> getType() {
        return TYPE.get();
    }
}
