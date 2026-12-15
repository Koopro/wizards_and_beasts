package at.koopro.wizardsandbeasts.wand.registry;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.TagsUpdatedEvent;

import java.util.HashMap;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;

@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class WandDatapackRegistries {
    public static final ResourceKey<Registry<WandWoodDefinition>> WAND_WOOD_REGISTRY =
            ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "wand_woods"));
    public static final ResourceKey<Registry<WandCoreDefinition>> WAND_CORE_REGISTRY =
            ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "wand_cores"));

    private WandDatapackRegistries() {
    }

    /** Warn once when tags bind, never in the per-tick carving path. */
    @SubscribeEvent
    public static void validateCarvingTags(TagsUpdatedEvent event) {
        var provider = event.getLookupProvider();
        var woods = provider.lookup(WAND_WOOD_REGISTRY);
        var blocks = provider.lookup(Registries.BLOCK);
        if (woods.isEmpty() || blocks.isEmpty()) return;
        var owners = new HashMap<Identifier, Identifier>();
        woods.get().listElements().sorted(java.util.Comparator.comparing(h -> h.key().identifier())).forEach(wood -> {
            Identifier id = wood.key().identifier();
            wood.value().carvingBlockTag().flatMap(tag -> blocks.get().get(tag)).ifPresent(members -> {
                for (var block : members) {
                    var key = block.unwrapKey().orElseThrow().identifier();
                    var earlier = owners.putIfAbsent(key, id);
                    if (earlier != null && !earlier.equals(id)) {
                        LogUtils.getLogger().warn("Carving block {} maps to {} and {}. Using {}", key, earlier, id, earlier);
                    }
                }
            });
        });
    }

    public static void registerDatapackRegistries(DataPackRegistryEvent.NewRegistry event) {
        event.dataPackRegistry(WAND_WOOD_REGISTRY, WandWoodDefinition.CODEC, WandWoodDefinition.CODEC);
        event.dataPackRegistry(WAND_CORE_REGISTRY, WandCoreDefinition.CODEC, WandCoreDefinition.CODEC);
    }
}
