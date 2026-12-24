package at.koopro.wizardsandbeasts.market;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.currency.vault.CurrencyHelper;
import at.koopro.wizardsandbeasts.location.LocationDefinition;
import at.koopro.wizardsandbeasts.location.LocationText;
import at.koopro.wizardsandbeasts.location.Locations;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * One true thing about today's prices, for somebody in the street to be cross about ("Dragon liver, sixteen Sickles an
 * ounce, they're mad" - Philosopher's Stone ch. 5).
 */
@NullMarked
public final class MarketGossip {

    /** A price is talked about from this much above the usual one. */
    private static final double DEAR = 1.1;
    private static final String KEY = "street.wizards_and_beasts.gossip.";

    private MarketGossip() {}

    /** Something out of the ordinary at one of {@code shops}, the same one for the same {@code seed}; null when nothing is. */
    public static @Nullable Component about(ServerPlayer player, List<String> shops, long seed) {
        if (!MarketTrade.open()) {
            return null;
        }
        List<Component> talk = new ArrayList<>();
        MarketBook book = MarketBook.get(player.level().getServer());
        for (String shop : shops) {
            Identifier location = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, shop);
            LocationDefinition def = Locations.open(location);
            MarketDefinition market = def == null ? null : def.market().orElse(null);
            if (market == null) {
                continue;
            }
            for (MarketGood good : market.sells()) {
                double pressure = book.pressure(MarketBook.key(location.toString(), MarketDefinition.Side.SELLS, good.id()),
                        MarketTrade.now(player), MarketTrade.halfLife(market));
                double unit = MarketPricing.buyUnit(good.priceKnuts(), good.depth(), pressure);
                if (unit >= DEAR * good.priceKnuts()) {
                    talk.add(Component.translatable(KEY + "dear", MarketTrade.goodName(good, player), LocationText.name(location),
                            CurrencyHelper.formatFromKnuts((long) Math.ceil(unit * MarketTrade.scale()))));
                }
            }
            for (MarketGood good : market.buys()) {
                if (market.demandBonus() > 0.0f
                        && MarketTrade.inDemand(location, market, good, MarketTrade.day(player))) {
                    talk.add(Component.translatable(KEY + "wanted", MarketTrade.goodName(good, player),
                            LocationText.name(location)));
                }
            }
        }
        return talk.isEmpty() ? null : talk.get(new Random(seed).nextInt(talk.size()));
    }
}
