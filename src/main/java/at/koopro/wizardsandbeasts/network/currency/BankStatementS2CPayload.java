package at.koopro.wizardsandbeasts.network.currency;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.currency.billing.MoneyFlow;
import at.koopro.wizardsandbeasts.currency.billing.MoneyJournal;
import at.koopro.wizardsandbeasts.market.MarketPricing;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.List;

/** The player's own last movements of money, newest first: the {@link MoneyJournal} as a goblin would read it out. */
@NullMarked
public record BankStatementS2CPayload(List<Line> lines) implements CustomPacketPayload {

    /**
     * @param flow    the {@link MoneyFlow} id
     * @param knuts   into the vault (positive) or out of it (negative)
     * @param daysAgo whole in-game days since, 0 for today
     */
    public record Line(String flow, long knuts, int daysAgo) {
        static final StreamCodec<ByteBuf, Line> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(64), Line::flow,
                ByteBufCodecs.VAR_LONG, Line::knuts,
                ByteBufCodecs.VAR_INT, Line::daysAgo,
                Line::new);
    }

    public static final Type<BankStatementS2CPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "bank_statement"));

    public static final StreamCodec<ByteBuf, BankStatementS2CPayload> STREAM_CODEC = Line.STREAM_CODEC
            .apply(ByteBufCodecs.list(MoneyJournal.CAPACITY))
            .map(BankStatementS2CPayload::new, BankStatementS2CPayload::lines);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** The journal as signed lines, newest first. Retired flows and money the vault never saw are left out. */
    public static List<Line> read(MoneyJournal journal, long gameTime) {
        long today = Math.floorDiv(gameTime, MarketPricing.TICKS_PER_DAY);
        List<Line> lines = new ArrayList<>();
        for (MoneyJournal.Entry entry : journal.entries().reversed()) {
            MoneyFlow flow = MoneyFlow.byId(entry.flow());
            if (flow == null || flow == MoneyFlow.DRAGOT_TENDER) {
                continue;
            }
            long ago = today - Math.floorDiv(entry.gameTime(), MarketPricing.TICKS_PER_DAY);
            lines.add(new Line(flow.id(), flow.credits() ? entry.knuts() : -entry.knuts(),
                    (int) Math.clamp(ago, 0L, Integer.MAX_VALUE)));
        }
        return lines;
    }

    public static void sendToPlayer(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new BankStatementS2CPayload(
                read(player.getData(ModAttachments.MONEY_JOURNAL.get()), player.level().getGameTime())));
    }
}
