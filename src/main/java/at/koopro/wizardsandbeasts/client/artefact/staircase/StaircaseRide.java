package at.koopro.wizardsandbeasts.client.artefact.staircase;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.artefact.staircase.TurningStaircase;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Carries the player along on a staircase that turns. Before the player's own step they are moved and turned with the
 * stone under them; after it they are set down on the tread they have come to, so they can walk, turn and jump all the
 * while.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class StaircaseRide {

    private static final List<TurningStaircase> TURNING = new ArrayList<>();
    private static boolean riding;
    /** The staircase that carried the player last, and the game time up to which it has. */
    private static @Nullable TurningStaircase carrier;
    private static long carriedTo;

    private StaircaseRide() {}

    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof TurningStaircase staircase) {
            TURNING.add(staircase);
        }
    }

    @SubscribeEvent
    static void onLeave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof TurningStaircase staircase) {
            TURNING.remove(staircase);
            if (carrier == staircase) {
                carrier = null;
            }
        }
    }

    private static boolean walks(LocalPlayer player) {
        return !player.isSpectator() && !player.getAbilities().flying && !player.isPassenger() && !player.noPhysics;
    }

    @SubscribeEvent
    static void before(PlayerTickEvent.Pre event) {
        if (TURNING.isEmpty() || !(event.getEntity() instanceof LocalPlayer player) || !walks(player)) {
            return;
        }
        long now = player.level().getGameTime();
        for (TurningStaircase staircase : TURNING) {
            // the clock is set by the server now and then, so a tick is not always one tick on
            long from = staircase == carrier && Math.abs(now - carriedTo) < 20 ? carriedTo : now - 1;
            if (staircase.level() == player.level() && staircase.isTurning() && staircase.isOn(player.position(), from, 1.3)) {
                carrier = staircase;
                carriedTo = now;
                Vec3 to = staircase.carried(player.position(), from, now);
                if (player.level().noCollision(player, player.getBoundingBox().move(to.subtract(player.position())).deflate(0.05))) {
                    player.setPos(to);
                    float turned = (float) Math.toDegrees(staircase.angle(now) - staircase.angle(from));
                    player.setYRot(player.getYRot() + turned);
                    player.yBodyRot += turned;
                }
                return;
            }
        }
        carrier = null;
    }

    @SubscribeEvent
    static void after(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof LocalPlayer player)) {
            return;
        }
        boolean was = riding;
        riding = false;
        if (TURNING.isEmpty() || !walks(player) || player.getDeltaMovement().y > 0.01) {
            return;
        }
        long now = player.level().getGameTime();
        for (TurningStaircase staircase : TURNING) {
            if (staircase.level() != player.level() || !staircase.isTurning()) {
                continue;
            }
            Vec3 stands = staircase.standing(player.position(), now, was || player.onGround());
            if (stands != null) {
                player.setPos(stands);
                player.setDeltaMovement(player.getDeltaMovement().multiply(1, 0, 1));
                player.setOnGround(true);
                player.resetFallDistance();
                riding = true;
                return;
            }
        }
    }
}
