package at.koopro.wizardsandbeasts.tent;

import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The threshold of a tent leads to the same spot on both sides, whichever way the tent faces. */
class TentGeometryTest {

    private static TentRecord tent(Direction facing) {
        return new TentRecord(new UUID(1, 2), 4, Level.OVERWORLD, new BlockPos(100, 70, -30), facing, true);
    }

    @Test
    void throughAndBackIsWhereOneStarted() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            TentPassage in = tent(facing).inward();
            Vec3 point = in.here().add(0.3, 0.7, -0.4);
            assertNear(point, in.back().carry(in.carry(point)));
            assertEquals(in.depth(point), -in.back().depth(in.carry(point)), 1.0E-9, "depth, facing " + facing);
        }
    }

    @Test
    void whoLooksInLooksIntoTheRoom() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            TentPassage in = tent(facing).inward();
            assertEquals(facing.getOpposite(), in.into());
            assertNear(TentRoom.INTO.getUnitVec3(), in.turn(facing.getOpposite().getUnitVec3()));
            assertEquals(0.0f, net.minecraft.util.Mth.wrapDegrees(
                    in.turnYaw(facing.getOpposite().toYRot()) - TentRoom.INTO.toYRot()), 1.0E-4f);
        }
    }

    @Test
    void onlyThroughTheEntranceCountsAsWalkingIn() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            TentPassage in = tent(facing).inward();
            Vec3 into = in.into().getUnitVec3();
            Vec3 side = in.into().getClockWise().getUnitVec3();
            assertTrue(in.hasCrossed(in.here().add(into.scale(0.1)), 2.4));
            assertFalse(in.hasCrossed(in.here().add(into.scale(-0.1)), 2.4), "in front of it");
            assertFalse(in.hasCrossed(in.here().add(into.scale(0.1)).add(side), 2.4), "beside it");
            assertFalse(in.hasCrossed(in.here().add(into.scale(0.1)).add(0, 2.5, 0), 2.4), "on the roof");
            assertFalse(in.hasCrossed(in.here().add(into.scale(3.0)), 2.4), "behind the tent");
        }
    }

    @Test
    void theEntranceIsOpenAndTheWallsAreNot() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            TentPassage in = tent(facing).inward();
            Vec3 into = in.into().getUnitVec3();
            Vec3 door = in.here().add(into.scale(0.06));
            AABB player = AABB.ofSize(door.add(0, 0.9, 0), 0.6, 1.8, 0.6);
            assertFalse(hits(facing, player), "a player does not fit through, facing " + facing);
            assertTrue(hits(facing, player.move(in.into().getClockWise().getUnitVec3())), "no canvas beside the entrance");
            assertTrue(hits(facing, player.move(into.scale(2.6))), "no canvas at the back");
        }
    }

    @Test
    void whoeverWalksAtThePostsIsLedToTheMiddle() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            TentPassage in = tent(facing).inward();
            Vec3 into = in.into().getUnitVec3();
            Vec3 side = in.into().getClockWise().getUnitVec3();
            for (double off : new double[]{-0.6, 0.4}) {
                Vec3 feet = in.here().add(into.scale(-0.3)).add(side.scale(off));
                for (int tick = 0; tick < 8; tick++) {
                    feet = feet.add(in.lead(feet, into));
                }
                assertTrue(Math.abs(in.aside(feet)) <= 0.15, "still at the post, facing " + facing);
                assertEquals(Vec3.ZERO, in.lead(in.here().add(into.scale(-0.3)).add(side.scale(off)), side), "led without walking in");
            }
            assertEquals(Vec3.ZERO, in.lead(in.here().add(into.scale(-0.3)).add(side.scale(1.2)), into), "led from beside the tent");
            assertEquals(Vec3.ZERO, in.lead(in.here().add(into.scale(-2)).add(side.scale(0.4)), into), "led from afar");
        }
    }

    private static boolean hits(Direction facing, AABB box) {
        BlockPos centre = tent(facing).pos();
        for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-1, 0, -1), centre.offset(1, 2, 1))) {
            for (AABB part : TentShape.cut(pos.getX() - centre.getX(), pos.getY() - centre.getY(), pos.getZ() - centre.getZ(),
                    facing).toAabbs()) {
                if (part.move(pos).intersects(box)) {
                    return true;
                }
            }
        }
        return false;
    }

    @Test
    void roomsLieWhereNoTrunkEverIsAndKnowTheirNumber() {
        for (int slot : new int[]{0, 1, 77}) {
            BlockPos corner = TentRoom.corner(slot);
            assertTrue(corner.getX() < 0);
            assertEquals(slot, TentRoom.slotAt(corner));
            assertEquals(slot, TentRoom.slotAt(corner.offset(TentRoom.WIDE - 1, 3, TentRoom.BACK)));
            assertEquals(slot, TentRoom.slotAt(corner.offset(TentRoom.WEST, 1, 8)));
            assertEquals(slot, TentRoom.slotAt(corner.offset(TentRoom.EAST, 1, 9)));
            assertEquals(-1, TentRoom.slotAt(corner.offset(100, 0, 0)));
            assertEquals(-1, TentRoom.slotAt(corner.offset(-100, 0, 0)));
            // one section for the sitting room, so it is on the screen at once
            assertEquals(corner.getX() >> 4, corner.getX() + TentRoom.WIDE - 1 >> 4);
            assertEquals(corner.getY() >> 4, corner.getY() + TentRoom.HIGH - 1 >> 4);
            assertEquals(corner.getZ() >> 4, corner.getZ() + TentRoom.BACK >> 4);
        }
        assertEquals(-1, TentRoom.slotAt(new BlockPos(8, 65, 8)));
        assertEquals(-1, TentRoom.slotAt(new BlockPos(0, 65, 0)));
    }

    @Test
    void aTentIsReadBackAsItWasSaved() {
        TentRecord tent = tent(Direction.WEST);
        assertEquals(tent, TentRecord.CODEC.parse(JsonOps.INSTANCE,
                TentRecord.CODEC.encodeStart(JsonOps.INSTANCE, tent).getOrThrow()).getOrThrow());
    }

    private static void assertNear(Vec3 expected, Vec3 actual) {
        assertTrue(expected.distanceTo(actual) < 1.0E-6, expected + " but was " + actual);
    }
}
