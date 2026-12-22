package at.koopro.wizardsandbeasts.creature.ability;

import at.koopro.wizardsandbeasts.creature.schedule.AiCadence;
import at.koopro.wizardsandbeasts.entity.creature.GenericBeastEntity;
import at.koopro.wizardsandbeasts.event.bestiary.BestiaryDiscoveryHandler;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Signature ability (Giant Squid), the one in the Hogwarts lake.
 *
 * <ul>
 *   <li><b>It rescues the drowning.</b> It put Dennis Creevey back in his boat (<i>Goblet of Fire</i> ch. 12). Somebody in
 *       reach whose air is down to {@code rescue_air} is taken hold of and lifted until their head is out of the
 *       water.</li>
 *   <li><b>It eats toast.</b> Students feed it (<i>Order of the Phoenix</i> ch. 28 and before). {@code food} thrown into the
 *       water is fetched and eaten, and for a day it forgives whoever threw it a blow.</li>
 *   <li><b>It has ink.</b> Struck, it darkens the water and blinds whatever is close.</li>
 * </ul>
 */
public record LakeKeeper(double range, int rescueAir, Identifier food) implements CreatureAbility {

    static final String FED_BY = "fed_by:";
    static final String LIFTING = "lifting:";
    static final String TOLD = "rescue_told:";
    static final String INK = "ink";
    static final int GRATEFUL_TICKS = 24000;
    static final int LIFT_TICKS = 100;
    static final int INK_COOLDOWN = 200;
    static final double INK_REACH = 5.0;
    /** How near its middle somebody has to be for its arms to have them; the arms are six blocks long. */
    static final double GRASP = 7.0;
    static final double LIFT_SPEED = 0.32;

    public static final MapCodec<LakeKeeper> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.doubleRange(1.0, 48.0).optionalFieldOf("range", 20.0).forGetter(LakeKeeper::range),
            Codec.intRange(0, 300).optionalFieldOf("rescue_air", 80).forGetter(LakeKeeper::rescueAir),
            Identifier.CODEC.optionalFieldOf("food", Identifier.withDefaultNamespace("bread")).forGetter(LakeKeeper::food)
    ).apply(instance, LakeKeeper::new));

    @Override
    public CreatureAbility.@NonNull Type type() {
        return CreatureAbility.Type.LAKE_KEEPER;
    }

    @Override
    public void tick(@NonNull GenericBeastEntity entity) {
        if (!(entity.level() instanceof ServerLevel level) || !entity.isInWater() || entity.tickCount % 2 != 0) {
            return;
        }
        Player drowning = drowning(entity);
        if (drowning != null) {
            rescue(entity, drowning);
        } else if (AiCadence.every(entity, 10) && entity.getTarget() == null) {
            fetchFood(entity, level);
        }
    }

    // ── the rescue ──────────────────────────────────────────────────────────────────────────────

    /** The nearest person under water who is out of air, or whom it already has hold of. Never one it is fighting. */
    public @Nullable Player drowning(@NonNull GenericBeastEntity entity) {
        Player nearest = null;
        for (Player player : AbilitySupport.nearbyPlayers(entity, range)) {
            if (player == entity.getTarget() || !player.isUnderWater() || player.hasEffect(MobEffects.WATER_BREATHING)) {
                continue;
            }
            boolean held = entity.getCooldown(LIFTING + player.getUUID()) > 0;
            if ((held || player.getAirSupply() <= rescueAir)
                    && (nearest == null || entity.distanceToSqr(player) < entity.distanceToSqr(nearest))) {
                nearest = player;
            }
        }
        return nearest;
    }

    /** Swims to them, and once its arms have them, lifts. Returns whether it has hold of them. */
    public boolean rescue(@NonNull GenericBeastEntity entity, @NonNull Player player) {
        entity.getLookControl().setLookAt(player);
        if (entity.distanceTo(player) > GRASP) {
            if (entity.tickCount % 10 == 0) {
                entity.getNavigation().moveTo(player, 1.6);
            }
            return false;
        }
        String key = LIFTING + player.getUUID();
        if (entity.getCooldown(key) == 0) {
            entity.triggerDeclared("grab");
        }
        entity.setCooldown(key, LIFT_TICKS);
        Vec3 motion = player.getDeltaMovement();
        player.setDeltaMovement(motion.x * 0.5, LIFT_SPEED, motion.z * 0.5);
        player.hurtMarked = true;   // a player moves itself: the push has to be sent
        if (player instanceof ServerPlayer rescued && entity.getCooldown(TOLD + player.getUUID()) == 0) {
            entity.setCooldown(TOLD + player.getUUID(), 1200);
            rescued.displayClientMessage(Component.translatable("entity.wizards_and_beasts.giant_squid.rescue"), true);
            BestiaryDiscoveryHandler.witnessedSignature(rescued, entity);
        }
        return true;
    }

    // ── toast ───────────────────────────────────────────────────────────────────────────────────

    private void fetchFood(GenericBeastEntity entity, ServerLevel level) {
        Item wanted = BuiltInRegistries.ITEM.getValue(food);
        ItemEntity nearest = null;
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, entity.getBoundingBox().inflate(range),
                i -> i.isAlive() && i.isInWater() && i.getItem().is(wanted))) {
            if (nearest == null || entity.distanceToSqr(item) < entity.distanceToSqr(nearest)) {
                nearest = item;
            }
        }
        if (nearest == null) {
            return;
        }
        if (entity.getBoundingBox().inflate(2.0).intersects(nearest.getBoundingBox())) {
            eat(entity, level, nearest);
        } else {
            entity.getNavigation().moveTo(nearest, 1.2);
        }
    }

    /** One piece eaten; whoever threw it is remembered for a day. */
    public void eat(@NonNull GenericBeastEntity entity, @NonNull ServerLevel level, @NonNull ItemEntity item) {
        if (item.getOwner() instanceof Player feeder) {
            entity.setCooldown(FED_BY + feeder.getUUID(), GRATEFUL_TICKS);
        }
        item.getItem().shrink(1);
        if (item.getItem().isEmpty()) {
            item.discard();
        }
        entity.heal(4.0f);
        level.playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.DOLPHIN_EAT, SoundSource.NEUTRAL,
                1.2f, 0.6f);
    }

    /** Whether this person's bread is still remembered. */
    public boolean remembers(@NonNull GenericBeastEntity entity, @NonNull Player player) {
        return entity.getCooldown(FED_BY + player.getUUID()) > 0;
    }

    // ── ink ─────────────────────────────────────────────────────────────────────────────────────

    @Override
    public void onHurt(@NonNull GenericBeastEntity entity, @NonNull DamageSource source, float amount) {
        if (!(entity.level() instanceof ServerLevel level)) {
            return;
        }
        if (source.getEntity() instanceof Player player && remembers(entity, player)) {
            entity.setLastHurtByMob(null);   // one blow is forgiven, and it is wary of the next
            entity.setCooldown(FED_BY + player.getUUID(), 0);
        }
        if (entity.isInWater() && entity.getCooldown(INK) == 0) {
            entity.setCooldown(INK, INK_COOLDOWN);
            level.sendParticles(ParticleTypes.SQUID_INK, entity.getX(), entity.getY(0.5), entity.getZ(), 80, 2.0, 1.0, 2.0, 0.05);
            level.playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.SQUID_SQUIRT, SoundSource.NEUTRAL,
                    1.6f, 0.6f);
            for (LivingEntity near : AbilitySupport.nearbyLiving(entity, INK_REACH)) {
                if (near.isInWater() && near.getType() != entity.getType()) {
                    near.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80, 0));
                }
            }
        }
    }
}
