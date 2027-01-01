package at.koopro.wizardsandbeasts.artefact.portrait;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * What a portrait keeps to itself: who went by, and the word it lets people through for. Saved with the painting and
 * never sent to a client.
 */
@NullMarked
public record PortraitMind(List<Passer> passers, Optional<Watchword> watchword) {

    public static final PortraitMind EMPTY = new PortraitMind(List.of(), Optional.empty());
    public static final int REMEMBERS = 5;

    /** Somebody seen from the wall. {@code told} when it was not this portrait that saw them but one it talked to. */
    public record Passer(UUID who, Component name, long at, boolean told) {
        static final Codec<Passer> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("who").forGetter(Passer::who),
                ComponentSerialization.CODEC.fieldOf("name").forGetter(Passer::name),
                Codec.LONG.fieldOf("at").forGetter(Passer::at),
                Codec.BOOL.optionalFieldOf("told", false).forGetter(Passer::told)).apply(i, Passer::new));
    }

    /** The word, and who set it: only they may change it. */
    public record Watchword(String word, UUID setter) {
        static final Codec<Watchword> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("word").forGetter(Watchword::word),
                UUIDUtil.CODEC.fieldOf("setter").forGetter(Watchword::setter)).apply(i, Watchword::new));

        boolean isSaidIn(String line) {
            return plain(line).equals(plain(word));
        }
    }

    public static final Codec<PortraitMind> CODEC = RecordCodecBuilder.create(i -> i.group(
            Passer.CODEC.listOf().optionalFieldOf("passers", List.of()).forGetter(PortraitMind::passers),
            Watchword.CODEC.optionalFieldOf("watchword").forGetter(PortraitMind::watchword)).apply(i, PortraitMind::new));

    /** A spoken word has neither capitals nor full stops. */
    static String plain(String line) {
        return line.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
    }

    /** The newest sight of each passer, newest first, the oldest forgotten. */
    public PortraitMind seen(Passer passer) {
        List<Passer> next = new ArrayList<>();
        next.add(passer);
        for (Passer old : passers) {
            if (old.who().equals(passer.who())) {
                if (old.at() > passer.at()) {
                    return this;
                }
            } else {
                next.add(old);
            }
        }
        next.sort((a, b) -> Long.compare(b.at(), a.at()));
        return new PortraitMind(List.copyOf(next.subList(0, Math.min(next.size(), REMEMBERS))), watchword);
    }

    public PortraitMind hearing(PortraitMind other) {
        PortraitMind mind = this;
        for (Passer passer : other.passers) {
            mind = mind.seen(new Passer(passer.who(), passer.name(), passer.at(), true));
        }
        return mind;
    }

    public PortraitMind guarding(Optional<Watchword> word) {
        return new PortraitMind(passers, word);
    }
}
