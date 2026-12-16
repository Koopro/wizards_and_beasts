package at.koopro.wizardsandbeasts.spell.lib;

import at.koopro.wizardsandbeasts.registry.ModSounds;
import at.koopro.wizardsandbeasts.spell.core.Spell;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * What a landed spell sounds like.
 *
 * <p>Until 2026-12 a bolt that struck something was silent unless it was Stupefy, Expelliarmus or the Killing Curse:
 * the cast had a voice, the hit had none, and at twenty blocks a caster could not tell a hit from a miss. Each spell
 * now names an impact voice in its {@code vfx.impactSound} (a jet's thump and sparks, a blast, a slice), and the
 * caster alone hears a soft confirmation when a living thing is struck.
 */
@NullMarked
public final class SpellHitAudio {

    /** Block hits are a little quieter than body hits: the flash and the chips already say where it landed. */
    public static final float BLOCK_VOLUME = 0.7f;

    private SpellHitAudio() {}

    /** The spell's authored impact voice at {@code pos}, heard by everyone nearby. No voice authored: nothing. */
    public static void impact(ServerLevel level, Spell spell, Vec3 pos, float volume) {
        SoundEvent sound = impactSound(spell);
        if (sound == null) {
            return;
        }
        level.playSound(null, pos.x, pos.y, pos.z, sound, SoundSource.PLAYERS, volume,
                0.92f + level.random.nextFloat() * 0.16f);
    }

    /** The registered event a spell's {@code vfx.impactSound} names, or null when it names none or an unknown one. */
    static @Nullable SoundEvent impactSound(Spell spell) {
        return spell.vfx().impactSound()
                .map(id -> BuiltInRegistries.SOUND_EVENT.getValue(id))
                .orElse(null);
    }

    /**
     * The caster's private "it landed": played at the caster's own ears, sent to them and nobody else, like the
     * ding a bow's owner hears. Only for a living thing other than the caster.
     */
    public static void confirm(@Nullable Entity owner, Entity struck) {
        if (!(owner instanceof ServerPlayer caster) || !(struck instanceof LivingEntity) || struck == owner) {
            return;
        }
        caster.connection.send(new ClientboundSoundPacket(ModSounds.SPELL_HIT_CONFIRM, SoundSource.PLAYERS,
                caster.getX(), caster.getEyeY(), caster.getZ(), 0.55f,
                0.95f + caster.getRandom().nextFloat() * 0.1f, caster.getRandom().nextLong()));
    }
}
