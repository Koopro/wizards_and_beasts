package at.koopro.wizardsandbeasts.travel.knightbus;

import org.jspecify.annotations.NullMarked;

/** What the conductor asks (PoA ch. 3): eleven Sickles, thirteen with hot chocolate, fifteen with a bed made up. */
@NullMarked
public enum BusFare {

    SEAT(11),
    CHOCOLATE(13),
    BED(15);

    private static final int KNUTS_A_SICKLE = 29;

    private final int sickles;

    BusFare(int sickles) {
        this.sickles = sickles;
    }

    public int sickles() {
        return sickles;
    }

    public long knuts() {
        return (long) sickles * KNUTS_A_SICKLE;
    }

    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    /** The next one on the card; after the dearest the first again. */
    public BusFare next() {
        return values()[(ordinal() + 1) % values().length];
    }
}
