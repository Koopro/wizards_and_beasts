package at.koopro.wizardsandbeasts.entity.inferius;

import org.jspecify.annotations.NullMarked;

import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;

/**
 * Turns a player's skin into the skin of their corpse.
 *
 * <p>Pure pixel work on a 64x64 ARGB sheet in the player layout, so it runs in a unit test and never sees a texture
 * class. Everything a person would be recognised by stays (hair, the cut and colour of the clothes); what goes is the
 * life in it: the colour bleeds out, the clothes rot open over ribs and spine, the eyes cloud over.
 *
 * <p>Deterministic: the same skin always gives the same corpse. {@code textures/entity/inferius.png} is this applied to
 * one of the mod's own skins, and {@code CorpseSkinTest} holds the two together.
 */
@NullMarked
public final class CorpseSkin {

    public static final int SIZE = 64;

    /** Steps in which body and limbs darken downwards: bands, as pixel art has them, and not a gradient of every row. */
    private static final int SHADES = 3;

    /** Corpse flesh and bone, dark to light. */
    private static final int[] FLESH = {0xFF3B4644, 0xFF5C6965, 0xFF7F8C85, 0xFFA3AEA5, 0xFFC5CDC2, 0xFFE0E4D8};
    private static final int DARK = 0xFF161C1C;
    private static final int SHADE = 0xFF2A3231;
    private static final int EYE = 0xFFEEF5F1;
    private static final int TOOTH = 0xFFCFC8A6;

    /** One box of the sheet: where its unwrapped faces start and how big it is. */
    private record Box(String name, int u, int v, int w, int h, int d) {

        boolean arm() {
            return name.startsWith("arm");
        }

        boolean limb() {
            return arm() || name.startsWith("leg");
        }

        /** Texels round the four sides. */
        int girth() {
            return 2 * (w + d);
        }
    }

    private static final String[] RIBS = {
            "..xxx...", ".xbbbx..", ".xdddxx.", ".bbbbbx.", ".xddddx.", "..bbbbx.", "..xdddx.", "...xbb..", "....x..."};

    /** The face from its fourth row down; each letter is a colour of {@link #faceColour}. */
    private static final String[] FACE = {
            ".ss..ss.",
            ".2e..e2.",
            ".1d33d1.",
            "11dtdd11",
            "..2dd2.."};

    private final int[] out = new int[SIZE * SIZE];

    private CorpseSkin() {}

    /**
     * @param skin 64x64 ARGB pixels, row by row
     * @param slim whether the skin is drawn on the body with three-texel arms
     * @return a new sheet of the same size
     */
    public static int[] corpse(int[] skin, boolean slim) {
        if (skin.length != SIZE * SIZE) {
            throw new IllegalArgumentException("a skin is " + SIZE + "x" + SIZE + ", got " + skin.length + " pixels");
        }
        CorpseSkin c = new CorpseSkin();
        Box[] body = boxes(slim, false);
        Box[] clothes = boxes(slim, true);
        c.drown(skin, body);
        c.drown(skin, clothes);
        c.rot(clothes);
        c.face();
        c.ribsAndSpine();
        c.bareBone(44, 24, 5, 0, 16);
        c.bareBone(20, 58, 4, -16, 0);
        for (int i = 0; i < body.length; i++) {
            if (body[i].limb()) {
                c.fingersAndToes(body[i], clothes[i]);
            }
        }
        return c.out;
    }

    private static Box[] boxes(boolean slim, boolean outer) {
        int arm = slim ? 3 : 4;
        return outer
                ? new Box[] {new Box("head", 32, 0, 8, 8, 8), new Box("body", 16, 32, 8, 12, 4),
                        new Box("arm_right", 40, 32, arm, 12, 4), new Box("arm_left", 48, 48, arm, 12, 4),
                        new Box("leg_right", 0, 32, 4, 12, 4), new Box("leg_left", 0, 48, 4, 12, 4)}
                : new Box[] {new Box("head", 0, 0, 8, 8, 8), new Box("body", 16, 16, 8, 12, 4),
                        new Box("arm_right", 40, 16, arm, 12, 4), new Box("arm_left", 32, 48, arm, 12, 4),
                        new Box("leg_right", 0, 16, 4, 12, 4), new Box("leg_left", 16, 48, 4, 12, 4)};
    }

    // ── colour ──

    private void drown(int[] skin, Box[] boxes) {
        for (Box b : boxes) {
            for (int x = b.u; x < b.u + b.girth(); x++) {
                for (int y = b.v; y < b.v + b.d + b.h; y++) {
                    int argb = skin[y * SIZE + x];
                    if (argb >>> 24 < 128) {
                        continue;
                    }
                    int row = y - b.v - b.d;
                    double low = b.name.equals("head") || row < 0 ? 0 : row * SHADES / b.h / (double) SHADES;
                    put(x, y, drowned(argb, low));
                }
            }
        }
    }

