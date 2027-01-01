package at.koopro.wizardsandbeasts.journey;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.jspecify.annotations.NullMarked;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The only thing the Apprentice's Path stores: which steps are done, which of those still owe their reward, and
 * whether the player walks the path at all. Everything else is read from the systems that own it. A step stays done
 * once recorded, even if its fact later stops holding (the wand lost, the heritage reassigned).
 *
 * <p>Paying is two writes around the hand-over: a step is recorded done <em>and owed</em>, the reward is handed over,
 * then the debt is struck. A reward that throws half-way stays owed and is paid at the next login; a step is never
 * owed twice, so nothing is paid twice.
 *
 * <p>Ids rather than {@link PathStep} values, so a save that holds a step this build no longer has still loads,
 * and keeps it.
 *
 * @param guided false for a player who switched the path off ({@code /wandb player path off}): no hints, no rewards,
 *               and nothing is noticed until it is switched back on. Game-test mock players start unguided, so a
 *               scenario about something else is never paid by the path
 * @param heard   ids of the {@link Lead}s somebody has told this player about, which the planner keeps while they are of use
 */
@NullMarked
public record PathRecord(Set<String> done, Set<String> owed, boolean guided, Set<String> heard) {

    public static final PathRecord EMPTY = new PathRecord(Set.of(), Set.of(), true, Set.of());

    public static final Codec<PathRecord> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.listOf().fieldOf("done").forGetter(record -> List.copyOf(record.done())),
            Codec.STRING.listOf().optionalFieldOf("owed", List.of()).forGetter(record -> List.copyOf(record.owed())),
            Codec.BOOL.optionalFieldOf("guided", true).forGetter(PathRecord::guided),
            Codec.STRING.listOf().optionalFieldOf("heard", List.of()).forGetter(record -> List.copyOf(record.heard()))
    ).apply(instance, (done, owed, guided, heard) ->
            new PathRecord(new LinkedHashSet<>(done), new LinkedHashSet<>(owed), guided, new LinkedHashSet<>(heard))));

    public PathRecord {
        done = Set.copyOf(done);
        owed = Set.copyOf(owed);
        heard = Set.copyOf(heard);
    }

    public boolean heard(Lead lead) {
        return heard.contains(lead.id());
    }

    /** As it is, with {@code lead} told. */
    public PathRecord hearing(Lead lead) {
        return noting(lead.id());
    }

    /** As it is, with {@code note} kept beside the leads heard: a lead's id, or something handed over with one. */
    public PathRecord noting(String note) {
        if (heard.contains(note)) {
            return this;
        }
        Set<String> next = new LinkedHashSet<>(heard);
        next.add(note);
        return new PathRecord(done, owed, guided, next);
    }

    public boolean has(PathStep step) {
        return done.contains(step.id());
    }

    public boolean owes(PathStep step) {
        return owed.contains(step.id());
    }

    /** Recorded done with nothing owed: a step reconciled from an old save, or one switched off. */
    public PathRecord with(PathStep step) {
        if (has(step)) {
            return this;
        }
        Set<String> next = new LinkedHashSet<>(done);
        next.add(step.id());
        return new PathRecord(next, owed, guided, heard);
    }

    /** Recorded done and owed its reward. A step already done is left as it is, so it can never be owed twice. */
    public PathRecord earned(PathStep step) {
        if (has(step)) {
            return this;
        }
        Set<String> nextDone = new LinkedHashSet<>(done);
        nextDone.add(step.id());
        Set<String> nextOwed = new LinkedHashSet<>(owed);
        nextOwed.add(step.id());
        return new PathRecord(nextDone, nextOwed, guided, heard);
    }

    /** The reward handed over: the debt is struck, the step stays done. */
    public PathRecord paid(PathStep step) {
        if (!owes(step)) {
            return this;
        }
        Set<String> next = new LinkedHashSet<>(owed);
        next.remove(step.id());
        return new PathRecord(done, next, guided, heard);
    }

    public PathRecord guided(boolean on) {
        return new PathRecord(done, owed, on, heard);
    }
}
