package at.koopro.wizardsandbeasts.snatcher.camp;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Beasts on their way out of a pen. Their own ideas would have them graze in front of the gate. */
@NullMarked
final class FreedBeasts {

    private static final int RUN_TICKS = 100;

    private static final class Run {
        final Mob beast;
        final BlockPos to;
        final double speed;
        int left = RUN_TICKS;

        Run(Mob beast, BlockPos to, double speed) {
            this.beast = beast;
            this.to = to;
            this.speed = speed;
        }
    }

    private static final List<Run> RUNS = new ArrayList<>();

    private FreedBeasts() {}

    static void run(Mob beast, BlockPos to, double speed) {
        RUNS.add(new Run(beast, to, speed));
    }

    static void tick() {
        Iterator<Run> runs = RUNS.iterator();
        while (runs.hasNext()) {
            Run run = runs.next();
            if (--run.left <= 0 || !run.beast.isAlive() || run.beast.blockPosition().closerThan(run.to, 3.0)) {
                runs.remove();
            } else if (run.left % 10 == 9) {
                run.beast.getNavigation().moveTo(run.to.getX() + 0.5, run.to.getY(), run.to.getZ() + 0.5, run.speed);
            }
        }
    }

    static void clear() {
        RUNS.clear();
    }
}
