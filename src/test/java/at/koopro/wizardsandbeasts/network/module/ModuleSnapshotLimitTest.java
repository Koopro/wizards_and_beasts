package at.koopro.wizardsandbeasts.network.module;

import at.koopro.wizardsandbeasts.module.ModuleState;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.EncoderException;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ModuleSnapshotLimitTest {
    @Test
    void fullSnapshotFitsAndOverflowWritesNothing() {
        var states = new LinkedHashMap<Identifier, ModuleState>();
        for (int i = 0; i < 256; i++) states.put(Identifier.parse("test:m" + i), ModuleState.DISABLED);
        var codec = ModuleStateSyncPayload.STREAM_CODEC;
        var buffer = Unpooled.buffer();
        try {
            var full = new ModuleStateSyncPayload(states, Map.of());
            codec.encode(buffer, full);
            assertEquals(full, codec.decode(buffer));
            assertFalse(buffer.isReadable());
            buffer.clear();
            states.put(Identifier.parse("test:overflow"), ModuleState.PREVIEW);
            assertThrows(EncoderException.class, () -> codec.encode(buffer, new ModuleStateSyncPayload(states, Map.of())));
            assertEquals(0, buffer.writerIndex());
        } finally {
            buffer.release();
        }
    }
}
