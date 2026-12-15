package at.koopro.wizardsandbeasts.brew.process;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The live potion procedures: what the datapacks define ({@code brew_procedures/}), with the administrator's
 * overrides on top ({@code brew.tuning.BrewTuning} re-registers them). Every reader — the cauldron, recipe
 * knowledge, loot, the admin pages, the client sync, JEI — reads this. Ids are the old recipe ids
 * ({@code wizards_and_beasts:draught_of_peace}), so a player's known recipes carry over.
 */
public final class BrewProcedures {

    public static final String DIRECTORY = "brew_procedures";
    private static final Logger LOGGER = LogUtils.getLogger();
    private static volatile Map<String, BrewProcedure> live = Map.of();

    private BrewProcedures() {
    }

    public static @Nullable BrewProcedure byId(String id) {
        return live.get(id);
    }

    public static Collection<BrewProcedure> all() {
        return live.values();
    }

    /** The procedures that make {@code brewId}, in load order. */
    public static List<BrewProcedure> making(String brewId) {
        List<BrewProcedure> out = new ArrayList<>();
        for (BrewProcedure p : live.values()) if (p.brew().equals(brewId)) out.add(p);
        return out;
    }

    /** Replaces the live set; the tuning overlay's one writer. */
    public static void replaceAll(Collection<BrewProcedure> next) {
        Map<String, BrewProcedure> map = new LinkedHashMap<>();
        for (BrewProcedure p : next) map.put(p.id(), p);
        live = Map.copyOf(map);
    }

    /** Loads the authored procedures and hands them to the tuning overlay, which publishes the live set. */
    public static final class Loader extends SimpleJsonResourceReloadListener<BrewProcedure> {
        public Loader() {
            super(BrewProcedure.CODEC, FileToIdConverter.json(DIRECTORY));
        }

        @Override
        protected void apply(Map<Identifier, BrewProcedure> map, ResourceManager manager, ProfilerFiller profiler) {
            if (map.size() > BrewProcedure.MAX_RECIPES) {
                throw new IllegalStateException("Too many brew_procedures (" + map.size()
                        + "), maximum " + BrewProcedure.MAX_RECIPES);
            }
            List<BrewProcedure> loaded = new ArrayList<>();
            map.forEach((id, p) -> loaded.add(p.withId(id.toString())));
            loaded.sort(java.util.Comparator.comparing(BrewProcedure::id));
            at.koopro.wizardsandbeasts.brew.tuning.BrewTuning.acceptAuthoredProcedures(loaded);
            LOGGER.info("[Brewing] {} brewing procedures loaded", loaded.size());
        }
    }
}
