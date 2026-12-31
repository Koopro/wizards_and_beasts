package at.koopro.wizardsandbeasts.world.landscape;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Registers what the mod's own world type is made of. The type itself is data: {@code worldgen/world_preset}. */
public final class ModLandscapes {

    private static final DeferredRegister<MapCodec<? extends DensityFunction>> FUNCTIONS =
            DeferredRegister.create(Registries.DENSITY_FUNCTION_TYPE, WizardsAndBeastsMod.MODID);
    private static final DeferredRegister<MapCodec<? extends SurfaceRules.RuleSource>> SURFACES =
            DeferredRegister.create(Registries.MATERIAL_RULE, WizardsAndBeastsMod.MODID);
    private static final DeferredRegister<MapCodec<? extends BiomeSource>> BIOME_SOURCES =
            DeferredRegister.create(Registries.BIOME_SOURCE, WizardsAndBeastsMod.MODID);

    static {
        FUNCTIONS.register("landscape", () -> Landscape.CODEC);
        FUNCTIONS.register("landscape_terrain", () -> LandscapeFunctions.Terrain.CODEC);
        FUNCTIONS.register("landscape_surface_level", () -> LandscapeFunctions.SurfaceLevel.CODEC);
        FUNCTIONS.register("landscape_climate", () -> LandscapeFunctions.Climate.CODEC);
        SURFACES.register("landscape", () -> LandscapeSurface.CODEC);
        BIOME_SOURCES.register("landscape", () -> LandscapeBiomeSource.CODEC);
    }

    private ModLandscapes() {}

    public static void register(IEventBus modEventBus) {
        FUNCTIONS.register(modEventBus);
        SURFACES.register(modEventBus);
        BIOME_SOURCES.register(modEventBus);
    }
}
