package at.koopro.wizardsandbeasts.entity.wizard;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Every loaded {@code wizard_npcs} file. Server side: the client gets the id, the face and the worn stacks. */
@NullMarked
public final class WizardNpcTypes {

    public static final String DIRECTORY = "wizard_npcs";
    /** Faces anybody may have: {@code textures/entity/wizard/face_00.png} up to one below this. */
    public static final int COMMON_FACES = 28;

    private static final Logger LOGGER = LogUtils.getLogger();
    private static volatile Map<Identifier, WizardNpcType> types = Map.of();

    private WizardNpcTypes() {}

    public static Map<Identifier, WizardNpcType> all() {
        return types;
    }

    public static @Nullable WizardNpcType get(String id) {
        Identifier parsed = Identifier.tryParse(id);
        return parsed == null ? null : types.get(parsed);
    }

    public static void replaceAll(Map<Identifier, WizardNpcType> loaded) {
        types = Map.copyOf(loaded);
    }

    /** A weighted draw among one side's kinds sent at {@code wanted} or below; null when none is loaded. */
    public static @Nullable Identifier draw(RandomSource random, WizardNpcType.Side side, int wanted) {
        List<Map.Entry<Identifier, WizardNpcType>> open = new ArrayList<>();
        int total = 0;
        for (Map.Entry<Identifier, WizardNpcType> entry : types.entrySet()) {
            WizardNpcType type = entry.getValue();
            if (type.side() == side && type.weight() > 0 && type.minWanted() <= wanted) {
                open.add(entry);
                total += type.weight();
            }
        }
        if (total <= 0) {
            return null;
        }
        // Sorted so the draw is stable for a given random value, whatever order the map iterates in.
        open.sort(Map.Entry.comparingByKey());
        int roll = random.nextInt(total);
        for (Map.Entry<Identifier, WizardNpcType> entry : open) {
            roll -= entry.getValue().weight();
            if (roll < 0) {
                return entry.getKey();
            }
        }
        return open.getLast().getKey();
    }

    /** One of the kind's own faces, or one from the common pool. */
    public static String drawFace(RandomSource random, WizardNpcType type) {
        return type.faces().isEmpty()
                ? String.format(java.util.Locale.ROOT, "face_%02d", random.nextInt(COMMON_FACES))
                : type.faces().get(random.nextInt(type.faces().size()));
    }

    /** Loads {@code wizard_npcs/}. Wired from the mod's server reload listeners. */
    public static final class Loader extends SimpleJsonResourceReloadListener<WizardNpcType> {

        public Loader() {
            super(WizardNpcType.CODEC, FileToIdConverter.json(DIRECTORY));
        }

        @Override
        protected void apply(Map<Identifier, WizardNpcType> entries, ResourceManager resourceManager,
                             ProfilerFiller profiler) {
            replaceAll(entries);
            LOGGER.info("[W&B] Loaded {} kinds of duelling wizard.", entries.size());
        }
    }
}
