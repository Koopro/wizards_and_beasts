package at.koopro.wizardsandbeasts.creature.ability;

import at.koopro.wizardsandbeasts.creature.schedule.AiCadence;
import at.koopro.wizardsandbeasts.entity.creature.GenericBeastEntity;
import at.koopro.wizardsandbeasts.event.bestiary.BestiaryDiscoveryHandler;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.NonNull;

import java.util.List;

/**
 * Signature ability (Peeves): a poltergeist, "an indestructible being of chaos". He throws things that do no harm, pulls
 * faces and shouts, and is gone when anybody hits back.
 *
 * <ul>
 *   <li><b>He throws what is to hand</b>: stale bread, chalk, ink pellets. It never wounds.</li>
 *   <li><b>He cannot be killed</b> (Pottermore: no Headmaster ever got rid of him). A blow makes him vanish and turn up a
 *       little way off, whole ({@link CreatureAbilityEvents#onDeath}).</li>
 *   <li><b>He obeys the Bloody Baron</b>, and nobody else. He takes a voice out of empty air for the Baron's, as he did
 *       when Harry croaked at him from under the Cloak (<i>Philosopher's Stone</i> ch. 16): come close unseen and he begs
 *       pardon and leaves.</li>
 * </ul>
 */
public record PoltergeistMischief(double range, int intervalTicks) implements CreatureAbility {

    static final String PRANK = "prank";
    static final String BARON = "baron";
    static final String VANISHING = "vanishing";
    /** The vanish clip's length: he is seen to go, and only then is he gone. */
    static final int VANISH_TICKS = 16;
    static final int HIDDEN_TICKS = 100;
    static final int COWED_TICKS = 1200;
    static final double BARON_REACH = 6.0;
    /** Lines he may shout: {@code entity.wizards_and_beasts.peeves.line.1} to this many. */
    public static final int LINES = 6;
    private static final float THROW_SPEED = 1.1f;

    public static final MapCodec<PoltergeistMischief> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.doubleRange(1.0, 48.0).optionalFieldOf("range", 14.0).forGetter(PoltergeistMischief::range),
            Codec.intRange(20, 72000).optionalFieldOf("interval_ticks", 160).forGetter(PoltergeistMischief::intervalTicks)
    ).apply(instance, PoltergeistMischief::new));

    @Override
    public CreatureAbility.@NonNull Type type() {
        return CreatureAbility.Type.POLTERGEIST_MISCHIEF;
    }

    @Override
    public void tick(@NonNull GenericBeastEntity entity) {
        if (entity.level().isClientSide()) {
            return;
        }
        if (entity.getCooldown(VANISHING) == 1) {
            turnUpElsewhere(entity);
        }
        if (!AiCadence.every(entity, 10) || entity.isInvisible() || entity.getCooldown(VANISHING) > 0) {
            return;
        }
        for (Player player : AbilitySupport.nearbyPlayers(entity, BARON_REACH)) {
            if (player.isInvisible() && mistakesForTheBaron(entity, player)) {
                return;
            }
        }
        if (entity.getCooldown(PRANK) > 0 || entity.getCooldown(BARON) > 0) {
            return;
        }
        List<Player> audience = AbilitySupport.nearbyPlayers(entity, range).stream()
                .filter(p -> !p.isInvisible() && entity.getSensing().hasLineOfSight(p)).toList();
        if (audience.isEmpty()) {
            return;
        }
        entity.setCooldown(PRANK, intervalTicks / 2 + entity.getRandom().nextInt(intervalTicks));
        Player victim = audience.get(entity.getRandom().nextInt(audience.size()));
        entity.getNavigation().moveTo(victim.getX(), victim.getEyeY() + 1.0, victim.getZ(), 1.1);
        if (entity.getRandom().nextInt(3) == 0) {
            taunt(entity);
        } else {
            throwAt(entity, victim);
        }
    }

    /** Something light, thrown with intent. It has a snowball's harmlessness and the look of what he picked up. */
    public void throwAt(@NonNull GenericBeastEntity entity, @NonNull Player victim) {
        if (!(entity.level() instanceof ServerLevel level)) {
            return;
        }
        Item[] toHand = {Items.BREAD, Items.CLAY_BALL, Items.INK_SAC, Items.PAPER};
        Snowball thrown = new Snowball(level, entity, new ItemStack(toHand[entity.getRandom().nextInt(toHand.length)]));
        double dx = victim.getX() - entity.getX();
        double dz = victim.getZ() - entity.getZ();
        double flat = Math.sqrt(dx * dx + dz * dz);
        thrown.shoot(dx, victim.getY(0.6) - thrown.getY() + RangedShot.lift(flat, THROW_SPEED, 0.03), dz, THROW_SPEED, 5.0f);
        level.addFreshEntity(thrown);
        entity.getLookControl().setLookAt(victim);
        entity.triggerDeclared("throw");
        level.playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.WITCH_THROW, SoundSource.NEUTRAL, 1.0f, 1.4f);
        BestiaryDiscoveryHandler.signatureSeenByNearby(entity, range);
    }

    private void taunt(GenericBeastEntity entity) {
        entity.triggerDeclared("taunt");
        say(entity, "line." + (1 + entity.getRandom().nextInt(LINES)));
    }

    private void say(GenericBeastEntity entity, String line) {
        for (Player player : AbilitySupport.nearbyPlayers(entity, range)) {
            if (player instanceof ServerPlayer listener) {
                listener.displayClientMessage(Component.translatable("entity.wizards_and_beasts.peeves." + line), true);
            }
        }
    }

    /** Somebody unseen is near. He takes them for the Baron, once a minute at most, and goes. */
    public boolean mistakesForTheBaron(@NonNull GenericBeastEntity entity, @NonNull Player unseen) {
        if (entity.getCooldown(BARON) > 0) {
            return false;
        }
        entity.setCooldown(BARON, COWED_TICKS);
        say(entity, "baron");
        vanish(entity);
        return true;
    }

    @Override
    public void onHurt(@NonNull GenericBeastEntity entity, @NonNull DamageSource source, float amount) {
        if (entity.isAlive()) {
            entity.setHealth(entity.getMaxHealth());
            vanish(entity);
        }
    }

    /** He goes. {@link #turnUpElsewhere} follows when the clip is over. */
    public void vanish(@NonNull GenericBeastEntity entity) {
        entity.setLastHurtByMob(null);
        if (entity.getCooldown(VANISHING) == 0 && !entity.isInvisible()) {
            entity.setCooldown(VANISHING, VANISH_TICKS);
            entity.triggerDeclared("vanish");
        }
    }

    /** Gone, and somewhere else: unseen for five seconds, up to eight blocks away. */
    public void turnUpElsewhere(@NonNull GenericBeastEntity entity) {
        if (!(entity.level() instanceof ServerLevel level)) {
            return;
        }
        entity.setCooldown(VANISHING, 0);
        level.sendParticles(ParticleTypes.POOF, entity.getX(), entity.getY(0.5), entity.getZ(), 12, 0.3, 0.5, 0.3, 0.02);
        level.playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.NEUTRAL,
                0.7f, 1.8f);
        entity.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, HIDDEN_TICKS, 0, false, false));
        for (int attempt = 0; attempt < 8; attempt++) {
            double x = entity.getX() + (entity.getRandom().nextDouble() - 0.5) * 16.0;
            double y = entity.getY() + entity.getRandom().nextInt(5) - 1;
            double z = entity.getZ() + (entity.getRandom().nextDouble() - 0.5) * 16.0;
            if (entity.randomTeleport(x, y, z, false)) {
                break;
            }
        }
    }
}
