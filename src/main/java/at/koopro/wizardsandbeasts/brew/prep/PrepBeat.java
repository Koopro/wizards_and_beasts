package at.koopro.wizardsandbeasts.brew.prep;

import at.koopro.wizardsandbeasts.brew.process.PrepForm;
import org.jspecify.annotations.NullMarked;

/**
 * How well something was prepared, from how long the tool was held. Pure.
 *
 * <p>Let go inside the tool's window and it is fine work (80-100, best at the window's middle). Early is rough,
 * late is overdone; both fall off to a floor. Let go almost at once and nothing happened. The silver dagger crushing
 * gets more out of it, as the Prince found with the sopophorous bean (HBP9).
 *
 * <p>Quality is rounded to tens so that prepared stacks still stack.
 */
@NullMarked
public final class PrepBeat {

    /** Held for fewer ticks than this, nothing was done. */
    public static final int MIN_TICKS = 6;
    public static final int FLOOR = 30;
    /** Lost per tick outside the window. */
    public static final int FALLOFF = 6;
    public static final int DAGGER_CRUSH_BONUS = 10;

    private PrepBeat() {
    }

    /** Quality 0-100 in tens, or -1 when the tool was not held long enough to do anything. */
    public static int quality(PrepTool tool, int heldTicks, PrepForm form) {
        if (heldTicks < MIN_TICKS) return -1;
        double centre = (tool.windowLo() + tool.windowHi()) / 2.0;
        double half = (tool.windowHi() - tool.windowLo()) / 2.0;
        double q;
        if (heldTicks >= tool.windowLo() && heldTicks <= tool.windowHi()) {
            q = 100 - 20 * Math.abs(heldTicks - centre) / half;
        } else {
            int off = heldTicks < tool.windowLo() ? tool.windowLo() - heldTicks : heldTicks - tool.windowHi();
            q = Math.max(FLOOR, 80 - FALLOFF * off);
        }
        if (tool == PrepTool.DAGGER && form == PrepForm.CRUSHED) q += DAGGER_CRUSH_BONUS;
        return (int) Math.min(100, Math.round(q / 10.0) * 10);
    }
}
