package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.world.kindred.KindredBiomes;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.FeatureSorter;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.neoforged.neoforge.common.world.ModifiableBiomeInfo;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.check;

/** What the mod owes to the other mods in a pack: that it finds its place in their worlds, and says what its things are. */
public final class ModCompatTests {

    private ModCompatTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.add("compat_foreign_biome_gets_its_kins_beasts",
                "compat: a biome from another mod that counts as a swamp gets the beasts and plants of a swamp, each once",
                ModCompatTests::foreignBiomeIsSettled);
        tests.add("compat_known_biomes_are_left_alone",
                "compat: no vanilla biome and none of the mod's own is anybody's kin, so worlds without other mods stay as they were",
                ModCompatTests::knownBiomesAreLeftAlone);
        tests.add("compat_kin_agree_on_the_order_of_features",
                "compat: whatever a foreign biome is kin to, it names the mod's plants in the order vanilla's biomes do",
                ModCompatTests::kinKeepTheOrder);
    }

    private static KindredBiomes table(GameTestHelper helper) {
        var key = ResourceKey.create(NeoForgeRegistries.Keys.BIOME_MODIFIERS,
                Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "kindred_biomes"));
        return (KindredBiomes) helper.getLevel().registryAccess()
                .lookupOrThrow(NeoForgeRegistries.Keys.BIOME_MODIFIERS).getOrThrow(key).value();
    }

    /** A biome with nothing in it, after it has been given the share of {@code kin}. */
    private static ModifiableBiomeInfo.BiomeInfo settled(RegistryAccess registries, List<Holder<Biome>> kin) {
        var plain = registries.lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.THE_VOID).value()
                .modifiableBiomeInfo().getOriginalBiomeInfo();
        var builder = ModifiableBiomeInfo.BiomeInfo.Builder.copyOf(new ModifiableBiomeInfo.BiomeInfo(
                plain.climateSettings(), plain.effects(), BiomeGenerationSettings.EMPTY, MobSpawnSettings.EMPTY));
        KindredBiomes.share(kin, home -> false, registries, builder);
        return builder.build();
    }

    private static List<String> beasts(MobSpawnSettings settings) {
        List<String> out = new ArrayList<>();
        for (MobCategory category : MobCategory.values()) {
            settings.getMobs(category).unwrap().forEach(entry -> {
                Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(entry.value().type());
                if (id.getNamespace().equals(WizardsAndBeastsMod.MODID)) {
                    out.add(id.getPath() + " " + entry.weight());
                }
            });
        }
        return out.stream().sorted().toList();
    }

    private static List<String> plants(BiomeGenerationSettings settings) {
        return settings.features().stream().flatMap(step -> step.stream()).map(Holder::getRegisteredName)
                .filter(name -> name.startsWith(WizardsAndBeastsMod.MODID)).toList();
    }

    private static void foreignBiomeIsSettled(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        var biomes = registries.lookupOrThrow(Registries.BIOME);
        Holder<Biome> swamp = biomes.getOrThrow(Biomes.SWAMP);
        var marsh = settled(registries, List.of(swamp));
        List<String> expected = beasts(swamp.value().getMobSettings());
        check(helper, expected.size() > 5, () -> "the swamp itself has only " + expected);
        check(helper, beasts(marsh.mobSpawnSettings()).equals(expected),
                () -> "a marsh gets " + beasts(marsh.mobSpawnSettings()) + " and not " + expected);
        check(helper, plants(marsh.generationSettings()).equals(plants(swamp.value().getGenerationSettings())),
                () -> "a marsh grows " + plants(marsh.generationSettings()));

        var both = settled(registries, List.of(swamp, biomes.getOrThrow(Biomes.RIVER)));
        List<String> kinds = beasts(both.mobSpawnSettings());
        check(helper, new TreeSet<>(kinds).size() == kinds.size(), () -> "named twice: " + kinds);
        helper.succeed();
    }

    private static void knownBiomesAreLeftAlone(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        var biomes = registries.lookupOrThrow(Registries.BIOME);
        KindredBiomes table = table(helper);
        Set<String> problems = new TreeSet<>();
        table.likenesses().forEach((tag, standIn) -> {
            if (biomes.get(tag).isEmpty()) {
                problems.add("no tag " + tag.location());
            }
            if (biomes.get(standIn).isEmpty()) {
                problems.add("no biome " + standIn.identifier());
            }
        });
        TagKey<Biome> named = TagKey.create(Registries.BIOME,
                Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "kin/named"));
        biomes.listElements().filter(biome -> !KindredBiomes.isForeign(biome)).forEach(biome -> {
            if (!biome.is(named)) {
                problems.add(biome.getRegisteredName() + " is missing from kin/named");
            }
            if (!table.kinOf(biome, registries).isEmpty()) {
                problems.add(biome.getRegisteredName() + " counts as foreign");
            }
        });
        check(helper, problems.isEmpty(), () -> String.join("; ", problems));
        helper.succeed();
    }

    private static void kinKeepTheOrder(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        var biomes = registries.lookupOrThrow(Registries.BIOME);
        List<Holder<Biome>> standIns = table(helper).likenesses().values().stream().distinct()
                .<Holder<Biome>>map(biomes::getOrThrow).toList();
        List<BiomeGenerationSettings> all = new ArrayList<>();
        biomes.listElements().forEach(biome -> all.add(biome.value().getGenerationSettings()));
        for (Holder<Biome> one : standIns) {
            for (Holder<Biome> other : standIns) {
                all.add(settled(registries, List.of(one, other)).generationSettings());
            }
        }
        try {
            FeatureSorter.buildFeaturesPerStep(all, BiomeGenerationSettings::features, true);
        } catch (IllegalStateException cycle) {
            check(helper, false, cycle::getMessage);
        }
        helper.succeed();
    }
}
