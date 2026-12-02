package at.koopro.wizardsandbeasts.brew.prep;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

import java.util.HashMap;
import java.util.Map;

/** The loaded {@link PrepRule}s, by item. Server side; reloaded with the datapack. */
@NullMarked
public final class PrepRules {

    public static final String DIRECTORY = "brew_prep";
    private static final Logger LOGGER = LogUtils.getLogger();
    private static volatile Map<Identifier, PrepRule> rules = Map.of();

    private PrepRules() {
    }

    public static @Nullable PrepRule of(Identifier item) {
        return rules.get(item);
    }

    public static Map<Identifier, PrepRule> all() {
        return rules;
    }

    /** For tests and the loader. */
    public static void replace(Map<Identifier, PrepRule> next) {
        rules = Map.copyOf(next);
    }

    public static final class Loader extends SimpleJsonResourceReloadListener<PrepRule> {
        public Loader() {
            super(PrepRule.CODEC, FileToIdConverter.json(DIRECTORY));
        }

        @Override
        protected void apply(Map<Identifier, PrepRule> map, ResourceManager manager, ProfilerFiller profiler) {
            Map<Identifier, PrepRule> next = new HashMap<>();
            for (PrepRule rule : map.values()) {
                if (next.put(rule.item(), rule) != null) {
                    LOGGER.warn("[Brewing] two brew_prep files name {}; the later one wins", rule.item());
                }
            }
            replace(next);
            LOGGER.info("[Brewing] {} preparation rules loaded", next.size());
        }
    }
}
