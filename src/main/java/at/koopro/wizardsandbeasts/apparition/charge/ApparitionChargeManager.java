package at.koopro.wizardsandbeasts.apparition.charge;

import at.koopro.wizardsandbeasts.ability.AbilityIds;
import at.koopro.wizardsandbeasts.ability.AbilityProficiency;
import at.koopro.wizardsandbeasts.apparition.ApparitionBroadcast;
import at.koopro.wizardsandbeasts.apparition.ApparitionPhase;
import at.koopro.wizardsandbeasts.apparition.ApparitionPoint;
import at.koopro.wizardsandbeasts.apparition.ApparitionServerLogic;
import at.koopro.wizardsandbeasts.apparition.ApparitionStartResult;
import at.koopro.wizardsandbeasts.apparition.ApparitionTier;
import at.koopro.wizardsandbeasts.util.PlayerScopedState;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Server-authoritative Three Ds. Owns the tick counter, the window and the release evaluation for every
 * in-flight attempt.
 *
 * <p>The client sends <i>intent</i> — "I have begun", "I have let go" — and never a timing result. Letting
 * the client report its own release tick would let a player always release perfectly and never splinch,
 * which is the whole design. The framework's {@code AbilityInput.chargeTicks} stays what it is (a
 * client-side input contract, un-revalidated) and every other ability keeps riding it unchanged.
 *
 * <p>State is transient and per-player, cleaned up on logout by {@link PlayerScopedState}.
 */
@NullMarked
public final class ApparitionChargeManager {

    /** Vanilla's sneak factor; moving faster than this fraction of your walk speed counts as moving. */
    private static final double SNEAK_SPEED_FACTOR = 0.3;
    /**
     * Blocks per tick walked per point of the movement-speed attribute on flat ground (default attribute
     * 0.1 walks about 0.216 b/t). The attribute is not itself a speed in blocks: comparing it straight
     * against a distance put the line at 0.03 b/t, below a sneak's ~0.065, so even sneaking counted as moving.
     */
    private static final double BLOCKS_PER_TICK_PER_SPEED = 2.16;
    /** Headroom over exact sneak speed, so a sneak with a little momentum is still a sneak. */
    private static final double SNEAK_HEADROOM = 1.25;
    /** Pack fullness above which the load itself destabilises the jump. */
    private static final double ENCUMBERED_FRACTION = 0.8;
    /** Food level at or below which a wizard is running on empty. Vanilla's own sprint threshold. */
    private static final int FAMISHED_FOOD_LEVEL = 6;

    private static final PlayerScopedState<ApparitionCharge> CHARGES =
            PlayerScopedState.create("apparition_charge");

    private ApparitionChargeManager() {}

    /**
     * Begins an attempt, replacing any already in flight.
     *
     * <p>Runs the gate and tells the player the outcome, so this is the single place an attempt is allowed
     * to start. Call it through {@link at.koopro.wizardsandbeasts.apparition.ApparitionService} rather than
     * directly: that is the door every entry point shares.
     *
     * @param anchor the memorised destination for {@link ApparitionTier#ANCHORED}, {@code null} for a blink
     * @return {@link ApparitionStartResult#STARTED}, or the reason nothing was started
     */
    public static ApparitionStartResult begin(ServerPlayer player, ApparitionTier tier,
                                              @Nullable ApparitionPoint anchor) {
        // An attempt already in flight is never replaced, and never complained about. This is what lets an
        // anchored jump be started from the destination selector and then released with the same key press
        // that would otherwise start a blink: the press finds a charge already running and does nothing.
        if (isCharging(player)) {
            return ApparitionStartResult.REJECTED_ALREADY_CHARGING;
        }
        ApparitionStartResult gate = ApparitionServerLogic.evaluateStart(player);
        ApparitionServerLogic.announce(player, gate);
        if (!gate.started()) {
            return gate;
        }
        float proficiency = AbilityProficiency.get(player, AbilityIds.APPARITION);
        ApparitionCharge charge = new ApparitionCharge(tier, proficiency,
                ApparitionServerLogic.windowFloorTicks(player), anchor, player.position());
        CHARGES.put(player, charge);
        ApparitionBroadcast.get().onChargeBegin(player, tier, charge.phase(),
                charge.windowOpen(), charge.windowClose());
        return ApparitionStartResult.STARTED;
    }

