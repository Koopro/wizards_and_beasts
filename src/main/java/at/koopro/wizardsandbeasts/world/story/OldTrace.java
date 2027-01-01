package at.koopro.wizardsandbeasts.world.story;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;

import java.util.List;

/**
 * What Appare Vestigium shows at a place with a past ({@code data/<ns>/old_traces/<id>.json}): figures of golden dust
 * where people stood, and the way they went. Positions are blocks from the mark's floor centre, for a mark that faces
 * south; the mark's facing turns the whole scene, as the building around it was turned.
 */
@NullMarked
public record OldTrace(List<Figure> figures, List<Walk> walks) {

    public static final int LONGEST = 400;

    public enum Pose implements StringRepresentable {
        STAND("stand"), SIT("sit"), KNEEL("kneel"), LIE("lie"), CAST("cast"), REACH("reach"), CARRY("carry"),
        WOLF("wolf"), CREATURE("creature");

        public static final Codec<Pose> CODEC = StringRepresentable.fromEnum(Pose::values);
        private final String id;

        Pose(String id) {
            this.id = id;
        }

        @Override
        public String getSerializedName() {
            return id;
        }
    }

    /** One figure: where, which way it looks (0 south, 90 west), and from when to when in ticks. */
    public record Figure(Vec3 at, float yaw, Pose pose, float size, int from, int to) {
        static final Codec<Figure> CODEC = RecordCodecBuilder.create(i -> i.group(
                Vec3.CODEC.fieldOf("at").forGetter(Figure::at),
                Codec.FLOAT.optionalFieldOf("yaw", 0.0f).forGetter(Figure::yaw),
                Pose.CODEC.optionalFieldOf("pose", Pose.STAND).forGetter(Figure::pose),
                Codec.floatRange(0.2f, 2.0f).optionalFieldOf("size", 1.0f).forGetter(Figure::size),
                Codec.intRange(0, LONGEST).fieldOf("from").forGetter(Figure::from),
                Codec.intRange(1, LONGEST).fieldOf("to").forGetter(Figure::to)).apply(i, Figure::new));
    }

    /** Footprints along a line of points, appearing one after the other from {@code from}. */
    public record Walk(List<Vec3> points, int from, int ticksPerStep, boolean paws) {
        static final Codec<Walk> CODEC = RecordCodecBuilder.create(i -> i.group(
                Vec3.CODEC.listOf(2, 32).fieldOf("points").forGetter(Walk::points),
                Codec.intRange(0, LONGEST).optionalFieldOf("from", 0).forGetter(Walk::from),
                ExtraCodecs.intRange(1, 20).optionalFieldOf("ticks_per_step", 4).forGetter(Walk::ticksPerStep),
                Codec.BOOL.optionalFieldOf("paws", false).forGetter(Walk::paws)).apply(i, Walk::new));
    }

    public static final Codec<OldTrace> CODEC = RecordCodecBuilder.create(i -> i.group(
            Figure.CODEC.listOf(0, 12).optionalFieldOf("figures", List.of()).forGetter(OldTrace::figures),
            Walk.CODEC.listOf(0, 8).optionalFieldOf("walks", List.of()).forGetter(OldTrace::walks)
    ).apply(i, OldTrace::new));
}
