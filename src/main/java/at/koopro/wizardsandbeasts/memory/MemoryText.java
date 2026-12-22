package at.koopro.wizardsandbeasts.memory;

import net.minecraft.network.chat.Component;

/** The words for a memory: what it is called, what one sees in it, when it was. */
public final class MemoryText {

    private static final String BASE = "memory.wizards_and_beasts.";
    private static final long DAY = 24000L;

    private MemoryText() {}

    /** What the memory is called ("The wand chose you"). */
    public static Component name(MemoryEntry memory) {
        return Component.translatableWithFallback(BASE + "name." + memory.kind(), plain(memory.source()), about(memory));
    }

    /** What the basin shows of it. */
    public static Component scene(MemoryEntry memory) {
        return Component.translatableWithFallback(BASE + "scene." + memory.kind(),
                Component.translatable(BASE + "scene.unknown").getString(), about(memory));
    }

    /** "day 3, evening", or that nobody wrote it down. */
    public static Component when(MemoryEntry memory) {
        if (memory.dayTime() < 0) {
            return Component.translatable(BASE + "when.unknown");
        }
        return Component.translatable(BASE + "when", memory.dayTime() / DAY + 1,
                Component.translatable(BASE + "when." + partOfDay(memory.dayTime())));
    }

    /** The part of the day a day-clock reading falls in. */
    static String partOfDay(long dayTime) {
        long t = Math.floorMod(dayTime, DAY);
        if (t < 5000) {
            return "morning";
        }
        if (t < 7000) {
            return "noon";
        }
        if (t < 11000) {
            return "afternoon";
        }
        return t < 14000 ? "evening" : t < 22500 ? "night" : "morning";
    }

    /** Who the memory is about: a given name, or the creature its source names. */
    private static Component about(MemoryEntry memory) {
        if (!memory.subject().isEmpty()) {
            return Component.literal(memory.subject());
        }
        int colon = memory.source().indexOf(':');
        if (colon < 0) {
            return Component.empty();
        }
        String id = memory.source().substring(colon + 1);
        return Component.translatableWithFallback("entity." + id.replace(':', '.'), plain(id));
    }

    private static String plain(String id) {
        String path = id.substring(id.lastIndexOf(':') + 1).replace('_', ' ').replace('.', ' ').trim();
        return path.isEmpty() ? "?" : Character.toUpperCase(path.charAt(0)) + path.substring(1);
    }
}
