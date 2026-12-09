package at.koopro.wizardsandbeasts.network.form;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.form.def.FormDefinition;
import at.koopro.wizardsandbeasts.form.def.FormDefinitions;
import at.koopro.wizardsandbeasts.network.PayloadBroadcast;
import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import org.jspecify.annotations.NullMarked;

import java.util.Map;

/**
 * Server → client copy of every form definition, on join and on {@code /reload}.
 *
 * <p>The whole definition is sent, not a digest: the client draws the rig, sizes the box and plays the shift from
 * it, so per-player form syncs only need to carry the form id and phase.
 */
@NullMarked
public record SyncFormDefinitionsPayload(Map<Identifier, FormDefinition> forms) implements CustomPacketPayload {

    public static final Type<SyncFormDefinitionsPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "sync_form_definitions"));

    public static final StreamCodec<ByteBuf, SyncFormDefinitionsPayload> STREAM_CODEC =
            ByteBufCodecs.fromCodec(Codec.unboundedMap(Identifier.CODEC, FormDefinition.CODEC))
                    .map(SyncFormDefinitionsPayload::new, SyncFormDefinitionsPayload::forms);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    @EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
    public static final class SyncOnDatapack {
        private SyncOnDatapack() {}

        @SubscribeEvent
        public static void onDatapackSync(OnDatapackSyncEvent event) {
            PayloadBroadcast.toSyncTarget(event, new SyncFormDefinitionsPayload(FormDefinitions.serverSnapshot()));
        }
    }
}
