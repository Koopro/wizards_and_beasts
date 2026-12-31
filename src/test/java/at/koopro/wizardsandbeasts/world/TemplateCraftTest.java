package at.koopro.wizardsandbeasts.world;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every structure template reads as built by hand: no lantern or chain hangs from nothing or stands on nothing, and
 * fences, bars and panes side by side are joined. A template is placed with its saved states, so a gap saved is a gap
 * seen. The showcase halls are a developer's display and are left out.
 */
class TemplateCraftTest {

    private static final Path STRUCTURES =
            Path.of("src", "main", "resources", "data", "wizards_and_beasts", "structure");
    private static final List<String> AIR = List.of("air", "cave_air", "structure_void", "jigsaw", "light");

    private record Cell(int x, int y, int z) {
        Cell plus(int dx, int dy, int dz) {
            return new Cell(x + dx, y + dy, z + dz);
        }
    }

    private record Block(String name, Map<String, String> state) {
        boolean is(String key, String value) {
            return value.equals(state.get(key));
        }

        boolean joins() {
            return name.endsWith("_fence") || name.endsWith("_pane") || name.endsWith("_bars");
        }
    }

    @Test
    void nothingHangsFromAirAndRunsAreJoined() throws IOException {
        List<String> faults = new ArrayList<>();
        int templates = 0;
        try (Stream<Path> files = Files.walk(STRUCTURES)) {
            for (Path file : files.filter(f -> f.toString().endsWith(".nbt")).sorted().toList()) {
                String id = STRUCTURES.relativize(file).toString().replace('\\', '/');
                if (!id.startsWith("showcase/")) {
                    templates++;
                    check(id, read(file), faults);
                }
            }
        }
        assertTrue(templates > 50, "only " + templates + " templates found");
        assertEquals(List.of(), faults);
    }

    private static void check(String id, Map<Cell, Block> blocks, List<String> faults) {
        blocks.forEach((cell, block) -> {
            boolean lantern = block.name.endsWith("lantern") && block.state.containsKey("hanging");
            if (lantern && empty(blocks, cell.plus(0, block.is("hanging", "true") ? 1 : -1, 0))) {
                faults.add(id + ": " + block.name + " holds on to nothing at " + cell);
            }
            if (block.name.endsWith("chain") && block.is("axis", "y") && empty(blocks, cell.plus(0, 1, 0))) {
                faults.add(id + ": a chain hangs from nothing at " + cell);
            }
            if (block.joins()) {
                gap(id, blocks, cell, block, "east", 1, 0, faults);
                gap(id, blocks, cell, block, "south", 0, 1, faults);
            }
        });
    }

    private static void gap(String id, Map<Cell, Block> blocks, Cell cell, Block block, String side, int dx, int dz,
                            List<String> faults) {
        Block next = blocks.get(cell.plus(dx, 0, dz));
        String back = side.equals("east") ? "west" : "north";
        if (next != null && next.joins() && next.name.endsWith("_fence") == block.name.endsWith("_fence")
                && !(block.is(side, "true") && next.is(back, "true"))) {
            faults.add(id + ": " + block.name + " is not joined to the " + side + " at " + cell);
        }
    }

    /** Outside the template's own box is not known, so it does not count as empty. */
    private static boolean empty(Map<Cell, Block> blocks, Cell cell) {
        Block block = blocks.get(cell);
        return block != null && AIR.contains(block.name);
    }

    private static Map<Cell, Block> read(Path file) throws IOException {
        CompoundTag root = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
        List<Block> palette = new ArrayList<>();
        for (Tag tag : root.getListOrEmpty("palette")) {
            CompoundTag state = (CompoundTag) tag;
            Map<String, String> properties = new HashMap<>();
            CompoundTag saved = state.getCompoundOrEmpty("Properties");
            saved.keySet().forEach(key -> properties.put(key, saved.getStringOr(key, "")));
            palette.add(new Block(state.getStringOr("Name", "").replaceFirst("^[^:]*:", ""), properties));
        }
        Map<Cell, Block> blocks = new HashMap<>();
        for (Tag tag : root.getListOrEmpty("blocks")) {
            CompoundTag block = (CompoundTag) tag;
            ListTag pos = block.getListOrEmpty("pos");
            blocks.put(new Cell(pos.getIntOr(0, 0), pos.getIntOr(1, 0), pos.getIntOr(2, 0)),
                    palette.get(block.getIntOr("state", 0)));
        }
        return blocks;
    }
}
