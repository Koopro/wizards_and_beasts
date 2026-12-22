package at.koopro.wizardsandbeasts.memory;

import at.koopro.wizardsandbeasts.registry.ModAttachments;
import net.minecraft.server.level.ServerPlayer;

import java.util.Comparator;
import java.util.List;

public final class MemoryService {

    public static final float MEMORY_BONUS_SCALE = 6.0f;
    public static final float MAX_MEMORY_BONUS   = 20.0f;

    private MemoryService() {}

    /**
     * Forms a memory keyed by sourceKey unless that key is on cooldown.
     * Returns true if a memory was actually formed. All timing via level.getGameTime() (monotonic).
     */
    public static boolean tryFormMemory(ServerPlayer player, MemoryType type, float intensity,
                                        String sourceKey, long cooldownTicks) {
        return tryFormMemory(player, type, intensity, sourceKey, cooldownTicks, "");
    }

    /** {@link #tryFormMemory(ServerPlayer, MemoryType, float, String, long)}, naming who the memory is about. */
    public static boolean tryFormMemory(ServerPlayer player, MemoryType type, float intensity,
                                        String sourceKey, long cooldownTicks, String subject) {
        PlayerMemoryData data = player.getData(ModAttachments.MEMORIES.get());
        long now = player.level().getGameTime();
        if (data.isOnCooldown(sourceKey, now)) return false;

        float clamped = Math.max(0f, Math.min(1f, intensity));
        data.addMemory(new MemoryEntry(type, clamped, sourceKey, now, MemoryPlace.keyFor(player),
                player.level().getServer().overworld().getDayTime(), witnesses(player), subject, false, ""));
        data.setCooldown(sourceKey, now + cooldownTicks);
        return true;
    }

    /** Within how many blocks another player counts as having been there, and how many of them are remembered. */
    private static final double WITNESS_REACH = 24.0;
    private static final int MAX_WITNESSES = 3;

    private static List<String> witnesses(ServerPlayer player) {
        return player.level().getPlayers(other -> other != player && !other.isSpectator() && !other.isInvisible()
                        && other.distanceToSqr(player) <= WITNESS_REACH * WITNESS_REACH).stream()
                .sorted(Comparator.comparingDouble(other -> other.distanceToSqr(player)))
                .limit(MAX_WITNESSES)
                .map(other -> other.getGameProfile().name())
                .toList();
    }

    /** How much each unit of painful intensity takes from the Patronus, and the most it can take. */
    public static final float PAIN_SCALE       = 5.0f;
    public static final float MAX_PAIN_PENALTY = 15.0f;

    /**
     * What painful memories take from the Patronus (owner, A12 option 1): bounded, so the charm grows harder but never
     * impossible. Canon: the Dementors' pull is the memories a wizard would rather not keep.
     */
    public static float patronusMemoryPenalty(ServerPlayer player) {
        float sum = player.getData(ModAttachments.MEMORIES.get()).intensitySum(MemoryType.PAINFUL);
        return Math.min(MAX_PAIN_PENALTY, sum * PAIN_SCALE);
    }

    /** Takes the newest painful memory away (a Swooping Evil's sting); whether there was one. */
    public static boolean forgetNewestPainful(ServerPlayer player) {
        return player.getData(ModAttachments.MEMORIES.get()).forgetNewest(MemoryType.PAINFUL).isPresent();
    }

    /** Bounded, intensity-weighted Patronus contribution from accumulated HAPPY memories. */
    public static float patronusMemoryBonus(ServerPlayer player) {
        float sum = player.getData(ModAttachments.MEMORIES.get()).happyIntensitySum();
        return Math.min(MAX_MEMORY_BONUS, sum * MEMORY_BONUS_SCALE);
    }
}
