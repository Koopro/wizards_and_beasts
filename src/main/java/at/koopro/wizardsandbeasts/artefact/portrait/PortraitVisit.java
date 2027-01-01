package at.koopro.wizardsandbeasts.artefact.portrait;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import org.jspecify.annotations.NullMarked;

import java.util.UUID;

/**
 * One walk from a sitter's own frame to another and back. Written once, to both portraits; every position on the way
 * follows from the game time, so neither side needs further word and a reloaded world picks the walk up where it was.
 *
 * @param sitter    who walks
 * @param home      the portrait they come from
 * @param host      the portrait they call on
 * @param leaves    game time they set out
 * @param arrives   game time they step into the other frame
 * @param departs   game time they start back
 * @param homeSide  the side of their own frame they leave by, as the viewer sees it: -1 left, 1 right
 * @param hostSide  the side of the other frame they come in by
 */
@NullMarked
public record PortraitVisit(Sitter sitter, UUID home, UUID host, long leaves, long arrives, long departs,
                            int homeSide, int hostSide) {

    /** Ticks a sitter takes from the middle of a frame to its edge. */
    public static final int WALK = 36;

    public static final Codec<PortraitVisit> CODEC = RecordCodecBuilder.create(i -> i.group(
            Sitter.CODEC.fieldOf("sitter").forGetter(PortraitVisit::sitter),
            UUIDUtil.CODEC.fieldOf("home").forGetter(PortraitVisit::home),
            UUIDUtil.CODEC.fieldOf("host").forGetter(PortraitVisit::host),
            Codec.LONG.fieldOf("leaves").forGetter(PortraitVisit::leaves),
            Codec.LONG.fieldOf("arrives").forGetter(PortraitVisit::arrives),
            Codec.LONG.fieldOf("departs").forGetter(PortraitVisit::departs),
            Codec.INT.fieldOf("home_side").forGetter(PortraitVisit::homeSide),
            Codec.INT.fieldOf("host_side").forGetter(PortraitVisit::hostSide)).apply(i, PortraitVisit::new));

    public static final StreamCodec<ByteBuf, PortraitVisit> STREAM_CODEC = StreamCodec.composite(
            Sitter.STREAM_CODEC, PortraitVisit::sitter, UUIDUtil.STREAM_CODEC, PortraitVisit::home,
            UUIDUtil.STREAM_CODEC, PortraitVisit::host, ByteBufCodecs.VAR_LONG, PortraitVisit::leaves,
            ByteBufCodecs.VAR_LONG, PortraitVisit::arrives, ByteBufCodecs.VAR_LONG, PortraitVisit::departs,
            ByteBufCodecs.VAR_INT, PortraitVisit::homeSide, ByteBufCodecs.VAR_INT, PortraitVisit::hostSide,
            PortraitVisit::new);

    /** Game time they step back into their own frame. */
    public long returns() {
        return departs + WALK + (arrives - leaves - WALK);
    }

    /** Game time the walk is over and both portraits may forget it. */
    public long over() {
        return returns() + WALK;
    }

    /**
     * Where the sitter is in their own frame: 0 in their place, 1 past the edge they leave by, and anything above 1
     * out of sight.
     */
    public float outOfHome(float time) {
        if (time < leaves) {
            return 0f;
        }
        if (time < returns()) {
            return Math.min((time - leaves) / WALK, 2f);
        }
        return Math.max(0f, 1f - (time - returns()) / WALK);
    }

    /** Where the sitter is in the host's frame: 1 past the edge, 0 in the place beside the host; above 1 not there. */
    public float outOfHost(float time) {
        if (time < arrives || time > departs + WALK) {
            return 2f;
        }
        return time < departs ? Math.max(0f, 1f - (time - arrives) / WALK) : (time - departs) / WALK;
    }

    /** True while the sitter stands in the host's frame and neither comes nor goes. */
    public boolean together(long time) {
        return time >= arrives + WALK && time < departs;
    }
}
