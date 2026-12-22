package at.koopro.wizardsandbeasts.creature.ability;

import at.koopro.wizardsandbeasts.creature.schedule.AiCadence;
import at.koopro.wizardsandbeasts.entity.creature.GenericBeastEntity;
import at.koopro.wizardsandbeasts.entity.creature.ai.AttendMasterGoal;
import at.koopro.wizardsandbeasts.event.bestiary.BestiaryDiscoveryHandler;
import at.koopro.wizardsandbeasts.heritage.elf.ElfMagic;
import at.koopro.wizardsandbeasts.heritage.elf.HouseElfBond;
import at.koopro.wizardsandbeasts.util.InventoryHandover;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Signature ability (house-elf): it keeps a household, by the same rules a player elf lives by
 * ({@link HouseElfBond}, {@link ElfMagic}).
 *
 * <ul>
 *   <li><b>Service.</b> An elf without a household serves whoever offers it an empty hand. It attends its master,
 *       Apparates to them when they are far off, and stays where it is told to (sneak and use).</li>
 *   <li><b>The house.</b> What lies about for half a minute goes into the nearest chest or barrel. Raw food handed to it
 *       comes back cooked.</li>
 *   <li><b>Protection.</b> Whatever strikes its master is thrown off with a snap of the fingers, as Dobby threw Lucius
 *       Malfoy down the stairs (<i>Chamber of Secrets</i> ch. 18).</li>
 *   <li><b>Freedom.</b> A garment from its master sets it free, for good. It keeps the garment, and it goes on protecting
 *       the person who freed it, because it wants to.</li>
 * </ul>
 *
 * <p>Whom it serves is kept in the creature's saved ability counters under a key that never runs out in practice, the way
 * {@link Shed} arms itself, so the elf needs no storage of its own.
 */
public record HouseholdService(double tidyRadius, int tidyAge) implements CreatureAbility {

    static final String BOUND = "in_service";
    static final String MASTER = "master:";
    static final String FREE = "free_elf";
    static final String FRIEND = "friend:";
    static final String STAY = "told_to_stay";
    static final String SNAP = "snap";
    static final String TIDY = "tidy";
    static final String KITCHEN = "kitchen";
    static final int FOR_GOOD = Integer.MAX_VALUE;
    static final double PROTECT_REACH = 12.0;
    static final double APPARATE_BEYOND = 24.0;

