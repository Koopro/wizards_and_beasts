package at.koopro.wizardsandbeasts.world.story;

import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Map;

/** The loaded {@link OldTrace}s by file id. */
@NullMarked
public final class OldTraces {

    public static final String DIRECTORY = "old_traces";
    private static volatile Map<Identifier, OldTrace> traces = Map.of();

    private OldTraces() {}

    public static @Nullable OldTrace get(String id) {
        Identifier key = Identifier.tryParse(id);
        return key == null ? null : traces.get(key);
    }

    public static final class Loader extends SimpleJsonResourceReloadListener<OldTrace> {

        public Loader() {
            super(OldTrace.CODEC, FileToIdConverter.json(DIRECTORY));
        }

        @Override
        protected void apply(Map<Identifier, OldTrace> entries, ResourceManager resources, ProfilerFiller profiler) {
            traces = Map.copyOf(entries);
        }
    }
}
