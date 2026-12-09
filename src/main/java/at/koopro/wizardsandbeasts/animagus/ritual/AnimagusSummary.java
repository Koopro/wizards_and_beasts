package at.koopro.wizardsandbeasts.animagus.ritual;

import at.koopro.wizardsandbeasts.ability.PlayerAbilityHelper;
import at.koopro.wizardsandbeasts.network.animagus.AnimagusSummaryS2CPayload;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.NullMarked;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Builds a player's {@link AnimagusSummaryS2CPayload} and sends it when it differs from the last one sent. */
@NullMarked
public final class AnimagusSummary {

    private static final Map<UUID, AnimagusSummaryS2CPayload> LAST = new ConcurrentHashMap<>();

    private AnimagusSummary() {}

    public static AnimagusSummaryS2CPayload of(ServerPlayer player) {
        AnimagusRitual ritual = AnimagusRitualService.get(player);
        AnimagusMastery mastery = player.getData(ModAttachments.ANIMAGUS_MASTERY.get());
        long now = AnimagusRitualService.sky(player).now();
        long gameTime = player.level().getGameTime();
        String form = PlayerAbilityHelper.getAnimagusFormId(player);
        boolean unlocked = PlayerAbilityHelper.isAnimagusUnlocked(player);
        boolean known = unlocked || mastery.mishap();
        return new AnimagusSummaryS2CPayload(
                ritual.stage().name().toLowerCase(java.util.Locale.ROOT),
                ritual.stage() == AnimagusRitual.Stage.LEAF
                        ? (int) AnimagusRitualRules.leafDaysLeft(ritual.leafDay(), now) : 0,
                ritual.recitals(),
                AnimagusRitualRules.heartbeat(ritual.recitals()),
                ritual.dewSpot().isPresent() ? (int) AnimagusRitualRules.dewDaysLeft(ritual.dewSince(), now) : -1,
                known && form != null ? form : "",
                known ? mastery.coat() : "",
                unlocked,
                PlayerAbilityHelper.isAnimagusRegistered(player),
                mastery.changes(),
                (int) Math.max(0L, Math.min(Integer.MAX_VALUE, mastery.lockUntil() - gameTime)),
                mastery.animalMind() && mastery.locked(gameTime),
                mastery.mishap());
    }

    /** Sends if changed. The hold's countdown is rounded to seconds so it does not resend every tick. */
    public static void pushIfChanged(ServerPlayer player) {
        AnimagusSummaryS2CPayload now = of(player);
        AnimagusSummaryS2CPayload key = new AnimagusSummaryS2CPayload(now.stage(), now.leafDaysLeft(),
                now.recitals(), now.heartbeat(), now.dewDaysLeft(), now.form(), now.coat(), now.unlocked(),
                now.registered(), now.changes(), now.lockTicksLeft() / 20, now.animalMind(), now.mishap());
        if (key.equals(LAST.get(player.getUUID()))) {
            return;
        }
        LAST.put(player.getUUID(), key);
        PacketDistributor.sendToPlayer(player, now);
    }

    public static void forget(UUID player) {
        LAST.remove(player);
    }
}
