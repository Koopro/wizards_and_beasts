package at.koopro.wizardsandbeasts.network.form;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.form.state.FormState;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.NullMarked;

import java.util.UUID;

/**
 * One player's {@link FormState}, sent to that player and everyone tracking them.
 *
 * <p>Only the id, variant and phase travel: the body numbers, rig and shift live in the form definition the client
 * already holds ({@code SyncFormDefinitionsPayload}). A condition is never sent, only the body, so nobody learns
 * from the wire that a player carries lycanthropy until the moon shows it.
 */
@NullMarked
public record FormStateS2CPayload(UUID player, FormState state) implements CustomPacketPayload {

    public static final Type<FormStateS2CPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "form_state"));

    public static final StreamCodec<ByteBuf, FormStateS2CPayload> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, FormStateS2CPayload::player,
            FormState.STREAM_CODEC, FormStateS2CPayload::state,
            FormStateS2CPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Tells {@code player} and everyone tracking them. */
    public static void broadcast(ServerPlayer player, FormState state) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new FormStateS2CPayload(player.getUUID(), state));
    }

    /** Tells one observer about {@code target}, when the observer first sees them. */
    public static void tell(ServerPlayer observer, ServerPlayer target, FormState state) {
        PacketDistributor.sendToPlayer(observer, new FormStateS2CPayload(target.getUUID(), state));
    }
}
