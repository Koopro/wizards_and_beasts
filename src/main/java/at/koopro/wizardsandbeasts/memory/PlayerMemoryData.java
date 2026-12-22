package at.koopro.wizardsandbeasts.memory;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class PlayerMemoryData {

    private static final Codec<Map<String, Long>> COOLDOWN_CODEC =
            Codec.unboundedMap(Codec.STRING, Codec.LONG);

    public static final Codec<PlayerMemoryData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            MemoryEntry.CODEC.listOf().optionalFieldOf("memories", List.of()).forGetter(d -> d.memories),
            COOLDOWN_CODEC.optionalFieldOf("cooldowns", Map.of()).forGetter(d -> d.cooldowns),
            Codec.STRING.optionalFieldOf("patronus", "").forGetter(d -> d.patronus)
    ).apply(instance, PlayerMemoryData::new));

    private final List<MemoryEntry> memories;
    private final Map<String, Long> cooldowns;
    /** {@link MemoryEntry#key()} of the happy memory held on to for the Patronus, or empty. */
    private String patronus;

    /** Most memories one wizard keeps. Past it the faintest happy one of their own fades first. */
    public static final int MAX_MEMORIES = 120;

    public PlayerMemoryData() { this(List.of(), Map.of(), ""); }

    private PlayerMemoryData(List<MemoryEntry> memories, Map<String, Long> cooldowns, String patronus) {
        this.patronus = patronus;
        this.memories = new ArrayList<>(memories);
        this.cooldowns = new HashMap<>(cooldowns);
    }

    public List<MemoryEntry> memories() { return memories; }

    public void addMemory(MemoryEntry entry) {
        memories.add(entry);
        while (memories.size() > MAX_MEMORIES) {
            memories.remove(faintest(entry));
        }
    }

    /**
     * What fades when there are too many: your own faintest happy or everyday memory, the oldest of equals; painful
     * and borrowed ones only when nothing else is left. The newcomer and the Patronus memory never do.
     */
    private MemoryEntry faintest(MemoryEntry newcomer) {
        return memories.stream()
                .filter(m -> m != newcomer && !m.key().equals(patronus))
                .min(Comparator.comparing((MemoryEntry m) -> m.type() == MemoryType.PAINFUL || m.borrowed())
                        .thenComparing(MemoryEntry::intensity)
                        .thenComparing(MemoryEntry::createdGameTime))
                .orElse(newcomer);
    }

    public Optional<MemoryEntry> find(String key) {
        return memories.stream().filter(m -> m.key().equals(key)).findFirst();
    }

    public String patronus() { return patronus; }

    /** Holds on to a happy memory of one's own for the Patronus, or lets go of it if it was the one. */
    public boolean togglePatronus(String key) {
        if (key.equals(patronus)) {
            patronus = "";
            return true;
        }
        if (find(key).filter(m -> m.type() == MemoryType.HAPPY && m.weighs()).isEmpty()) {
            return false;
        }
        patronus = key;
        return true;
    }

    /** Leaves a painful memory of one's own in the basin, or takes it back. */
    public boolean setInBasin(String key, boolean left) {
        for (int i = 0; i < memories.size(); i++) {
            MemoryEntry m = memories.get(i);
            if (m.key().equals(key) && m.type() == MemoryType.PAINFUL && !m.borrowed() && m.inBasin() != left) {
                memories.set(i, m.withInBasin(left));
                return true;
            }
        }
        return false;
    }

    /** Pours a friend's memory away. Your own cannot be thrown out like that. */
    public boolean pourAway(String key) {
        return memories.removeIf(m -> m.borrowed() && m.key().equals(key));
    }

    public boolean isOnCooldown(String sourceKey, long currentTick) {
        Long expiry = cooldowns.get(sourceKey);
        return expiry != null && currentTick < expiry;
    }
    public void setCooldown(String sourceKey, long expiryTick) { cooldowns.put(sourceKey, expiryTick); }

    /** What the happy memories add up to; the one held on to for the Patronus counts twice. */
    public float happyIntensitySum() {
        return intensitySum(MemoryType.HAPPY) + find(patronus).map(MemoryEntry::intensity).orElse(0f);
    }

    /** Only what {@linkplain MemoryEntry#weighs() weighs}: nothing left in the basin, nothing borrowed. */
    public float intensitySum(MemoryType type) {
        float sum = 0f;
        for (MemoryEntry m : memories) if (m.type() == type && m.weighs()) sum += m.intensity();
        return sum;
    }

    /** Removes the most recently formed memory of {@code type} still in the head; empty when there is none. */
    public Optional<MemoryEntry> forgetNewest(MemoryType type) {
        MemoryEntry newest = null;
        for (MemoryEntry m : memories) {
            if (m.type() == type && m.weighs() && (newest == null || m.createdGameTime() >= newest.createdGameTime())) newest = m;
        }
        if (newest == null) return Optional.empty();
        memories.remove(newest);
        return Optional.of(newest);
    }
}