    /** Bled out and cold. Skin loses nearly all its hue; cloth keeps enough of it to be recognised. */
    static int drowned(int argb, double low) {
        double r = argb >> 16 & 0xFF;
        double g = argb >> 8 & 0xFF;
        double b = argb & 0xFF;
        double light = .3 * r + .59 * g + .11 * b;
        boolean flesh = r > g && g > b && r - b > 28 && light > 95;
        double hue = flesh ? .2 : .68;
        double mix = flesh ? .30 : .2;
        double shade = (flesh ? 1.02 : .9) * (1 - .2 * low);
        return 0xFF000000
                | channel(light + (r - light) * hue, 126, mix, shade) << 16
                | channel(light + (g - light) * hue, 146, mix, shade) << 8
                | channel(light + (b - light) * hue, 136, mix, shade);
    }

    private static int channel(double value, int cold, double mix, double shade) {
        return (int) Math.max(0, Math.min(255, (value * (1 - mix) + cold * mix) * shade));
    }

    // ── decay ──

    /** Ragged hems and moth holes in the outer layer. */
    private void rot(Box[] clothes) {
        for (Box b : clothes) {
            boolean head = b.name.equals("head");
            for (int i = 0; i < b.girth(); i++) {
                int hem = (int) (pick("('hem', '" + b.name + "', " + i / 2 + ")") * (head ? 3 : 5));
                for (int j = 0; j < b.h; j++) {
                    boolean torn = !head && j >= b.h - hem;
                    if (torn || pick("('hole', '" + b.name + "', " + i / 2 + ", " + j / 2 + ")") > (head ? .93 : .8)) {
                        put(b.u + i, b.v + b.d + j, 0);
                    }
                }
            }
        }
    }

    /** Sunken sockets, a cloudy point in each, hollow cheeks and a jaw that hangs. Nothing of a fringe covers it. */
    private void face() {
        for (int row = 0; row < FACE.length; row++) {
            for (int i = 0; i < 8; i++) {
                char key = FACE[row].charAt(i);
                if (key != '.') {
                    put(8 + i, 11 + row, faceColour(key));
                    put(40 + i, 11 + row, 0);
                }
            }
        }
    }

    private static int faceColour(char key) {
        return switch (key) {
            case 's' -> SHADE;
            case 'd' -> DARK;
            case 'e' -> EYE;
            case 't' -> TOOTH;
            default -> FLESH[key - '0'];
        };
    }

    private void ribsAndSpine() {
        for (int j = 0; j < RIBS.length; j++) {
            for (int i = 0; i < 8; i++) {
                char key = RIBS[j].charAt(i);
                if (key != '.') {
                    put(20 + i, 21 + j, key == 'x' ? FLESH[1] : key == 'b' ? FLESH[4] : SHADE);
                    put(20 + i, 37 + j, 0);
                }
            }
        }
        for (int j = 1; j < 10; j += 2) {
            for (int x = 35; x <= 36; x++) {
                put(x, 20 + j, FLESH[4]);
                put(x, 21 + j, FLESH[1]);
                put(x, 36 + j, 0);
                put(x, 37 + j, 0);
            }
        }
    }

    private void bareBone(int x, int y, int length, int outerX, int outerY) {
        for (int k = 0; k < length; k++) {
            put(x + (k % 3 == 1 ? 1 : 0), y + k, k % 3 != 0 ? FLESH[5] : FLESH[3]);
            put(x + 1, y + k, FLESH[4]);
            put(x + 2, y + k, k % 2 != 0 ? SHADE : FLESH[1]);
            for (int m = 0; m < 3; m++) {
                put(x + m + outerX, y + k + outerY, 0);
            }
        }
    }

    /** Rotten gloves and shoes leave grey fingers and toes with black nails. */
    private void fingersAndToes(Box limb, Box clothes) {
        int top = limb.v + limb.d;
        for (int i = 0; i < limb.girth(); i++) {
            for (int j = limb.h - (limb.arm() ? 3 : 2); j < limb.h; j++) {
                int colour = j < limb.h - 1 ? FLESH[(i + j) % 4 != 0 ? 3 : 2] : i % 2 != 0 ? SHADE : FLESH[2];
                put(limb.u + i, top + j, colour);
            }
            if (!limb.arm() && pick("('t', '" + limb.name + "', " + i / 2 + ")") > .4) {
                put(limb.u + i, top + limb.h - 3, FLESH[2]);
            }
        }
        for (int i = 0; i < limb.w; i++) {
            for (int j = 0; j < 4; j++) {
                put(limb.u + limb.d + limb.w + i, limb.v + j, FLESH[i % 2 != 0 ? 2 : 1]);
            }
        }
        for (int i = 0; i < clothes.girth(); i++) {
            for (int j = clothes.h - 3; j < clothes.h; j++) {
                put(clothes.u + i, clothes.v + clothes.d + j, 0);
            }
        }
    }

    private void put(int x, int y, int argb) {
        out[y * SIZE + x] = argb;
    }

    /** A steady 0..1 for a key, so holes and hems sit in the same place on every corpse. */
    private static double pick(String key) {
        CRC32 crc = new CRC32();
        crc.update(key.getBytes(StandardCharsets.UTF_8));
        return crc.getValue() % 1000 / 1000.0;
    }
}