    public static final MapCodec<HouseholdService> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.doubleRange(1.0, 16.0).optionalFieldOf("tidy_radius", 8.0).forGetter(HouseholdService::tidyRadius),
            Codec.intRange(0, 5999).optionalFieldOf("tidy_age", 600).forGetter(HouseholdService::tidyAge)
    ).apply(instance, HouseholdService::new));

    @Override
    public CreatureAbility.@NonNull Type type() {
        return CreatureAbility.Type.HOUSEHOLD_SERVICE;
    }

    @Override
    public void registerGoals(@NonNull GenericBeastEntity entity, @NonNull GoalSelector goalSelector) {
        goalSelector.addGoal(2, new AttendMasterGoal(entity, this));
    }

    // ── who is what ─────────────────────────────────────────────────────────────────────────────

    public boolean inService(@NonNull GenericBeastEntity elf) {
        return elf.getCooldown(BOUND) > 0;
    }

    public boolean isFree(@NonNull GenericBeastEntity elf) {
        return elf.getCooldown(FREE) > 0;
    }

    public boolean serves(@NonNull GenericBeastEntity elf, @NonNull Player player) {
        return elf.getCooldown(MASTER + player.getUUID()) > 0;
    }

    public boolean toldToStay(@NonNull GenericBeastEntity elf) {
        return elf.getCooldown(STAY) > 0;
    }

    /** Its master, if they are in this world and alive. */
    public @Nullable Player master(@NonNull GenericBeastEntity elf) {
        return inService(elf) ? withKey(elf, MASTER) : null;
    }

    private static @Nullable Player withKey(GenericBeastEntity elf, String key) {
        for (Player player : elf.level().players()) {
            if (player.isAlive() && !player.isSpectator() && elf.getCooldown(key + player.getUUID()) > 0) {
                return player;
            }
        }
        return null;
    }

    // ── what a player does with it ──────────────────────────────────────────────────────────────

    @Override
    public @NonNull InteractionResult onInteract(@NonNull GenericBeastEntity elf, @NonNull Player player,
                                                 @NonNull InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer person)
                || !(elf.level() instanceof ServerLevel level)) {
            return InteractionResult.PASS;
        }
        ItemStack held = player.getItemInHand(hand);
        if (!inService(elf)) {
            if (!held.isEmpty()) {
                return InteractionResult.PASS;
            }
            if (isFree(elf)) {
                elf.triggerDeclared("bow");
                tell(person, "is_free");
                return InteractionResult.SUCCESS;
            }
            return enterService(elf, person) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }
        if (!serves(elf, player)) {
            if (held.isEmpty()) {
                tell(person, "serves_another");
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        }
        if (HouseElfBond.isGarment(held)) {
            free(elf, person, held);
            return InteractionResult.SUCCESS;
        }
        if (held.isEmpty()) {
            if (player.isShiftKeyDown()) {
                boolean stay = !toldToStay(elf);
                elf.setCooldown(STAY, stay ? FOR_GOOD : 0);
                tell(person, stay ? "stays" : "follows");
            }
            elf.triggerDeclared("bow");
            return InteractionResult.SUCCESS;
        }
        return cook(elf, level, person, held) ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }

    /** Takes {@code person} for its master. Refused when it serves somebody, is free, or they are an elf themselves. */
    public boolean enterService(@NonNull GenericBeastEntity elf, @NonNull ServerPlayer person) {
        if (inService(elf) || isFree(elf) || HouseElfBond.isElf(person)) {
            return false;
        }
        elf.setCooldown(BOUND, FOR_GOOD);
        elf.setCooldown(MASTER + person.getUUID(), FOR_GOOD);
        elf.setPersistenceRequired();
        elf.triggerDeclared("bow");
        tell(person, "enters_service");
        BestiaryDiscoveryHandler.witnessedSignature(person, elf);
        return true;
    }

    /** "Master has given Dobby a sock." One garment, and nobody owns it again. */
    public void free(@NonNull GenericBeastEntity elf, @NonNull ServerPlayer master, @NonNull ItemStack garment) {
        garment.consume(1, master);
        elf.setCooldown(BOUND, 0);
        elf.setCooldown(MASTER + master.getUUID(), 0);
        elf.setCooldown(STAY, 0);
        elf.setCooldown(FREE, FOR_GOOD);
        elf.setCooldown(FRIEND + master.getUUID(), FOR_GOOD);
        elf.triggerDeclared("bow");
        if (elf.level() instanceof ServerLevel level) {
            AbilitySupport.emitAtBody(level, elf, AbilitySupport.Particle.LIGHT, 16);
        }
        tell(master, "freed");
    }

    private boolean cook(GenericBeastEntity elf, ServerLevel level, ServerPlayer master, ItemStack raw) {
        ItemStack cooked = ElfMagic.cookedFood(level, raw);
        if (cooked.isEmpty()) {
            return false;
        }
        if (elf.getCooldown(KITCHEN) > 0) {
            return true;   // still at it; the click is not wasted on eating the raw food
        }
        elf.setCooldown(KITCHEN, 40);
        int count = Math.min(ElfMagic.KITCHEN_ITEMS, raw.getCount());
        raw.consume(count, master);
        InventoryHandover.giveOrDrop(master, cooked.copyWithCount(count));
        elf.triggerDeclared("serve");
        level.playSound(null, elf.getX(), elf.getY(), elf.getZ(), SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.NEUTRAL, 1.0f, 1.2f);
        level.sendParticles(ParticleTypes.SMOKE, elf.getX(), elf.getY() + 1.0, elf.getZ(), 10, 0.3, 0.3, 0.3, 0.01);
        return true;
    }

    private static void tell(ServerPlayer person, String key) {
        person.displayClientMessage(Component.translatable("entity.wizards_and_beasts.household_elf." + key), true);
    }

    // ── what it does by itself ──────────────────────────────────────────────────────────────────

    @Override
    public void tick(@NonNull GenericBeastEntity elf) {
        if (!(elf.level() instanceof ServerLevel level) || !AiCadence.every(elf, 10)) {
            return;
        }
        Player charge = inService(elf) ? master(elf) : isFree(elf) ? withKey(elf, FRIEND) : null;
        if (charge != null) {
            protect(elf, level, charge);
            if (inService(elf) && !toldToStay(elf) && elf.distanceTo(charge) > APPARATE_BEYOND) {
                apparateTo(elf, level, charge);
            }
        }
        if (inService(elf) && elf.getCooldown(TIDY) == 0) {
            elf.setCooldown(TIDY, tidy(elf, level) ? 40 : 100);
        }
    }

    /** Throws off whatever struck {@code charge} within the last five seconds. Another player only where PvP is on. */
    public boolean protect(@NonNull GenericBeastEntity elf, @NonNull ServerLevel level, @NonNull Player charge) {
        LivingEntity foe = charge.getLastHurtByMob();
        if (foe == null || foe == elf || !foe.isAlive() || elf.getCooldown(SNAP) > 0
                || charge.tickCount - charge.getLastHurtByMobTimestamp() > 100
                || elf.distanceTo(foe) > PROTECT_REACH
                || foe instanceof Player && !level.isPvpAllowed()) {
            return false;
        }
        elf.setCooldown(SNAP, 60);
        elf.getLookControl().setLookAt(foe);
        elf.triggerDeclared("snap");
        Vec3 away = foe.position().subtract(charge.position()).multiply(1.0, 0.0, 1.0);
        away = away.lengthSqr() < 1.0E-4 ? elf.getLookAngle().multiply(1.0, 0.0, 1.0) : away.normalize();
        foe.push(away.x * ElfMagic.SNAP_PUSH, 0.45, away.z * ElfMagic.SNAP_PUSH);
        foe.hurtMarked = true;
        HouseElfBond.crack(level, elf.position());
        level.sendParticles(ParticleTypes.CRIT, foe.getX(), foe.getY(0.6), foe.getZ(), 12, 0.3, 0.3, 0.3, 0.1);
        return true;
    }

    /** One stack that has lain about long enough, straight into the nearest chest or barrel. Nothing is ever carried. */
    public boolean tidy(@NonNull GenericBeastEntity elf, @NonNull ServerLevel level) {
        ItemEntity litter = null;
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, elf.getBoundingBox().inflate(tidyRadius),
                i -> i.isAlive() && i.onGround() && !i.hasPickUpDelay() && i.getAge() >= tidyAge)) {
            if (litter == null || elf.distanceToSqr(item) < elf.distanceToSqr(litter)) {
                litter = item;
            }
        }
        if (litter == null) {
            return false;
        }
        Container pantry = pantry(elf, level);
        if (pantry == null) {
            return false;
        }
        ItemStack before = litter.getItem();
        ItemStack left = HopperBlockEntity.addItem(null, pantry, before.copy(), null);
        if (left.getCount() == before.getCount()) {
            return false;   // no room
        }
        level.sendParticles(ParticleTypes.POOF, litter.getX(), litter.getY() + 0.2, litter.getZ(), 4, 0.1, 0.1, 0.1, 0.01);
        if (left.isEmpty()) {
            litter.discard();
        } else {
            litter.setItem(left);
        }
        elf.getLookControl().setLookAt(litter);
        elf.triggerDeclared("snap");
        return true;
    }

    private @Nullable Container pantry(GenericBeastEntity elf, ServerLevel level) {
        int r = (int) Math.ceil(tidyRadius);
        BlockPos centre = elf.blockPosition();
        Container best = null;
        double nearest = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-r, -2, -r), centre.offset(r, 3, r))) {
            if (!level.getBlockState(pos).hasBlockEntity() || pos.distSqr(centre) >= nearest) {
                continue;
            }
            BlockEntity block = level.getBlockEntity(pos);
            if (block instanceof ChestBlockEntity || block instanceof BarrelBlockEntity) {
                nearest = pos.distSqr(centre);
                best = (Container) block;
            }
        }
        return best;
    }

    /** With a crack, beside {@code person}. Returns whether there was room to stand. */
    public boolean apparateTo(@NonNull GenericBeastEntity elf, @NonNull ServerLevel level, @NonNull Player person) {
        BlockPos around = person.blockPosition();
        for (BlockPos pos : BlockPos.withinManhattan(around, 2, 1, 2)) {
            Vec3 spot = Vec3.atBottomCenterOf(pos);
            AABB body = elf.getBoundingBox().move(spot.subtract(elf.position()));
            if (!pos.equals(around) && level.noCollision(elf, body)
                    && !level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty()) {
                HouseElfBond.crack(level, elf.position());
                elf.teleportTo(spot.x, spot.y, spot.z);
                elf.getNavigation().stop();
                HouseElfBond.crack(level, elf.position());
                return true;
            }
        }
        return false;
    }

    @Override
    public void onHurt(@NonNull GenericBeastEntity elf, @NonNull DamageSource source, float amount) {
        if (elf.isAlive()) {
            elf.triggerDeclared("cower");
        }
    }
}
