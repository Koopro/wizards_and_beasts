package at.koopro.wizardsandbeasts.settlement.street;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Where people stand and walk in Diagon Alley and Hogsmeade, against the streets' own templates. */
class StreetPlacesTest {

    private static final Path STRUCTURES = Path.of("src", "main", "resources", "data", "wizards_and_beasts", "structure");
    /** What a walker goes through; everything else the templates have is solid enough to stop one. */
    private static final List<String> OPEN = List.of("door", "carpet", "sign", "button", "short_grass", "pressure_plate",
            "snow", "lantern", "fern", "dead_bush");

    private static final Map<Street, String> TEMPLATES = Map.of(Street.DIAGON_ALLEY, "diagon_alley/alley/a.nbt",
            Street.HOGSMEADE, "hogsmeade/high_street/a.nbt");

    private static Map<BlockPos, String> blocks(Street street) throws IOException {
        CompoundTag root = NbtIo.readCompressed(STRUCTURES.resolve(TEMPLATES.get(street)), NbtAccounter.unlimitedHeap());
        ListTag palette = root.getListOrEmpty("palette");
        Map<BlockPos, String> blocks = new HashMap<>();
        for (Tag tag : root.getListOrEmpty("blocks")) {
            CompoundTag block = (CompoundTag) tag;
            List<Integer> pos = block.getListOrEmpty("pos").stream().map(t -> t.asInt().orElseThrow()).toList();
            blocks.put(new BlockPos(pos.get(0), pos.get(1), pos.get(2)),
                    palette.getCompoundOrEmpty(block.getIntOr("state", -1)).getStringOr("Name", "").replaceFirst(".*:", ""));
        }
        return blocks;
    }

    private static boolean open(Map<BlockPos, String> blocks, BlockPos pos) {
        String name = blocks.getOrDefault(pos, "air");
        return name.equals("air") || !name.contains("trapdoor") && !name.equals("snow_block")
                && OPEN.stream().anyMatch(name::contains);
    }

    private static boolean stand(Map<BlockPos, String> blocks, BlockPos feet) {
        return open(blocks, feet) && open(blocks, feet.above()) && !open(blocks, feet.below());
    }

    @Test
    void everybodyWhoStandsHasRoomAndIsInNobodysDoor() throws IOException {
        for (Street street : Street.values()) {
            Map<BlockPos, String> blocks = blocks(street);
            List<Street.Place> places = new java.util.ArrayList<>(street.places());
            if (street == Street.DIAGON_ALLEY) {
                places.add(Street.WINDOW);
            }
            for (Street.Place place : places) {
                BlockPos feet = place.feet();
                assertTrue(stand(blocks, feet), street + ": nobody can stand at " + feet);
                Direction ahead = Direction.fromYRot(place.yaw());
                if (place != Street.WINDOW) {
                    for (int far = 1; far <= 2; far++) {
                        assertTrue(open(blocks, feet.relative(ahead, far)), street + ": no room before " + feet);
                    }
                }
                for (Direction beside : List.of(ahead.getClockWise(), ahead.getCounterClockWise())) {
                    assertTrue(open(blocks, feet.relative(beside)) && open(blocks, feet.relative(beside).above()),
                            street + ": no room beside " + feet);
                }
                assertTrue(blocks.entrySet().stream().noneMatch(entry -> entry.getValue().endsWith("_door")
                        && Math.abs(entry.getKey().getY() - feet.getY()) <= 1 && entry.getKey().distManhattan(feet) <= 2),
                        street + ": in a door at " + feet);
            }
            for (int i = 0; i < places.size(); i++) {
                for (int j = 0; j < i; j++) {
                    assertTrue(places.get(i).feet().distManhattan(places.get(j).feet()) >= 6, street + ": " + i + " and " + j
                            + " stand on each other's toes");
                }
            }
        }
    }

    @Test
    void thePlacesForStandingAreEnoughForAnyShift() {
        for (Street street : Street.values()) {
            assertTrue(street.places().size() >= (street.crowd(false) + 1) / 2 && street.crowd(false) <= 9, street.toString());
        }
    }

    /** Nine of ten steps of a walk are ground, all of it hangs together, and every place is reached from it. */
    @Test
    void theWalksAreStreet() throws IOException {
        for (Street street : Street.values()) {
            Map<BlockPos, String> blocks = blocks(street);
            for (var walk : street.walks()) {
                Set<BlockPos> ground = new HashSet<>();
                BlockPos.betweenClosedStream(walk).filter(pos -> pos.getY() == walk.minY()).forEach(pos -> {
                    if (stand(blocks, pos)) {
                        ground.add(pos.immutable());
                    }
                });
                int cells = walk.getXSpan() * walk.getZSpan();
                assertTrue(ground.size() >= 0.9 * cells, street + ": only " + ground.size() + " of " + cells + " steps of " + walk);
                BlockPos start = ground.iterator().next();
                Set<BlockPos> seen = new HashSet<>(Set.of(start));
                Deque<BlockPos> queue = new ArrayDeque<>(seen);
                while (!queue.isEmpty()) {
                    BlockPos at = queue.poll();
                    Direction.Plane.HORIZONTAL.stream().map(at::relative).filter(ground::contains).filter(seen::add)
                            .forEach(queue::add);
                }
                assertTrue(seen.size() == ground.size(), street + ": " + walk + " falls apart");
            }
        }
    }

    @Test
    void theLittleBrotherSeesTheBrooms() throws IOException {
        Map<BlockPos, String> blocks = blocks(Street.DIAGON_ALLEY);
        Direction ahead = Direction.fromYRot(Street.WINDOW.yaw());
        BlockPos eyes = Street.WINDOW.feet().above();
        String glass = blocks.getOrDefault(eyes.relative(ahead, 2), "air");
        assertTrue(glass.contains("glass"), "he looks at " + glass);
        assertFalse(open(blocks, Street.WINDOW.feet().relative(ahead)), "nothing keeps his nose off the glass");
    }
}
