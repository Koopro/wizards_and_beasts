package at.koopro.wizardsandbeasts.world.kindred;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.BiomeModifiers.AddFeaturesBiomeModifier;
import net.neoforged.neoforge.common.world.BiomeModifiers.AddSpawnsBiomeModifier;
import net.neoforged.neoforge.common.world.ModifiableBiomeInfo;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Gives a biome from another mod the beasts, trees and plants of the vanilla biome it is most like.
 *
 * <p>The mod's own biome modifiers name vanilla biomes one by one, because a beast belongs to a marsh and not to
 * everything wet. A biome they have never heard of would therefore stay empty. This modifier holds one table, from a
 * {@code kin/} biome tag to the vanilla biome its members stand in for, and applies the mod's own modifiers to them as
 * though they were that biome. A beast added later is covered without anyone having to remember it. Structures read the
 * same tags through their {@code has_structure} tags.
 *
 * <p>Vanilla's biomes and the mod's own are never touched: what lives there is decided by name.
 */
@NullMarked
public record KindredBiomes(Map<TagKey<Biome>, ResourceKey<Biome>> likenesses) implements BiomeModifier {

    public static final DeferredRegister<MapCodec<? extends BiomeModifier>> SERIALIZERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.BIOME_MODIFIER_SERIALIZERS, WizardsAndBeastsMod.MODID);

    private static final MapCodec<KindredBiomes> CODEC =
            Codec.unboundedMap(TagKey.hashedCodec(Registries.BIOME), ResourceKey.codec(Registries.BIOME))
                    .fieldOf("likenesses").xmap(KindredBiomes::new, KindredBiomes::likenesses);

    private static final Supplier<MapCodec<? extends BiomeModifier>> TYPE = SERIALIZERS.register("kindred_biomes", () -> CODEC);

    @Override
    public void modify(Holder<Biome> biome, Phase phase, ModifiableBiomeInfo.BiomeInfo.Builder builder) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (phase == Phase.ADD && server != null && isForeign(biome)) {
            List<Holder<Biome>> kin = kinOf(biome, server.registryAccess());
            // A modifier that already names this biome, through a tag, adds its share itself.
            share(kin, home -> home.contains(biome), server.registryAccess(), builder);
        }
    }

    /**
     * Adds to {@code builder} whatever the mod's own modifiers give to any of {@code kin}, each modifier once and in
     * the order they were loaded. The order matters: two biomes that name the same features the other way round stop
     * the world generator.
     */
    public static void share(List<Holder<Biome>> kin, Predicate<HolderSet<Biome>> served, RegistryAccess registries,
                             ModifiableBiomeInfo.BiomeInfo.Builder builder) {
        if (kin.isEmpty()) {
            return;
        }
        registries.lookupOrThrow(NeoForgeRegistries.Keys.BIOME_MODIFIERS).listElements()
                .filter(modifier -> ownNamespace(modifier.key().identifier()))
                .map(Holder::value)
                .forEach(modifier -> {
                    HolderSet<Biome> home = homeOf(modifier);
                    if (home != null && !served.test(home)) {
                        kin.stream().filter(home::contains).findFirst()
                                .ifPresent(standIn -> modifier.modify(standIn, Phase.ADD, builder));
                    }
                });
    }

    /** The vanilla biomes this one is treated as; empty for a biome that is like nothing the mod knows. */
    public List<Holder<Biome>> kinOf(Holder<Biome> biome, RegistryAccess registries) {
        var biomes = registries.lookupOrThrow(Registries.BIOME);
        List<Holder<Biome>> kin = new ArrayList<>();
        likenesses.forEach((tag, standIn) -> {
            if (biome.is(tag)) {
                biomes.get(standIn).ifPresent(kin::add);
            }
        });
        return kin;
    }

    private static @Nullable HolderSet<Biome> homeOf(BiomeModifier modifier) {
        return switch (modifier) {
            case AddSpawnsBiomeModifier spawns -> spawns.biomes();
            case AddFeaturesBiomeModifier features -> features.biomes();
            default -> null;
        };
    }

    public static boolean isForeign(Holder<Biome> biome) {
        return biome.unwrapKey().map(ResourceKey::identifier)
                .filter(id -> !id.getNamespace().equals(Identifier.DEFAULT_NAMESPACE) && !ownNamespace(id)).isPresent();
    }

    private static boolean ownNamespace(Identifier id) {
        return id.getNamespace().equals(WizardsAndBeastsMod.MODID);
    }

    @Override
    public MapCodec<? extends BiomeModifier> codec() {
        return TYPE.get();
    }
}
