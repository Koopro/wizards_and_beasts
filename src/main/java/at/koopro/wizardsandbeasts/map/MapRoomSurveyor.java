package at.koopro.wizardsandbeasts.map;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.map.chart.MapGlyph;
import at.koopro.wizardsandbeasts.map.chart.MapSheet;
import at.koopro.wizardsandbeasts.map.chart.MapSheetBook;
import at.koopro.wizardsandbeasts.map.chart.MapStorey;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.CeilingHangingSignBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.WallHangingSignBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Draws the rooms the holder is in, as a floor plan.
 *
 * <p>Spreads over the floor from the holder's feet the way a person could walk, and stops at closed walls and at
 * doors: a shop is drawn when somebody goes into it, not when they pass its window. Open country is left to
 * {@link MapSurfaceSurveyor}; a cave is a room like any other.
 */
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class MapRoomSurveyor {

    /** Floor blocks drawn from one spot, and how far away they may lie. */
    private static final int MAX_CELLS = 700;
    private static final int RADIUS = 20;
    /** Blocks walked before the same room is looked at again. */
    private static final int STRIDE = 2;
    private static final int LOOK_AGAIN_TICKS = 100;
    /** A sign hangs this near the door it belongs to. */
    private static final int SIGN_REACH = 4;
    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private static final int[][] CORNERS = {{1, 1}, {-1, 1}, {1, -1}, {-1, -1}};
    /** Blocks over a roof from which on somebody flies above the place instead of jumping on it. */
    private static final int HANGS_IN_AIR = 4;
    /** How far the ground reference holds after the holder last stood under the sky. */
    private static final int REFERENCE_REACH = 64;

    /** What is remembered of each holder between two passes. */
    private static final class Walk {
        private @Nullable Identifier dimension;
        private @Nullable BlockPos drawnFrom;
        private long drawnAt;
        private @Nullable BlockPos underSky;
        private @Nullable BlockPos lastStep;
        private int groundY;
    }

    private static final Map<UUID, Walk> WALKS = new HashMap<>();

    private MapRoomSurveyor() {
    }

    @SubscribeEvent
    public static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        WALKS.remove(event.getEntity().getUUID());
    }

    private static Walk walk(ServerPlayer player, Identifier dimension) {
        Walk walk = WALKS.computeIfAbsent(player.getUUID(), id -> new Walk());
        if (!dimension.equals(walk.dimension)) {
            walk.dimension = dimension;
            walk.drawnFrom = null;
            walk.underSky = null;
            walk.lastStep = null;
        }
        return walk;
    }

    /** Height of the ground floor where the holder is: what upper floors and cellars are counted from. */
    public static int groundY(ServerPlayer player, ServerLevel level) {
        if (level.dimensionType().hasCeiling()) {
            return player.getBlockY();
        }
        Walk walk = walk(player, level.dimension().identifier());
        BlockPos pos = player.blockPosition();
        if (walk.underSky != null && walk.underSky.distManhattan(pos.atY(walk.underSky.getY())) <= REFERENCE_REACH) {
            return walk.groundY;
        }
        return lowGround(new MapReach(level), pos, 2);
    }

    /** The floor the holder is on: the one the map opens on. */
    public static MapStorey storeyOfHolder(ServerPlayer player, ServerLevel level) {
        if (level.dimensionType().hasCeiling() || inTheOpen(new MapReach(level), player)) {
            return MapStorey.GROUND;
        }
        return MapStorey.of(player.getBlockY(), groundY(player, level));
    }

    /** {@link #storeyOf(MapReach, Entity)} for a single creature. */
    public static MapStorey storeyOf(ServerLevel level, Entity entity) {
        return storeyOf(new MapReach(level), entity);
    }

    /** The floor a creature is on, counted from the ground where it is itself. */
    static MapStorey storeyOf(MapReach reach, Entity entity) {
        if (entity.level().dimensionType().hasCeiling() || inTheOpen(reach, entity)) {
            return MapStorey.GROUND;
        }
        BlockPos pos = entity.blockPosition();
        return MapStorey.of(pos.getY(), lowGround(reach, pos, 1));
    }

    /**
     * Whether somebody is out in the country, at whatever height it lies: on natural ground or a fence on it, in the
     * air above, or in open water. A roof or a tower under the same sky is a floor.
     */
    private static boolean inTheOpen(MapReach reach, Entity entity) {
        BlockPos pos = entity.blockPosition();
        int x = pos.getX();
        int z = pos.getZ();
        int top = reach.top(x, z);
        if (top == Integer.MIN_VALUE) {
            return false;
        }
        if (!reach.openSky(x, pos.getY(), z)) {
            // Standing on farmland, a path or snow the feet are inside the topmost block.
            return pos.getY() == top && reach.natural(x, top, z)
                    || entity.isInWater() && !reach.state(x, top, z).getFluidState().isEmpty();
        }
        return pos.getY() - top > HANGS_IN_AIR || reach.natural(x, top, z) || reach.natural(x, top - 1, z)
                || !reach.state(x, top, z).getFluidState().isEmpty();
    }

    /** A low height among those around: roofs and hilltops are the exception, the street is what is left. */
    private static int lowGround(MapReach reach, BlockPos pos, int rings) {
        int[] tops = new int[(2 * rings + 1) * (2 * rings + 1)];
        int count = 0;
        for (int dz = -rings; dz <= rings; dz++) {
            for (int dx = -rings; dx <= rings; dx++) {
                int top = reach.top(pos.getX() + dx * 12, pos.getZ() + dz * 12);
                if (top != Integer.MIN_VALUE) {
                    tops[count++] = top + 1;
                }
            }
        }
        if (count == 0) {
            return pos.getY();
        }
        Arrays.sort(tops, 0, count);
        return tops[count / 4];
    }

    public static boolean survey(ServerPlayer player, ServerLevel level, MapAtlas atlas, UUID mapId, Identifier dimension) {
        Walk walk = walk(player, dimension);
        BlockPos feet = player.blockPosition();
        MapReach reach = new MapReach(level);
        if (!player.onGround() && !player.onClimbable() && !player.isInWater()) {
            return false;
        }
        boolean sky = reach.openSky(feet.getX(), feet.getY(), feet.getZ());
        boolean onNature = reach.natural(feet.getX(), feet.getY() - 1, feet.getZ())
                || reach.natural(feet.getX(), feet.getY(), feet.getZ());
        if (sky && (onNature || feet.getY() <= lowGround(reach, feet, 2) + 6)) {
            walk.underSky = feet;
            walk.groundY = feet.getY();
        }
        boolean changed = false;
        if (!sky && onNature && walk.lastStep != null && walk.lastStep.distManhattan(feet) <= 12
                && reach.openSky(walk.lastStep.getX(), walk.lastStep.getY(), walk.lastStep.getZ())
                && underRock(reach, feet)) {
            changed = markCave(atlas, mapId, dimension, walk.lastStep);
        }
        walk.lastStep = feet;

        long now = level.getGameTime();
        if (walk.drawnFrom != null && walk.drawnFrom.distManhattan(feet) < STRIDE
                && now - walk.drawnAt < LOOK_AGAIN_TICKS) {
            return changed;
        }
        walk.drawnFrom = feet;
        walk.drawnAt = now;
        if (sky && onNature || MapSecrets.hides(level, feet)) {
            return changed;
        }
        return new Room(level, reach, feet, groundY(player, level)).draw(atlas, mapId, dimension) || changed;
    }

    private static boolean underRock(MapReach reach, BlockPos feet) {
        for (int up = 2; up <= 10; up++) {
            if (!reach.state(feet.getX(), feet.getY() + up, feet.getZ()).isAir()) {
                return reach.natural(feet.getX(), feet.getY() + up, feet.getZ());
            }
        }
        return false;
    }

    private static boolean markCave(MapAtlas atlas, UUID mapId, Identifier dimension, BlockPos mouth) {
        MapSheetBook book = atlas.sheets(dimension);
        long key = MapSheetBook.key(mouth.getX() >> 4, mouth.getZ() >> 4);
        MapSheet sheet = book.open(key);
        if (!sheet.markCave(mouth.getX(), mouth.getZ())) {
            return false;
        }
        book.put(key, sheet);
        MapSessions.invalidateSheet(mapId, dimension, key);
        return true;
    }

    /** One look around a room. */
    private static final class Room {

        private record Door(int x, int y, int z, int dx, int dz) {
        }

        private record Drawn(byte glyph, int y) {
        }

        private final MapReach reach;
        private final BlockPos start;
        private final int groundY;
        private final boolean roofed;
        private final LongOpenHashSet seen = new LongOpenHashSet();
        private final ArrayDeque<BlockPos> open = new ArrayDeque<>();
        /** Per storey: column to what is drawn there. */
        private final List<Map<Long, Drawn>> storeys = List.of(new HashMap<>(), new HashMap<>(), new HashMap<>());
        private final List<Door> doors = new ArrayList<>();
        private final LongOpenHashSet columns = new LongOpenHashSet();
        private int cells;
        private long sumX;
        private long sumZ;
        private int minZ = Integer.MAX_VALUE;
        private int maxZ = Integer.MIN_VALUE;

        Room(ServerLevel level, MapReach reach, BlockPos feet, int groundY) {
            this.reach = reach;
            this.groundY = groundY;
            this.roofed = level.dimensionType().hasCeiling();
            // Standing on a slab or a stair the feet are inside its block; the floor is on top of it.
            this.start = reach.free(feet.getX(), feet.getY(), feet.getZ())
                    || reach.state(feet.getX(), feet.getY(), feet.getZ()).getBlock() instanceof DoorBlock
                    ? feet : feet.above();
        }

        boolean draw(MapAtlas atlas, UUID mapId, Identifier dimension) {
            seen.add(start.asLong());
            open.add(start);
            while (!open.isEmpty() && cells < MAX_CELLS) {
                stand(open.poll());
            }
            if (cells == 0) {
                return false;
            }
            return write(atlas, mapId, dimension);
        }

        private MapStorey storey(int y) {
            return roofed ? MapStorey.GROUND : MapStorey.of(y, groundY);
        }

        private void mark(int x, int y, int z, byte glyph) {
            MapStorey storey = storey(y);
            MapStorey own = storey(start.getY());
            // A tower has several floors that are all "upper": only the one the holder is on is drawn.
            if (storey == own && storey != MapStorey.GROUND && Math.abs(y - start.getY()) > tolerance(storey)) {
                return;
            }
            storeys.get(storey.ordinal()).merge(MapSheetBook.key(x, z), new Drawn(glyph, y),
                    (old, now) -> MapGlyph.isRoom(old.glyph()) || !MapGlyph.isRoom(now.glyph()) ? old : now);
        }

        private void stand(BlockPos at) {
            int x = at.getX();
            int y = at.getY();
            int z = at.getZ();
            BlockState feet = reach.state(x, y, z);
            boolean doorway = feet.getBlock() instanceof DoorBlock;
            cells++;
            columns.add(MapSheetBook.key(x, z));
            sumX += x;
            sumZ += z;
            minZ = Math.min(minZ, z);
            maxZ = Math.max(maxZ, z);
            byte glyph = doorway ? MapGlyph.DOOR
                    : !feet.getFluidState().isEmpty() ? MapGlyph.POOL
                    : feet.is(BlockTags.CLIMBABLE) || reach.state(x, y - 1, z).getBlock() instanceof StairBlock
                    ? MapGlyph.STAIRS : MapGlyph.FLOOR;
            mark(x, y, z, glyph);
            for (int[] side : SIDES) {
                step(x, y, z, side[0], side[1]);
            }
            for (int[] corner : CORNERS) {
                int nx = x + corner[0];
                int nz = z + corner[1];
                if (reach.loaded(nx, nz) && !reach.free(nx, y, nz) && !reach.free(nx, y + 1, nz)
                        && !(reach.state(nx, y, nz).getBlock() instanceof DoorBlock)) {
                    mark(nx, y, nz, obstacle(nx, y, nz));
                }
            }
            if (feet.is(BlockTags.CLIMBABLE)) {
                enter(x, y + 1, z);
                enter(x, y - 1, z);
            }
        }

        private void step(int x, int y, int z, int dx, int dz) {
            int nx = x + dx;
            int nz = z + dz;
            if (!reach.loaded(nx, nz) || Math.abs(nx - start.getX()) > RADIUS || Math.abs(nz - start.getZ()) > RADIUS) {
                return;
            }
            for (int dy : new int[]{0, 1, -1}) {
                if (reach.state(nx, y + dy, nz).getBlock() instanceof DoorBlock) {
                    if (seen.add(BlockPos.asLong(nx, y + dy, nz))) {
                        mark(nx, y + dy, nz, MapGlyph.DOOR);
                        doors.add(new Door(nx, y + dy, nz, dx, dz));
                    }
                    return;
                }
            }
            if (standable(nx, y, nz)) {
                enter(nx, y, nz);
            } else if (standable(nx, y + 1, nz) && reach.free(x, y + 2, z) && isStep(nx, y, nz)) {
                enter(nx, y + 1, nz);
            } else if (reach.free(nx, y, nz) && reach.free(nx, y + 1, nz)) {
                for (int down = 1; down <= 3; down++) {
                    if (standable(nx, y - down, nz)) {
                        enter(nx, y - down, nz);
                        return;
                    }
                }
                // Deeper than a jump: a balcony's edge. What is down there has its own floor to be drawn from.
            } else {
                mark(nx, y, nz, obstacle(nx, y, nz));
            }
        }

        private void enter(int x, int y, int z) {
            if (reach.openSky(x, y, z) && reach.natural(x, y - 1, z)) {
                return; // out in the open: the country begins here
            }
            if (reach.free(x, y, z) && seen.add(BlockPos.asLong(x, y, z))) {
                open.add(new BlockPos(x, y, z));
            }
        }

        private boolean standable(int x, int y, int z) {
            return reach.free(x, y, z) && reach.free(x, y + 1, z)
                    && (!reach.free(x, y - 1, z) || !reach.state(x, y, z).getFluidState().isEmpty()
                    || reach.state(x, y, z).is(BlockTags.CLIMBABLE));
        }

        /** Whether one walks up onto this, or would have to climb over it: a stair, a slab, rock, but not a counter. */
        private boolean isStep(int x, int y, int z) {
            BlockState state = reach.state(x, y, z);
            return state.getBlock() instanceof StairBlock || state.getBlock() instanceof SlabBlock
                    || state.is(MapReach.NATURAL_GROUND);
        }

        private byte obstacle(int x, int y, int z) {
            if (reach.free(x, y + 1, z) || !reach.fullBlock(x, y, z)) {
                return reach.free(x, y, z) ? MapGlyph.WALL : MapGlyph.FURNITURE;
            }
            BlockState head = reach.state(x, y + 1, z);
            boolean glazed = head.getBlock() instanceof TransparentBlock || head.getBlock() instanceof IronBarsBlock;
            return glazed || reach.state(x, y, z).is(BlockTags.ENCHANTMENT_POWER_PROVIDER)
                    ? MapGlyph.FURNITURE : MapGlyph.WALL;
        }

        // -- Onto the sheets

        private static int tolerance(MapStorey storey) {
            return switch (storey) {
                case UPPER -> 3;
                case BELOW -> 8;
                case GROUND -> 256;
            };
        }

        private boolean write(MapAtlas atlas, UUID mapId, Identifier dimension) {
            MapSheetBook book = atlas.sheets(dimension);
            Map<Long, MapSheet> drawing = new HashMap<>();
            LongOpenHashSet changed = new LongOpenHashSet();
            for (MapStorey storey : MapStorey.values()) {
                LongOpenHashSet opened = new LongOpenHashSet();
                for (Map.Entry<Long, Drawn> entry : storeys.get(storey.ordinal()).entrySet()) {
                    int x = MapSheetBook.keyX(entry.getKey());
                    int z = MapSheetBook.keyZ(entry.getKey());
                    long key = MapSheetBook.key(x >> 4, z >> 4);
                    MapSheet sheet = drawing.computeIfAbsent(key, book::open);
                    if (opened.add(key) && sheet.openPlan(storey, entry.getValue().y(), tolerance(storey))) {
                        changed.add(key);
                    }
                    byte glyph = entry.getValue().glyph();
                    // A wall seen from its other side is still the floor somebody walked on.
                    if (glyph == MapGlyph.WALL && MapGlyph.isRoom(sheet.plan(storey, x, z))
                            && entry.getValue().y() != start.getY()) {
                        continue;
                    }
                    if (sheet.setPlan(storey, x, z, glyph)) {
                        changed.add(key);
                    }
                }
            }
            name(book, drawing, changed);
            for (long key : changed) {
                book.put(key, drawing.get(key));
                MapSessions.invalidateSheet(mapId, dimension, key);
            }
            return !changed.isEmpty();
        }

        // -- Names off the signs

        private void name(MapSheetBook book, Map<Long, MapSheet> drawing, LongOpenHashSet changed) {
            if (doors.isEmpty()) {
                return;
            }
            List<SignBlockEntity> signs = signsAround();
            if (signs.isEmpty()) {
                return;
            }
            boolean named = false;
            for (Door door : doors) {
                SignBlockEntity sign = nearest(signs, door);
                if (sign == null) {
                    continue;
                }
                String text = text(sign);
                if (text.isEmpty()) {
                    continue;
                }
                BlockPos hangs = sign.getBlockPos();
                boolean outside = !columns.contains(MapSheetBook.key(hangs.getX(), hangs.getZ()));
                if (outside && !named && cells < MAX_CELLS) {
                    // The sign hangs on the far side of the door, so it names the room the holder is in.
                    named = true;
                    boolean below = door.dz() < 0;
                    write(book, drawing, changed, new MapSheet.Label(storey(start.getY()), (int) (sumX / cells),
                            below ? maxZ + 2 : minZ - 1, below, text), true);
                } else if (!outside) {
                    write(book, drawing, changed, new MapSheet.Label(storey(door.y()), door.x() + door.dx() * 2,
                            door.z() + door.dz() * 2, door.dz() > 0, text), false);
                }
            }
        }

        /** @param certain whether it was read from inside, which moves a name guessed from the street */
        private static void write(MapSheetBook book, Map<Long, MapSheet> drawing, LongOpenHashSet changed,
                                  MapSheet.Label label, boolean certain) {
            int cx = label.x() >> 4;
            int cz = label.z() >> 4;
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    long key = MapSheetBook.key(cx + dx, cz + dz);
                    MapSheet sheet = drawing.computeIfAbsent(key, book::open);
                    for (MapSheet.Label old : sheet.labels()) {
                        if (old.storey() != label.storey() || !old.text().equals(label.text())) {
                            continue;
                        }
                        if (!certain || old.equals(label)) {
                            return;
                        }
                        sheet.removeLabel(old.storey(), old.text());
                        changed.add(key);
                    }
                }
            }
            long key = MapSheetBook.key(cx, cz);
            if (drawing.computeIfAbsent(key, book::open).addLabel(label)) {
                changed.add(key);
            }
        }

        private List<SignBlockEntity> signsAround() {
            List<SignBlockEntity> signs = new ArrayList<>();
            int span = RADIUS + SIGN_REACH;
            for (int cz = (start.getZ() - span) >> 4; cz <= (start.getZ() + span) >> 4; cz++) {
                for (int cx = (start.getX() - span) >> 4; cx <= (start.getX() + span) >> 4; cx++) {
                    LevelChunk chunk = reach.chunkAt(cx << 4, cz << 4);
                    if (chunk == null) {
                        continue;
                    }
                    for (BlockEntity entity : chunk.getBlockEntities().values()) {
                        if (entity instanceof SignBlockEntity sign) {
                            signs.add(sign);
                        }
                    }
                }
            }
            return signs;
        }

        /** The sign a door goes by: the one hanging over it before the notice nailed up beside it. */
        private static @Nullable SignBlockEntity nearest(List<SignBlockEntity> signs, Door door) {
            SignBlockEntity best = null;
            int bestDistance = Integer.MAX_VALUE;
            for (SignBlockEntity sign : signs) {
                BlockPos pos = sign.getBlockPos();
                int dx = Math.abs(pos.getX() - door.x());
                int dz = Math.abs(pos.getZ() - door.z());
                int dy = pos.getY() - door.y();
                if (dx > SIGN_REACH || dz > SIGN_REACH || dy < 0 || dy > SIGN_REACH + 1) {
                    continue;
                }
                boolean hanging = sign.getBlockState().getBlock() instanceof CeilingHangingSignBlock
                        || sign.getBlockState().getBlock() instanceof WallHangingSignBlock;
                int distance = dx + dz + dy + (hanging ? 0 : 12);
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = sign;
                }
            }
            return best;
        }

        /** The first two written lines, each a translation key behind an {@code @} or the words somebody wrote. */
        private static String text(SignBlockEntity sign) {
            StringBuilder out = new StringBuilder();
            int lines = 0;
            for (int i = 0; i < 4 && lines < 2; i++) {
                Component line = sign.getFrontText().getMessage(i, false);
                if (line.getString().isBlank()) {
                    continue;
                }
                String part = line.getContents() instanceof TranslatableContents translated
                        ? "@" + translated.getKey()
                        : line.getString().replace('\n', ' ').replace('§', ' ').strip();
                if (part.startsWith("@") && !(line.getContents() instanceof TranslatableContents)) {
                    part = part.substring(1);
                }
                if (out.length() + part.length() + 1 > MapSheet.MAX_LABEL_LENGTH) {
                    break;
                }
                if (lines++ > 0) {
                    out.append('\n');
                }
                out.append(part);
            }
            return out.toString();
        }
    }
}
