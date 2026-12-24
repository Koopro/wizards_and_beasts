package at.koopro.wizardsandbeasts.azkaban.prison;

import at.koopro.wizardsandbeasts.azkaban.data.AzkabanWorldData;
import at.koopro.wizardsandbeasts.azkaban.structure.AzkabanPiece;
import at.koopro.wizardsandbeasts.azkaban.structure.AzkabanStructures;
import at.koopro.wizardsandbeasts.azkaban.structure.blueprint.AzkabanBlueprint;
import at.koopro.wizardsandbeasts.azkaban.structure.blueprint.Canvas;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * This world's Azkaban as the prison needs it: the cells, the locker, the gate and the cave, in world positions. Read
 * from the drawing, so it is known before the first chunk of the island exists.
 *
 * @param origin    world position of the drawing's (0, 0, 0)
 * @param cells     every cell that locks, lowest first
 * @param caveMouth where the sailors' passage meets the open sea
 * @param chests    the rooms of the old fortress with a chest in them
 */
@NullMarked
public record AzkabanSite(BlockPos origin, List<Cell> cells, BlockPos caveMouth,
                          List<AzkabanBlueprint.ChestRoom> chests) {

    /** How far from the middle of the shaft, along either axis, a prisoner counts as gone. */
    private static final int OFF_THE_ISLAND = 72;

    private static final Map<MinecraftServer, AzkabanSite> KNOWN = new WeakHashMap<>();

    /**
     * @param level   gallery the cell opens onto
     * @param feet    where a prisoner stands
     * @param door    lower half of the door
     * @param outside on the gallery before the door
     * @param inside  the room behind the bars
     * @param yaw     looking from the window to the door
     */
    public record Cell(int level, BlockPos feet, BlockPos door, BlockPos outside, AABB inside, float yaw) {

        public boolean holds(Entity entity) {
            return inside.contains(entity.position());
        }
    }

    public AzkabanSite {
        cells = List.copyOf(cells);
        chests = List.copyOf(chests);
    }

    /** This world's prison, or null while there is none: the module is off or the world has no place for it. */
    public static synchronized @Nullable AzkabanSite of(MinecraftServer server) {
        AzkabanSite known = KNOWN.get(server);
        if (known != null) {
            return known;
        }
        StructureStart start = AzkabanStructures.findStart(server.overworld());
        if (start == null) {
            return null;
        }
        for (StructurePiece piece : start.getPieces()) {
            if (piece instanceof AzkabanPiece azkaban) {
                AzkabanSite site = read(azkaban.origin(), azkaban.blueprint());
                KNOWN.put(server, site);
                return site;
            }
        }
        return null;
    }

    /** The same, but only once the island stands: asking is cheap, and finds no place for one that nobody has been to. */
    public static synchronized @Nullable AzkabanSite built(MinecraftServer server) {
        AzkabanSite known = KNOWN.get(server);
        return known != null || AzkabanWorldData.get(server.overworld()).getCenter() == null ? known : of(server);
    }

    /** For game tests, whose world has no sea to put an island in. Null forgets it again. */
    public static synchronized void stage(MinecraftServer server, @Nullable AzkabanSite site) {
        if (site == null) {
            KNOWN.remove(server);
        } else {
            KNOWN.put(server, site);
        }
    }

    static AzkabanSite read(BlockPos origin, AzkabanBlueprint blueprint) {
        List<Cell> cells = blueprint.cells().stream().map(cell -> {
            BlockPos feet = at(origin, cell.feet());
            BlockPos door = at(origin, cell.door());
            return cell(cell.level(), feet, door, at(origin, cell.outside()), cell.mirrored());
        }).toList();
        return new AzkabanSite(origin, cells, at(origin, blueprint.caveMouth()), blueprint.chestRooms());
    }

    /** A cell from its marks: three wide, six deep from the outer wall to the bars, six high. */
    public static Cell cell(int level, BlockPos feet, BlockPos door, BlockPos outside, boolean mirrored) {
        AABB inside = mirrored
                ? new AABB(feet.getX() - 1, feet.getY() - 1, feet.getZ() - 1, door.getX() + 0.6, feet.getY() + 6, feet.getZ() + 2)
                : new AABB(feet.getX() - 1, feet.getY() - 1, feet.getZ() - 1, feet.getX() + 2, feet.getY() + 6, door.getZ() + 0.6);
        return new Cell(level, feet, door, outside, inside, mirrored ? -90.0f : 0.0f);
    }

    private static BlockPos at(BlockPos origin, int[] local) {
        return origin.offset(local[0], local[1], local[2]);
    }

    /** A cell by number; a number from an older drawing falls back into range. */
    public Cell cell(int number) {
        return cells.get(Math.floorMod(number, cells.size()));
    }

    public boolean left(Vec3 pos) {
        return Math.abs(pos.x - origin.getX() - AzkabanBlueprint.CENTER_X) > OFF_THE_ISLAND
                || Math.abs(pos.z - origin.getZ() - AzkabanBlueprint.CENTER_Z) > OFF_THE_ISLAND;
    }

    public boolean isLocker(BlockPos pos) {
        int[] from = AzkabanBlueprint.LOCKER_FROM;
        int[] to = AzkabanBlueprint.LOCKER_TO;
        BlockPos local = pos.subtract(origin);
        return local.getX() >= from[0] && local.getX() <= to[0] && local.getY() >= from[1] && local.getY() <= to[1]
                && local.getZ() >= from[2] && local.getZ() <= to[2];
    }

    /** Where the sealed gate throws back somebody walking into it, or null for somebody who is not in it. */
    public @Nullable Vec3 thrownBack(Vec3 pos) {
        double x = pos.x - origin.getX();
        double z = pos.z - origin.getZ();
        double y = pos.y - origin.getY();
        double out = x + z - AzkabanBlueprint.LONG_WALL;
        if (out < -4.0 || out > 5.0 || Math.abs(x - z) > 6.0 || y < Canvas.FLOOR || y > Canvas.FLOOR + 11) {
            return null;
        }
        double back = (out + 7.0) / 2.0;
        return new Vec3(pos.x - back, origin.getY() + Canvas.FLOOR + 1, pos.z - back);
    }

    /** The middle of the shaft, some way up: where the alarm sounds from. */
    public Vec3 shaft() {
        return Vec3.atCenterOf(origin.offset(AzkabanBlueprint.CENTER_X, AzkabanBlueprint.CENTER_Y + 20,
                AzkabanBlueprint.CENTER_Z));
    }
}
