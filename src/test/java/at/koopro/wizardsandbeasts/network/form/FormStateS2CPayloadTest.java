package at.koopro.wizardsandbeasts.network.form;

import at.koopro.wizardsandbeasts.form.state.FormState;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FormStateS2CPayloadTest {

    private static FormStateS2CPayload roundTrip(FormStateS2CPayload payload) {
        ByteBuf buf = Unpooled.buffer();
        FormStateS2CPayload.STREAM_CODEC.encode(buf, payload);
        return FormStateS2CPayload.STREAM_CODEC.decode(buf);
    }

    @Test
    void shiftingStateSurvivesTheWire() {
        FormState state = FormState.shifting(FormState.Phase.SHIFTING_IN,
                Identifier.fromNamespaceAndPath("wizards_and_beasts", "werewolf"), "ash", 987654321L, 70,
                FormState.Cause.MOON);
        FormStateS2CPayload payload = new FormStateS2CPayload(UUID.randomUUID(), state);
        assertEquals(payload, roundTrip(payload));
    }

    @Test
    void humanStateSurvivesTheWire() {
        FormStateS2CPayload payload = new FormStateS2CPayload(UUID.randomUUID(), FormState.HUMAN);
        assertEquals(payload, roundTrip(payload));
    }
}
