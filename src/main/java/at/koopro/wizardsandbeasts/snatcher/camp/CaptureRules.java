package at.koopro.wizardsandbeasts.snatcher.camp;

/** The numbers and plain decisions of being carried off, apart from any world. */
public final class CaptureRules {

    /** How often a captive, and somebody about to become one, is looked at. */
    public static final int INTERVAL_TICKS = 5;
    /** Down beside a Snatcher this long, and they have you: the Aurors' own rule. */
    public static final int HOLD_TICKS = 60;
    public static final double HOLD_RADIUS = 5.0;
    /** From the last thing seen to the cage: as long as the screen takes to go black. */
    public static final int BLACK_TICKS = 12;
    /** Nothing harms whoever has just come to. */
    public static final int SAFE_TICKS = 100;
    public static final float WAKING_HEALTH = 12.0f;
    /** This far from the middle of the camp, one has got away. */
    public static final double AWAY = 64.0;
    /** The gang one got away from carries nobody off for this long. */
    public static final int QUIET_TICKS = 12_000;

    /** Working the bars loose: slowly and unheard while crouching, quickly and loudly while standing. */
    public static final int QUIET_WORK = 100;
    public static final int LOUD_WORK = 40;
    /** The hand let go of the bar if it was not at it for this long. */
    public static final int WORK_PAUSE = 10;
    /** A noise turns the nearest guard within this distance. */
    public static final double EARSHOT = 10.0;

    /** How far off a guard notices a prisoner out of the cage, walking and crouching, and when behind their back. */
    public static final double NOTICE = 16.0;
    public static final double NOTICE_CROUCHING = 8.0;
    public static final double NOTICE_BEHIND = 2.5;

    private CaptureRules() {}

    /** Ticks somebody has been down in a row, counted every {@link #INTERVAL_TICKS}. */
    public static int held(int before, int sinceLast) {
        return sinceLast <= INTERVAL_TICKS ? before + INTERVAL_TICKS : INTERVAL_TICKS;
    }

    /** How far the bars are after another stretch of work, 1 being loose; a pause starts it over. */
    public static float worked(float before, int sinceLast, boolean crouching) {
        if (sinceLast > WORK_PAUSE) {
            return 0.0f;
        }
        return Math.min(1.0f, before + sinceLast / (float) (crouching ? QUIET_WORK : LOUD_WORK));
    }

    /**
     * Whether a guard looking around notices a prisoner in plain view.
     *
     * @param facing cosine between where the guard looks and where the prisoner is
     */
    public static boolean notices(double distance, double facing, boolean crouching) {
        if (distance <= NOTICE_BEHIND) {
            return true;
        }
        return facing > 0.35 && distance <= (crouching ? NOTICE_CROUCHING : NOTICE);
    }
}
