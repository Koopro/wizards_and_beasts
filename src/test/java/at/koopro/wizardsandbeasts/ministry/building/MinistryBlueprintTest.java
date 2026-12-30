package at.koopro.wizardsandbeasts.ministry.building;

import at.koopro.wizardsandbeasts.ministry.building.blueprint.Board;
import at.koopro.wizardsandbeasts.ministry.building.blueprint.CourtReliefs;
import at.koopro.wizardsandbeasts.ministry.building.blueprint.MinistryBlueprint;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The Ministry as drawn, walked without a game: everybody has a place, every level can be reached, nothing leaks. */
class MinistryBlueprintTest {

    private static final Path RESOURCES = Path.of("src", "main", "resources");
    private static final Path GENERATED = Path.of("src", "generated", "resources");
    private static MinistryBlueprint ministry;
    private static Board board;

    @BeforeAll
    static void draw() {
        ministry = MinistryBlueprint.draw();
        board = ministry.board();
    }

    private static void assertFixture(String template, String id, int count) throws IOException {
        var path = RESOURCES.resolve("data/wizards_and_beasts/structure/ministry/departments/" + template + ".nbt");
        var tag = NbtIo.readCompressed(path, NbtAccounter.unlimitedHeap());
        var states = tag.getListOrEmpty("palette");
        var blocks = tag.getListOrEmpty("blocks");
        int found = 0;
        for (int i = 0; i < blocks.size(); i++) {
            var entry = blocks.getCompoundOrEmpty(i);
            var state = states.getCompoundOrEmpty(entry.getIntOr("state", -1));
            if (!state.getStringOr("Name", "").equals("wizards_and_beasts:ministry_" + id)) continue;
            var properties = state.getCompoundOrEmpty("Properties");
            assertEquals("north", properties.getStringOr("facing", ""));
            assertFalse(entry.contains("nbt"));
            found++;
        }
        assertEquals(count, found, template);
    }

    @Test
    void displayPiecesAreInTheIntendedTemplates() throws IOException {
        assertFixture("admin/decree_press", "seal_press", 2);
        assertFixture("law/evidence_vault", "evidence_case", 2);
        assertFixture("creatures/egg_nursery", "incubator", 2);
        assertFixture("cooperation/border_maps", "map_stand", 1);
        assertFixture("transport/broom_repairs", "broom_bench", 4);
        assertFixture("games/trophy_store", "trophy_display", 1);
        assertTrue(board.state(72, 28, 12).contains("ministry_wand_balance[facing=south]"));
        assertTrue(board.state(75, 28, 12).contains("wand_stand"));
    }

    @Test
    void secretaryDesksJoinAndSconcesHaveBacksAndHeadroom() {
        for (int x : new int[]{47, 53}) {
            assertTrue(board.state(x, 104, 7).contains("ministry_leaf_sconce[facing=south]"));
            assertFalse(board.air(x, 104, 6));
            assertTrue(board.air(x, 105, 7));
        }
        for (int x : new int[]{49, 50}) {
            assertTrue(board.state(x, 102, 11).contains("ministry_clerk_desk[facing=south,second=" + (x == 49) + "]"));
            assertTrue(board.air(x, 103, 11));
        }
    }

    @Test
    void prophecyShelvesFaceInwardAndLeaveTheCrossAisleOpen() {
        for (int z : new int[]{10, 14, 22, 26}) {
            for (int y = 17; y < 25; y++) {
                for (int x = 33; x <= 49; x++) {
                    if (x == 41) {
                        assertTrue(board.air(x, y, z));
                        continue;
                    }
                    String suffix = (y - 17) % 3 == 1 && x % 2 == 0 ? "_banded" : "";
                    assertEquals("wizards_and_beasts:prophecy_shelf" + suffix + "[facing="
                            + (z < 18 ? "south" : "north") + "]", board.state(x, y, z));
                }
            }
        }
        assertEquals("wizards_and_beasts:ministry_memo[facing=south]", board.state(61, 87, 13));
        assertTrue(board.state(61, 86, 13).contains("refectory_table"));
    }

