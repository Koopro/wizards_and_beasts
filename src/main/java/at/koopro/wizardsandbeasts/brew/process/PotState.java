package at.koopro.wizardsandbeasts.brew.process;

import java.util.List;
import java.util.Optional;

/**
 * Where a pot stands, as {@link PotEvaluator} reads it from the pot's events.
 *
 * @param step        the step being worked on (0-based); {@code steps} once every step is done
 * @param steps       how many steps the procedure has
 * @param progress    adds or stirs done in the current step
 * @param waitTicks   for a simmer or maturing step, ticks still to go at the right heat; 0 otherwise
 * @param wantHeat    the heat the current step wants, if it wants one
 * @param accuracy    how well it is going: 100 is the textbook done right, the Prince's way goes above
 * @param princeUsed  steps done the Prince's way
 * @param cue         what the pot looks like now
 * @param doses       bottles it will give
 */
public record PotState(Status status, int step, int steps, int progress, long waitTicks,
                       Optional<HeatLevel> wantHeat, List<Slip> slips, int accuracy, int princeUsed, Cue cue,
                       int doses) {

    public enum Status {
        /** Steps left to do. */
        BREWING,
        /** Every step done; waiting for a bottle. */
        READY,
        /** Judged at the bottle and good. */
        BOTTLED,
        /** Spoiled: pour it away (or Evanesco). */
        RUINED,
        /** The pot itself is gone (Neville, PS8). */
        MELTED;

        public boolean spoiled() {
            return this == RUINED || this == MELTED;
        }
    }

    public PotState {
        slips = List.copyOf(slips);
    }

    /** Accuracy below this at the bottle is a ruined batch however it got there. */
    public static final int RUIN_BELOW = 30;
}
