package at.koopro.wizardsandbeasts.azkaban.structure;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jspecify.annotations.NullMarked;

/**
 * Whether this world was made since one-per-world structures may stand near the spawn. A new world is marked while its
 * Overworld loads, before its spawn is sought and so before its first chunk exists; a world without the mark is older,
 * may already hold those structures farther out, and keeps looking for them there.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class NearSpawnWorlds extends SavedData {

    private static final SavedDataType<NearSpawnWorlds> TYPE = new SavedDataType<>(
            WizardsAndBeastsMod.MODID + "_near_spawn",
            NearSpawnWorlds::new,
            RecordCodecBuilder.create(instance -> instance.group(
                    Codec.BOOL.optionalFieldOf("near_spawn", false).forGetter(d -> d.nearSpawn)
            ).apply(instance, NearSpawnWorlds::new)));

    private boolean nearSpawn;

    private NearSpawnWorlds() {}

    private NearSpawnWorlds(boolean nearSpawn) {
        this.nearSpawn = nearSpawn;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
            apply(level, !level.getServer().getWorldData().overworldData().isInitialized());
        }
    }

    /** Marks a new world, and tells every placement which kind of world this is. */
    static void apply(ServerLevel overworld, boolean isNew) {
        NearSpawnWorlds data = overworld.getDataStorage().computeIfAbsent(TYPE);
        if (isNew && !data.nearSpawn) {
            data.nearSpawn = true;
            data.setDirty();
        }
        overworld.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET).forEach(set -> {
            if (set.placement() instanceof OnePerWorldPlacement placement) {
                placement.useNearSpawn(data.nearSpawn);
            }
        });
    }
}
