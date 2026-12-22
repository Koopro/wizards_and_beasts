package at.koopro.wizardsandbeasts.artefact.diary;

import org.jspecify.annotations.NullMarked;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What a line written into the diary is about, as Riddle reads it. Pure: words in, a {@link Reading} out. It knows a
 * few dozen words in English and German, which is enough for him to seem to listen; anything else is
 * {@link Topic#QUESTION} or {@link Topic#OTHER}, and he turns it back on the writer as he did with Ginny.
 */
@NullMarked
public final class DiaryTalk {

    public enum Topic {
        NAME, WHO, CHAMBER, CHAMBER_WHERE, BASILISK, VOLDEMORT, DUMBLEDORE, HAGRID, HARRY, SLYTHERIN, HOGWARTS,
        MUGGLES, DESTROY, YEAR, FEAR, FRIEND, DARK_ARTS, PERSON, GOODBYE, GREETING, QUESTION, OTHER;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        /** Whether he notices being asked the same again. Small talk and a plain question never get tiresome. */
        public boolean remembered() {
            return switch (this) {
                case NAME, PERSON, GOODBYE, GREETING, QUESTION, OTHER -> false;
                default -> true;
            };
        }
    }

    /** @param name the name the line gives: the writer's for {@link Topic#NAME}, somebody's for {@link Topic#PERSON}. */
    public record Reading(Topic topic, String name) {}

    private static final int MAX_NAME = 16;
    private static final String NAME = "(\\p{L}[\\p{L}\\p{N}_'-]{1," + (MAX_NAME - 1) + "})";
    private static final Pattern NAMED = Pattern.compile(
            "(?iu)\\b(?:my name is|my name's|i am called|call me|mein name ist|ich hei(?:ß|ss)e)\\s+" + NAME);
    /** "I am Harry", not "I am tired": only a capital makes it a name. */
    private static final Pattern I_AM = Pattern.compile(
            "(?:^|[\\s,.])(?:[Ii] am|[Ii]'m|[Ii]ch bin)\\s+(\\p{Lu}[\\p{L}\\p{N}_'-]{1," + (MAX_NAME - 1) + "})");

    private static final Set<String> WHERE = Set.of("where", "find", "show", "way", "direction", "entrance", "wo", "finde",
            "finden", "zeig", "weg", "eingang", "wohin");
    private static final Set<String> CHAMBER = Set.of("chamber", "kammer");
    private static final Set<String> YOU = Set.of("you", "your", "du", "dein", "deine");
    private static final Set<String> WHO = Set.of("who", "wer", "name");
    private static final Set<String> CREATURE = Set.of("basilisk", "monster", "snake", "serpent", "beast", "schlange",
            "ungeheuer", "parseltongue", "parsel", "petrified", "versteinert");
    private static final Set<String> DESTROY = Set.of("destroy", "burn", "fang", "horcrux", "fire", "zerstören",
            "verbrennen", "horkrux", "feuer", "giftzahn");
    private static final Set<String> MUGGLES = Set.of("muggle", "muggles", "muggleborn", "blood", "blut", "reinblut",
            "pureblood", "parents", "family", "father", "mother", "eltern", "vater", "mutter", "familie");
    private static final Set<String> FEAR = Set.of("afraid", "scared", "fear", "help", "alone", "lonely", "sad", "tired",
            "worried", "angst", "hilfe", "allein", "einsam", "traurig", "müde");
    private static final Set<String> FRIEND = Set.of("friend", "friends", "trust", "secret", "freund", "freunde",
            "vertrauen", "geheimnis");
    private static final Set<String> DARK = Set.of("curse", "curses", "spell", "spells", "power", "teach", "learn",
            "dark", "magic", "imperius", "cruciatus", "fluch", "zauber", "macht", "lernen", "magie", "dunkle");
    private static final Set<String> BYE = Set.of("bye", "goodbye", "farewell", "leave", "stop", "tschüss", "ciao");
    private static final Set<String> HELLO = Set.of("hello", "hi", "hey", "hallo", "greetings", "servus", "anyone");

    private DiaryTalk() {}

    /**
     * Reads a line.
     *
     * @param last   what the line before was about, so "Where is it?" after the Chamber is about the Chamber.
     * @param people names of others he may hear mentioned.
     */
    public static Reading read(String text, Topic last, Collection<String> people) {
        Matcher named = NAMED.matcher(text);
        if (named.find()) {
            return new Reading(Topic.NAME, capital(named.group(1)));
        }
        List<String> words = List.of(text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}_]+"));
        boolean where = any(words, WHERE);
        boolean chamberLast = last == Topic.CHAMBER || last == Topic.CHAMBER_WHERE;
        if (any(words, CHAMBER)) {
            return of(where ? Topic.CHAMBER_WHERE : Topic.CHAMBER);
        }
        if (any(words, CREATURE)) {
            return of(Topic.BASILISK);
        }
        if (words.contains("voldemort") || words.contains("lord")) {
            return of(Topic.VOLDEMORT);
        }
        if (words.contains("dumbledore")) {
            return of(Topic.DUMBLEDORE);
        }
        if (words.contains("hagrid")) {
            return of(Topic.HAGRID);
        }
        Matcher iAm = I_AM.matcher(text);
        if (iAm.find() && !iAm.group(1).equals("I")) {
            return new Reading(Topic.NAME, iAm.group(1));
        }
        if (words.contains("potter") || words.contains("harry")) {
            return of(Topic.HARRY);
        }
        for (String person : people) {
            if (words.contains(person.toLowerCase(Locale.ROOT))) {
                return new Reading(Topic.PERSON, person);
            }
        }
        if (any(words, DESTROY)) {
            return of(Topic.DESTROY);
        }
        if (words.contains("slytherin") || words.contains("salazar")) {
            return of(Topic.SLYTHERIN);
        }
        if (words.contains("hogwarts") || words.contains("school") || words.contains("schule")) {
            return of(Topic.HOGWARTS);
        }
        if (any(words, MUGGLES)) {
            return of(Topic.MUGGLES);
        }
        if (words.contains("1943") || words.contains("year") || words.contains("jahr") || words.contains("fifty")) {
            return of(Topic.YEAR);
        }
        if (any(words, WHO) && any(words, YOU)) {
            return of(Topic.WHO);
        }
        if (where && chamberLast) {
            return of(Topic.CHAMBER_WHERE);
        }
        if (any(words, FEAR)) {
            return of(Topic.FEAR);
        }
        if (any(words, FRIEND)) {
            return of(Topic.FRIEND);
        }
        if (any(words, DARK)) {
            return of(Topic.DARK_ARTS);
        }
        if (any(words, BYE)) {
            return of(Topic.GOODBYE);
        }
        if (any(words, HELLO)) {
            return of(Topic.GREETING);
        }
        return of(text.strip().endsWith("?") ? Topic.QUESTION : Topic.OTHER);
    }

    private static Reading of(Topic topic) {
        return new Reading(topic, "");
    }

    private static boolean any(List<String> words, Set<String> wanted) {
        return words.stream().anyMatch(wanted::contains);
    }

    private static String capital(String name) {
        return Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }

    /** The eighth of the compass from here to there: n, ne, e, se, s, sw, w, nw. */
    static String compass(double dx, double dz) {
        String[] points = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};
        double turn = Math.toDegrees(Math.atan2(dx, -dz));
        return points[Math.floorMod((int) Math.round(turn / 45.0), 8)];
    }
}
