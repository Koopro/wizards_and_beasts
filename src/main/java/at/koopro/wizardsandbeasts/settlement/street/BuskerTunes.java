package at.koopro.wizardsandbeasts.settlement.street;

import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.NullMarked;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * The busker's three tunes, our own, played on note block sounds: a guitar, and a bass under it. A step is an eighth note;
 * a tune takes eight to twelve seconds, and nobody plays two at once.
 */
@NullMarked
final class BuskerTunes {

    /** A letter is a note block pitch, {@code a} (0) to {@code y} (24); a dot is a rest. Both lines are equally long. */
    record Tune(int ticksPerStep, String guitar, String bass) {
        int ticks() {
            return ticksPerStep * guitar.length();
        }
    }

    static final List<Tune> TUNES = List.of(
            // A reel in E minor that will not sit still.
            new Tune(4, "kkrkpnmkmnpnmkfhkkrkpnmkmnpnmkk.kkrkpnmkmnpnmkk.",
                    "k...f...k...f...k...f...k...f...k...f...f...k..."),
            // A slow one, for the last dance.
            new Tune(6, "m..pt.r.p..mk...m..pt.w.t.......",
                    "a...h...f...m...a...h...h...a..."),
            // Three chords and a grudge.
            new Tune(4, "f.fi.fk.f.fi.lk.f.fi.fk.i.f.d.f.r.rp.mk.r.rp.mf.",
                    "f.f.f.f.i.i.i.i.f.f.f.f.d.d.d.f.k.k.k.k.f.f.f.f."));

    private record Playing(ServerLevel level, Entity busker, Tune tune, int[] tick) {}

    private static final Map<UUID, Playing> PLAYING = new HashMap<>();

    private BuskerTunes() {}

    static boolean playing(Entity busker) {
        return PLAYING.containsKey(busker.getUUID());
    }

    /** Strikes up one of the three. False while they are playing already. */
    static boolean play(ServerLevel level, Entity busker, Random random) {
        return PLAYING.putIfAbsent(busker.getUUID(), new Playing(level, busker, TUNES.get(random.nextInt(TUNES.size())),
                new int[1])) == null;
    }

    static void tick() {
        for (Iterator<Playing> all = PLAYING.values().iterator(); all.hasNext(); ) {
            Playing one = all.next();
            int tick = one.tick()[0]++;
            if (tick >= one.tune().ticks() || one.busker().isRemoved()) {
                all.remove();
            } else if (tick % one.tune().ticksPerStep() == 0) {
                int step = tick / one.tune().ticksPerStep();
                note(one, SoundEvents.NOTE_BLOCK_BASS, one.tune().bass().charAt(step), 0.7f);
                note(one, SoundEvents.NOTE_BLOCK_GUITAR, one.tune().guitar().charAt(step), 1.0f);
            }
        }
    }

    private static void note(Playing one, Holder<SoundEvent> instrument, char letter, float volume) {
        if (letter == '.') {
            return;
        }
        int note = letter - 'a';
        Entity busker = one.busker();
        one.level().playSound(null, busker.getX(), busker.getEyeY(), busker.getZ(), instrument, SoundSource.RECORDS, volume,
                (float) Math.pow(2.0, (note - 12) / 12.0));
        if (volume >= 1.0f) {
            one.level().sendParticles(ParticleTypes.NOTE, busker.getX(), busker.getEyeY() + 0.6, busker.getZ(), 0,
                    note / 24.0, 0.0, 0.0, 1.0);
        }
    }

    static void clear() {
        PLAYING.clear();
    }
}