    public static boolean isCharging(ServerPlayer player) {
        return CHARGES.contains(player.getUUID());
    }

    public static ApparitionPhase phase(ServerPlayer player) {
        ApparitionCharge charge = CHARGES.get(player);
        return charge == null ? ApparitionPhase.IDLE : charge.phase();
    }

    /**
     * Where this player's in-flight attempt would currently put them, or {@code null} when there is no
     * attempt or the aim is not viable. Read-only; the presentation layer uses it so the destination ring
     * marks the spot the <i>server</i> resolved rather than the client's own guess at the same raycast.
     */
    public static @Nullable Vec3 destinationOf(ServerPlayer player) {
        ApparitionCharge charge = CHARGES.get(player);
        return charge == null ? null : charge.destination();
    }

    /** Drops the attempt with no cooldown, no exhaustion and no splinch. */
    public static void abort(ServerPlayer player) {
        ApparitionCharge charge = CHARGES.remove(player);
        if (charge != null) {
            // IDLE tells the presentation layer to tear down its motes; without it they would hang until the
            // client happened to receive something else about this player.
            ApparitionBroadcast.get().onPhaseChange(player, charge.tier(), ApparitionPhase.IDLE,
                    charge.elapsed(), charge.windowOpen(), charge.windowClose());
        }
    }

    /**
     * One tick of an in-flight attempt: re-aims, then discharges if the window has closed unreleased.
     * Called from the player tick.
     */
    public static void tick(ServerPlayer player) {
        ApparitionCharge charge = CHARGES.get(player);
        if (charge == null) {
            return;
        }
        if (!(player.level() instanceof ServerLevel level)) {
            abort(player);
            return;
        }
        ApparitionPhase before = charge.phase();
        // Aim first, then advance. The clock only runs once a destination exists, so resolving the raycast
        // after advancing would cost the player the very tick on which they found their spot.
        if (charge.tier() == ApparitionTier.BLINK) {
            charge.setDestination(aim(level, player));
        }
        charge.advance();
        if (charge.isOverdue()) {
            resolve(player, charge, ApparitionWindow.FORCED_DISCHARGE);
            return;
        }

        if (charge.elapsed() % ApparitionRiskReadout.INTERVAL_TICKS == 0) {
            ApparitionRiskReadout.show(player, destabilization(player, charge));
        }

        ApparitionPhase after = charge.phase();
        if (after != before) {
            ApparitionBroadcast.get().onPhaseChange(player, charge.tier(), after,
                    charge.elapsed(), charge.windowOpen(), charge.windowClose());
        } else {
            ApparitionBroadcast.get().onChargeTick(player, charge.tier(), after,
                    charge.elapsed(), charge.windowOpen(), charge.windowClose());
        }
    }

    /** The player let go. Evaluates the window and resolves the attempt. */
    public static void release(ServerPlayer player) {
        ApparitionCharge charge = CHARGES.get(player);
        if (charge == null) {
            return;
        }
        if (!player.isAlive()) {
            // A release already on the wire when its sender died is read after the death: a corpse goes nowhere.
            abort(player);
            return;
        }
        resolve(player, charge, charge.missTicksOnRelease());
    }

    /**
     * Registers a hit taken mid-attempt. For {@link ApparitionTier#ANCHORED} this ends the attempt then and
     * there — a seventy-tick hold cannot survive being shot at, which is what makes it legal in combat and
     * impossible in one.
     *
     * <p>The abort resolves at a raw miss of zero: the wizard let go the instant they were struck, and it is
     * the hit's own {@code +4} inflation that lands them on the minor rung. Resolving at the real release
     * miss instead would read the interruption as sixty ticks of panic and tear them apart for being shot at
     * early, which is not what a flinch costs.
     */
    public static void onDamaged(ServerPlayer player) {
        ApparitionCharge charge = CHARGES.get(player);
        if (charge == null) {
            return;
        }
        charge.recordDamage();
        if (charge.tier().abortsOnDamage()) {
            resolve(player, charge, 0);
        }
    }

