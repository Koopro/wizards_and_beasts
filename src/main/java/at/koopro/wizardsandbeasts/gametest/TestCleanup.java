package at.koopro.wizardsandbeasts.gametest;

import net.minecraft.gametest.framework.GameTestHelper;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Undo that happens even when a scenario fails. A failed check stops a GameTest sequence where it stands, so a
 * cleanup written as its last step never runs — and a profile override, rain, or a changed time of day then leaks
 * into whichever scenario runs next, which fails for no reason of its own (found 2026-11-05: a shelter scenario
 * that failed early left the unicorn weather-shy and the world raining for the event-wake and nocturnal scenarios).
 *
 * <p>{@link #guard} wraps an undo: it runs once, either when the scenario calls it or when the scenario ends, pass or
 * fail ({@link WizardTestSupport#atEnd}). Until 2026-12-09 the fallback was a deadline in server ticks, which could
 * fire while a slow scenario still ran, or after the next one had started.
 */
public final class TestCleanup {

    private TestCleanup() {}

    /** {@code undo}, run once: by calling the returned runnable, or when the scenario ends. */
    public static Runnable guard(GameTestHelper helper, Runnable undo) {
        AtomicBoolean done = new AtomicBoolean();
        Runnable once = () -> {
            if (done.compareAndSet(false, true)) {
                undo.run();
            }
        };
        WizardTestSupport.atEnd(helper, once);
        return once;
    }
}
