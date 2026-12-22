package at.koopro.wizardsandbeasts.artefact.diary;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * What the diary remembers of whoever is writing in it, kept on the diary itself. It is one person's: another hand
 * starts from nothing.
 *
 * @param topics ids of what they have asked about ({@link DiaryTalk.Topic#remembered}).
 * @param lines  how many lines they have written, which also keeps him from saying the same thing twice running.
 */
@NullMarked
public record DiaryMemory(Optional<UUID> writer, String name, List<String> topics, DiaryTalk.Topic last, int lines) {

    public static final DiaryMemory NOBODY = new DiaryMemory(Optional.empty(), "", List.of(), DiaryTalk.Topic.OTHER, 0);

    private static final Codec<DiaryTalk.Topic> TOPIC = Codec.STRING.xmap(DiaryMemory::topic, DiaryTalk.Topic::id);

    public static final Codec<DiaryMemory> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            net.minecraft.core.UUIDUtil.CODEC.optionalFieldOf("writer").forGetter(DiaryMemory::writer),
            Codec.STRING.optionalFieldOf("name", "").forGetter(DiaryMemory::name),
            Codec.STRING.listOf().optionalFieldOf("topics", List.of()).forGetter(DiaryMemory::topics),
            TOPIC.optionalFieldOf("last", DiaryTalk.Topic.OTHER).forGetter(DiaryMemory::last),
            Codec.INT.optionalFieldOf("lines", 0).forGetter(DiaryMemory::lines)
    ).apply(instance, DiaryMemory::new));

    public DiaryMemory {
        topics = List.copyOf(topics);
    }

    private static DiaryTalk.Topic topic(String id) {
        for (DiaryTalk.Topic topic : DiaryTalk.Topic.values()) {
            if (topic.id().equals(id)) {
                return topic;
            }
        }
        return DiaryTalk.Topic.OTHER;
    }

    /** This memory if it is {@code who}'s, else a blank one of theirs. */
    public DiaryMemory of(UUID who) {
        return writer.filter(who::equals).isPresent() ? this
                : new DiaryMemory(Optional.of(who), "", List.of(), DiaryTalk.Topic.OTHER, 0);
    }

    public boolean knows(DiaryTalk.Topic topic) {
        return topics.contains(topic.id());
    }

    /** After one more line, answered as {@code reading}; {@code told} is whether he really answered it. */
    public DiaryMemory after(DiaryTalk.Reading reading, boolean told) {
        List<String> next = new ArrayList<>(topics);
        if (told && reading.topic().remembered() && !knows(reading.topic())) {
            next.add(reading.topic().id());
        }
        return new DiaryMemory(writer, reading.topic() == DiaryTalk.Topic.NAME ? reading.name() : name, next,
                reading.topic(), lines + 1);
    }
}