    private static void resolve(ServerPlayer player, ApparitionCharge charge, int missTicks) {
        CHARGES.remove(player);
        ApparitionServerLogic.completeAttempt(player, charge, missTicks, destabilization(player, charge));
    }

    /** Raycast from the eye, resolved to a spot the player fits in; {@code null} while the aim is invalid. */
    private static @Nullable Vec3 aim(ServerLevel level, ServerPlayer player) {
        float proficiency = AbilityProficiency.get(player, AbilityIds.APPARITION);
        double range = ApparitionTier.BLINK.rangeBlocks(proficiency);
        HitResult hit = player.pick(range, 0.0f, false);
        Vec3 aimed = hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK
                ? Vec3.atCenterOf(blockHit.getBlockPos().relative(blockHit.getDirection()))
                : player.getEyePosition().add(player.getLookAngle().scale(range));
        return ApparitionLanding.resolve(level, player, aimed);
    }

    /**
     * What would work against the player if they began now and stood still: the destination list says it before the
     * hold starts. Hits and footwork are left out, because both only count during the hold.
     */
    public static Destabilization standing(ServerPlayer player) {
        return new Destabilization(0, false, isSubmerged(player), isEncumbered(player), isFamished(player), false,
                ApparitionServerLogic.isLicensed(player));
    }

    /** Snapshot of everything working against the player right now. */
    private static Destabilization destabilization(ServerPlayer player, ApparitionCharge charge) {
        return new Destabilization(
                charge.damageInstances(),
                isMovingFasterThanSneak(player),
                isSubmerged(player),
                isEncumbered(player),
                isFamished(player),
                false,
                ApparitionServerLogic.isLicensed(player));
    }

    private static boolean isSubmerged(ServerPlayer player) {
        return player.isEyeInFluidType(NeoForgeMod.WATER_TYPE.value())
                || player.isEyeInFluidType(NeoForgeMod.LAVA_TYPE.value());
    }

    /**
     * Whether the wizard was moving faster than a sneak when they let go.
     *
     * <p>Reads the movement the client reported for its last tick ({@code getKnownMovement}), not the server
     * entity's {@code getDeltaMovement}: a player moves itself, and the server-side velocity of a player is
     * not its walking speed — it can hold stale knockback or nothing at all.
     */
    private static boolean isMovingFasterThanSneak(ServerPlayer player) {
        double sneakSpeed = player.getAttributeValue(Attributes.MOVEMENT_SPEED)
                * BLOCKS_PER_TICK_PER_SPEED * SNEAK_SPEED_FACTOR * SNEAK_HEADROOM;
        return player.getKnownMovement().horizontalDistance() > sneakSpeed;
    }

    /**
     * True when the pack is more than {@link #ENCUMBERED_FRACTION} full — a wizard laden is a wizard torn.
     *
     * <p>The pack, and not {@code getContainerSize()}: that is 43 in 1.21.11 because it counts the four
     * armour slots, the off-hand, body and saddle alongside the 36 real ones. Counting those made a fully
     * armoured wizard measurably closer to encumbered for wearing a helmet, and made the threshold mean
     * something different from what it says.
     */
    private static boolean isEncumbered(ServerPlayer player) {
        int used = 0;
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            if (!player.getInventory().getItem(slot).isEmpty()) {
                used++;
            }
        }
        return used > Inventory.INVENTORY_SIZE * ENCUMBERED_FRACTION;
    }

    /**
     * True when the wizard is too hungry to hold themselves together.
     *
     * <p>Set at the point vanilla stops letting you sprint, which is already the game's own line for "out of
     * fuel" and needs no second number invented for it.
     */
    private static boolean isFamished(ServerPlayer player) {
        return player.getFoodData().getFoodLevel() <= FAMISHED_FOOD_LEVEL;
    }
}
