package at.koopro.wizardsandbeasts.journey;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Where a wizard could turn once the first steps are behind them. Leads are not steps: they have no order, pay nothing,
 * and none has to be followed. A lead is open while it is of use to this player and gone when it is not: all that
 * is stored is which ones somebody has told the player ({@link PathRecord#heard}). The rules are pure; the server gathers the {@link Facts}.
 */
@NullMarked
public enum Lead {
    /** An examination not sat yet: the way to N.E.W.T. classes and to a career. */
    EXAMS,
    /** Grades good enough for a career, and none chosen. */
    CAREER,
    /** A spell the player could learn now, or is one practised spell away from, and the book it is in. */
    SPELL,
    /** Hogsmeade, which lies far from where anyone starts. */
    VILLAGE;

    /** Open at once at most: a few ways to go, not a list of chores. */
    public static final int MAX_OPEN = 3;

    /**
     * What the rules ask about a player.
     *
     * @param begun      past the first steps: a spell of their own, or the whole path for a heritage without a wand
     * @param examsOn    examinations are switched on
     * @param examTaken  has sat the O.W.L.s at least once
     * @param careerOpen may choose a career now
     * @param spell      there is a next spell to name ({@link NextSpell})
     * @param villageOn  Hogsmeade exists in this world
     * @param villageMet has been there
     */
    public record Facts(boolean begun, boolean examsOn, boolean examTaken, boolean careerOpen, boolean spell,
                        boolean villageOn, boolean villageMet) {}

    /** What a save and the client call it; also the end of its lang keys. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static @Nullable Lead byId(String id) {
        for (Lead lead : values()) {
            if (lead.id().equals(id)) {
                return lead;
            }
        }
        return null;
    }

    /** Which of the open leads is told now: one not heard yet, or else the one after {@code last}. Null without any. */
    public static @Nullable Lead tell(List<Lead> open, Set<String> heard, @Nullable Lead last) {
        for (Lead lead : open) {
            if (!heard.contains(lead.id())) {
                return lead;
            }
        }
        return open.isEmpty() ? null : open.get((open.indexOf(last) + 1) % open.size());
    }

    /** The leads open to this player, at most {@link #MAX_OPEN}, in the order they are told. */
    public static List<Lead> open(Facts facts) {
        List<Lead> out = new ArrayList<>(MAX_OPEN);
        if (!facts.begun()) {
            return out;
        }
        if (facts.examsOn() && facts.careerOpen()) {
            out.add(CAREER);
        } else if (facts.examsOn() && !facts.examTaken()) {
            out.add(EXAMS);
        }
        if (facts.spell()) {
            out.add(SPELL);
        }
        if (facts.villageOn() && !facts.villageMet()) {
            out.add(VILLAGE);
        }
        return out;
    }
}
