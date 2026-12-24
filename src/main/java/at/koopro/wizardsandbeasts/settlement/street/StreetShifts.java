package at.koopro.wizardsandbeasts.settlement.street;

import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Who is in a shopping street when, as rules. About half of a shift are people with something about them, the rest are
 * passers-by; nobody comes twice, and nobody at an hour that is not theirs.
 */
@NullMarked
public final class StreetShifts {

    public static final String LITTLE_BROTHER = "street_little_brother";

    /**
     * Somebody who may come.
     *
     * @param role   the role's id, without its namespace
     * @param common nobody in particular: one of the passers-by
     * @param stands keeps a place to be found at; anybody else strolls
     * @param hours  where they come, and when
     */
    public record Somebody(String role, boolean common, boolean stands, Map<Street, Street.Hours> hours) {
        boolean comes(Street street, boolean night) {
            return hours.containsKey(street) && hours.get(street).at(night);
        }
    }

    /**
     * Somebody who came.
     *
     * @param place the number of their place in {@link Street#places}, {@link #STROLLS} or {@link #AT_THE_WINDOW}
     */
    public record Visitor(String role, int place) {}

    public static final int STROLLS = -1;
    public static final int AT_THE_WINDOW = -2;

    private StreetShifts() {}

    /**
     * A shift of {@code street}, the ones who stay in the rain first.
     *
     * @param elsewhere people with something about them who are in another street now, and cannot be in this one too
     */
    public static List<Visitor> draw(long seed, long index, Street street, Collection<Somebody> everybody,
                                     Set<String> elsewhere) {
        Random random = Shifts.random(seed, index, 10 + street.ordinal());
        boolean night = Shifts.night(index);
        List<Somebody> known = new ArrayList<>();
        List<Somebody> common = new ArrayList<>();
        everybody.stream().sorted(Comparator.comparing(Somebody::role)).filter(one -> one.comes(street, night))
                .filter(one -> !elsewhere.contains(one.role())).forEach(one -> (one.common() ? common : known).add(one));
        Collections.shuffle(known, random);
        Collections.shuffle(common, random);
        List<Integer> places = new ArrayList<>();
        for (int i = 0; i < street.places().size(); i++) {
            places.add(i);
        }
        Collections.shuffle(places, random);
        int crowd = street.crowd(night);
        // Of an odd number the one in the middle may be either.
        int wanted = Math.min(known.size(), crowd / 2 + (crowd % 2 == 1 ? random.nextInt(2) : 0));
        List<Visitor> visitors = new ArrayList<>();
        for (int i = 0; visitors.size() < crowd && (i < wanted || i < common.size()); i++) {
            if (i < wanted) {
                Somebody one = known.get(i);
                visitors.add(new Visitor(one.role(), one.role().equals(LITTLE_BROTHER) ? AT_THE_WINDOW
                        : one.stands() ? places.removeFirst() : STROLLS));
            }
            if (i < common.size() && visitors.size() < crowd && visitors.size() - Math.min(i + 1, wanted) < crowd - wanted) {
                visitors.add(new Visitor(common.get(i).role(), STROLLS));
            }
        }
        return List.copyOf(visitors);
    }

    /** How many of {@code crowd} stay out in this weather. */
    public static int outside(int crowd, boolean rain) {
        return rain ? (crowd + 1) / 2 : crowd;
    }
}
