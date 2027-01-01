package at.koopro.wizardsandbeasts.artefact.portrait;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import org.jspecify.annotations.NullMarked;

import java.util.Optional;

/**
 * What everyone can see a portrait do. The server writes it, clients draw from it; all times are game times.
 *
 * @param awakeUntil woken in the night, and not yet asleep again
 * @param talksUntil the mouth moves until then
 * @param away       the sitter's own walk to another frame
 * @param guest      somebody else's walk to this one
 * @param openedAt   when the portrait last began to swing open, 0 if never
 * @param closedAt   when it last began to swing shut; open while this is the earlier one
 */
@NullMarked
public record PortraitLife(long awakeUntil, long talksUntil, Optional<PortraitVisit> away, Optional<PortraitVisit> guest,
                           long openedAt, long closedAt) {

    public static final PortraitLife STILL = new PortraitLife(0, 0, Optional.empty(), Optional.empty(), 0, 0);

    /** Ticks the frame takes to swing. */
    public static final int SWING = 14;

    private static final int DUSK = 13_500;
    private static final int DAWN = 23_000;

    public static final Codec<PortraitLife> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.optionalFieldOf("awake_until", 0L).forGetter(PortraitLife::awakeUntil),
            Codec.LONG.optionalFieldOf("talks_until", 0L).forGetter(PortraitLife::talksUntil),
            PortraitVisit.CODEC.optionalFieldOf("away").forGetter(PortraitLife::away),
            PortraitVisit.CODEC.optionalFieldOf("guest").forGetter(PortraitLife::guest),
            Codec.LONG.optionalFieldOf("opened_at", 0L).forGetter(PortraitLife::openedAt),
            Codec.LONG.optionalFieldOf("closed_at", 0L).forGetter(PortraitLife::closedAt)).apply(i, PortraitLife::new));

    public static final StreamCodec<ByteBuf, PortraitLife> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, PortraitLife::awakeUntil, ByteBufCodecs.VAR_LONG, PortraitLife::talksUntil,
            ByteBufCodecs.optional(PortraitVisit.STREAM_CODEC), PortraitLife::away,
            ByteBufCodecs.optional(PortraitVisit.STREAM_CODEC), PortraitLife::guest,
            ByteBufCodecs.VAR_LONG, PortraitLife::openedAt, ByteBufCodecs.VAR_LONG, PortraitLife::closedAt,
            PortraitLife::new);

    /** Portraits keep the hours of the people before them: they sleep at night unless somebody disturbs them. */
    public boolean asleep(long gameTime, long dayTime) {
        long hour = Math.floorMod(dayTime, 24_000L);
        return hour >= DUSK && hour < DAWN && gameTime >= awakeUntil && !isOpen()
                && guest.isEmpty() && away.isEmpty();
    }

    public boolean atHome(long gameTime) {
        return away.isEmpty() || away.get().outOfHome(gameTime) == 0f;
    }

    public boolean isOpen() {
        return openedAt > closedAt;
    }

    /** How far the frame stands open, 0 shut to 1 wide. */
    public float swing(float time) {
        float since = time - (isOpen() ? openedAt : closedAt);
        float part = openedAt == 0 ? 0f : Math.clamp(since / SWING, 0f, 1f);
        float eased = part * part * (3f - 2f * part);
        return openedAt == 0 ? 0f : isOpen() ? eased : 1f - eased;
    }

    public PortraitLife awake(long until) {
        return new PortraitLife(Math.max(awakeUntil, until), talksUntil, away, guest, openedAt, closedAt);
    }

    public PortraitLife talking(long until) {
        return new PortraitLife(Math.max(awakeUntil, until), until, away, guest, openedAt, closedAt);
    }

    public PortraitLife withAway(Optional<PortraitVisit> visit) {
        return new PortraitLife(awakeUntil, talksUntil, visit, guest, openedAt, closedAt);
    }

    public PortraitLife withGuest(Optional<PortraitVisit> visit) {
        return new PortraitLife(awakeUntil, talksUntil, away, visit, openedAt, closedAt);
    }

    public PortraitLife opened(long at) {
        return new PortraitLife(Math.max(awakeUntil, at + 200), talksUntil, away, guest, at, closedAt);
    }

    public PortraitLife closed(long at) {
        return new PortraitLife(awakeUntil, talksUntil, away, guest, openedAt, at);
    }
}
