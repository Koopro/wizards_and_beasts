package at.koopro.wizardsandbeasts.map.chart;

import org.jspecify.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/**
 * The map's close view of one chunk: every block column seen from above, up to three floors seen from inside, how the
 * ground rises, and the names read off the signs.
 *
 * <p>{@link at.koopro.wizardsandbeasts.map.MapRegion} holds one tile for the same chunk and is what the country view
 * draws; this is what is drawn when the map is held close. Both are only ever written by carrying the map there.
 *
 * <p>Plain Java on purpose, so the format and the painter that reads it can be tested without a game.
 */
public final class MapSheet {

    public static final int SIDE = 16;
    public static final int CELLS = SIDE * SIDE;
    /** Ground heights are kept once for every 4x4 blocks: a contour line does not need more. */
    public static final int HEIGHT_SIDE = 4;
    public static final short NO_HEIGHT = Short.MIN_VALUE;
    public static final int MAX_LABELS = 8;
    public static final int MAX_LABEL_LENGTH = 96;

    /** First byte of the packed form, readable without unpacking the rest. */
    public static final int HAS_SURFACE = 1;
    private static final int STOREYS = MapStorey.values().length;

    /**
     * A name written beside a room.
     *
     * @param text  the lines of the sign, joined by a line feed; a line that starts with {@code @} is a translation key
     * @param below written under the room instead of over it, because its door is on the upper side
     */
    public record Label(MapStorey storey, int x, int z, boolean below, String text) {
    }

    private byte @Nullable [] surface;
    private short @Nullable [] heights;
    private final byte[][] plans = new byte[STOREYS][];
    /** The height each floor plan was last drawn at, so a tower's storeys replace each other instead of mixing. */
    private final short[] planY = new short[STOREYS];
    private final List<Label> labels = new ArrayList<>(0);

    public MapSheet() {
        Arrays.fill(planY, NO_HEIGHT);
    }

    private static int cell(int x, int z) {
        return ((z & 15) << 4) | (x & 15);
    }

    // -- From above

    public boolean hasSurface() {
        return surface != null;
    }

    public byte surface(int x, int z) {
        return surface == null ? MapGlyph.UNKNOWN : surface[cell(x, z)];
    }

    /** Ground height of the 4x4 patch holding this block, or {@link #NO_HEIGHT}. */
    public short height(int x, int z) {
        return heights == null ? NO_HEIGHT : heights[((z & 15) >> 2) * HEIGHT_SIDE + ((x & 15) >> 2)];
    }

    /**
     * Replaces the view from above.
     *
     * @return whether anything is different now
     */
    public boolean setSurface(byte[] glyphs, short[] ground) {
        if (surface != null) {
            // A cave mouth is found by walking, not by looking down, so a new look from above keeps it.
            for (int i = 0; i < CELLS; i++) {
                if (surface[i] == MapGlyph.CAVE) {
                    glyphs[i] = MapGlyph.CAVE;
                }
            }
        }
        if (Arrays.equals(surface, glyphs) && Arrays.equals(heights, ground)) {
            return false;
        }
        surface = glyphs.clone();
        heights = ground.clone();
        return true;
    }

    public boolean markCave(int x, int z) {
        if (surface == null) {
            return false;
        }
        for (int dz = 0; dz < SIDE; dz++) {
            for (int dx = 0; dx < SIDE; dx++) {
                if (surface[dz * SIDE + dx] == MapGlyph.CAVE
                        && Math.abs(dx - (x & 15)) < 6 && Math.abs(dz - (z & 15)) < 6) {
                    return false;
                }
            }
        }
        surface[cell(x, z)] = MapGlyph.CAVE;
        return true;
    }

    // -- From inside

    public byte plan(MapStorey storey, int x, int z) {
        byte[] plan = plans[storey.ordinal()];
        return plan == null ? MapGlyph.UNKNOWN : plan[cell(x, z)];
    }

    public boolean hasPlan(MapStorey storey) {
        return plans[storey.ordinal()] != null;
    }

    /**
     * Says how high the floor about to be drawn lies, wiping the old one when that was another floor of the same tower.
     *
     * @param tolerance blocks the new floor may differ and still be the same one
     */
    public boolean openPlan(MapStorey storey, int y, int tolerance) {
        int i = storey.ordinal();
        boolean wiped = false;
        if (planY[i] != NO_HEIGHT && Math.abs(planY[i] - y) > tolerance && plans[i] != null) {
            plans[i] = null;
            labels.removeIf(label -> label.storey() == storey);
            wiped = true;
        }
        if (plans[i] == null) {
            plans[i] = new byte[CELLS];
            planY[i] = (short) y;
        }
        return wiped;
    }

