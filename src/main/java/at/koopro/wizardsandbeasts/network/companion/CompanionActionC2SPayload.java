package at.koopro.wizardsandbeasts.network.companion;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.creature.bond.BondableBeast;
import at.koopro.wizardsandbeasts.creature.companion.CompanionCommand;
import at.koopro.wizardsandbeasts.creature.companion.Companions;
import at.koopro.wizardsandbeasts.feedback.PlayerFeedback;
import at.koopro.wizardsandbeasts.network.PacketCodecUtils;
import at.koopro.wizardsandbeasts.util.PlayerScopedState;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jspecify.annotations.NullMarked;

import java.util.UUID;

/**
 * C→S: a button on the companions board — an order, a name, or letting a companion go.
 *
 * <p>Names a creature and an intent. The server finds the creature itself, checks the sender is its owner, and
 * lets the companion layer decide whether it obeys ({@link Companions#command}); a client cannot order someone
 * else's creature, one out of range, or one that has not learned the command.
 *
 * @param name the new name for {@link Action#NAME}; empty otherwise, and empty takes a name off
 */
@NullMarked
public record CompanionActionC2SPayload(UUID companion, Action action, CompanionCommand command, String name)
        implements CustomPacketPayload {

    public enum Action { COMMAND, RELEASE, REFRESH, NAME }

    public static final Type<CompanionActionC2SPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "companion_action"));

    private static final long MIN_TICKS_BETWEEN = 4;
    private static final PlayerScopedState<Long> LAST = PlayerScopedState.create("companion_action");

    /** Longer than any name that is kept, so a paste is cut by the server and not refused at decode. */
    private static final StreamCodec<ByteBuf, String> NAME = ByteBufCodecs.stringUtf8(64);

    /** Every action but naming. */
    public CompanionActionC2SPayload(UUID companion, Action action, CompanionCommand command) {
        this(companion, action, command, "");
    }

    public static CompanionActionC2SPayload named(UUID companion, String name) {
        return new CompanionActionC2SPayload(companion, Action.NAME, CompanionCommand.FOLLOW, name);
    }

    public static final StreamCodec<ByteBuf, CompanionActionC2SPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public CompanionActionC2SPayload decode(ByteBuf buf) {
            UUID id = PacketCodecUtils.readUUID(buf);
            int a = buf.readByte();
            int c = buf.readByte();
            Action[] actions = Action.values();
            CompanionCommand[] commands = CompanionCommand.values();
            return new CompanionActionC2SPayload(id,
                    a >= 0 && a < actions.length ? actions[a] : Action.REFRESH,
                    c >= 0 && c < commands.length ? commands[c] : CompanionCommand.FOLLOW,
                    NAME.decode(buf));
        }

        @Override
        public void encode(ByteBuf buf, CompanionActionC2SPayload payload) {
            PacketCodecUtils.writeUUID(buf, payload.companion());
            buf.writeByte(payload.action().ordinal());
            buf.writeByte(payload.command().ordinal());
            NAME.encode(buf, payload.name());
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(CompanionActionC2SPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            long now = player.level().getGameTime();
            if (!PlayerScopedState.throttle(LAST, player, now, MIN_TICKS_BETWEEN)) {
                return;
            }
            if (payload.action() == Action.REFRESH) {
                CompanionRosterS2CPayload.send(player);
                // The Creatures page also says how much watching a page still needs, which is not synced as it grows.
                at.koopro.wizardsandbeasts.network.bestiary.BestiaryDataSyncPayload.syncToPlayer(player);
                return;
            }
            BondableBeast beast = Companions.find(player, payload.companion());
            if (beast == null) {
                PlayerFeedback.actionBar(player, Component.translatable("companion.wizards_and_beasts.not_here"));
                return;
            }
            switch (payload.action()) {
                case COMMAND -> Companions.command(player, beast, payload.command());
                case RELEASE -> Companions.release(player, beast);
                case NAME -> Companions.name(player, beast, payload.name());
                default -> { }
            }
        });
    }
}
