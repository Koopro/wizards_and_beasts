package at.koopro.wizardsandbeasts.snatcher.camp.blueprint;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

/**
 * A Snatcher camp in the woods, drawn as text states ({@code wb:} and no prefix stand for the mod's and the game's own
 * namespace). Plain Java, so the whole camp can be drawn and walked in a unit test.
 *
 * <p>Local coordinates: x runs east and z south from the north-west corner, y = 0 is the ground's top block and y = 1 the
 * first block above it. A cell that was never drawn leaves the forest as it is; {@link #AIR} clears what grows there.
 *
 * <p>CANON (DH ch. 19 and 23): Snatchers work in gangs, live in the open and carry their prisoners off. FILM: the camp in
 * the wood. ORIGINAL DESIGN: this layout, the cage, and the poachers who trade beasts at the same fire.
 */
public final class CampBlueprint {

    public static final int SIZE = 35;
    public static final int HEIGHT = 9;
    public static final String AIR = "minecraft:air";
    private static final int MID = 17;

    /** A place somebody or something stands; {@code yaw} as the game counts it, 0 looking south. */
    public record Spot(int x, int y, int z, float yaw) {}

    /** A pen for a caught beast: where it stands and the gate that lets it out. */
    public record Pen(Spot beast, Spot gate) {}

    public static final int CAGE_X = 24;
    public static final int CAGE_Z = 20;
    public static final int CAGE_SPAN = 4;

    /** Whether somebody whose feet are here is inside the cage. */
    public static boolean inCage(int x, int y, int z) {
        return x > CAGE_X && x < CAGE_X + CAGE_SPAN && z > CAGE_Z && z < CAGE_Z + CAGE_SPAN && y >= 1 && y <= 3;
    }

    /** Whether this block belongs to what holds a prisoner: floor, bars, door and roof. */
    public static boolean ofCage(int x, int y, int z) {
        return x >= CAGE_X && x <= CAGE_X + CAGE_SPAN && z >= CAGE_Z && z <= CAGE_Z + CAGE_SPAN && y >= 0 && y <= 4
                && !inCage(x, y, z);
    }

    private final Map<Integer, String> cells = new TreeMap<>();
    private final Random random;
    private final List<Spot> guards = new ArrayList<>();
    private final List<Pen> pens = new ArrayList<>();
    private final List<Spot> poachers = new ArrayList<>();
    private final List<Spot> looseBars = new ArrayList<>();
    private Spot chief = new Spot(0, 0, 0, 0);
    private Spot strongbox = chief;
    private Spot prisoner = chief;
    private Spot smuggler = chief;
    private Spot patron = chief;

    private CampBlueprint(long seed) {
        random = new Random(seed * 0x9E3779B97F4A7C15L + 17);
    }

    public static CampBlueprint draw(long seed) {
        CampBlueprint camp = new CampBlueprint(seed);
        camp.clearing();
        camp.fire();
        camp.chiefsTent();
        camp.tent(4, 11, "gray_wool", "light_gray_wool");
        camp.tent(5, 19, "brown_wool", "terracotta");
        camp.guards.add(new Spot(10, 1, 13, -90f));
        camp.patronsTent();
        camp.cage();
        camp.pen(24, 6, "north");
        camp.pen(28, 9, "east");
        camp.poachers.add(new Spot(23, 1, 9, -135f));
        camp.poachers.add(new Spot(27, 1, 12, 160f));
        camp.stall();
        camp.watchFires();
        camp.connect();
        return camp;
    }

    // ---- board

    private static int cell(int x, int y, int z) {
        return (x * SIZE + z) * HEIGHT + y;
    }

    private static boolean inside(int x, int y, int z) {
        return x >= 0 && x < SIZE && z >= 0 && z < SIZE && y >= 0 && y < HEIGHT;
    }

