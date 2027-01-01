package at.koopro.wizardsandbeasts.settlement;

import at.koopro.wizardsandbeasts.feedback.NoticeKind;
import at.koopro.wizardsandbeasts.feedback.PlayerFeedback;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.settlement.street.Streets;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.NullMarked;

/**
 * A player has reached a settlement. Posts report this from their once-a-second look, so finding a place costs no
 * per-player tick: nothing runs for a player who is nowhere near one.
 */
@NullMarked
public final class SettlementDiscovery {

    private SettlementDiscovery() {}

    /** Records the first arrival and says the place's name once. Later visits are silent. */
    public static void arrive(ServerPlayer player, String site) {
        arrive(player, site, player.blockPosition());
    }

    /** {@code post} is a spot that belongs to the place: a player is usually still outside its walls on arriving. */
    public static void arrive(ServerPlayer player, String site, net.minecraft.core.BlockPos post) {
        KnownPlaces known = player.getData(ModAttachments.KNOWN_PLACES.get());
        if (known.has(site)) {
            // A save from before the village had its own name knows its shops and not the village.
            if (!known.has(SettlementNames.HOGSMEADE) && Streets.inVillage(player.level(), post)) {
                player.setData(ModAttachments.KNOWN_PLACES.get(), known.with(SettlementNames.HOGSMEADE));
            }
            return;
        }
        player.setData(ModAttachments.KNOWN_PLACES.get(), known.with(site));
        String landmark = SettlementNames.landmark(player.level(), post);
        if (SettlementNames.HOGSMEADE.equals(landmark)) {
            // Every shop there keeps its own post; the village is arrived at once.
            if (known.has(landmark)) {
                return;
            }
            player.setData(ModAttachments.KNOWN_PLACES.get(), known.with(site).with(landmark));
        }
        if (landmark != null) {
            PlayerFeedback.toast(player, NoticeKind.DISCOVERY,
                    Component.translatable("settlement.wizards_and_beasts." + landmark + ".title"),
                    Component.translatable("settlement.wizards_and_beasts." + landmark + ".subtitle"));
            return;
        }
        SettlementData.Site data = SettlementData.get(player.level()).site(site);
        Component name = data == null ? Component.translatable("settlement.wizards_and_beasts.unnamed")
                : SettlementNames.ofSeed(data.seed());
        PlayerFeedback.toast(player, NoticeKind.DISCOVERY,
                Component.translatable("settlement.wizards_and_beasts.discovered.title"), name);
    }
}
