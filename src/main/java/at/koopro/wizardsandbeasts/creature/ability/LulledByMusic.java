package at.koopro.wizardsandbeasts.creature.ability;

import at.koopro.wizardsandbeasts.creature.profile.CreatureActivity;
import at.koopro.wizardsandbeasts.entity.creature.GenericBeastEntity;
import at.koopro.wizardsandbeasts.entity.creature.ai.LulledSleepGoal;
import at.koopro.wizardsandbeasts.event.bestiary.BestiaryDiscoveryHandler;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import org.jspecify.annotations.NonNull;

/**
 * Signature ability (three-headed dog): music sends it to sleep. "Fluffy's a piece o' cake if yeh know how ter calm him
 * down, jus' play him a bit o' music an' he'll go straight off ter sleep" (<i>Philosopher's Stone</i> ch. 16).
 *
 * <p>A note block, a jukebox and a goat horn all count; {@link CreatureAbilityEvents} hears them through vanilla's own
 * game events, so nothing here searches for instruments. Each note keeps it asleep for {@code sleep_ticks}, so a tune has
 * to go on: when the music stops it wakes, as it did when the harp fell silent. A blow wakes it at once and it will not
 * listen again for {@code deaf_ticks}.
 */
public record LulledByMusic(double range, int sleepTicks, int deafTicks) implements CreatureAbility {

    static final String LULLED = "lulled";
    static final String DEAF = "deaf_to_music";

    public static final MapCodec<LulledByMusic> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.doubleRange(1.0, 48.0).optionalFieldOf("range", 16.0).forGetter(LulledByMusic::range),
            Codec.intRange(20, 72000).optionalFieldOf("sleep_ticks", 160).forGetter(LulledByMusic::sleepTicks),
            Codec.intRange(0, 72000).optionalFieldOf("deaf_ticks", 100).forGetter(LulledByMusic::deafTicks)
    ).apply(instance, LulledByMusic::new));

    @Override
    public CreatureAbility.@NonNull Type type() {
        return CreatureAbility.Type.LULLED_BY_MUSIC;
    }

    @Override
    public void registerGoals(@NonNull GenericBeastEntity entity, @NonNull GoalSelector goalSelector) {
        goalSelector.addGoal(0, new LulledSleepGoal(entity, this));
    }

    /** A note reached it. Returns whether it sleeps because of it. */
    public boolean hear(@NonNull GenericBeastEntity entity) {
        if (entity.getCooldown(DEAF) > 0 || !entity.isAlive()) {
            return false;
        }
        boolean fellAsleep = !asleep(entity);
        entity.setCooldown(LULLED, sleepTicks);
        if (fellAsleep) {
            entity.setTarget(null);
            entity.setActivity(CreatureActivity.SLEEP);
            BestiaryDiscoveryHandler.signatureSeenByNearby(entity, range);
        }
        return true;
    }

    public boolean asleep(@NonNull GenericBeastEntity entity) {
        return entity.getCooldown(LULLED) > 0;
    }

    @Override
    public void onHurt(@NonNull GenericBeastEntity entity, @NonNull DamageSource source, float amount) {
        entity.setCooldown(LULLED, 0);
        entity.setCooldown(DEAF, deafTicks);
    }
}