    private void put(int x, int y, int z, String state) {
        if (!inside(x, y, z)) {
            throw new IllegalArgumentException("outside the camp: " + x + " " + y + " " + z + " " + state);
        }
        cells.put(cell(x, y, z), state.startsWith("wb:") ? "wizards_and_beasts:" + state.substring(3) : "minecraft:" + state);
    }

    private void fill(int x0, int y0, int z0, int x1, int y1, int z1, String state) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                for (int y = y0; y <= y1; y++) {
                    put(x, y, z, state);
                }
            }
        }
    }

    /** The full state text at a spot, or an empty string where the forest stays. */
    public String state(int x, int y, int z) {
        return inside(x, y, z) ? cells.getOrDefault(cell(x, y, z), "") : "";
    }

    /** Every state the camp uses. */
    public Set<String> states() {
        return new HashSet<>(cells.values());
    }

    public Spot chief() {
        return chief;
    }

    /** The chest in the chief's tent: what was taken from prisoners lies here. */
    public Spot strongbox() {
        return strongbox;
    }

    /** Where a prisoner comes to, inside the cage. */
    public Spot prisoner() {
        return prisoner;
    }

    /** The two fence posts, one above the other, that a prisoner can work loose, on the side away from the fire. */
    public List<Spot> looseBars() {
        return List.copyOf(looseBars);
    }

    public List<Spot> guards() {
        return List.copyOf(guards);
    }

    /** Where the two stand who look after the pens. */
    public List<Spot> poachers() {
        return List.copyOf(poachers);
    }

    public List<Pen> pens() {
        return List.copyOf(pens);
    }

    public Spot smuggler() {
        return smuggler;
    }

    public Spot patron() {
        return patron;
    }

    // ---- drawing

    /** Trodden earth, wider in some places than in others, and the trees gone above it. */
    private void clearing() {
        double wobble = random.nextDouble() * Math.PI;
        for (int x = 1; x < SIZE - 1; x++) {
            for (int z = 1; z < SIZE - 1; z++) {
                double dx = x - MID;
                double dz = z - MID;
                double far = Math.sqrt(dx * dx + dz * dz);
                double edge = 15 + 1.1 * Math.sin(3 * Math.atan2(dz, dx) + wobble);
                if (far > edge) {
                    continue;
                }
                fill(x, 1, z, x, HEIGHT - 1, z, "air");
                int roll = random.nextInt(100);
                if (far < 4.5) {
                    put(x, 0, z, roll < 70 ? "coarse_dirt" : "dirt_path");
                } else if (far < 11.5) {
                    put(x, 0, z, roll < 45 ? "coarse_dirt" : roll < 75 ? "podzol" : roll < 92 ? "dirt_path" : "rooted_dirt");
                } else {
                    put(x, 0, z, roll < 50 ? "podzol" : roll < 65 ? "coarse_dirt" : "grass_block");
                    if (roll > 80) {
                        put(x, 1, z, roll > 92 ? "fern" : "leaf_litter[facing=" + (roll % 2 == 0 ? "north" : "east")
                                + ",segment_amount=" + (1 + roll % 4) + "]");
                    }
                }
            }
        }
    }

    private void bare(int x0, int z0, int x1, int z1) {
        fill(x0, 1, z0, x1, HEIGHT - 1, z1, "air");
    }

    private void fire() {
        fill(MID - 1, 0, MID - 1, MID + 1, 0, MID + 1, "gravel");
        put(MID, 1, MID, "campfire[facing=north]");
        put(MID + 1, 1, MID + 1, "cauldron");
        // Two logs to sit on, a stump, and one place left open towards the cage.
        fill(MID - 1, 1, MID - 4, MID + 2, 1, MID - 4, "spruce_log[axis=x]");
        fill(MID - 4, 1, MID - 1, MID - 4, 1, MID + 1, "stripped_spruce_log[axis=z]");
        put(MID - 3, 1, MID + 3, "spruce_log[axis=y]");
        put(MID - 2, 1, MID + 4, "wb:firewhisky_bottles[facing=south]");
        guards.add(new Spot(MID + 3, 1, MID - 2, 60f));
        guards.add(new Spot(MID - 2, 1, MID - 2, -45f));
    }

    /** The big one, open to the fire: carpet, bed, a table with the list of names, and the box. */
    private void chiefsTent() {
        int x0 = 13;
        int x1 = 21;
        int z0 = 4;
        int z1 = 10;
        bare(x0 - 1, z0 - 1, x1 + 1, z1 + 1);
        fill(x0 + 1, 0, z0, x1 - 1, 0, z1, "spruce_planks");
        for (int z = z0; z <= z1; z++) {
            boolean patch = z == 6 || z == 9;
            for (int i = 0; i <= 4; i++) {
                String cloth = patch && i % 2 == 1 ? "brown_wool" : "green_wool";
                put(x0 + i, 1 + i, z, cloth);
                put(x1 - i, 1 + i, z, cloth);
            }
        }
        // The back wall and the poles.
        for (int x = x0 + 1; x < x1; x++) {
            for (int y = 1; y < 1 + Math.min(x - x0, x1 - x); y++) {
                put(x, y, z0, "green_wool");
            }
        }
        fill(17, 1, z1, 17, 4, z1, "spruce_fence");
        fill(17, 1, z1, 17, 3, z1, "air");
        put(17, 4, 7, "lantern[hanging=true]");
        fill(16, 1, 6, 18, 1, 9, "red_carpet");
        strongbox = new Spot(17, 1, 5, 0f);
        put(17, 1, 5, "chest[facing=south]");
        put(18, 1, 5, "wb:wand_boxes[count=2,facing=south]");
        put(19, 1, 5, "wb:storage_crate[facing=south]");
        put(15, 1, 7, "brown_bed[facing=north,part=foot]");
        put(15, 1, 6, "brown_bed[facing=north,part=head]");
        put(19, 1, 7, "wb:side_table[facing=west]");
        put(19, 1, 8, "wb:desk_set[facing=west]");
        put(22, 1, 11, "wb:academy_notice_board[facing=south]");
        chief = new Spot(17, 1, 8, 0f);
    }

    /** A small ridge tent, open to the east. */
    private void tent(int x0, int z0, String cloth, String patch) {
        bare(x0, z0 - 1, x0 + 6, z0 + 5);
        for (int x = x0; x <= x0 + 4; x++) {
            for (int i = 0; i <= 2; i++) {
                put(x, 1 + i, z0 + i, x == x0 + 2 && i == 1 ? patch : cloth);
                put(x, 1 + i, z0 + 4 - i, x == x0 + 3 && i == 0 ? patch : cloth);
            }
        }
        put(x0, 1, z0 + 1, cloth);
        put(x0, 1, z0 + 2, cloth);
        put(x0, 1, z0 + 3, cloth);
        put(x0, 2, z0 + 2, cloth);
        put(x0 + 1, 1, z0 + 2, "brown_bed[facing=west,part=head]");
        put(x0 + 2, 1, z0 + 2, "brown_bed[facing=west,part=foot]");
        put(x0 + 1, 1, z0 + 1, "wb:storage_crate[facing=east]");
        put(x0 + 1, 1, z0 + 3, "barrel[facing=up]");
    }

    /** Somebody with money, who does not want to be seen here: a clean tent apart from the others. */
    private void patronsTent() {
        int x0 = 12;
        int z0 = 25;
        bare(x0 - 1, z0 - 1, x0 + 5, z0 + 5);
        fill(x0, 0, z0, x0 + 4, 0, z0 + 4, "dark_oak_planks");
        for (int dx = 0; dx <= 4; dx += 4) {
            for (int dz = 0; dz <= 4; dz += 4) {
                fill(x0 + dx, 1, z0 + dz, x0 + dx, 3, z0 + dz, "dark_oak_fence");
            }
        }
        fill(x0 + 1, 1, z0 + 4, x0 + 3, 3, z0 + 4, "purple_wool");
        fill(x0, 1, z0 + 1, x0, 3, z0 + 3, "purple_wool");
        fill(x0 + 4, 1, z0 + 1, x0 + 4, 3, z0 + 3, "purple_wool");
        fill(x0, 4, z0, x0 + 4, 4, z0 + 4, "purple_wool");
        fill(x0 + 1, 5, z0 + 1, x0 + 3, 5, z0 + 3, "purple_wool");
        fill(x0 + 1, 4, z0 + 1, x0 + 3, 4, z0 + 3, "air");
        put(x0 + 2, 4, z0 + 2, "lantern[hanging=true]");
        fill(x0 + 1, 1, z0 + 1, x0 + 3, 1, z0 + 3, "purple_carpet");
        put(x0 + 3, 1, z0 + 3, "wb:side_table[facing=west]");
        put(x0 + 1, 1, z0 + 3, "wb:luggage[count=2,facing=north]");
        patron = new Spot(x0 + 2, 1, z0 + 2, 180f);
    }

    /** Dark oak, too close to squeeze through. The posts at the back have been worked at before. */
    private void cage() {
        int x0 = CAGE_X;
        int z0 = CAGE_Z;
        int x1 = CAGE_X + CAGE_SPAN;
        int z1 = CAGE_Z + CAGE_SPAN;
        bare(x0 - 1, z0 - 1, x1 + 1, z1 + 1);
        fill(x0, 0, z0, x1, 0, z1, "dark_oak_planks");
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean edgeX = x == x0 || x == x1;
                boolean edgeZ = z == z0 || z == z1;
                if (edgeX && edgeZ) {
                    fill(x, 1, z, x, 4, z, "dark_oak_log[axis=y]");
                } else if (edgeX || edgeZ) {
                    fill(x, 1, z, x, 3, z, "dark_oak_fence");
                    put(x, 4, z, "dark_oak_log[axis=" + (edgeZ ? "x" : "z") + "]");
                } else {
                    put(x, 4, z, "spruce_trapdoor[facing=north,half=bottom,open=false]");
                }
            }
        }
        // The door to the fire is iron and has no handle on either side.
        put(x0, 1, 22, "iron_door[facing=west,half=lower,hinge=left]");
        put(x0, 2, 22, "iron_door[facing=west,half=upper,hinge=left]");
        put(x0, 3, 22, "dark_oak_planks");
        put(x0 + 1, 1, z1 - 1, "hay_block[axis=y]");
        put(x1 - 1, 1, z0 + 1, "bone_block[axis=x]");
        looseBars.add(new Spot(x1, 1, 23, 0f));
        looseBars.add(new Spot(x1, 2, 23, 0f));
        prisoner = new Spot(x0 + 2, 1, 22, 90f);
        // The guard at the door looks at the fire more than at the cage.
        guards.add(new Spot(x0 - 2, 1, 23, 90f));
    }

    /** Three by three of iron bars on a sled, with a gate. */
    private void pen(int x0, int z0, String away) {
        bare(x0 - 1, z0 - 1, x0 + 3, z0 + 3);
        for (int x = x0; x <= x0 + 2; x++) {
            for (int z = z0; z <= z0 + 2; z++) {
                put(x, 0, z, "stripped_spruce_log[axis=" + (away.equals("east") ? "x" : "z") + "]");
                if (x == x0 + 1 && z == z0 + 1) {
                    put(x, 3, z, "spruce_slab[type=bottom]");
                    continue;
                }
                fill(x, 1, z, x, 2, z, "iron_bars");
                put(x, 3, z, "spruce_slab[type=bottom]");
            }
        }
        boolean west = away.equals("east");
        int gx = west ? x0 : x0 + 1;
        int gz = west ? z0 + 1 : z0 + 2;
        String gate = "spruce_fence_gate[facing=" + (west ? "west" : "south") + "]";
        put(gx, 1, gz, gate);
        put(gx, 2, gz, gate);
        pens.add(new Pen(new Spot(x0 + 1, 1, z0 + 1, west ? 90f : 0f), new Spot(gx, 1, gz, 0f)));
    }

    /** The smuggler's cart, with a cloth over it and eggs in hay. */
    private void stall() {
        int x0 = 28;
        int z0 = 14;
        bare(x0 - 1, z0 - 1, x0 + 2, z0 + 4);
        for (int dz = 0; dz <= 3; dz += 3) {
            fill(x0, 1, z0 + dz, x0, 3, z0 + dz, "spruce_fence");
            fill(x0 + 2, 1, z0 + dz, x0 + 2, 3, z0 + dz, "spruce_fence");
        }
        for (int z = z0; z <= z0 + 3; z++) {
            fill(x0, 4, z, x0 + 2, 4, z, z % 2 == 0 ? "orange_wool" : "brown_wool");
        }
        put(x0, 1, z0 + 1, "hay_block[axis=y]");
        put(x0, 2, z0 + 1, "turtle_egg[eggs=3,hatch=0]");
        put(x0, 1, z0 + 2, "wb:storage_crate[facing=west]");
        put(x0, 2, z0 + 2, "wb:specimen_jars[count=2,facing=west]");
        put(x0 + 2, 1, z0 + 1, "wb:spider_cage[facing=west]");
        put(x0 + 2, 1, z0 + 2, "wb:owl_cage_barn[facing=west]");
        put(x0 + 1, 3, z0, "lantern[hanging=true]");
        smuggler = new Spot(x0 + 1, 1, z0 + 1, 90f);
    }

    /** Lights at the edge, a cut stump and the wood for the night. */
    private void watchFires() {
        int[][] posts = {{10, 7}, {24, 28}, {8, 26}, {25, 12}};
        for (int[] at : posts) {
            fill(at[0], 1, at[1], at[0], 2, at[1], "spruce_fence");
            put(at[0], 3, at[1], "lantern[hanging=false]");
        }
        fill(20, 1, 28, 22, 1, 28, "spruce_log[axis=x]");
        fill(20, 1, 29, 22, 1, 29, "spruce_log[axis=x]");
        fill(20, 2, 28, 21, 2, 28, "spruce_log[axis=x]");
        put(19, 1, 26, "spruce_log[axis=y]");
        put(11, 1, 22, "red_banner[rotation=12]");
        put(22, 1, 14, "red_banner[rotation=2]");
        guards.add(new Spot(20, 1, 24, 180f));
    }

    /** Joins fences and bars to their neighbours: a structure piece gets no neighbour updates for these. */
    private void connect() {
        int[][] sides = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};
        String[] names = {"north", "south", "west", "east"};
        for (Map.Entry<Integer, String> entry : cells.entrySet()) {
            String name = entry.getValue();
            boolean fence = name.endsWith("_fence");
            if (!fence && !name.endsWith("iron_bars")) {
                continue;
            }
            int y = entry.getKey() % HEIGHT;
            int z = entry.getKey() / HEIGHT % SIZE;
            int x = entry.getKey() / HEIGHT / SIZE;
            StringBuilder text = new StringBuilder(name).append('[');
            for (int i = 0; i < 4; i++) {
                String other = state(x + sides[i][0], y, z + sides[i][1]);
                boolean joined = other.contains("_log[") || other.endsWith("_planks") || other.endsWith("_wool")
                        || (fence ? other.contains("_fence") : other.contains("iron_bars") || other.contains("_fence_gate"));
                text.append(i > 0 ? "," : "").append(names[i]).append('=').append(joined);
            }
            entry.setValue(text.append(']').toString());
        }
    }
}
