package at.koopro.wizardsandbeasts.tent;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;

/**
 * A doorway that is in two places: {@code here}, the middle of its threshold on this side, looked through along
 * {@code into}, and the same threshold {@code there}, on the other side, looked through along {@code thereInto}.
 * What is one step past the threshold here is one step past it there, turned by the angle between the two.
 */
@NullMarked
public record TentPassage(Vec3 here, Direction into, Vec3 there, Direction thereInto) {

    /** The doorway is one block wide and two high. */
    public static final double WIDTH = 1.0;
    public static final double HEIGHT = 2.0;
    /** This far off the middle a player still fits through. */
    private static final double CLEAR = 0.15;
    private static final double LED_FROM = 0.9;
    private static final double LED_STEP = 0.1;

    /** Quarter turns, clockwise from above, from this side to the other. */
    public int quarterTurns() {
        return Math.floorMod(thereInto.get2DDataValue() - into.get2DDataValue(), 4);
    }

    /** How far {@code point} is past the threshold; negative in front of it. */
    public double depth(Vec3 point) {
        return (point.x - here.x) * into.getStepX() + (point.z - here.z) * into.getStepZ();
    }

    /** How far {@code point} is to the side of the doorway's middle. */
    public double aside(Vec3 point) {
        Direction side = into.getClockWise();
        return (point.x - here.x) * side.getStepX() + (point.z - here.z) * side.getStepZ();
    }

    /** Whether someone standing at {@code feet} is past the threshold, no more than {@code reach} deep. */
    public boolean hasCrossed(Vec3 feet, double reach) {
        double depth = depth(feet);
        return depth >= 0.0 && depth <= reach && Math.abs(aside(feet)) <= WIDTH / 2.0 + 0.1
                && feet.y > here.y - 0.6 && feet.y < here.y + HEIGHT;
    }

    /**
     * The doorway is hardly wider than a player, so one who walks at its posts is led to its middle.
     *
     * @param feet where they stand
     * @param wish which way they mean to walk
     * @return a small step to the side, or zero
     */
    public Vec3 lead(Vec3 feet, Vec3 wish) {
        double depth = depth(feet);
        double aside = aside(feet);
        double ahead = wish.dot(into.getUnitVec3());
        if (depth < -LED_FROM || depth > 0.4 || Math.abs(aside) <= CLEAR || Math.abs(aside) > WIDTH * 0.75
                || Math.abs(feet.y - here.y) > 0.6 || ahead < 0.5 || ahead < wish.horizontalDistance() * 0.7) {
            return Vec3.ZERO;
        }
        double step = Math.min(LED_STEP, Math.abs(aside) - CLEAR / 2.0);
        return into.getClockWise().getUnitVec3().scale(-Math.signum(aside) * step);
    }

    public Vec3 carry(Vec3 point) {
        return there.add(turn(point.subtract(here)));
    }

    public Vec3 turn(Vec3 vector) {
        return switch (quarterTurns()) {
            case 1 -> new Vec3(-vector.z, vector.y, vector.x);
            case 2 -> new Vec3(-vector.x, vector.y, -vector.z);
            case 3 -> new Vec3(vector.z, vector.y, -vector.x);
            default -> vector;
        };
    }

    public float turnYaw(float yaw) {
        return Mth.wrapDegrees(yaw + 90.0f * quarterTurns());
    }

    /** The same doorway walked the other way. */
    public TentPassage back() {
        return new TentPassage(there, thereInto.getOpposite(), here, into.getOpposite());
    }
}
