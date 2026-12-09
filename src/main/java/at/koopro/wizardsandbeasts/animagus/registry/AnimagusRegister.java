package at.koopro.wizardsandbeasts.animagus.registry;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.ability.PlayerAbilityHelper;
import at.koopro.wizardsandbeasts.animagus.ritual.AnimagusCoat;
import at.koopro.wizardsandbeasts.animagus.ritual.AnimagusVision;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Ministry's Animagus Registry (CANON_ANIMAGUS.md §5): who, what animal, what markings. Public: Hermione looked it
 * up at thirteen (PoA ch. 18), and it is short, "only seven Animagi this century". Registering is free and lawful;
 * not registering is the offence. The flag on the player ({@code animagusRegistered}) is what the law reads; this is
 * the record anyone can read at the counter.
 */
@NullMarked
public final class AnimagusRegister extends SavedData {

    /** One line of the register. {@code coat} is the coat variant, markings included. */
    public record Entry(UUID who, String name, String form, String coat, long day) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("who").forGetter(Entry::who),
                Codec.STRING.fieldOf("name").forGetter(Entry::name),
                Codec.STRING.fieldOf("form").forGetter(Entry::form),
                Codec.STRING.optionalFieldOf("coat", "").forGetter(Entry::coat),
                Codec.LONG.optionalFieldOf("day", 0L).forGetter(Entry::day)
        ).apply(i, Entry::new));
    }

    public static final SavedDataType<AnimagusRegister> TYPE = new SavedDataType<>(
            WizardsAndBeastsMod.MODID + "_animagus_register",
            AnimagusRegister::new,
            RecordCodecBuilder.create(i -> i.group(
                    Entry.CODEC.listOf().optionalFieldOf("entries", List.of()).forGetter(r -> List.copyOf(r.entries.values()))
            ).apply(i, AnimagusRegister::new)));

    private final Map<UUID, Entry> entries = new LinkedHashMap<>();

    private AnimagusRegister() {
    }

    private AnimagusRegister(List<Entry> stored) {
        stored.forEach(e -> entries.put(e.who(), e));
    }

    public static AnimagusRegister get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public List<Entry> entries() {
        return new ArrayList<>(entries.values());
    }

    /** Puts the player on the register (and the law's flag with it). Returns false if they cannot be. */
    public static boolean register(ServerPlayer player) {
        if (!PlayerAbilityHelper.isAnimagusUnlocked(player)) {
            return false;
        }
        String form = PlayerAbilityHelper.getAnimagusFormId(player);
        String coat = player.getData(ModAttachments.ANIMAGUS_MASTERY.get()).coat();
        long day = player.level().getServer().overworld().getDayTime() / 24000L;
        AnimagusRegister register = get(player.level().getServer());
        register.entries.put(player.getUUID(), new Entry(player.getUUID(), player.getGameProfile().name(),
                form == null ? "" : form, coat, day));
        register.setDirty();
        PlayerAbilityHelper.setAnimagusRegistered(player, true);
        return true;
    }

    /** Takes the player off (an operator's revocation). */
    public static void revoke(ServerPlayer player) {
        AnimagusRegister register = get(player.level().getServer());
        if (register.entries.remove(player.getUUID()) != null) {
            register.setDirty();
        }
        PlayerAbilityHelper.setAnimagusRegistered(player, false);
    }

    /** "A Cat, silver tabby, spectacle markings round the eyes" — what the register says of an entry. */
    public static MutableComponent describe(String form, String coat) {
        MutableComponent text = AnimagusVision.animal(form);
        if (coat.isEmpty()) {
            return text;
        }
        String plain = coat;
        String marking = null;
        for (String m : AnimagusCoat.MARKINGS) {
            if (coat.endsWith("_" + m)) {
                plain = coat.substring(0, coat.length() - m.length() - 1);
                marking = m;
            }
        }
        text.append(", ").append(Component.translatableWithFallback(
                "animagus.wizards_and_beasts.coat." + plain, plain.replace('_', ' ')));
        if (marking != null) {
            text.append(", ").append(Component.translatable("animagus.wizards_and_beasts.marking." + marking));
        }
        return text;
    }
}
