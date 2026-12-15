package at.koopro.wizardsandbeasts.spell.lib;

import at.koopro.wizardsandbeasts.feedback.PlayerFeedback;
import at.koopro.wizardsandbeasts.particle.SpellTintParticleOptions;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.registry.ModParticles;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

/** A target carries one water trace, so two casters can cooperate without sharing cast sessions. */
public final class ElementalReactions {
    private ElementalReactions() {}

    public static int soakTicks(float durationMultiplier) {
        return Math.round(120 * durationMultiplier);
    }

    private static boolean hasTrace(LivingEntity target) {
        return target.hasData(ModAttachments.SOAKED_UNTIL.get())
                && target.getData(ModAttachments.SOAKED_UNTIL.get()) > target.level().getGameTime();
    }

    /** Refreshing the stream extends the window without playing the first splash every tick. */
    public static boolean soak(ServerLevel level, LivingEntity target, int ticks) {
        boolean fresh = !hasTrace(target);
        long until = level.getGameTime() + ticks;
        if (!fresh) until = Math.max(until, target.getData(ModAttachments.SOAKED_UNTIL.get()));
        target.setData(ModAttachments.SOAKED_UNTIL.get(), until);
        if (fresh) {
            var c = target.getBoundingBox().getCenter();
            level.sendParticles(ParticleTypes.SPLASH, c.x, c.y, c.z, 15, .35, .45, .35, .12);
            level.sendParticles(new SpellTintParticleOptions(ModParticles.WATER_DROPLET.get(), 0xFF72D7FF),
                    c.x, c.y, c.z, 10, .35, .4, .35, .04);
        }
        return fresh;
    }

    /** Rain and immersion keep supplying water. A jet on dry ground pays for one reaction. */
    public static boolean consumeWater(LivingEntity target) {
        boolean soaked = hasTrace(target);
        if (target.hasData(ModAttachments.SOAKED_UNTIL.get())) target.removeData(ModAttachments.SOAKED_UNTIL.get());
        return soaked || target.isInWaterOrRain();
    }

    public static void frost(ServerLevel level, LivingEntity target) {
        target.clearFire();
        var c = target.getBoundingBox().getCenter();
        level.sendParticles(ParticleTypes.SNOWFLAKE, c.x, c.y, c.z, 45, .42, .62, .42, .055);
        level.sendParticles(new SpellTintParticleOptions(ModParticles.GLINT.get(), 0xFFB7EEFF),
                c.x, c.y, c.z, 12, .32, .58, .32, .025);
        level.playSound(null, target.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, .45f, 1.65f);
    }

    public static void steam(ServerLevel level, LivingEntity target, float durationMultiplier) {
        target.clearFire();
        target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, Math.round(40 * durationMultiplier), 1));
        var c = target.getBoundingBox().getCenter();
        level.sendParticles(ParticleTypes.CLOUD, c.x, c.y, c.z, 22, .42, .48, .42, .04);
        level.playSound(null, target.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, .6f, 1.25f);
    }

    public static void announceSoak(ServerPlayer player) {
        PlayerFeedback.actionBar(player, Component.translatable("spell.wizards_and_beasts.reaction.soaked"));
    }
}
