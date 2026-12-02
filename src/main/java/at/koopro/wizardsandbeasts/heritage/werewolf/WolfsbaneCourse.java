package at.koopro.wizardsandbeasts.heritage.werewolf;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.effect.ModEffects;
import at.koopro.wizardsandbeasts.feedback.PlayerFeedback;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.TreeSet;

/**
 * Wolfsbane is a course, not a single cup (brewing remake P6). Lupin: "I have to take it every day for the week before
 * the full moon" (PA18); Snape brings him a goblet each evening. A dose taken only on the night does nothing for the
 * mind.
 *
 * <p>Minecraft's moon goes round in eight days, so the canon week (about a quarter of a lunar month) becomes
 * {@link WerewolfConfig#wolfsbaneCourseDays} days, two by default: a dose on each of the days before the full moon, and
 * one on the night itself to have the effect running. 0 turns the course off (one dose on the night is enough, the
 * old rule).
 *
 * <p>Every dose counts, however it arrives (the brewed potion, the admin command, an addon): the day is noted when the
 * Wolfsbane effect is added. The record keeps the last eight days.
 *
 * @param days the game days (day time / 24000) a dose was taken on, ascending
 */
@NullMarked
public record WolfsbaneCourse(List<Long> days) {

    public static final WolfsbaneCourse EMPTY = new WolfsbaneCourse(List.of());
    public static final Codec<WolfsbaneCourse> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.listOf().fieldOf("days").forGetter(WolfsbaneCourse::days)
    ).apply(i, WolfsbaneCourse::new));
    private static final int KEEP = 8;

    public WolfsbaneCourse {
        days = List.copyOf(days);
    }

    /** The game day {@code player} is on. */
    public static long today(Player player) {
        return Math.floorDiv(player.level().getDayTime(), 24000L);
    }

    /** This course with a dose on {@code day}, oldest days dropped. */
    public WolfsbaneCourse with(long day) {
        TreeSet<Long> set = new TreeSet<>(days);
        set.add(day);
        while (set.size() > KEEP) set.pollFirst();
        return new WolfsbaneCourse(new ArrayList<>(set));
    }

    /** Whether a dose was taken on each of the {@code need} days before {@code today}. */
    public static boolean kept(Collection<Long> days, long today, int need) {
        for (int d = 1; d <= need; d++) {
            if (!days.contains(today - d)) return false;
        }
        return true;
    }

    /** How many of the {@code need} days before {@code today} had a dose. */
    public static int taken(Collection<Long> days, long today, int need) {
        int n = 0;
        for (int d = 1; d <= need; d++) {
            if (days.contains(today - d)) n++;
        }
        return n;
    }

    /** Whether {@code player} has kept the course up to today (always, with the course switched off). */
    public static boolean kept(Player player) {
        int need = WerewolfConfig.wolfsbaneCourseDays;
        return need <= 0 || kept(player.getData(ModAttachments.WOLFSBANE_COURSE.get()).days(), today(player), need);
    }

    /** Notes the day of every Wolfsbane dose, and tells a werewolf where their course stands. */
    @EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
    public static final class Recorder {

        private Recorder() {
        }

        @SubscribeEvent
        public static void onEffectAdded(MobEffectEvent.Added event) {
            if (!(event.getEntity() instanceof ServerPlayer player)
                    || !event.getEffectInstance().is(ModEffects.WOLFSBANE)) {
                return;
            }
            long today = today(player);
            WolfsbaneCourse course = player.getData(ModAttachments.WOLFSBANE_COURSE.get()).with(today);
            player.setData(ModAttachments.WOLFSBANE_COURSE.get(), course);
            int need = WerewolfConfig.wolfsbaneCourseDays;
            if (need > 0 && WerewolfRules.isWerewolf(player)) {
                int taken = taken(course.days(), today, need);
                PlayerFeedback.actionBar(player, Component.translatable(taken >= need
                        ? "heritage.wizards_and_beasts.wolfsbane.course_kept"
                        : "heritage.wizards_and_beasts.wolfsbane.course_short", taken, need));
            }
        }
    }
}