    public boolean setPlan(MapStorey storey, int x, int z, byte glyph) {
        byte[] plan = plans[storey.ordinal()];
        if (plan == null) {
            plan = plans[storey.ordinal()] = new byte[CELLS];
        }
        int i = cell(x, z);
        if (plan[i] == glyph) {
            return false;
        }
        plan[i] = glyph;
        return true;
    }

    // -- Names

    public List<Label> labels() {
        return List.copyOf(labels);
    }

    public boolean removeLabel(MapStorey storey, String text) {
        return labels.removeIf(label -> label.storey() == storey && label.text().equals(text));
    }

    public boolean addLabel(Label label) {
        if (label.text().isBlank() || label.text().length() > MAX_LABEL_LENGTH || labels.contains(label)) {
            return false;
        }
        labels.removeIf(old -> old.storey() == label.storey() && old.text().equals(label.text()));
        if (labels.size() >= MAX_LABELS) {
            labels.removeFirst();
        }
        labels.add(label);
        return true;
    }

    // -- Packed form

    public byte[] pack() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(256);
        int mask = surface != null ? HAS_SURFACE : 0;
        for (int i = 0; i < STOREYS; i++) {
            if (plans[i] != null) {
                mask |= 2 << i;
            }
        }
        bytes.write(mask);
        Deflater deflater = new Deflater(Deflater.BEST_COMPRESSION, true);
        try (DataOutputStream out = new DataOutputStream(new DeflaterOutputStream(bytes, deflater))) {
            if (surface != null && heights != null) {
                out.write(surface);
                for (short height : heights) {
                    out.writeShort(height);
                }
            }
            for (int i = 0; i < STOREYS; i++) {
                if (plans[i] != null) {
                    out.writeShort(planY[i]);
                    out.write(plans[i]);
                }
            }
            out.writeByte(labels.size());
            for (Label label : labels) {
                out.writeByte(label.storey().ordinal());
                out.writeInt(label.x());
                out.writeInt(label.z());
                out.writeBoolean(label.below());
                out.writeUTF(label.text());
            }
        } catch (IOException e) {
            throw new IllegalStateException("A byte array does not run out of room", e);
        } finally {
            deflater.end();
        }
        return bytes.toByteArray();
    }

    /** Whether a packed sheet holds the view from above. */
    public static boolean packedHasSurface(byte[] packed) {
        return packed.length > 0 && (packed[0] & HAS_SURFACE) != 0;
    }

    /** Reads the packed form back, or {@code null} for anything that is not one whole sheet. */
    public static @Nullable MapSheet unpack(byte[] packed) {
        if (packed.length < 2) {
            return null;
        }
        MapSheet sheet = new MapSheet();
        int mask = packed[0];
        java.util.zip.Inflater inflater = new java.util.zip.Inflater(true);
        try (DataInputStream in = new DataInputStream(new InflaterInputStream(
                new ByteArrayInputStream(packed, 1, packed.length - 1), inflater))) {
            if ((mask & HAS_SURFACE) != 0) {
                sheet.surface = in.readNBytes(CELLS);
                sheet.heights = new short[HEIGHT_SIDE * HEIGHT_SIDE];
                for (int i = 0; i < sheet.heights.length; i++) {
                    sheet.heights[i] = in.readShort();
                }
            }
            for (int i = 0; i < STOREYS; i++) {
                if ((mask & (2 << i)) != 0) {
                    sheet.planY[i] = in.readShort();
                    sheet.plans[i] = in.readNBytes(CELLS);
                    if (sheet.plans[i].length != CELLS) {
                        return null;
                    }
                }
            }
            int count = in.readUnsignedByte();
            for (int i = 0; i < Math.min(count, MAX_LABELS); i++) {
                sheet.labels.add(new Label(MapStorey.byId(in.readUnsignedByte()), in.readInt(), in.readInt(),
                        in.readBoolean(), in.readUTF()));
            }
        } catch (IOException e) {
            return null;
        } finally {
            inflater.end();
        }
        return sheet;
    }
}
