package at.koopro.wizardsandbeasts.ministry.building.blueprint;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The Ministry of Magic, drawn once: the Atrium on level eight, seven floors of offices above it, the Department of
 * Mysteries below, and under that the old courtroom, which no lift reaches.
 *
 * <p>Canon (OotP ch. 7 to 9, 34, 35; DH ch. 12, 13): ten levels numbered from the top; the visitors' entrance is a red
 * telephone box that sinks into the Atrium; dark polished floor, peacock-blue ceiling with moving golden symbols, gilded
 * fireplaces along both long walls, the Fountain of Magical Brethren halfway down, golden gates and the security desk
 * before the lifts; level nine is one plain corridor and a black door; the courtrooms lie a flight of steps below it.
 * The two pools, glazed towers and shadowed dome follow the film of the fifth book; the peacock ceiling with its moving
 * symbols is kept as the dome's crown.
 *
 * <p>Axes: x runs from the telephone box (west) to the lifts (east), rooms lie north of their corridor. A level's number
 * maps to the height of its floor, {@link #floor}: the first block a visitor's feet stand in.
 */
public final class MinistryBlueprint {

    /** Feet height of levels 1 to 10; index 0 is unused. */
    private static final int[] FLOOR = {0, 102, 94, 86, 78, 70, 62, 54, 27, 17, 3};
    public static final int LEVELS = 9;
    public static final int COURTROOM = 10;
    /** The three lifts, by the z of the middle of the cage. */
    private static final int[] LIFTS = {13, 19, 25};
    private static final int CAGE_X = 96;

    private static final String BLACK = "wb:ministry_black_marble";
    private static final String TILES = "wb:ministry_black_marble_tiles";
    private static final String GILDED = "wb:ministry_gilded_black_marble";
    private static final String TRIM = "wb:ministry_gilded_trim";
    private static final String PILLAR = "wb:ministry_black_marble_pillar[axis=y]";
    private static final String DARK = "wb:ministry_dark_tile";
    private static final String GREEN = "wb:ministry_floor_tile";
    private static final String PANEL = "wb:ministry_wall_panel";
    private static final String SKY = "wb:ministry_peacock_ceiling";
    private static final String WALNUT = "wb:walnut_planks";
    private static final String SLATE = "wb:knockturn_slate_bricks";
    private static final String STONE = "wb:hogwarts_dark_stone";
    private static final String BARS = "wb:ministry_gilt_bars";
    private static final String LAMP = "wb:warm_lantern[hanging=true]";
    private static final String AIR = Board.AIR;
    private static final String PLASTER = "white_terracotta";

    /** A spot on the floor and the way somebody standing there looks (degrees as the game counts them: 0 is south). */
    public record Spot(int x, int y, int z, float yaw) {}

    /** Somebody's place: the {@code npc_roles} id without namespace. */
    public record Post(String role, Spot at) {}

    /** One lift cage on one level: the inside runs one block round {@code at}, the panel hangs on its north wall. */
    public record Cage(int level, int lift, Spot at) {}

    /** A Floo hearth: where the grate stands and which way it faces. */
    public record Hearth(int x, int y, int z, String facing) {}

    private final Board board = new Board();
    private final List<Post> posts = new ArrayList<>();
    private final List<Cage> cages = new ArrayList<>();
    private final List<Hearth> hearths = new ArrayList<>();
    private final Map<String, Spot> spots = new LinkedHashMap<>();

    private MinistryBlueprint() {}

    public static MinistryBlueprint draw() {
        MinistryBlueprint m = new MinistryBlueprint();
        m.minister();
        m.aurors();
        m.accidents();
        m.creatures();
        m.cooperation();
        m.transport();
        m.games();
        m.atrium();
        m.mysteries();
        m.courtroom();
        for (int level = 1; level <= LEVELS; level++) {
            m.lifts(level);
        }
        m.glow();
        return m;
    }

    public static int floor(int level) {
        return FLOOR[level];
    }

    public Board board() {
        return board;
    }

    public List<Post> posts() {
        return posts;
    }

    public List<Cage> cages() {
        return cages;
    }

    public List<Hearth> hearths() {
        return hearths;
    }

    /** {@code arrival} (in front of the telephone box), {@code box}, {@code dock} (the accused's chair, seen from the door). */
    public Spot spot(String name) {
        return spots.get(name);
    }

    // ---- the tools every floor shares

    private void put(int x, int y, int z, String state) {
        board.put(x, y, z, state);
    }

    private void fill(int x0, int y0, int z0, int x1, int y1, int z1, String state) {
        board.fill(x0, y0, z0, x1, y1, z1, state);
    }

    /** A room by its inside: {@code h} blocks high, floored, ceiled, and walled where nothing stands yet. */
    private void room(int x0, int y, int z0, int x1, int h, int z1, String wall, String floor, String ceiling) {
        fill(x0, y, z0, x1, y + h - 1, z1, AIR);
        fill(x0, y - 1, z0, x1, y - 1, z1, floor);
        fill(x0, y + h, z0, x1, y + h, z1, ceiling);
        board.shell(x0 - 1, y - 1, z0 - 1, x1 + 1, y + h, z1 + 1, wall);
    }

    private void door(int x, int y, int z, String facing, String block) {
        put(x, y, z, block + "[facing=" + facing + ",half=lower]");
        put(x, y + 1, z, block + "[facing=" + facing + ",half=upper]");
    }

    private void lamp(int x, int ceiling, int z, int drop) {
        for (int i = 1; i < drop; i++) {
            put(x, ceiling - i, z, "iron_chain[axis=y]");
        }
        put(x, ceiling - drop, z, LAMP);
    }

    /**
     * Fill light nobody sees, once everything stands: black marble swallows what the lamps give. The lamps and torches
     * say where the light comes from; this only makes it reach the corners. {@code level} sets the mood of a room.
     */
    private void glow() {
        for (int level = 1; level <= 7; level++) {
            int y = floor(level) + 2;
            glow(WEST, BACK, EAST, FRONT, y, 4, 15);
            glow(WEST, HALL, EAST, HALL_END, y, 4, 14);
        }
        for (int level = 1; level <= LEVELS; level++) {
            glow(90, 11, 93, 27, floor(level) + 2, 4, level == 9 ? 11 : 14);
        }
        int atrium = floor(8);
        glow(HALL_WEST, NORTH_WALL + 1, EAST, SOUTH_WALL - 1, atrium + 3, 4, 15);
        glow(HALL_WEST, NORTH_WALL + 2, EAST, SOUTH_WALL - 2, atrium + 12, 5, 15);
        glow(32, 8, 52, 30, atrium + 19, 5, 14);
        int mysteries = floor(9);
        glow(69, 17, EAST, 19, mysteries + 2, 3, 14);
        glow(ROUND_X - 6, ROUND_Z - 6, ROUND_X + 6, ROUND_Z + 6, mysteries + 2, 3, 14);
        glow(31, 8, 51, 28, mysteries + 2, 3, 14);
        glow(31, 8, 51, 28, mysteries + 5, 4, 13);
        glow(53, 27, 67, 37, mysteries + 2, 4, 13);
        glow(10, 8, 29, 28, mysteries + 1, 5, 11);
        glow(16, 14, 23, 22, mysteries - 2, 3, 12);
        int court = floor(COURTROOM);
        glow(COURT_WEST, 16, COURT_EAST, 28, court + 3, 4, 14);
        glow(COURT_WEST, 8, COURT_EAST, 15, court + 6, 5, 13);
        glow(14, 34, 86, 36, court + 2, 5, 11);
        glow(15, 29, 33, 32, court + 1, 4, 9);
        board.putIfAir(COURT_X, court + 4, 20, "light[level=15]");
    }

    private void glow(int x0, int z0, int x1, int z1, int y, int step, int level) {
        for (int x = x0 + ((x1 - x0) % step) / 2; x <= x1; x += step) {
            for (int z = z0 + ((z1 - z0) % step) / 2; z <= z1; z += step) {
                board.putIfAir(x, y, z, "light[level=" + level + "]");
            }
        }
    }

    private void post(String role, int x, int y, int z, float yaw) {
        posts.add(new Post(role, new Spot(x, y, z, yaw)));
    }

    /**
     * A desk across the room: the official stands behind it (north) and looks south, the visitor's chair in front.
     * {@code x} is the middle of three; the clutter on it differs by {@code style}.
     */
    private void desk(int x, int y, int z, int style) {
        String table = "wb:refectory_table[facing=north,run=";
        put(x - 1, y, z, table + "start]");
        put(x, y, z, table + "middle]");
        put(x + 1, y, z, table + "end]");
        String[][] tops = {
            {"wb:scroll_pile[facing=south,count=3]", "wb:desk_set[facing=north]", "wb:book_stack[facing=west,count=3]"},
            {"wb:book_stack_leather[facing=east,count=2]", "wb:enchanted_quill[facing=north]", "wb:scroll_pile_sealed[facing=south,count=4]"},
            {"wb:desk_globe[facing=north]", "wb:desk_set[facing=north]", "wb:scroll_pile[facing=west,count=2]"},
            {"wb:daily_prophet_stack[facing=north]", "wb:enchanted_quill_raven[facing=north]", "wb:candelabra[facing=north]"}};
        String[] top = tops[Math.floorMod(style, tops.length)];
        for (int i = 0; i < 3; i++) {
            put(x - 1 + i, y + 1, z, top[i]);
        }
        put(x, y, z + 2, "wb:ministry_leather_chair[facing=north]");
    }

    private void shelves(int x0, int x1, int y, int z, int h) {
        for (int x = x0; x <= x1; x++) {
            String run = x0 == x1 ? "single" : x == x0 ? "end" : x == x1 ? "start" : "middle";
            for (int dy = 0; dy < h; dy++) {
                String shelf = (x * 7 + dy * 3) % 5 == 0 ? "wb:library_bookshelf_sparse" : "wb:library_bookshelf";
                put(x, y + dy, z, shelf + "[facing=south,run=" + run + "]");
            }
        }
    }

    private void cabinets(int x0, int x1, int y, int z, int h) {
        fill(x0, y, z, x1, y + h - 1, z, "wb:ministry_filing_cabinet[facing=south]");
    }

    private void window(int x0, int x1, int y0, int y1, int z, String kind) {
        fill(x0, y0, z, x1, y1, z, "wb:ministry_" + kind + "_window");
    }

    private void banner(int x, int y, int z, String colour) {
        put(x, y, z, colour + "_wall_banner[facing=south]");
    }

    // ---- the office floors: a corridor with weather in its windows, and doors into the rooms north of it

    private static final int BACK = 7;
    private static final int FRONT = 20;
    private static final int HALL = 22;
    private static final int HALL_END = 26;
    private static final int WEST = 14;
    private static final int EAST = 88;
    private static final int H = 6;

    private int corridor(int level, String carpet, String weather, String plaqueWall) {
        int y = floor(level);
        room(WEST, y, HALL, EAST, H, HALL_END, plaqueWall, TILES, TILES);
        fill(WEST, y - 1, HALL + 1, EAST, y - 1, HALL_END - 1, carpet);
        fill(WEST, y + H - 1, HALL_END + 1, EAST, y + H - 1, HALL_END + 1, TRIM);
        fill(WEST, y, HALL_END + 1, EAST, y, HALL_END + 1, BLACK);
        for (int x = WEST + 3; x < EAST - 3; x += 9) {
            window(x, x + 2, y + 1, y + 3, HALL_END + 1, weather);
            fill(x - 1, y + 1, HALL_END + 1, x - 1, y + 4, HALL_END + 1, PILLAR);
            fill(x + 3, y + 1, HALL_END + 1, x + 3, y + 4, HALL_END + 1, PILLAR);
        }
        for (int x = WEST + 8; x < EAST; x += 12) {
            lamp(x, y + H, HALL + 2, 2);
        }
        put(WEST, y, HALL, "wb:ministry_filing_cabinet[facing=south]");
        put(WEST, y, HALL_END, "wb:gargoyle_statue[facing=east]");
        return y;
    }

    /**
     * One room of a floor: the door, its plaque beside it, wainscot, gilt under a plastered ceiling between walnut beams,
     * a row of lamps, sconces beside the door, and chairs for those who wait. What a room keeps for itself is drawn after.
     */
    private void office(int x0, int x1, int y, String wall, String wainscot, String floor, int doorX) {
        room(x0, y, BACK, x1, H, FRONT, wall, floor, PLASTER);
        fill(x0, y, BACK - 1, x1, y + 1, BACK - 1, wainscot);
        fill(x0, y + H - 1, BACK - 1, x1, y + H - 1, BACK - 1, TRIM);
        fill(x0, y, FRONT + 1, x1, y, FRONT + 1, wainscot);
        fill(x0, y + H - 1, FRONT + 1, x1, y + H - 1, FRONT + 1, TRIM);
        fill(x0 - 1, y, BACK - 1, x0 - 1, y + H - 1, FRONT + 1, wall);
        fill(x1 + 1, y, BACK - 1, x1 + 1, y + H - 1, FRONT + 1, wall);
        door(doorX, y, FRONT + 1, "south", "wb:walnut_door");
        put(doorX + 1, y + 1, HALL, "wb:ministry_gilt_plaque[facing=south]");
        int width = x1 - x0 + 1;
        int lamps = Math.max(1, Math.round(width / 8f));
        for (int i = 0; i < lamps; i++) {
            lamp(x0 + width * (2 * i + 1) / (2 * lamps), y + H, 14, 2);
        }
        for (int i = 1; i < lamps; i++) {
            int beam = x0 + width * i / lamps;
            fill(beam, y + H, BACK, beam, y + H, FRONT, WALNUT);
        }
        for (int side : new int[] {-3, 3}) {
            if (doorX + side >= x0 && doorX + side <= x1) {
                put(doorX + side, y + 2, FRONT, "wb:iron_wall_sconce[facing=north]");
            }
        }
        if (width > 12 && x1 - doorX > 5) {
            put(x1 - 2, y, FRONT, "wb:ministry_leather_chair[facing=north]");
            put(x1 - 1, y, FRONT, "wb:side_table[facing=north]");
            put(x1 - 1, y + 1, FRONT, "wb:daily_prophet_stack[facing=north]");
            put(x1, y, FRONT, "wb:ministry_leather_chair[facing=north]");
        }
        if (width > 12 && doorX - x0 > 5) {
            put(x0, y, FRONT, "wb:side_table[facing=north]");
            put(x0, y + 1, FRONT, "potted_fern");
        }
    }

    /** Level one: the Minister, his secretary, and the Senior Undersecretary's pink office. */
    private void minister() {
        int y = corridor(1, "purple_wool", "sunny", PANEL);
        office(15, 38, y, PANEL, WALNUT, "purple_wool", 34);
        window(20, 22, y + 2, y + 4, BACK - 1, "sunny");
        window(30, 32, y + 2, y + 4, BACK - 1, "sunny");
        shelves(15, 18, y, BACK, 4);
        shelves(35, 38, y, BACK, 4);
        desk(26, y, 11, 2);
        put(26, y + 3, BACK, "wb:heraldic_shield[facing=south]");
        fill(23, y - 1, 13, 29, y - 1, 17, "red_wool");
        put(16, y, 17, "wb:wingback_armchair_plum[facing=east]");
        put(19, y, 17, "wb:wingback_armchair_plum[facing=west]");
        put(17, y, 17, "wb:round_table[facing=north]");
        put(17, y + 1, 17, "wb:firewhisky_bottles[facing=north,count=2]");
        put(38, y, 16, "wb:grandfather_clock[facing=west,half=lower]");
        put(38, y + 1, 16, "wb:grandfather_clock[facing=west,half=upper]");
        put(15, y, 14, "wb:owl_statue[facing=east]");
        post("ministry_minister", 26, y, 9, 0);

        office(40, 60, y, PANEL, WALNUT, "purple_wool", 50);
        put(47, y + 2, BACK, "wb:ministry_leaf_sconce[facing=south]");
        put(53, y + 2, BACK, "wb:ministry_leaf_sconce[facing=south]");
        put(50, y, 11, "wb:ministry_clerk_desk[facing=south,second=false]");
        put(49, y, 11, "wb:ministry_clerk_desk[facing=south,second=true]");
        put(50, y, 13, "wb:ministry_leather_chair[facing=north]");
        cabinets(41, 45, y, BACK, 2);
        shelves(56, 59, y, BACK, 3);
        for (int x : new int[] {42, 44, 56, 58}) {
            put(x, y, 19, "wb:ministry_leather_chair[facing=north]");
        }
        post("ministry_secretary", 50, y, 9, 0);

        office(62, 78, y, "pink_terracotta", "pink_wool", "magenta_terracotta", 70);
        window(65, 66, y + 2, y + 3, BACK - 1, "sunny");
        desk(70, y, 11, 1);
        for (int i = 0; i < 4; i++) {
            put(74 + i, y + 2 + i % 2, BACK, "wb:magical_wall_clock[facing=south]");
        }
        put(63, y, 9, "wb:side_table[facing=east]");
        put(63, y + 1, 9, "wb:bubbling_pot_copper[facing=east]");
        put(77, y, 16, "wb:wingback_armchair_crimson[facing=west]");
        fill(66, y - 1, 13, 74, y - 1, 17, "pink_wool");
        post("ministry_undersecretary", 70, y, 9, 0);

        office(80, 88, y, PANEL, WALNUT, "purple_wool", 84);
        desk(84, y, 11, 3);
        cabinets(81, 83, y, BACK, 3);
        shelves(86, 88, y, BACK, 3);
    }

    /** Level two: cubicles of the Auror Headquarters, Improper Use of Magic, and the head of the department. */
    private void aurors() {
        int y = corridor(2, "red_wool", "rainy", DARK);
        office(15, 54, y, DARK, BLACK, GREEN, 35);
        int[] cubicles = {18, 25, 32, 39, 46};
        for (int i = 0; i < cubicles.length; i++) {
            int x = cubicles[i];
            if (i > 0) {
                fill(x - 3, y, BACK, x - 3, y + 1, 14, WALNUT);
            }
            desk(x, y, 11, i);
            put(x - 2, y, BACK, "wb:ministry_filing_cabinet[facing=south]");
            put(x, y + 2, BACK, "wb:academy_notice_board[facing=south]");
            put(x + 1, y + 2, BACK, "wb:academy_notice_board[facing=south]");
        }
        fill(50, y, BACK, 50, y + 1, 14, WALNUT);
        cabinets(51, 54, y, BACK, 3);
        put(16, y, 19, "wb:broom_barrel[facing=north,count=4]");
        put(17, y, 19, "wb:broom_barrel[facing=north,count=2]");
        put(53, y, 18, "wb:dark_mirror[facing=west]");
        post("ministry_auror_captain", 25, y, 9, 0);
        post("ministry_auror", 39, y, 9, 0);
        post("ministry_hit_wizard", 52, y, 12, 90);

        office(56, 70, y, WALNUT, WALNUT, GREEN, 63);
        desk(63, y, 11, 1);
        cabinets(57, 60, y, BACK, 3);
        cabinets(66, 69, y, BACK, 3);
        put(57, y, 16, "wb:owl_cage_barn[facing=east]");
        put(57, y, 18, "wb:owl_cage_tawny[facing=east]");
        post("ministry_improper_use", 63, y, 9, 0);

        office(72, 88, y, DARK, BLACK, "red_wool", 80);
        desk(80, y, 11, 2);
        shelves(73, 76, y, BACK, 4);
        shelves(84, 87, y, BACK, 4);
        banner(79, y + 4, BACK, "purple");
        banner(81, y + 4, BACK, "purple");
        put(80, y + 3, BACK, "wb:heraldic_shield[facing=south]");
        post("ministry_law_head", 80, y, 9, 0);
    }

    /** Level three: Obliviators on one side, the committee that invents excuses on the other. */
    private void accidents() {
        int y = corridor(3, "cyan_terracotta", "rainy", PANEL);
        office(15, 48, y, PANEL, WALNUT, "cyan_terracotta", 30);
        for (int x = 18; x <= 42; x += 12) {
            window(x, x + 1, y + 2, y + 3, BACK - 1, "rainy");
        }
        desk(24, y, 11, 0);
        desk(38, y, 11, 1);
        shelves(28, 34, y, BACK, 4);
        cabinets(44, 48, y, BACK, 2);
        put(16, y, 18, "wb:specimen_jars[facing=east,count=4]");
        put(16, y, 17, "wb:enchanted_mirror[facing=east]");
        post("ministry_obliviator", 24, y, 9, 0);
        post("ministry_obliviator", 33, y, 15, 60);

        office(50, 74, y, PANEL, WALNUT, "cyan_terracotta", 62);
        for (int x = 55; x <= 69; x++) {
            put(x, y, 13, "wb:refectory_table[facing=north]");
            if (x % 3 == 1) {
                put(x, y, 11, "wb:ministry_leather_chair[facing=south]");
                put(x, y, 15, "wb:ministry_leather_chair[facing=north]");
                put(x, y + 1, 13, x == 61 ? "wb:ministry_memo[facing=south]" : "wb:scroll_pile[facing=north,count=" + (1 + x % 4) + "]");
            } else if (x % 6 == 0) {
                put(x, y + 1, 13, "wb:butterbeer_tankards[facing=north,count=3]");
            }
        }
        shelves(52, 56, y, BACK, 4);
        for (int x = 59; x <= 63; x++) {
            put(x, y + 2, BACK, "wb:academy_notice_board[facing=south]");
        }
        cabinets(67, 72, y, BACK, 3);
        post("ministry_excuse_clerk", 62, y, 9, 0);

        office(76, 88, y, PANEL, WALNUT, "cyan_terracotta", 82);
        fill(77, y, BACK, 87, y, BACK, "wb:storage_crate[facing=south]");
        fill(78, y + 1, BACK, 81, y + 1, BACK, "wb:storage_crate[facing=south]");
        put(84, y + 1, BACK, "wb:luggage[facing=south,count=3]");
        put(77, y, 12, "wb:dress_form_black[facing=east]");
        put(77, y, 15, "wb:dress_form_plum[facing=east]");
        shelves(86, 88, y, BACK + 1, 1);
    }

    /** Level four: beasts, beings and spirits, and the room nobody likes to be sent to. */
    private void creatures() {
        int y = corridor(4, "green_terracotta", "sunny", WALNUT);
        office(15, 42, y, WALNUT, "dark_oak_planks", "green_terracotta", 28);
        desk(24, y, 11, 2);
        shelves(16, 20, y, BACK, 4);
        window(27, 29, y + 2, y + 4, BACK - 1, "sunny");
        for (int x = 32; x <= 38; x += 5) {
            fill(x, y, BACK, x + 3, y + 3, BACK + 3, "iron_bars");
            fill(x, y + 3, BACK, x + 3, y + 3, BACK + 3, "dark_oak_slab[type=bottom]");
            fill(x + 1, y, BACK, x + 2, y + 2, BACK + 2, AIR);
            fill(x, y - 1, BACK, x + 3, y - 1, BACK + 3, "hay_block[axis=y]");
        }
        put(16, y, 18, "wb:spider_cage[facing=east]");
        put(16, y, 16, "wb:owl_cage_snowy[facing=east]");
        post("ministry_beast_officer", 24, y, 9, 0);

        office(44, 66, y, WALNUT, "dark_oak_planks", "green_terracotta", 55);
        desk(55, y, 11, 0);
        cabinets(45, 51, y, BACK, 3);
        cabinets(59, 65, y, BACK, 3);
        put(55, y + 3, BACK, "wb:academy_notice_board[facing=south]");
        for (int x = 46; x <= 50; x += 2) {
            put(x, y, 19, "wb:ministry_leather_chair[facing=north]");
        }
        post("ministry_werewolf_registrar", 55, y, 9, 0);

        office(68, 88, y, WALNUT, "dark_oak_planks", "wb:hogwarts_flagstone", 78);
        put(77, y, 12, "wb:refectory_table[facing=north]");
        put(78, y, 12, "wb:refectory_table[facing=north]");
        put(79, y, 12, "wb:refectory_table[facing=north]");
        put(78, y + 1, 12, "wb:scroll_pile_sealed[facing=north,count=2]");
        put(86, y, 9, "stripped_oak_log[axis=y]");
        put(69, y, 8, "wb:storage_crate[facing=south]");
        put(70, y, 8, "wb:storage_crate[facing=south]");
        put(69, y + 1, 8, "wb:storage_crate[facing=south]");
        put(73, y, BACK, "grindstone[face=floor,facing=south]");
        post("ministry_executioner", 82, y, 11, 30);
    }

    /** Level five: a council table under foreign flags, and the desk where traders get their papers. */
    private void cooperation() {
        int y = corridor(5, "blue_wool", "sunny", PANEL);
        office(15, 50, y, PANEL, WALNUT, "blue_wool", 32);
        String[] flags = {"red", "blue", "green", "yellow", "white", "light_blue", "orange", "purple", "black", "lime"};
        for (int i = 0; i < flags.length; i++) {
            banner(17 + i * 3 + i / 3, y + 4, BACK, flags[i]);
        }
        for (int x = 20; x <= 45; x++) {
            put(x, y, 12, "wb:refectory_table[facing=north]");
            put(x, y, 13, "wb:refectory_table[facing=south]");
            if (x % 3 == 0) {
                put(x, y, 10, "wb:ministry_leather_chair[facing=south]");
                put(x, y, 15, "wb:ministry_leather_chair[facing=north]");
                put(x, y + 1, 12, "wb:scroll_pile[facing=south,count=2]");
            } else if (x % 7 == 0) {
                put(x, y + 1, 13, "wb:candelabra[facing=north]");
            }
        }
        put(32, y + 1, 12, "wb:desk_globe[facing=north]");
        post("ministry_envoy", 31, y, 9, 0);

        office(52, 88, y, PANEL, WALNUT, "blue_wool", 70);
        desk(62, y, 11, 1);
        desk(78, y, 11, 3);
        for (int x = 68; x <= 72; x++) {
            put(x, y + 2, BACK, "wb:academy_notice_board[facing=south]");
        }
        shelves(53, 58, y, BACK, 4);
        shelves(82, 87, y, BACK, 4);
        put(76, y, BACK, "wb:display_case[facing=south]");
        put(66, y, BACK, "wb:display_case[facing=south]");
        post("ministry_trading_standards", 62, y, 9, 0);
    }

    /** Level six: Floo, brooms, Portkeys and the Apparition test each have a room of their own. */
    private void transport() {
        int y = corridor(6, "wb:gilt_mosaic_floor", "rainy", DARK);
        office(15, 32, y, DARK, BLACK, "wb:walnut_parquet", 24);
        desk(24, y, 11, 0);
        cabinets(27, 31, y, BACK, 3);
        put(16, y, 9, "wb:side_table[facing=south]");
        put(16, y + 1, 9, "wb:floo_powder_pot[fill=3]");
        put(17, y, 9, "wb:side_table[facing=south]");
        put(17, y + 1, 9, "wb:floo_powder_pot[fill=1]");
        fill(18, y + 2, BACK, 20, y + 2, BACK, "wb:academy_notice_board[facing=south]");
        post("ministry_floo_regulator", 24, y, 9, 0);

        office(34, 50, y, DARK, BLACK, "wb:walnut_parquet", 42);
        desk(42, y, 11, 1);
        for (int x = 35; x <= 38; x++) {
            put(x, y, BACK, "wb:broom_barrel[facing=south,count=" + (1 + x % 4) + "]");
        }
        shelves(46, 49, y, BACK, 3);
        post("ministry_broom_regulator", 42, y, 9, 0);

        office(52, 68, y, DARK, BLACK, "wb:walnut_parquet", 60);
        desk(60, y, 11, 2);
        for (int x = 53; x <= 56; x++) {
            put(x, y, BACK, "wb:refectory_table[facing=south]");
        }
        put(53, y + 1, BACK, "wb:luggage[facing=south,count=2]");
        put(54, y + 1, BACK, "wb:golden_trophy_cup[facing=south]");
        put(56, y + 1, BACK, "wb:hourglass[facing=south]");
        fill(64, y + 2, BACK, 66, y + 2, BACK, "wb:academy_notice_board[facing=south]");
        post("ministry_portkey_officer", 60, y, 9, 0);

        office(70, 88, y, DARK, BLACK, "wb:walnut_parquet", 79);
        for (int cx = 74; cx <= 84; cx += 5) {
            ring(cx, y - 1, 15);
        }
        desk(79, y, 10, 3);
        put(75, y + 3, BACK, "wb:magical_wall_clock[facing=south]");
        put(83, y + 3, BACK, "wb:magical_wall_clock[facing=south]");
        post("ministry_apparition_examiner", 79, y, 8, 0);
    }

    /** One of the Apparition test's wooden hoops, inlaid in gold. */
    private void ring(int cx, int y, int cz) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                put(cx + dx, y, cz + dz, dx == 0 && dz == 0 ? BLACK : TRIM);
            }
        }
    }

    /** Level seven: Quidditch colours to the ceiling, and patents nobody asked for. */
    private void games() {
        int y = corridor(7, "yellow_terracotta", "sunny", PANEL);
        office(15, 54, y, PANEL, WALNUT, "yellow_terracotta", 34);
        String[] clubs = {"red", "yellow", "blue", "green", "orange", "purple", "light_blue", "white", "black", "lime", "magenta"};
        for (int i = 0; i < clubs.length; i++) {
            banner(17 + i * 3 + i / 4, y + 3 + i % 2, BACK, clubs[i]);
        }
        desk(28, y, 11, 3);
        put(36, y, BACK, "wb:broom_barrel[facing=south,count=4]");
        put(37, y, BACK, "wb:broom_barrel[facing=south,count=3]");
        put(40, y, BACK, "wb:quaffle_crate[facing=south]");
        put(41, y, BACK, "wb:bludger_crate[facing=south]");
        put(44, y, 12, "wb:round_table[facing=north]");
        put(44, y + 1, 12, "wb:wizard_chess[facing=north]");
        put(43, y, 12, "wb:ministry_leather_chair[facing=east]");
        put(45, y, 12, "wb:ministry_leather_chair[facing=west]");
        put(48, y, BACK, "wb:display_case[facing=south]");
        put(49, y, BACK, "wb:display_case[facing=south]");
        put(52, y, BACK, "wb:side_table[facing=south]");
        put(52, y + 1, BACK, "wb:golden_trophy_cup[facing=south]");
        post("ministry_games_officer", 28, y, 9, 0);

        office(56, 88, y, PANEL, WALNUT, "yellow_terracotta", 72);
        desk(66, y, 11, 1);
        cabinets(57, 60, y, BACK, 3);
        for (int x = 74; x <= 86; x++) {
            put(x, y, 9, "wb:refectory_table[facing=south]");
        }
        String[] toys = {"wb:orrery", "wb:hourglass_silver", "wb:crystal_ball_smoky", "wb:bubbling_pot_brass", "wb:orrery_silver"};
        for (int i = 0; i < toys.length; i++) {
            put(75 + i * 2 + i / 2, y + 1, 9, toys[i] + "[facing=south]");
        }
        fill(78, y + 2, BACK, 82, y + 2, BACK, "wb:academy_notice_board[facing=south]");
        post("ministry_patents_clerk", 66, y, 9, 0);
    }

    // ---- level eight

    private static final int HALL_WEST = 8;
    private static final int NORTH_WALL = 4;
    private static final int SOUTH_WALL = 34;
    private static final int VAULT = 25;
    private static final int GATE_X = 80;

    private static final String GLAZE = "wb:ministry_bottle_glaze";
    private static final String JADE = "wb:ministry_jade_glaze";
    private static final String OXBLOOD = "wb:ministry_oxblood_glaze";
    private static final String WINDOW = "wb:ministry_court_window";
    private static final String PAVING = "wb:ministry_court_paving";

    private void atrium() {
        int y = floor(8);
        room(HALL_WEST, y, 5, EAST, VAULT, 33, GLAZE, PAVING, DARK);
        room(30, y, 1, 54, VAULT, 37, GLAZE, PAVING, DARK);
        // The extra recesses must be closed even where the two shells meet.
        for (int x : new int[] {29, 55}) {
            fill(x, y, 0, x, y + VAULT, 4, GLAZE);
            fill(x, y, 34, x, y + VAULT, 38, GLAZE);
        }
        for (int z : new int[] {16, 22}) {
            fill(8, y - 1, z, EAST, y - 1, z, GILDED);
        }
        for (int x = 8; x <= EAST; x++) {
            for (int z = x >= 30 && x <= 54 ? 1 : 5; z <= (x >= 30 && x <= 54 ? 37 : 33); z++) {
                int dx = Math.abs(x - 42);
                int dz = Math.abs(z - 19);
                int h = dx > 15 ? 19 : VAULT - (int) Math.round(3.5 * (dx * dx / 225.0 + dz * dz / 361.0));
                double crown = Math.hypot(dx, dz);
                fill(x, y + h, z, x, y + VAULT, z, crown <= 5.3 ? SKY : crown <= 6.4 ? TRIM
                        : dx == dz || dx == 0 || dz == 0 ? GLAZE : DARK);
            }
        }
        for (int x : new int[] {27, 57}) arch(true, x, 19, 9, 7, y);
        for (int z : new int[] {5, 33}) arch(false, z, 42, 11, 9, y);
        for (int x : new int[] {27, 57}) {
            for (int z : new int[] {6, 32}) tower(x, y, z);
        }
        for (int in : new int[] {1, -1}) {
            for (int x : new int[] {17, 34, 42, 50, 65, 75}) {
                int z = 19 - in * (x >= 34 && x <= 50 ? 18 : 15);
                for (int up : new int[] {10, 14}) {
                    for (int side : new int[] {-2, 0, 2}) {
                        fill(x + side, y + up, z, x + side, y + up + 2, z,
                                (x + side + up) % 7 == 0 ? "wb:ministry_office_window" : WINDOW);
                    }
                }
                hearth(x, y, z, in, in == 1 ? "south" : "north");
            }
        }
        endWalls(y);
        for (int z : new int[] {11, 27}) basin(y, z);
        CourtReliefs.figures(board, y);
        bodies(y);
        gates(y);
        cafe(y);
        post("ministry_maintenance", 55, y, 14, 120);
        post("ministry_visitor_witch", 22, y, 20, -90);
        post("ministry_visitor_wizard", 47, y, 23, 60);
        post("ministry_auror", 76, y, 15, 90);
    }

    /** Three-deep voussoirs, with a projecting glazed course on each face. */
    private void arch(boolean east, int axis, int mid, int radius, int spring, int y) {
        for (int i = -radius; i <= radius; i++) {
            int underside = spring + (int) Math.round(Math.sqrt(radius * radius - i * i));
            for (int depth = -2; depth <= 2; depth++) {
                int x = east ? axis + depth : mid + i;
                int z = east ? mid + i : axis + depth;
                if (Math.abs(depth) < 2) fill(x, y + underside, z, x, y + VAULT, z, GLAZE);
                put(x, y + underside, z, i == 0 ? TRIM : JADE);
                put(x, y + underside + 1, z, BLACK);
                put(x, y + underside + 2, z, JADE);
            }
        }
    }

    private void tower(int x, int y, int z) {
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                double r = Math.hypot(dx, dz);
                if (r > 5.7) continue;
                for (int up = 0; up <= VAULT; up++) {
                    int course = (up - 7) % 5;
                    boolean belt = up >= 7 && course == 0;
                    if (r > (up < 6 ? 4.1 : up == 6 ? 5.2 : belt ? 5.7 : 5.49)) continue;
                    String material = up == 6 ? TRIM : belt || up == 1 || up == 5 ? JADE : GLAZE;
                    if (up >= 7 && up < 22 && !belt && r >= 4.4) {
                        int pane = Math.min(Math.abs(dx), Math.abs(dz));
                        material = course == 4 || pane % 3 == 2 ? OXBLOOD
                                : (x + z + dx + dz + up / 5) % 6 == 0 ? "wb:ministry_office_window" : WINDOW;
                    }
                    put(x + dx, y + up, z + dz, material);
                }
            }
        }
    }

    /** The figures are only models; what a visitor bumps into stands inside them, wherever no model has its cell. */
    private void bodies(int y) {
        int[][] boxes = {{42, 10, 43, 13, 8}, {41, 8, 41, 10, 5}, {42, 25, 43, 30, 4}, {42, 25, 43, 26, 6}, {40, 28, 40, 29, 3},
                {40, 25, 40, 25, 2}};
        for (int[] b : boxes) {
            for (int x = b[0]; x <= b[2]; x++) {
                for (int z = b[1]; z <= b[3]; z++) {
                    for (int up = 0; up < b[4]; up++) {
                        board.putIfAir(x, y + 2 + up, z, "barrier");
                    }
                }
            }
        }
    }

    private void basin(int y, int z) {
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                double r = Math.hypot(dx, dz);
                if (r > 5.2) continue;
                int x = 42 + dx;
                int row = z + dz;
                put(x, y - 1, row, r <= 4.18 ? "wb:gilt_mosaic_floor" : BLACK);
                put(x, y, row, r > 4.18 ? GILDED : r <= 3.05 ? BLACK : "water[level=0]");
                if (r <= 3.05) put(x, y + 1, row, GILDED);
            }
        }
    }

    /** One gilded fireplace, to the pattern {@code floo_hearth/atrium.json}, set into the long wall. */
    private void hearth(int x, int y, int z, int in, String facing) {
        fill(x - 2, y - 1, z - in, x + 2, y + 5, z - in, GREEN);
        fill(x - 2, y - 1, z, x + 2, y - 1, z, GREEN);
        fill(x - 2, y - 1, z + in, x + 2, y - 1, z + in, GREEN);
        fill(x - 3, y, z, x + 3, y + 6, z, GILDED);
        fill(x - 2, y, z, x + 2, y + 4, z, "wb:gilt_mosaic_floor");
        fill(x - 2, y + 5, z, x + 2, y + 5, z, GREEN);
        fill(x - 1, y, z, x + 1, y + 3, z, AIR);
        put(x, y, z, "wb:floo_grate[facing=" + facing + ",fuel=true,fire=warm]");
        fill(x - 3, y + 6, z, x + 3, y + 8, z, GLAZE);
        CourtReliefs.grille(board, x, y, z, in);
        hearths.add(new Hearth(x, y, z, facing));
    }

    /** West: the shaft the telephone box comes down. East: the arch to the lifts under a golden M. */
    private void endWalls(int y) {
        fill(7, y, 5, 7, y + VAULT - 1, 33, DARK);
        fill(7, y + 8, 5, 7, y + 8, 33, TRIM);
        fill(7, y + 16, 5, 7, y + 16, 33, TRIM);
        room(4, y, 18, 6, VAULT, 20, TILES, TRIM, TILES);
        fill(7, y, 18, 7, y + 4, 20, AIR);
        fill(7, y + 5, 17, 7, y + 5, 21, TRIM);
        fill(7, y, 17, 7, y + 5, 17, TRIM);
        fill(7, y, 21, 7, y + 5, 21, TRIM);
        put(5, y, 19, "wb:telephone_box[facing=east,half=lower]");
        put(5, y + 1, 19, "wb:telephone_box[facing=east,half=upper]");
        for (int up = y + 6; up < y + VAULT; up += 6) {
            put(4, up, 18, "wb:iron_wall_sconce[facing=south]");
        }
        spots.put("box", new Spot(5, y, 19, -90));
        spots.put("arrival", new Spot(9, y, 19, -90));

        int wall = EAST + 1;
        fill(wall, y, 5, wall, y + VAULT - 1, 33, DARK);
        fill(wall, y + 8, 5, wall, y + 8, 33, TRIM);
        fill(wall, y + 16, 5, wall, y + 16, 33, TRIM);
        for (int z : new int[] {8, 9, 12, 13, 25, 26, 29, 30}) {
            fill(wall, y + 10, z, wall, y + 14, z, "wb:ministry_office_window");
        }
        fill(wall, y + 9, 15, wall, y + 15, 23, TRIM);
        fill(wall, y + 10, 16, wall, y + 14, 22, BLACK);
        String[] letter = {"X.....X", "XX...XX", "X.X.X.X", "X..X..X", "X.....X"};
        for (int row = 0; row < letter.length; row++) {
            for (int i = 0; i < 7; i++) {
                if (letter[row].charAt(i) == 'X') {
                    put(wall, y + 14 - row, 16 + i, "gold_block");
                }
            }
        }
    }

    /** Golden gates across the hall, open in the middle, and the desk where wands are weighed. */
    private void gates(int y) {
        fill(GATE_X, y, 5, GATE_X, y + 6, 33, BARS);
        fill(GATE_X, y + 7, 5, GATE_X, y + 7, 33, TRIM);
        fill(GATE_X, y, 16, GATE_X, y + 6, 22, AIR);
        for (int z : new int[] {5, 11, 15, 23, 27, 33}) {
            fill(GATE_X, y, z, GATE_X, y + 8, z, GILDED);
        }
        for (int x = 72; x <= 75; x++) {
            put(x, y, 12, "wb:refectory_table[facing=north]");
        }
        put(72, y + 1, 12, "wb:ministry_wand_balance[facing=south]");
        put(74, y + 1, 12, "wb:scroll_pile[facing=north,count=3]");
        put(75, y + 1, 12, "wb:wand_stand[facing=south]");
        put(71, y, 12, "wb:refectory_table[facing=north]");
        put(71, y + 1, 12, "wb:daily_prophet_stack[facing=south]");
        post("ministry_wand_weigher", 73, y, 10, 0);
    }

    private void cafe(int y) {
        for (int x = 62; x <= 67; x++) {
            put(x, y, 9, WALNUT);
            put(x, y + 3, 9, (x % 2 == 0 ? "red" : "white") + "_wool");
            put(x, y + 3, 8, (x % 2 == 0 ? "red" : "white") + "_wool");
        }
        for (int x : new int[] {62, 67}) {
            put(x, y + 1, 9, "wb:walnut_fence");
            put(x, y + 2, 9, "wb:walnut_fence");
        }
        put(63, y + 1, 9, "wb:butterbeer_tankards[facing=south,count=4]");
        put(65, y + 1, 9, "wb:bubbling_pot_copper[facing=south]");
        put(66, y + 1, 9, "cake[bites=0]");
        for (int x : new int[] {61, 65}) {
            put(x, y, 13, "wb:round_table[facing=north]");
            put(x - 1, y, 13, "wb:academy_chair[facing=east]");
            put(x + 1, y, 13, "wb:academy_chair[facing=west]");
        }
        post("ministry_cafe_witch", 64, y, 7, 0);
    }

    // ---- level nine

    private static final int ROUND_X = 60;
    private static final int ROUND_Z = 18;

    /** A bare corridor to one black door, and behind it the round room whose twelve doors look alike. */
    private void mysteries() {
        int y = floor(9);
        room(69, y, 17, EAST, 5, 19, TILES, TILES, TILES);
        for (int x = 71; x <= 87; x += 4) {
            put(x, y + 2, 17, "soul_wall_torch[facing=south]");
            if (x < 83) {
                put(x, y + 2, 19, "soul_wall_torch[facing=north]");
            }
        }
        round(y);
        prophecies(y);
        time(y);
        veil(y);
        door(68, y, 18, "west", "dark_oak_door");
        put(67, y, 18, AIR);
        put(67, y + 1, 18, AIR);
        // The steps down to the courtrooms begin in this corridor's south wall.
        for (int k = 1; k <= 14; k++) {
            int z = 19 + k;
            int feet = y - k + 1;
            fill(84, feet, z, 86, feet + 3, z, AIR);
            fill(84, feet - 1, z, 86, feet - 1, z, "wb:knockturn_slate_bricks_stairs[facing=north,half=bottom]");
            fill(84, feet - 2, z, 86, feet - 2, z, SLATE);
            board.shell(83, feet - 2, z, 87, feet + 4, z, SLATE);
            if (k % 3 == 0) {
                put(84, feet + 2, z, "wall_torch[facing=east]");
            }
        }
    }

    private void round(int y) {
        for (int dx = -9; dx <= 9; dx++) {
            for (int dz = -9; dz <= 9; dz++) {
                double r = Math.hypot(dx, dz);
                if (r < 6.6) {
                    fill(ROUND_X + dx, y, ROUND_Z + dz, ROUND_X + dx, y + 5, ROUND_Z + dz, AIR);
                }
                if (r < 9.1) {
                    board.shell(ROUND_X + dx, y - 1, ROUND_Z + dz, ROUND_X + dx, y + 6, ROUND_Z + dz, BLACK);
                }
            }
        }
        // Doors on the four axes; those that are not ways on open on bare marble.
        put(ROUND_X, y, ROUND_Z - 7, AIR);
        door(ROUND_X, y, ROUND_Z - 7, "north", "dark_oak_door");
        door(ROUND_X, y, ROUND_Z + 7, "south", "dark_oak_door");
        door(ROUND_X - 7, y, ROUND_Z, "west", "dark_oak_door");
        for (int[] at : new int[][] {{-3, -7}, {3, -7}, {-3, 7}, {3, 7}}) {
            door(ROUND_X + at[0], y, ROUND_Z + at[1], at[1] < 0 ? "north" : "south", "dark_oak_door");
        }
        for (int[] at : new int[][] {{-7, -3}, {-7, 3}, {7, -3}, {7, 3}}) {
            door(ROUND_X + at[0], y, ROUND_Z + at[1], at[0] < 0 ? "west" : "east", "dark_oak_door");
        }
        for (int s : new int[] {-1, 1}) {
            for (int beside : new int[] {-1, 1}) {
                put(ROUND_X + beside, y + 2, ROUND_Z + s * 6, "soul_wall_torch[facing=" + (s < 0 ? "south" : "north") + "]");
                put(ROUND_X + s * 6, y + 2, ROUND_Z + beside, "soul_wall_torch[facing=" + (s < 0 ? "east" : "west") + "]");
            }
        }
        post("ministry_unspeakable", ROUND_X + 2, y, ROUND_Z - 2, 45);
    }

    /** The Hall of Prophecy: rows of shelves to the ceiling, a glass ball in every place. */
    private void prophecies(int y) {
        // One lower than the Atrium allows: the block above this ceiling is the Atrium's floor.
        room(31, y, 8, 51, 8, 28, TILES, TILES, "black_concrete");
        put(52, y, ROUND_Z, AIR);
        put(52, y + 1, ROUND_Z, AIR);
        for (int z : new int[] {10, 14, 22, 26}) {
            for (int x = 33; x <= 49; x++) {
                if (x == 41) {
                    continue;
                }
                for (int tier = 0; tier < 8; tier++) {
                    String shelf = tier % 3 == 1 && x % 2 == 0 ? "wb:prophecy_shelf_banded" : "wb:prophecy_shelf";
                    put(x, y + tier, z, shelf + (z < ROUND_Z ? "[facing=south]" : "[facing=north]"));
                }
            }
        }
        for (int z : new int[] {12, 24}) {
            for (int x : new int[] {36, 41, 46}) {
                put(x, y + 7, z, "soul_lantern[hanging=true]");
            }
        }
        put(41, y + 7, 18, "soul_lantern[hanging=true]");
        put(48, y + 7, 18, "soul_lantern[hanging=true]");
    }

    /** The Time Room: clocks on every wall and the great bell jar where a bird hatches and grows small again. */
    private void time(int y) {
        room(53, y, 27, 67, 6, 37, GREEN, "wb:walnut_parquet", TILES);
        put(ROUND_X, y, 26, AIR);
        put(ROUND_X, y + 1, 26, AIR);
        for (int x = 54; x <= 66; x += 3) {
            put(x, y + 2 + x % 2, 37, "wb:magical_wall_clock[facing=north]");
        }
        for (int x : new int[] {53, 67}) {
            String facing = x == 53 ? "east" : "west";
            for (int z : new int[] {30, 34}) {
                put(x, y, z, "wb:grandfather_clock[facing=" + facing + ",half=lower]");
                put(x, y + 1, z, "wb:grandfather_clock[facing=" + facing + ",half=upper]");
            }
            put(x, y + 3, 32, "wb:magical_wall_clock[facing=" + facing + "]");
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                boolean middle = dx == 0 && dz == 0;
                put(ROUND_X + dx, y, 33 + dz, middle ? "sea_lantern" : TRIM);
                fill(ROUND_X + dx, y + 1, 33 + dz, ROUND_X + dx, y + 3, 33 + dz, middle ? AIR : "glass");
                put(ROUND_X + dx, y + 4, 33 + dz, middle ? "sea_lantern" : "glass");
            }
        }
        put(ROUND_X, y + 1, 33, "wb:hourglass[facing=north]");
        for (int x : new int[] {56, 64}) {
            put(x, y, 30, "wb:side_table[facing=north]");
            put(x, y + 1, 30, x == 56 ? "wb:hourglass_silver[facing=north]" : "wb:orrery[facing=north]");
            put(x, y + 5, 31, LAMP);
        }
        post("ministry_unspeakable", 57, y, 32, -60);
    }

    /** The Death Chamber: stone benches down into a pit, and on its dais the arch with the veil. */
    private void veil(int y) {
        room(10, y, 8, 29, 8, 28, STONE, STONE, STONE);
        put(30, y, ROUND_Z, AIR);
        put(30, y + 1, ROUND_Z, AIR);
        for (int tier = 1; tier <= 4; tier++) {
            int in = tier + 1;
            fill(10 + in, y - tier, 8 + in, 29 - in, y - 1, 28 - in, AIR);
            fill(10 + in, y - tier - 1, 8 + in, 29 - in, y - tier - 1, 28 - in, STONE);
            board.shell(10 + in - 1, y - tier - 1, 8 + in - 1, 29 - in + 1, y - 1, 28 - in + 1, STONE);
            for (int z = 17; z <= 19; z++) {
                put(29 - in, y - tier, z, "wb:hogwarts_dark_stone_stairs[facing=east,half=bottom]");
            }
        }
        int pit = y - 4;
        fill(17, pit, 15, 21, pit, 21, STONE);
        arch(pit + 1);
        for (int z : new int[] {15, 21}) {
            put(21, pit + 1, z, "soul_lantern[hanging=false]");
        }
        for (int x : new int[] {13, 26}) {
            for (int z : new int[] {11, 25}) {
                put(x, y + 7, z, "soul_lantern[hanging=true]");
            }
        }
    }

    /**
     * The arch on the dais: free-standing, pointed, so old that it should have fallen long ago (CANON, OotP ch. 34), and
     * in it the veil. Each course above the shoulders steps in, outside as inside.
     */
    private void arch(int foot) {
        String bricks = "stone_bricks";
        String cracked = "cracked_stone_bricks";
        for (int side : new int[] {-1, 1}) {
            String in = side < 0 ? "south" : "north";
            String out = side < 0 ? "north" : "south";
            int z = 18 + 3 * side;
            fill(19, foot, z, 19, foot + 5, z, bricks);
            put(19, foot, z, "chiseled_stone_bricks");
            put(19, foot + (side < 0 ? 3 : 1), z, cracked);
            put(19, foot + (side < 0 ? 4 : 2), z, "mossy_stone_bricks");
            put(19, foot + 6, z, "stone_brick_stairs[facing=" + in + ",half=bottom]");
            // Shoulder: the soffit begins to lean in.
            put(19, foot + 4, 18 + 2 * side, "stone_brick_stairs[facing=" + out + ",half=top]");
            put(19, foot + 5, 18 + 2 * side, side < 0 ? bricks : cracked);
            put(19, foot + 6, 18 + 2 * side, side < 0 ? cracked : bricks);
            put(19, foot + 7, 18 + 2 * side, "stone_brick_stairs[facing=" + in + ",half=bottom]");
            put(19, foot + 6, 18 + side, "stone_brick_stairs[facing=" + out + ",half=top]");
            put(19, foot + 7, 18 + side, side < 0 ? bricks : cracked);
            // The point's own courses; on the south side a stone has come away.
            put(19, foot + 8, 18 + side, side < 0 ? "stone_brick_stairs[facing=" + in + ",half=bottom]" : "stone_brick_slab[type=bottom]");
        }
        put(19, foot + 8, 18, "chiseled_stone_bricks");
        put(19, foot + 9, 18, "stone_brick_wall");
        // What fell lies where it fell.
        put(17, foot, 21, "stone_brick_slab[type=bottom]");
        String veil = "wb:death_veil[axis=z,main=";
        for (int up = 0; up <= 7; up++) {
            int half = up <= 3 ? 2 : up <= 5 ? 1 : 0;
            for (int z = 18 - half; z <= 18 + half; z++) {
                put(19, foot + up, z, veil + (up == 0 && z == 18) + "]");
            }
        }
    }

    // ---- level ten

    private static final int COURT_WEST = 36;
    private static final int COURT_EAST = 80;
    private static final int COURT_X = 58;

    /** Courtroom Ten: dark stone, torches, rising benches on three sides, and one chair with chains in the middle. */
    private void courtroom() {
        int y = floor(COURTROOM);
        room(COURT_WEST, y, 8, COURT_EAST, 10, 28, SLATE, STONE, STONE);
        for (int tier = 0; tier < 4; tier++) {
            int back = 8 + tier * 2;
            int height = 4 - tier;
            fill(COURT_WEST, y, back, COURT_EAST, y + height - 1, back + 1, SLATE);
            for (int x = COURT_WEST; x <= COURT_EAST; x++) {
                boolean aisle = x == 46 || x == 47 || x == 69 || x == 70;
                if (!aisle) {
                    put(x, y + height, back, "dark_oak_stairs[facing=north,half=bottom]");
                } else if (tier > 0) {
                    put(x, y + height, back, "wb:knockturn_slate_bricks_stairs[facing=north,half=bottom]");
                }
            }
        }
        for (int x : new int[] {46, 47, 69, 70}) {
            put(x, y, 16, "wb:knockturn_slate_bricks_stairs[facing=north,half=bottom]");
        }
        for (int tier = 0; tier < 2; tier++) {
            int height = 2 - tier;
            int west = COURT_WEST + tier * 2;
            int east = COURT_EAST - tier * 2;
            fill(west, y, 18, west + 1, y + height - 1, 27, SLATE);
            fill(east - 1, y, 18, east, y + height - 1, 27, SLATE);
            for (int z = 18; z <= 27; z++) {
                boolean aisle = z == 22 || z == 23;
                put(west, y + height, z, aisle ? tier == 0 ? AIR : "wb:knockturn_slate_bricks_stairs[facing=west,half=bottom]"
                        : "dark_oak_stairs[facing=west,half=bottom]");
                put(east, y + height, z, aisle ? tier == 0 ? AIR : "wb:knockturn_slate_bricks_stairs[facing=east,half=bottom]"
                        : "dark_oak_stairs[facing=east,half=bottom]");
            }
        }
        for (int z : new int[] {22, 23}) {
            put(COURT_WEST + 4, y, z, "wb:knockturn_slate_bricks_stairs[facing=west,half=bottom]");
            put(COURT_EAST - 4, y, z, "wb:knockturn_slate_bricks_stairs[facing=east,half=bottom]");
        }
        // The Chief Warlock's place, a step above everybody.
        fill(COURT_X - 2, y + 4, 8, COURT_X + 2, y + 4, 9, "dark_oak_planks");
        fill(COURT_X - 2, y + 5, 8, COURT_X + 2, y + 5, 8, AIR);
        for (int x = COURT_X - 2; x <= COURT_X + 2; x++) {
            put(x, y + 5, 9, "wb:refectory_table[facing=north]");
        }
        put(COURT_X - 1, y + 6, 9, "wb:scroll_pile_sealed[facing=south,count=3]");
        put(COURT_X + 1, y + 6, 9, "wb:desk_set[facing=north]");
        fill(COURT_X - 3, y + 4, 7, COURT_X + 3, y + 9, 7, GILDED);
        banner(COURT_X - 2, y + 9, 8, "purple");
        banner(COURT_X, y + 9, 8, "purple");
        banner(COURT_X + 2, y + 9, 8, "purple");
        for (int x : new int[] {38, 43, 48, 53, 63, 68, 73, 78}) {
            put(x, y + 7, 8, "wall_torch[facing=south]");
        }
        for (int z : new int[] {12, 17, 22, 27}) {
            put(COURT_WEST, y + 6, z, "wall_torch[facing=east]");
            put(COURT_EAST, y + 6, z, "wall_torch[facing=west]");
        }
        for (int x : new int[] {44, 53, 63, 72}) {
            put(x, y + 9, 21, "iron_chain[axis=y]");
            put(x, y + 8, 21, "iron_chain[axis=y]");
            put(x, y + 7, 21, "lantern[hanging=true]");
        }
        for (int x : new int[] {COURT_X - 4, COURT_X + 4, 44, 72}) {
            put(x, y + 3, 28, "wall_torch[facing=north]");
        }
        put(COURT_X, y, 20, "wb:chained_chair[facing=north]");
        spots.put("dock", new Spot(COURT_X, y, 21, 180));
        post("ministry_chief_warlock", COURT_X, y + 5, 8, 0);
        post("ministry_wizengamot", COURT_X - 5, y + 3, 11, 0);
        post("ministry_wizengamot", COURT_X + 5, y + 3, 11, 0);
        post("ministry_wizengamot", COURT_X - 8, y + 2, 13, -10);
        post("ministry_wizengamot", COURT_X + 8, y + 2, 13, 10);
        post("ministry_auror", COURT_X + 3, y, 22, 150);

        // Outside: a rough passage from the foot of the steps past the court's door to the holding cells.
        room(14, y, 34, 86, 4, 36, SLATE, STONE, SLATE);
        room(COURT_X - 1, y, 30, COURT_X + 1, 4, 33, SLATE, STONE, SLATE);
        door(COURT_X, y, 29, "north", "dark_oak_door");
        for (int x = 20; x <= 80; x += 6) {
            put(x, y + 2, 36, "wall_torch[facing=north]");
        }
        for (int x = 15; x <= 30; x += 5) {
            room(x, y, 29, x + 3, 3, 32, SLATE, STONE, SLATE);
            fill(x, y, 33, x + 3, y + 2, 33, "iron_bars");
            put(x, y, 29, "wb:refectory_bench[facing=south,run=start]");
            put(x + 1, y, 29, "wb:refectory_bench[facing=south,run=end]");
        }
    }

    // ---- the lifts

    /** The lobby on one level, and three cages open on it: they rattle between levels one and nine. */
    private void lifts(int level) {
        int y = floor(level);
        int h = level == 9 ? 5 : 6;
        String wall = level == 9 ? TILES : DARK;
        room(90, y, 11, 93, h, 27, wall, level == 9 ? TILES : "wb:ministry_checkered_marble", TILES);
        if (level == 9) {
            fill(89, y, 17, 89, y + 4, 19, AIR);
            fill(89, y - 1, 17, 89, y - 1, 19, TILES);
        } else if (level == 8) {
            fill(89, y, 14, 89, y + 5, 24, AIR);
            fill(89, y - 1, 14, 89, y - 1, 24, BLACK);
            fill(89, y + 6, 13, 89, y + 6, 25, TRIM);
            fill(89, y, 13, 89, y + 6, 13, PILLAR);
            fill(89, y, 25, 89, y + 6, 25, PILLAR);
        } else {
            fill(89, y, HALL, 89, y + 4, HALL_END, AIR);
            fill(89, y - 1, HALL, 89, y - 1, HALL_END, "wb:ministry_checkered_marble");
        }
        fill(94, y, 11, 94, y + h - 1, 27, GILDED);
        fill(94, y + 4, 11, 94, y + 4, 27, TRIM);
        for (int lift = 0; lift < LIFTS.length; lift++) {
            int z = LIFTS[lift];
            room(CAGE_X - 1, y, z - 1, CAGE_X + 1, 4, z + 1, GILDED, "wb:gilt_mosaic_floor", TRIM);
            fill(94, y, z - 1, 94, y + 3, z + 1, BARS);
            fill(94, y, z, 94, y + 2, z, AIR);
            put(CAGE_X, y + 3, z, LAMP);
            put(CAGE_X, y + 1, z - 1, "wb:lift_panel[facing=south]");
            cages.add(new Cage(level, lift, new Spot(CAGE_X, y, z, 90)));
            if (lift > 0) {
                put(93, y + 2, z - 3, "wb:ministry_gilt_plaque[facing=west]");
            }
        }
        lamp(91, y + h, 16, 1);
        lamp(91, y + h, 22, 1);
        if (level == 8) {
            post("ministry_lift_attendant", CAGE_X + 1, y, LIFTS[1] + 1, 135);
        }
    }

    /** Behind the black door on level nine, in the Department of Mysteries. */
    public static boolean inMysteries(int x, int y, int z) {
        return x < 68 && y >= floor(9) - 5 && y < floor(9) + 10;
    }

    /** Where a visitor stepping out of the lift on a level stands. */
    public static Spot landing(int level) {
        return new Spot(92, floor(level), LIFTS[1], 90);
    }
}
