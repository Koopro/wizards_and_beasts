package at.koopro.wizardsandbeasts.network.handbook;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.handbook.HandbookProgress;
import at.koopro.wizardsandbeasts.util.PlayerScopedState;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jspecify.annotations.NullMarked;

/**
 * Client → server: the reader opened an entry, or laid or lifted a ribbon in one. Carries only the intent; whether the
 * entry exists and may be read is decided in {@link HandbookProgress}.
 */
@NullMarked
public record HandbookActionC2SPayload(Action action, Identifier entry) implements CustomPacketPayload {

    public enum Action { READ, BOOKMARK }

    /** Ticks between handled actions per player: a held click is not a stream of ribbons. */
    private static final long MIN_TICKS_BETWEEN = 2;
    private static final PlayerScopedState<Long> LAST_ACTION = PlayerScopedState.create("handbook_action");

    public static final Type<HandbookActionC2SPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "handbook_action"));

    public static final StreamCodec<ByteBuf, HandbookActionC2SPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(i -> Action.values()[Math.floorMod(i, Action.values().length)], Action::ordinal),
            HandbookActionC2SPayload::action,
            Identifier.STREAM_CODEC,
            HandbookActionC2SPayload::entry,
            HandbookActionC2SPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(HandbookActionC2SPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            // Reading is never throttled away: a page turned fast is still read. Ribbons are.
            if (payload.action() == Action.BOOKMARK
                    && !PlayerScopedState.throttle(LAST_ACTION, player, player.level().getGameTime(), MIN_TICKS_BETWEEN)) {
                return;
            }
            switch (payload.action()) {
                case READ -> HandbookProgress.markRead(player, payload.entry());
                case BOOKMARK -> HandbookProgress.toggleBookmark(player, payload.entry());
            }
        });
    }
}
