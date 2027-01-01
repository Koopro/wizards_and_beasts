package at.koopro.wizardsandbeasts.settlement.hours;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.jspecify.annotations.NullMarked;

import java.util.Locale;

/**
 * When a shop is open, in ticks of the world's day (0 is six in the morning). {@code closes} before {@code opens} is a
 * place that is open over midnight. Pure, and read from the clock every time: nothing about it is saved, so a night slept
 * through or a clock set by hand needs no catching up.
 *
 * <p>Nobody turns the key on the stroke: each role is a little late or early by its own constant ({@link #spread}), so a
 * street shuts one door after another.
 *
 * @param opens  the tick of the day they open at
 * @param closes the tick of the day they close at
 */
@NullMarked
public record ShopHours(int opens, int closes) {

    public static final int DAY = 24000;
    /** The most ticks one shop opens and closes after the hour on its sign. */
    public static final int SPREAD = 400;

    private static final Codec<Integer> TICK = Codec.intRange(0, DAY - 1);

    public static final Codec<ShopHours> CODEC = RecordCodecBuilder.create(i -> i.group(
            TICK.fieldOf("opens").forGetter(ShopHours::opens),
            TICK.fieldOf("closes").forGetter(ShopHours::closes)
    ).apply(i, ShopHours::new));

    /** How late {@code role} is, always the same for the same role. */
    public static int spread(String role) {
        return Math.floorMod(role.hashCode() * 31, SPREAD);
    }

    /** Whether somebody {@code late} ticks behind the hour has the shop open at this day time. */
    public boolean open(long dayTime, int late) {
        int now = (int) Math.floorMod(dayTime - late, (long) DAY);
        return opens <= closes ? now >= opens && now < closes : now >= opens || now < closes;
    }

    /** The day time of the next opening after {@code dayTime}. */
    public long nextOpening(long dayTime, int late) {
        return dayTime + 1 + Math.floorMod(opens + late - (dayTime + 1), (long) DAY);
    }

    /** A tick of the day as the clock on the wall has it: {@code 7:00}. */
    public static String clock(int tick) {
        int minutes = (tick + 6000) % DAY * 60 / 1000;
        return String.format(Locale.ROOT, "%d:%02d", minutes / 60, minutes % 60);
    }
}
