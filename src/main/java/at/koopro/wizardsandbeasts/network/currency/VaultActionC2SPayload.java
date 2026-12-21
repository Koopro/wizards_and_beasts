package at.koopro.wizardsandbeasts.network.currency;

import at.koopro.wizardsandbeasts.util.TickBudget;
import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.command.debug.DebugHooks;
import at.koopro.wizardsandbeasts.currency.dragot.DragotExchange;
import at.koopro.wizardsandbeasts.currency.vault.CurrencyHelper;
import at.koopro.wizardsandbeasts.currency.vault.GringottsTransaction;
import at.koopro.wizardsandbeasts.currency.vault.PlayerVaultData;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import at.koopro.wizardsandbeasts.registry.CurrencyItemRegistry;

public record VaultActionC2SPayload(int actionOrdinal, int amount) implements CustomPacketPayload {
    /** The most coins one action moves; the counter's amount field stops there too. */
    public static final int MAX_TRANSACTION_AMOUNT = 4096;

    private static final String REJECT_NO_COINS = "gringotts.wizards_and_beasts.reject.no_coins";
    private static final String REJECT_INSUFFICIENT = "gringotts.wizards_and_beasts.reject.insufficient";
    private static final String REJECT_EXCHANGE = "gringotts.wizards_and_beasts.reject.exchange";
    private static final String REJECT_LARGEST = "gringotts.wizards_and_beasts.reject.largest";
    private static final String REJECT_FULL = "gringotts.wizards_and_beasts.reject.full";

