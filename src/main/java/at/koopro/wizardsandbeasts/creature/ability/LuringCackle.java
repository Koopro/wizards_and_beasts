package at.koopro.wizardsandbeasts.creature.ability;

import at.koopro.wizardsandbeasts.creature.profile.CreatureActivity;
import at.koopro.wizardsandbeasts.creature.schedule.AiCadence;
import at.koopro.wizardsandbeasts.entity.creature.GenericBeastEntity;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.villager.Villager;
import org.jspecify.annotations.NonNull;

/**
 * Signature ability (Erkling): its high-pitched cackle entrances children and draws them away from their guardians
 * (Fantastic Beasts). Village children in earshot walk toward it for a while after each cackle, unless it is driven
 * off first. Grown people, players among them, only hear it.
 *
 * @param radius        how far the cackle works
 * @param intervalTicks from one cackle to the next
 */
public record LuringCackle(double radius, int intervalTicks) implements CreatureAbility {

    public static final MapCodec<LuringCackle> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.DOUBLE.optionalFieldOf("radius", 16.0).forGetter(LuringCackle::radius),
            Codec.INT.optionalFieldOf("interval_ticks", 200).forGetter(LuringCackle::intervalTicks)
    ).apply(instance, LuringCackle::new));

    @Override
    public CreatureAbility.Type type() {
        return CreatureAbility.Type.LURING_CACKLE;
    }

    @Override
    public void tick(@NonNull GenericBeastEntity entity) {
        if (entity.level() instanceof ServerLevel && AiCadence.every(entity, intervalTicks)
                && entity.activity() != CreatureActivity.SLEEP && entity.activity() != CreatureActivity.REST) {
            cackle(entity);
        }
    }

    /**
     * One cackle.
     *
     * @return how many children it drew
     */
    public int cackle(@NonNull GenericBeastEntity entity) {
        List<Villager> children = entity.level().getEntitiesOfClass(Villager.class,
                entity.getBoundingBox().inflate(radius), child -> child.isAlive() && child.isBaby() && !child.isSleeping());
        if (children.isEmpty() && AbilitySupport.nearbyPlayers(entity, radius).isEmpty()) {
            return 0;
        }
        entity.triggerDeclared("call");
        entity.playSound(SoundEvents.WITCH_CELEBRATE, 1.2f, 1.7f);
        for (Villager child : children) {
            child.getBrain().setMemoryWithExpiry(MemoryModuleType.WALK_TARGET, new WalkTarget(entity, 0.55f, 2), intervalTicks);
        }
        return children.size();
    }
}
