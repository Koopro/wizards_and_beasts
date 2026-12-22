package at.koopro.wizardsandbeasts.memory;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.List;

/**
 * One memory.
 *
 * @param source    what made it: a bare id ({@code sleep}) or an id with a subject ({@code bestiary:ns:entry}).
 * @param place     translation key of where it happened; empty for a memory older than this field.
 * @param dayTime   the world's day clock at that moment, or -1 when it was not written down.
 * @param witnesses names of the other players who were near.
 * @param subject   the name of who it is about, where the source alone cannot say it (a lost companion).
 * @param inBasin   left in the Pensieve: it can still be looked at and weighs on nobody.
 * @param from      whose memory it was, for one poured in from a friend's vial; empty for your own.
 */
public record MemoryEntry(MemoryType type, float intensity, String source, long createdGameTime, String place,
                          long dayTime, List<String> witnesses, String subject, boolean inBasin, String from) {

    public static final long UNKNOWN_TIME = -1L;

    public static final Codec<MemoryEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            MemoryType.CODEC.fieldOf("type").forGetter(MemoryEntry::type),
            Codec.FLOAT.fieldOf("intensity").forGetter(MemoryEntry::intensity),
            Codec.STRING.fieldOf("source").forGetter(MemoryEntry::source),
            Codec.LONG.fieldOf("createdGameTime").forGetter(MemoryEntry::createdGameTime),
            Codec.STRING.optionalFieldOf("place", "").forGetter(MemoryEntry::place),
            Codec.LONG.optionalFieldOf("dayTime", UNKNOWN_TIME).forGetter(MemoryEntry::dayTime),
            Codec.STRING.listOf().optionalFieldOf("witnesses", List.of()).forGetter(MemoryEntry::witnesses),
            Codec.STRING.optionalFieldOf("subject", "").forGetter(MemoryEntry::subject),
            Codec.BOOL.optionalFieldOf("inBasin", false).forGetter(MemoryEntry::inBasin),
            Codec.STRING.optionalFieldOf("from", "").forGetter(MemoryEntry::from)
    ).apply(instance, MemoryEntry::new));

    public MemoryEntry {
        witnesses = List.copyOf(witnesses);
    }

    /** A memory of which nothing but the feeling is known. */
    public MemoryEntry(MemoryType type, float intensity, String source, long createdGameTime) {
        this(type, intensity, source, createdGameTime, "", UNKNOWN_TIME, List.of(), "", false, "");
    }

    /** What tells this memory from every other one of the same wizard. */
    public String key() {
        return source + "@" + createdGameTime + "@" + from;
    }

    /** A friend's memory, poured in from a vial. */
    public boolean borrowed() {
        return !from.isEmpty();
    }

    /** Whether the Patronus feels it: your own, and still in your head. */
    public boolean weighs() {
        return !inBasin && from.isEmpty();
    }

    public MemoryEntry withInBasin(boolean left) {
        return new MemoryEntry(type, intensity, source, createdGameTime, place, dayTime, witnesses, subject, left, from);
    }

    /** The copy a vial carries. One that was already a friend's stays that friend's. */
    public MemoryEntry inVial(String owner) {
        return new MemoryEntry(type, intensity, source, createdGameTime, place, dayTime, witnesses, subject, false,
                from.isEmpty() ? owner : from);
    }

    /** The source without its subject and band: {@code dementor_chill} for {@code dementor_chill_2}. */
    public String kind() {
        int colon = source.indexOf(':');
        String kind = colon >= 0 ? source.substring(0, colon) : source;
        return kind.replaceFirst("_\\d+$", "");
    }
}