    @Test
    void everyRoleStandsSomewhereAndEveryPostHasARole() throws IOException {
        Set<String> roles;
        try (Stream<Path> files = Files.list(RESOURCES.resolve("data/wizards_and_beasts/npc_roles"))) {
            roles = files.map(file -> file.getFileName().toString().replace(".json", ""))
                    .filter(id -> id.startsWith("ministry_")).collect(Collectors.toSet());
        }
        assertEquals(roles, ministry.posts().stream().map(MinistryBlueprint.Post::role).collect(Collectors.toSet()));
    }

    @Test
    void everybodyStandsOnAFloorWithRoomForTheirHead() {
        for (MinistryBlueprint.Post post : ministry.posts()) {
            assertStands(post.role(), post.at());
        }
        assertStands("arrival", ministry.spot("arrival"));
        for (int level = 1; level <= MinistryBlueprint.LEVELS; level++) {
            assertStands("landing " + level, MinistryBlueprint.landing(level));
        }
    }

    private static void assertStands(String who, MinistryBlueprint.Spot at) {
        assertTrue(board.air(at.x(), at.y(), at.z()) && board.air(at.x(), at.y() + 1, at.z()), who + " stands in "
                + board.state(at.x(), at.y(), at.z()) + " / " + board.state(at.x(), at.y() + 1, at.z()));
        String floor = board.state(at.x(), at.y() - 1, at.z());
        assertFalse(floor.isEmpty() || floor.equals("minecraft:air"), who + " stands on nothing");
    }

    @Test
    void threeLiftsStopOnNineLevelsAndNoneOnTheTenth() {
        assertEquals(3 * MinistryBlueprint.LEVELS, ministry.cages().size());
        for (int level = 1; level <= MinistryBlueprint.LEVELS; level++) {
            int here = level;
            assertEquals(3, ministry.cages().stream().filter(cage -> cage.level() == here).map(MinistryBlueprint.Cage::lift)
                    .distinct().count());
        }
        for (MinistryBlueprint.Cage cage : ministry.cages()) {
            MinistryBlueprint.Spot at = cage.at();
            assertStands("lift " + cage, at);
            assertTrue(board.state(at.x(), at.y() + 1, at.z() - 1).startsWith("wizards_and_beasts:lift_panel"), cage.toString());
        }
    }

    /** From the telephone box on foot (doors open, one step up, falls of three), with the lifts running. */
    @Test
    void everyPostAndTheAccusedsChairAreReached() {
        Set<Long> seen = new HashSet<>();
        Deque<int[]> open = new ArrayDeque<>();
        MinistryBlueprint.Spot arrival = ministry.spot("arrival");
        open.add(new int[] {arrival.x(), arrival.y(), arrival.z()});
        for (MinistryBlueprint.Cage cage : ministry.cages()) {
            if (cage.level() != 8) {
                open.add(new int[] {cage.at().x(), cage.at().y(), cage.at().z()});
            }
        }
        while (!open.isEmpty()) {
            int[] at = open.poll();
            if (!seen.add(BlockPos.asLong(at[0], at[1], at[2]))) {
                continue;
            }
            for (int[] way : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                for (int dy = 1; dy >= -3; dy--) {
                    int x = at[0] + way[0];
                    int y = at[1] + dy;
                    int z = at[2] + way[1];
                    if (walkable(x, y, z)) {
                        open.add(new int[] {x, y, z});
                        break;
                    }
                }
            }
        }
        for (MinistryBlueprint.Post post : ministry.posts()) {
            MinistryBlueprint.Spot at = post.at();
            boolean near = false;
            // Officials stand behind their desks, the Wizengamot on benches: near enough to speak to is what counts.
            for (int dx = -4; dx <= 4 && !near; dx++) {
                for (int dy = -4; dy <= 2 && !near; dy++) {
                    for (int dz = -5; dz <= 5 && !near; dz++) {
                        near = seen.contains(BlockPos.asLong(at.x() + dx, at.y() + dy, at.z() + dz));
                    }
                }
            }
            assertTrue(near, post + " cannot be reached");
        }
        MinistryBlueprint.Spot dock = ministry.spot("dock");
        assertTrue(seen.contains(BlockPos.asLong(dock.x(), dock.y(), dock.z())), "the courtroom cannot be reached");
    }

