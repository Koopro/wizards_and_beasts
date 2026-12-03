package at.koopro.wizardsandbeasts.heritage.identity;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.feedback.NoticeKind;
import at.koopro.wizardsandbeasts.feedback.PlayerFeedback;
import at.koopro.wizardsandbeasts.heritage.Heritage;
import at.koopro.wizardsandbeasts.heritage.HeritageAPI;
import at.koopro.wizardsandbeasts.heritage.data.PlayerHeritageData;
import at.koopro.wizardsandbeasts.network.heritage.MetamorphHairS2CPayload;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.jspecify.annotations.NullMarked;

import java.util.List;

/**
 * The Metamorphmagus: born, never made (Tonks, Teddy Lupin; CANON_PEOPLES.md section 6).
 *
 * <p>Owner ruling 2026-12-03: a rare roll when a character is first born Wizardkind (about 1 in 20), and an operator
 * can grant or take it. The gift here is the hair, changed at will with a moment's concentration (the wheel ability
 * cycles colours); emotion shows through on its own: badly hurt, the colour drains to mousy brown, as grief left
 * Tonks's hair (HBP). That part is client-side, read off health every player already sees.
 *
 * <p>A birth trait, stored as the flag {@code birth:metamorphmagus} so {@code PlayerHeritageData.hasTrait} sees it
 * like any lineage trait; the chosen colour is the flag {@link #HAIR_FLAG}.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class Metamorphmagus {

    public static final String TRAIT = "metamorphmagus";
    public static final String HAIR_FLAG = "metamorph_hair";
    /** One in this many Wizardkind characters is born one. */
    public static final int BIRTH_ODDS = 20;
    /** No colour chosen: the player's own hair. */
    public static final int NATURAL = -1;

    /**
     * The colours the wheel cycles through, then back to natural: film Tonks's violet and bubblegum pink, the red
     * her temper flips it to, turquoise, white-blonde and raven black.
     */
    public static final List<Integer> PALETTE = List.of(0xFFB040E0, 0xFFFF4FA0, 0xFFD8302A, 0xFF2FC8C0, 0xFFF0E6C8,
            0xFF1A1A1E);

    private Metamorphmagus() {}

    public static boolean is(PlayerHeritageData data) {
        return data.hasTrait(TRAIT);
    }

    public static boolean is(ServerPlayer player) {
        return is(HeritageAPI.getData(player));
    }

    /**
     * The birth roll, made once, the first time a character is committed as Wizardkind. Returns whether they were
     * born one.
     */
    public static boolean rollAtBirth(ServerPlayer player, Heritage heritage, RandomSource random) {
        if (heritage != Heritage.WIZARDKIND || random.nextInt(BIRTH_ODDS) != 0) {
            return false;
        }
        grant(player, true);
        PlayerFeedback.toast(player, NoticeKind.DISCOVERY,
                Component.translatable("message.wizards_and_beasts.metamorph.born.title"),
                Component.translatable("message.wizards_and_beasts.metamorph.born.body"));
        return true;
    }

    /** Operator grant or removal. Removing also drops the chosen colour. */
    public static void grant(ServerPlayer player, boolean on) {
        PlayerHeritageData data = HeritageAPI.getData(player);
        if (on) {
            data.setFlag(PlayerHeritageData.BIRTH_TRAIT_PREFIX + TRAIT, "true");
        } else {
            data.removeFlag(PlayerHeritageData.BIRTH_TRAIT_PREFIX + TRAIT);
            data.removeFlag(HAIR_FLAG);
        }
        HeritageAPI.syncTransformation(player);
        MetamorphHairS2CPayload.broadcast(player, hair(player));
    }

    /** The chosen colour, or {@link #NATURAL}. */
    public static int hair(ServerPlayer player) {
        PlayerHeritageData data = HeritageAPI.getData(player);
        if (!is(data)) {
            return NATURAL;
        }
        String raw = data.getFlag(HAIR_FLAG);
        try {
            return raw == null ? NATURAL : (int) Long.parseLong(raw, 16);
        } catch (NumberFormatException e) {
            return NATURAL;
        }
    }

    /** The wheel: the next colour, and after the last one the player's own hair again. */
    public static void cycle(ServerPlayer player) {
        if (!is(player)) {
            return;
        }
        int now = hair(player);
        int i = PALETTE.indexOf(now);
        int next = i + 1 >= PALETTE.size() ? NATURAL : PALETTE.get(i + 1);
        PlayerHeritageData data = HeritageAPI.getData(player);
        if (next == NATURAL) {
            data.removeFlag(HAIR_FLAG);
        } else {
            data.setFlag(HAIR_FLAG, Integer.toHexString(next));
        }
        // The visible effort: Tonks screws up her eyes (OotP ch. 3).
        player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS,
                0.4f, 1.6f);
        MetamorphHairS2CPayload.broadcast(player, next);
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer observer && event.getTarget() instanceof ServerPlayer target) {
            MetamorphHairS2CPayload.tell(observer, target, hair(target));
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            MetamorphHairS2CPayload.broadcast(player, hair(player));
        }
    }
}
