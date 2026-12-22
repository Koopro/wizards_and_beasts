package at.koopro.wizardsandbeasts.career.track;

import at.koopro.wizardsandbeasts.career.CareerProfile;
import at.koopro.wizardsandbeasts.career.Profession;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Where a career leads: its ranks in order, each with its wage a day. The one thing about a track a player needs
 * before holding the career, for the leaflet that offers it; the rest of the track stays on the server.
 *
 * @param steps the ranks, the first held on choosing the career
 */
@NullMarked
public record CareerLadder(List<Step> steps) {

    /** The most ranks a track may have ({@link CareerTrack#CODEC}), so the most a packet may name. */
    private static final int MAX_STEPS = 32;

    /** One rank: its id in the track (named by {@link CareerText#rank}) and what it pays a day. */
    public record Step(String rankId, int wageKnuts) {

        public static final StreamCodec<ByteBuf, Step> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(64), Step::rankId,
                ByteBufCodecs.VAR_INT, Step::wageKnuts,
                Step::new);
    }

    public static final StreamCodec<ByteBuf, CareerLadder> STREAM_CODEC =
            Step.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_STEPS)).map(CareerLadder::new, CareerLadder::steps);

    public CareerLadder {
        steps = List.copyOf(steps);
    }

    /** The ladder of a track, its wages worked out as {@code CareerWork} pays them. */
    public static CareerLadder of(Profession profession, CareerTrack track) {
        int base = CareerProfile.of(profession).dailyWage();
        List<Step> steps = new ArrayList<>(track.ranks().size());
        for (CareerTrack.Rank rank : track.ranks()) {
            steps.add(new Step(rank.id(), (int) Math.round(base * (double) rank.wageMultiplier())));
        }
        return new CareerLadder(steps);
    }

    /** Every loaded track's ladder. */
    public static Map<Profession, CareerLadder> all() {
        Map<Profession, CareerLadder> out = new EnumMap<>(Profession.class);
        for (Profession profession : Profession.values()) {
            CareerTrack track = CareerTracks.get(profession);
            if (track != null) {
                out.put(profession, of(profession, track));
            }
        }
        return out;
    }
}
