package at.koopro.wizardsandbeasts.client.gui.config;

import org.jspecify.annotations.NullMarked;

/**
 * Where a setting's value sits on its dial. The value the mod ships with is the middle of the groove, whatever the
 * range: a multiplier from 0.1 to 10 would otherwise have its 1.0 crammed against the left end and nine tenths of the
 * travel beyond anything a player wants. Either half moves in round steps counted from that value, so it is always
 * reachable again by hand. A range that starts or ends at the shipped value runs straight through.
 */
@NullMarked
record DialScale(double min, double max, double shipped, boolean whole) {

    /** How many steps a half is cut into at the least; a step is the round number that gives it. */
    private static final int STEPS = 20;

    double toDial(double value) {
        double v = Math.clamp(value, min, max);
        if (max <= min) {
            return 0;
        }
        if (oneSided()) {
            return (v - min) / (max - min);
        }
        return v <= shipped ? 0.5 * (v - min) / (shipped - min) : 0.5 + 0.5 * (v - shipped) / (max - shipped);
    }

    double fromDial(double dial) {
        double d = Math.clamp(dial, 0, 1);
        double raw;
        double half;
        if (oneSided()) {
            raw = min + d * (max - min);
            half = max - min;
        } else if (d <= 0.5) {
            half = shipped - min;
            raw = min + 2 * d * half;
        } else {
            half = max - shipped;
            raw = shipped + (2 * d - 1) * half;
        }
        double step = step(half);
        double from = Math.clamp(shipped, min, max);
        double snapped = from + Math.round((raw - from) / step) * step;
        // The ends are reachable even where no whole number of steps lands on them.
        if (d <= 0) {
            snapped = min;
        } else if (d >= 1) {
            snapped = max;
        }
        return tidy(Math.clamp(snapped, min, max));
    }

    private boolean oneSided() {
        return shipped <= min || shipped >= max;
    }

    /** The largest of 1, 2 or 5 times a power of ten that cuts {@code half} into at least {@link #STEPS} steps. */
    private double step(double half) {
        double wanted = half / STEPS;
        double power = Math.pow(10, Math.floor(Math.log10(wanted)));
        double lead = wanted / power + 1e-9;
        double step = power * (lead >= 5 ? 5 : lead >= 2 ? 2 : 1);
        return whole ? Math.max(1, Math.rint(step)) : step;
    }

    /** Without the crumbs of binary fractions: 0.30000000000000004 is not what anyone wants in their settings file. */
    private static double tidy(double v) {
        return Math.round(v * 10_000) / 10_000.0;
    }
}