    public static final Type<VaultActionC2SPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "vault_action"));

    public static final StreamCodec<ByteBuf, VaultActionC2SPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public VaultActionC2SPayload decode(ByteBuf buf) {
            return new VaultActionC2SPayload(buf.readByte(), buf.readInt());
        }

        @Override
        public void encode(ByteBuf buf, VaultActionC2SPayload pkt) {
            buf.writeByte(pkt.actionOrdinal);
            buf.writeInt(pkt.amount);
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /**
     * Actions handled per player per server tick. Not a gap between actions: a lagging server runs every click that piled
     * up in one tick, and a gap of two ticks once dropped all but the first of them without a word. Each action is decided
     * on the vault and the pocket as they stand when it runs, so a burst can move only what is there, and TCP delivers
     * each click once and in order, so nothing is ever applied twice. The budget only bounds what a client can make the
     * server do; anything over it is refused, and told.
     */
    public static final int ACTIONS_PER_TICK = 64;
    private static final String REJECT_BUSY = "gringotts.wizards_and_beasts.reject.busy";
    private static final String REJECT_NOT_AT_COUNTER = "gringotts.wizards_and_beasts.reject.not_at_counter";

    private static final TickBudget BUDGET = new TickBudget("vault_action", ACTIONS_PER_TICK);

    public static void handle(VaultActionC2SPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) {
                submit(player, pkt);
            }
        });
    }

    /**
     * One click as it reaches the server: handled now, or refused with a word when the tick's budget is spent. Public for
     * the tests, which send bursts the way a lagging server receives them.
     *
     * @return whether it was handled
     */
    public static boolean submit(ServerPlayer player, VaultActionC2SPayload pkt) {
        TickBudget.Verdict verdict = BUDGET.spend(player, player.level().getGameTime());
        if (!verdict.taken()) {
            if (verdict == TickBudget.Verdict.REFUSED_FIRST) {
                player.displayClientMessage(Component.translatable(REJECT_BUSY, ACTIONS_PER_TICK)
                        .withStyle(ChatFormatting.RED), true);
            }
            return false;
        }
        perform(player, pkt);
        return true;
    }

    /** The server's handling of one vault action, after the network hop. Public for the authority tests. */
    public static void perform(ServerPlayer player, VaultActionC2SPayload pkt) {
        {
            // A malformed action comes from no honest client, and is not answered.
            if (pkt.actionOrdinal < 0 || pkt.actionOrdinal >= Action.values().length) return;
            if (pkt.amount <= 0 || pkt.amount > MAX_TRANSACTION_AMOUNT) return;
            // Only at the counter of the teller that checked this player's papers — see GringottsCounter. An honest click
            // lands here when the player walked off with the screen open, so it is answered.
            if (!at.koopro.wizardsandbeasts.currency.vault.GringottsCounter.atCounter(player)) {
                player.displayClientMessage(Component.translatable(REJECT_NOT_AT_COUNTER).withStyle(ChatFormatting.RED), true);
                return;
            }

            Action action = Action.values()[pkt.actionOrdinal];
            PlayerVaultData vault = player.getData(ModAttachments.VAULT_DATA.get());

            // Reject reason for a no-op action, so a failed click gives feedback instead of a silent
            // nothing. null = the action moved coins; non-null = an action-bar line explaining why not.
            @Nullable String failKey = null;

            // A deposit that would take the vault past its ceiling is refused before a coin leaves the pocket, so no
            // coin is ever taken and then not credited.
            long incoming = incomingKnuts(player, action, pkt.amount);
            if (incoming > 0 && !vault.canCredit(incoming)) {
                player.displayClientMessage(Component.translatable(REJECT_FULL).withStyle(ChatFormatting.RED), true);
                return;
            }

            long before = vault.getTotalInKnuts();
            switch (action) {
                case DEPOSIT_KNUT -> {
                    if (!GringottsTransaction.isAcceptedCoin(new net.minecraft.world.item.ItemStack(CurrencyItemRegistry.KNUT.get()))) return;
                    int have = CurrencyHelper.countItem(player.getInventory(), CurrencyItemRegistry.KNUT.get());
                    int toDeposit = Math.min(pkt.amount, have);
                    if (toDeposit > 0 && CurrencyHelper.removeItems(player.getInventory(), CurrencyItemRegistry.KNUT.get(), toDeposit)) {
                        vault.depositKnuts(toDeposit);
                    } else {
                        failKey = REJECT_NO_COINS;
                    }
                }
                case DEPOSIT_SICKLE -> {
                    if (!GringottsTransaction.isAcceptedCoin(new net.minecraft.world.item.ItemStack(CurrencyItemRegistry.SICKLE.get()))) return;
                    int have = CurrencyHelper.countItem(player.getInventory(), CurrencyItemRegistry.SICKLE.get());
                    int toDeposit = Math.min(pkt.amount, have);
                    if (toDeposit > 0 && CurrencyHelper.removeItems(player.getInventory(), CurrencyItemRegistry.SICKLE.get(), toDeposit)) {
                        vault.depositSickles(toDeposit);
                    } else {
                        failKey = REJECT_NO_COINS;
                    }
                }
                case DEPOSIT_GALLEON -> {
                    if (!GringottsTransaction.isAcceptedCoin(new net.minecraft.world.item.ItemStack(CurrencyItemRegistry.GALLEON.get()))) return;
                    int have = CurrencyHelper.countItem(player.getInventory(), CurrencyItemRegistry.GALLEON.get());
                    int toDeposit = Math.min(pkt.amount, have);
                    if (toDeposit > 0 && CurrencyHelper.removeItems(player.getInventory(), CurrencyItemRegistry.GALLEON.get(), toDeposit)) {
                        vault.depositGalleons(toDeposit);
                    } else {
                        failKey = REJECT_NO_COINS;
                    }
                }
                case DEPOSIT_ALL -> {
                    if (!GringottsTransaction.isAcceptedCoin(new net.minecraft.world.item.ItemStack(CurrencyItemRegistry.KNUT.get()))
                            || !GringottsTransaction.isAcceptedCoin(new net.minecraft.world.item.ItemStack(CurrencyItemRegistry.SICKLE.get()))
                            || !GringottsTransaction.isAcceptedCoin(new net.minecraft.world.item.ItemStack(CurrencyItemRegistry.GALLEON.get()))) {
                        return;
                    }
                    int haveK = CurrencyHelper.countItem(player.getInventory(), CurrencyItemRegistry.KNUT.get());
                    int haveS = CurrencyHelper.countItem(player.getInventory(), CurrencyItemRegistry.SICKLE.get());
                    int haveG = CurrencyHelper.countItem(player.getInventory(), CurrencyItemRegistry.GALLEON.get());
                    if (haveK > 0) {
                        CurrencyHelper.removeItems(player.getInventory(), CurrencyItemRegistry.KNUT.get(), haveK);
                        vault.depositKnuts(haveK);
                    }
                    if (haveS > 0) {
                        CurrencyHelper.removeItems(player.getInventory(), CurrencyItemRegistry.SICKLE.get(), haveS);
                        vault.depositSickles(haveS);
                    }
                    if (haveG > 0) {
                        CurrencyHelper.removeItems(player.getInventory(), CurrencyItemRegistry.GALLEON.get(), haveG);
                        vault.depositGalleons(haveG);
                    }
                    if (haveK == 0 && haveS == 0 && haveG == 0) {
                        failKey = REJECT_NO_COINS;
                    }
                }
                case WITHDRAW_KNUT -> {
                    // Smart withdraw: auto-breaks sickles/galleons if not enough knuts
                    long withdrawn = vault.withdrawSmartKnuts(pkt.amount);
                    if (withdrawn > 0) {
                        CurrencyHelper.giveItems(player.getInventory(), CurrencyItemRegistry.KNUT.get(), (int) withdrawn);
                    } else {
                        failKey = REJECT_INSUFFICIENT;
                    }
                }
                case WITHDRAW_SICKLE -> {
                    // Smart withdraw: auto-breaks galleons if not enough sickles
                    long withdrawn = vault.withdrawSmartSickles(pkt.amount);
                    if (withdrawn > 0) {
                        CurrencyHelper.giveItems(player.getInventory(), CurrencyItemRegistry.SICKLE.get(), (int) withdrawn);
                    } else {
                        failKey = REJECT_INSUFFICIENT;
                    }
                }
                case WITHDRAW_GALLEON -> {
                    int toWithdraw = (int) Math.min(pkt.amount, vault.getGalleons());
                    if (toWithdraw > 0 && vault.withdrawGalleons(toWithdraw)) {
                        CurrencyHelper.giveItems(player.getInventory(), CurrencyItemRegistry.GALLEON.get(), toWithdraw);
                    } else {
                        failKey = REJECT_INSUFFICIENT;
                    }
                }
                case WITHDRAW_ALL -> {
                    // Same per-transaction cap as every other verb: "all" used to hand out the whole balance and cast
                    // it to int, so a balance past 2^31 coins wrapped to a negative stack count (or a huge one). The
                    // rest stays in the vault for the next press; nothing is lost and nothing is minted.
                    long k = Math.min(vault.getKnuts(), MAX_TRANSACTION_AMOUNT);
                    long s = Math.min(vault.getSickles(), MAX_TRANSACTION_AMOUNT);
                    long g = Math.min(vault.getGalleons(), MAX_TRANSACTION_AMOUNT);
                    if (k > 0) { vault.withdrawKnuts(k); CurrencyHelper.giveItems(player.getInventory(), CurrencyItemRegistry.KNUT.get(), (int) k); }
                    if (s > 0) { vault.withdrawSickles(s); CurrencyHelper.giveItems(player.getInventory(), CurrencyItemRegistry.SICKLE.get(), (int) s); }
                    if (g > 0) { vault.withdrawGalleons(g); CurrencyHelper.giveItems(player.getInventory(), CurrencyItemRegistry.GALLEON.get(), (int) g); }
                    if (k == 0 && s == 0 && g == 0) {
                        failKey = REJECT_INSUFFICIENT;
                    }
                }
                case EXCHANGE_KNUTS_TO_SICKLE -> { if (!vault.exchangeKnutsToSickle()) failKey = REJECT_EXCHANGE; }
                case EXCHANGE_SICKLE_TO_KNUTS -> { if (!vault.exchangeSickleToKnuts()) failKey = REJECT_EXCHANGE; }
                case EXCHANGE_SICKLES_TO_GALLEON -> { if (!vault.exchangeSicklesToGalleon()) failKey = REJECT_EXCHANGE; }
                case EXCHANGE_GALLEON_TO_SICKLES -> { if (!vault.exchangeGalleonToSickles()) failKey = REJECT_EXCHANGE; }
                case EXCHANGE_TO_LARGEST -> { if (!vault.exchangeToLargest()) failKey = REJECT_LARGEST; }
                case SELL_DRAGOTS -> {
                    // Result carries its own sentence — a Dragot exchange can fail six different ways
                    // and "the exchange failed" would tell the player nothing about which.
                    DragotExchange.Result result = DragotExchange.sell(player, pkt.amount);
                    player.displayClientMessage(result.message().copy()
                            .withStyle(result.ok() ? ChatFormatting.GOLD : ChatFormatting.RED), true);
                }
                case BUY_DRAGOTS -> {
                    DragotExchange.Result result = DragotExchange.buy(player, pkt.amount);
                    player.displayClientMessage(result.message().copy()
                            .withStyle(result.ok() ? ChatFormatting.GOLD : ChatFormatting.RED), true);
                }
            }
            DebugHooks.logVault(player, action.name(), pkt.amount, vault.getKnuts(), vault.getSickles(), vault.getGalleons());
            // Pocket coins in or out. A Dragot trade books itself as an exchange, and coin exchanges keep the value.
            if (action != Action.SELL_DRAGOTS && action != Action.BUY_DRAGOTS) {
                long moved = vault.getTotalInKnuts() - before;
                if (moved > 0) {
                    at.koopro.wizardsandbeasts.currency.billing.GringottsBilling.recordCirculation(player,
                            at.koopro.wizardsandbeasts.currency.billing.MoneyFlow.COUNTER_DEPOSIT, moved);
                } else if (moved < 0) {
                    at.koopro.wizardsandbeasts.currency.billing.GringottsBilling.recordCirculation(player,
                            at.koopro.wizardsandbeasts.currency.billing.MoneyFlow.COUNTER_WITHDRAWAL, -moved);
                }
            }

            if (failKey != null) {
                player.displayClientMessage(Component.translatable(failKey).withStyle(ChatFormatting.RED), true);
            }
            GringottsOpenS2CPayload.sendToPlayer(player);
            // Purse count and standing quote, so a Dragot trade updates the counter it was made at.
            DragotQuoteS2CPayload.sendToPlayer(player);
        }
    }

    /** The most a deposit action could add to the vault, in Knuts; 0 for anything that is not a deposit. */
    static long incomingKnuts(ServerPlayer player, Action action, int amount) {
        var inventory = player.getInventory();
        long knuts = CurrencyHelper.countItem(inventory, CurrencyItemRegistry.KNUT.get());
        long sickles = CurrencyHelper.countItem(inventory, CurrencyItemRegistry.SICKLE.get());
        long galleons = CurrencyHelper.countItem(inventory, CurrencyItemRegistry.GALLEON.get());
        return switch (action) {
            case DEPOSIT_KNUT -> Math.min(amount, knuts);
            case DEPOSIT_SICKLE -> Math.min(amount, sickles) * CurrencyHelper.KNUTS_PER_SICKLE;
            case DEPOSIT_GALLEON -> Math.min(amount, galleons) * CurrencyHelper.KNUTS_PER_GALLEON;
            case DEPOSIT_ALL -> CurrencyHelper.toKnuts(galleons, sickles, knuts);
            default -> 0L;
        };
    }

    public enum Action {
        DEPOSIT_KNUT,
        DEPOSIT_SICKLE,
        DEPOSIT_GALLEON,
        DEPOSIT_ALL,
        WITHDRAW_KNUT,
        WITHDRAW_SICKLE,
        WITHDRAW_GALLEON,
        WITHDRAW_ALL,
        EXCHANGE_KNUTS_TO_SICKLE,
        EXCHANGE_SICKLE_TO_KNUTS,
        EXCHANGE_SICKLES_TO_GALLEON,
        EXCHANGE_GALLEON_TO_SICKLES,
        /** Sell Dragots from the purse into the vault at the standing quote. */
        SELL_DRAGOTS,
        /** Buy Dragots into the purse out of the vault at the standing quote. */
        BUY_DRAGOTS,
        /** Change the whole vault into the largest coins it comes to. */
        EXCHANGE_TO_LARGEST
    }
}
