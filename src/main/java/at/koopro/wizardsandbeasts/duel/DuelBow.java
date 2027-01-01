package at.koopro.wizardsandbeasts.duel;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.util.WandHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A challenge made and taken with a bow instead of a command: duellists bow to one another first (<i>Chamber of
 * Secrets</i> ch. 11). Crouching for a moment, wand in hand, in front of a wizard who looks back is a bow. To somebody
 * who has challenged you it is the answer; from a duelist it is the challenge; from anybody else it is a courtesy and
 * does nothing. The gesture is ORIGINAL DESIGN.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class DuelBow {

    /** How long the crouch is held before it counts as a bow. */
    public static final int BOW_TICKS = 15;
    private static final double REACH = 8.0;
    /** Cosine of how far off each may look and still be facing the other: about 25 degrees. */
    private static final double FACING = 0.9;

    /** Ticks each crouching player has been down; only players with a wand in hand are in here. */
    private static final Map<UUID, Integer> CROUCHED = new ConcurrentHashMap<>();

    private DuelBow() {}

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!player.isCrouching() || player.isUsingItem() || !WandHelper.isWand(player.getMainHandItem())) {
            CROUCHED.remove(player.getUUID());
            return;
        }
        if (CROUCHED.merge(player.getUUID(), 1, Integer::sum) == BOW_TICKS) {
            bow(player);
        }
    }

    private static void bow(ServerPlayer player) {
        if (FormalDuels.inDuel(player)) {
            return;
        }
        ServerPlayer other = facing(player);
        if (other == null) {
            return;
        }
        if (FormalDuels.challengedBy(player, other)) {
            FormalDuels.accept(player);
        } else if (!FormalDuels.challengedBy(other, player)) {
            FormalDuels.challenge(player, other);
        }
    }

    /** The wizard {@code player} stands eye to eye with, wand in hand as well; null when there is none. */
    private static @Nullable ServerPlayer facing(ServerPlayer player) {
        for (Player near : player.level().players()) {
            if (near instanceof ServerPlayer other && other != player && !other.isSpectator() && !other.isInvisible()
                    && other.distanceToSqr(player) <= REACH * REACH && WandHelper.isWand(other.getMainHandItem())
                    && looksAt(player, other) && looksAt(other, player) && player.hasLineOfSight(other)) {
                return other;
            }
        }
        return null;
    }

    private static boolean looksAt(Player one, Player two) {
        Vec3 way = two.getEyePosition().subtract(one.getEyePosition()).multiply(1, 0, 1).normalize();
        Vec3 look = one.getLookAngle().multiply(1, 0, 1).normalize();
        return way.dot(look) >= FACING;
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        CROUCHED.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        CROUCHED.clear();
    }
}