    private static boolean walkable(int x, int y, int z) {
        return passable(x, y, z) && passable(x, y + 1, z) && !passable(x, y - 1, z) && !board.state(x, y - 1, z).isEmpty();
    }

    private static boolean passable(int x, int y, int z) {
        String state = board.state(x, y, z);
        return state.equals("minecraft:air") || state.contains("_door[") || state.contains("torch") || state.contains("plaque")
                || state.contains("banner") || state.contains("lift_panel");
    }

    /** The veil fills the whole opening of its arch: beside it and above it is veil or stone, and one block draws it. */
    @Test
    void theVeilHangsInItsArchWithoutAGap() {
        int mains = 0;
        int blocks = 0;
        int top = 0;
        int foot = Integer.MAX_VALUE;
        for (int x = 0; x < Board.WIDTH; x++) {
            for (int y = 0; y < Board.HEIGHT; y++) {
                for (int z = 0; z < Board.DEPTH; z++) {
                    if (!board.state(x, y, z).contains("death_veil")) {
                        continue;
                    }
                    blocks++;
                    mains += board.state(x, y, z).contains("main=true") ? 1 : 0;
                    top = Math.max(top, y);
                    foot = Math.min(foot, y);
                    for (int[] d : new int[][] {{0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}}) {
                        String beside = board.state(x, y + d[1], z + d[2]);
                        assertTrue(beside.contains("death_veil") || beside.contains("stone"),
                                beside + " beside the veil at " + x + " " + y + " " + z);
                    }
                    for (int side : new int[] {-1, 1}) {
                        assertTrue(board.air(x + side, y, z), "something hangs before the veil at " + x + " " + y + " " + z);
                    }
                }
            }
        }
        assertEquals(1, mains);
        assertEquals(8, top - foot + 1);
        assertTrue(blocks > 20, "a slit of " + blocks);
    }

    /** No air touches the void: whoever walks inside cannot walk out. */
    @Test
    void theHullIsClosed() {
        for (int x = 0; x < Board.WIDTH; x++) {
            for (int y = 0; y < Board.HEIGHT; y++) {
                for (int z = 0; z < Board.DEPTH; z++) {
                    if (board.air(x, y, z)) {
                        for (int[] d : new int[][] {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}}) {
                            assertFalse(board.at(x + d[0], y + d[1], z + d[2]) == Board.UNTOUCHED,
                                    "a hole beside " + x + " " + y + " " + z);
                        }
                    }
                }
            }
        }
    }

    @Test
    void fountainCourtFramesAnUnbrokenLevelRoute() {
        assertEquals(new MinistryBlueprint.Spot(9, 27, 19, -90), ministry.spot("arrival"));
        assertEquals(new MinistryBlueprint.Hearth(17, 27, 4, "south"), ministry.hearths().getFirst());
        for (int x = 8; x <= 96; x++) {
            for (int z = 17; z <= 21; z++) {
                if (x >= 94 && z != 19) continue;
                assertTrue(board.air(x, 27, z) && board.air(x, 28, z), x + "," + z);
                assertFalse(board.air(x, 26, z) || board.state(x, 26, z).isEmpty());
            }
        }
        for (int x : new int[]{27, 57}) {
            assertTrue(board.air(x, 42, 19));
            assertFalse(board.air(x, 43, 19));
            for (int z : new int[]{6, 32}) {
                assertTrue(board.state(x, 34, z).endsWith("ministry_jade_glaze"));
            }
        }
        assertTrue(board.air(42, 51, 19));
        assertFalse(board.air(42, 52, 19));
        for (int centre : new int[]{11, 27}) {
            assertTrue(board.state(42, 27, centre + 4).contains("water"));
            assertTrue(board.state(42, 27, centre + 5).contains("gilded"));
            assertTrue(board.state(42, 29, centre).contains("ministry_relief"));
        }
    }

    /** Every jet of the fountain ends over the water, and nobody walks through a golden figure. */
    @Test
    void theFountainsJetsMeetTheWaterAndItsFiguresAreSolid() {
        assertEquals(6, CourtReliefs.SPLASHES.size());
        for (CourtReliefs.Splash splash : CourtReliefs.SPLASHES) {
            boolean found = false;
            for (int x = 38; x <= 46; x++) {
                for (int y = 28; y <= 40; y++) {
                    for (int z = 5; z <= 33; z++) {
                        if (board.state(x, y, z).equals("wizards_and_beasts:ministry_relief[part=" + splash.part() + "]")) {
                            found = true;
                            String under = board.state((int) Math.floor(x + splash.x()), (int) Math.floor(y + splash.y()),
                                    (int) Math.floor(z + splash.z()));
                            assertTrue(under.contains("water"), splash + " falls on " + under);
                        }
                    }
                }
            }
            assertTrue(found, splash + " has no part");
        }
        for (int[] at : new int[][] {{42, 12}, {41, 9}, {42, 28}, {40, 29}, {40, 25}}) {
            assertTrue(board.state(at[0], 29, at[1]).equals("minecraft:barrier")
                    || board.state(at[0], 29, at[1]).contains("ministry_relief"), "a hollow figure at " + at[0] + " " + at[1]);
        }
    }

    @Test
    void everySeedMixesTheTwoReservationsAndKeepsTallRoomsBehindTheShortFloors() {
        for (long seed = 0; seed < 24; seed++) {
            assertFalse(DepartmentWings.gallery(seed, 1));
            assertTrue(DepartmentWings.gallery(seed, 2));
            for (int floor = 1; floor <= 7; floor++) {
                int y = MinistryBlueprint.floor(floor) - 1;
                var tall = new net.minecraft.world.level.levelgen.structure.BoundingBox(38,y,55,60,y+13,81);
                assertEquals(floor % 2 == 1, DepartmentWings.reserved(tall, floor));
                assertFalse(DepartmentWings.reserved(new net.minecraft.world.level.levelgen.structure.BoundingBox(
                        38,y,54,60,y+13,81),floor));
            }
        }
    }

    @Test
    void allDepartmentTemplatesHavePortsAndRoomsUseTheReviewedEnvelopes() throws IOException {
        var root = RESOURCES.resolve("data/wizards_and_beasts/structure/ministry/departments");
        var roomIds = new HashSet<String>();
        var sizes = new HashSet<String>();
        int tall = 0;
        try (Stream<Path> files = Files.walk(root)) {
            for (var file : files.filter(p -> p.toString().endsWith(".nbt")).toList()) {
                var tag = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
                var blocks = tag.getListOrEmpty("blocks");
                var size = tag.getListOrEmpty("size");
                int width = size.getIntOr(0, -1), height = size.getIntOr(1, -1), depth = size.getIntOr(2, -1);
                assertEquals(width * height * depth, blocks.size(), file.toString());
                var ports = new HashSet<String>();
                for (int i = 0; i < blocks.size(); i++) {
                    var nbt = blocks.getCompoundOrEmpty(i).getCompoundOrEmpty("nbt");
                    if (nbt.getStringOr("id", "").equals("minecraft:jigsaw")) {
                        var name = nbt.getStringOr("name", "");
                        ports.add(name);
                        if (!name.contains("/room/")) continue;
                        assertEquals("wizards_and_beasts:ministry/room/" +
                                file.getFileName().toString().replace(".nbt", ""), name);
                        assertTrue(roomIds.add(name));
                        assertEquals("minecraft:air", nbt.getStringOr("final_state", ""));
                        assertEquals(1, width % 2);
                        sizes.add(size.toString());
                        if (height > 8) tall++;
                    }
                }
                assertFalse(ports.isEmpty());
                if (ports.stream().anyMatch(port -> port.contains("/room/"))) assertEquals(1, ports.size());
            }
        }
        assertEquals(21, roomIds.size());
        assertEquals(17, sizes.size());
        assertEquals(4, tall);
    }

    @Test
    void previousLayoutKeepsItsOwnBoundary() {
        for (int level = 1; level <= 7; level++) {
            int y = MinistryBlueprint.floor(level);
            for (int x : new int[]{25, 49, 73}) {
                assertTrue(DepartmentWings.legacySocket(new BlockPos(x, y, 34)));
                assertFalse(DepartmentWings.legacySocket(new BlockPos(x + 10, y, 34)));
                assertFalse(DepartmentWings.legacySocket(new BlockPos(x, y, 40)));
            }
        }
        assertFalse(DepartmentWings.legacySocket(new BlockPos(25, 27, 34)));
    }

    @Test
    void preflightAlsoRefusesAnOccupiedFarCornerWithoutLayoutMetadata() {
        var obstruction = new BlockPos(49, 67, 81);
        assertEquals(obstruction, MinistryBuilding.firstOccupied(obstruction::equals));
        assertEquals(null, MinistryBuilding.firstOccupied(pos -> false));
    }

    @Test
    void twelveFiresBurnInTheAtrium() {
        assertEquals(12, ministry.hearths().size());
        for (MinistryBlueprint.Hearth hearth : ministry.hearths()) {
            assertTrue(board.state(hearth.x(), hearth.y(), hearth.z()).startsWith("wizards_and_beasts:floo_grate"));
        }
    }

    /** The ceilings of the Department of Mysteries end below the Atrium's floor. */
    @Test
    void nothingFromBelowShowsInTheAtriumsFloor() {
        int floor = MinistryBlueprint.floor(8) - 1;
        for (int x = 8; x <= 88; x++) {
            for (int z = 5; z <= 33; z++) {
                String state = board.state(x, floor, z);
                assertTrue(state.startsWith("wizards_and_beasts:"), state + " at " + x + " " + floor + " " + z);
            }
        }
    }

    /** The mod's own blocks named in the drawing have a block state file. */
    @Test
    void theModsBlocksExist() {
        for (String state : board.palette()) {
            if (state.startsWith("wizards_and_beasts:")) {
                String id = state.substring("wizards_and_beasts:".length()).replaceAll("\\[.*", "");
                String file = "assets/wizards_and_beasts/blockstates/" + id + ".json";
                assertTrue(Files.exists(RESOURCES.resolve(file)) || Files.exists(GENERATED.resolve(file)), id);
            }
        }
    }

    @Test
    void theStreetCornerHasItsTelephoneBoxWhereTheMinistryLooksForIt() throws IOException {
        CompoundTag corner = NbtIo.readCompressed(RESOURCES.resolve(
                "data/wizards_and_beasts/structure/ministry/telephone_box.nbt"), NbtAccounter.unlimitedHeap());
        ListTag palette = corner.getListOrEmpty("palette");
        ListTag blocks = corner.getListOrEmpty("blocks");
        BlockPos want = MinistryBuildingEvents.BOX;
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag block = blocks.getCompoundOrEmpty(i);
            ListTag pos = block.getListOrEmpty("pos");
            if (pos.getIntOr(0, -1) == want.getX() && pos.getIntOr(1, -1) == want.getY() && pos.getIntOr(2, -1) == want.getZ()) {
                CompoundTag state = palette.getCompoundOrEmpty(block.getIntOr("state", 0));
                assertEquals("wizards_and_beasts:telephone_box", state.getStringOr("Name", ""));
                assertEquals("south", state.getCompoundOrEmpty("Properties").getStringOr("facing", ""));
                assertEquals("lower", state.getCompoundOrEmpty("Properties").getStringOr("half", ""));
                return;
            }
        }
        throw new AssertionError("nothing stands at " + want);
    }
}
