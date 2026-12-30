package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.azkaban.structure.AzkabanStructures;
import at.koopro.wizardsandbeasts.azkaban.structure.OnePerWorldPlacement;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.module.ModuleState;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureCheck;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.storage.DerivedLevelData;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.check;

public final class OnePerWorldLocateTests {
    private static final ResourceKey<Structure> BOX = ResourceKey.create(Registries.STRUCTURE,
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "telephone_box"));

    private OnePerWorldLocateTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.addAlone("one_per_world_locate_commands",
                "locate finds the same telephone and Azkaban starts beyond 100 chunks without referencing them",
                helper -> run(helper, OnePerWorldLocateTests::commands));
        tests.addAlone("one_per_world_locate_disabled_azkaban",
                "locate cannot create an Azkaban start while the module is disabled",
                helper -> run(helper, OnePerWorldLocateTests::disabledAzkaban));
        tests.addAlone("one_per_world_locate_maps",
                "mixed map searches reference only their winner and skip previously returned starts",
                helper -> run(helper, OnePerWorldLocateTests::maps));
    }

    private static void run(GameTestHelper helper, java.util.function.BiConsumer<GameTestHelper, LocateLevel> test) {
        var server = helper.getLevel().getServer();
        WizardTestSupport.atEnd(helper, WizardTestSupport.leaseModule(Module.AZKABAN));
        var stem = server.registryAccess().lookupOrThrow(Registries.WORLD_PRESET)
                .getOrThrow(WorldPresets.NORMAL).value().overworld().orElseThrow();
        try (LocateLevel level = new LocateLevel(server, stem)) {
            test.accept(helper, level);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        helper.succeed();
    }

    private static void commands(GameTestHelper helper, LocateLevel level) {
        var registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        var origin = new BlockPos(8192, 64, 8192);
        for (var key : List.of(BOX, AzkabanStructures.AZKABAN_FORTRESS_KEY)) {
            var structure = registry.getOrThrow(key);
            var expected = level.target(structure);
            level.enabled = false;
            check(helper, level.locate(HolderSet.direct(structure), origin, false) == null,
                    () -> "disabled structures returned " + key);
            level.enabled = true;
            var server = level.getServer();
            var messages = new ArrayList<String>();
            var source = server.createCommandSourceStack().withLevel(level).withPosition(Vec3.atLowerCornerOf(origin))
                    .withSource(WizardTestSupport.recordingSource(messages));
            String command = "locate structure " + key.identifier();
            server.getCommands().performPrefixedCommand(source, command);
            check(helper, messages.stream().anyMatch(line -> line.contains(expected.getX() + ", ~, " + expected.getZ())),
                    () -> command + " expected " + expected + ", got " + messages);
            var start = level.start(expected, structure);
            int reads = level.reads;
            var repeated = level.locate(HolderSet.direct(structure), origin, false);
            check(helper, Pair.of(expected, structure).equals(repeated) && level.reads == reads,
                    () -> "cached locate reloaded a chunk or returned " + repeated);
            check(helper, start.isValid() && start.getReferences() == 0 && level.count(structure) == 1,
                    () -> "locate consumed or duplicated " + key);
        }
    }

    private static void disabledAzkaban(GameTestHelper helper, LocateLevel level) {
        var prison = level.registryAccess().lookupOrThrow(Registries.STRUCTURE)
                .getOrThrow(AzkabanStructures.AZKABAN_FORTRESS_KEY);
        var was = ModuleManager.state(Module.AZKABAN);
        ModuleManager.overrideCached(Module.AZKABAN, ModuleState.DISABLED);
        try {
            check(helper, level.locate(HolderSet.direct(prison), BlockPos.ZERO, false) == null && level.reads == 0,
                    () -> "locate generated a disabled Azkaban");
        } finally {
            ModuleManager.overrideCached(Module.AZKABAN, was);
        }
    }

    private static void maps(GameTestHelper helper, LocateLevel level) {
        var registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        var box = registry.getOrThrow(BOX);
        var prison = registry.getOrThrow(AzkabanStructures.AZKABAN_FORTRESS_KEY);
        var phone = level.target(box);
        var fortress = level.target(prison);
        var portals = registry.getOrThrow(StructureTags.RUINED_PORTAL);
        var vanilla = level.locate(portals, phone, false);
        check(helper, vanilla != null && !vanilla.getFirst().equals(phone), () -> "missing distinct vanilla portal");
        var portal = level.start(vanilla.getFirst(), vanilla.getSecond());
        var mixed = HolderSet.direct(vanilla.getSecond(), prison, box);
        var first = level.locate(mixed, phone, true);
        check(helper, Pair.of(phone, box).equals(first) && level.start(phone, box).getReferences() == 1
                        && portal.getReferences() == 0,
                () -> "the telephone did not win alone: " + first);
        var second = level.locate(mixed, vanilla.getFirst(), true);
        check(helper, vanilla.equals(second) && portal.getReferences() == 1,
                () -> "the vanilla portal did not win alone: " + second);
        var both = HolderSet.direct(box, prison);
        var third = level.locate(both, phone, true);
        check(helper, Pair.of(fortress, prison).equals(third) && level.start(fortress, prison).getReferences() == 1,
                () -> "a known telephone hid Azkaban: " + third);
        check(helper, level.locate(both, phone, true) == null
                        && first.equals(level.locate(both, phone, false))
                        && level.count(box) == 1 && level.count(prison) == 1,
                () -> "map references were reused, hid a command result or duplicated a start");
    }

    /**
     * GameTestServer is flat with structure generation off. Use the normal preset and run the structure-start
     * step in memory, leaving the server's world options, chunks and reference counts untouched.
     */
    private static final class LocateLevel extends ServerLevel {
        private final Map<ChunkPos, ChunkAccess> chunks = new HashMap<>();
        private final StructureCheck presence;
        private final StructureManager manager;
        private final StructureManager disabled;
        private boolean enabled = true;
        private int reads;

        LocateLevel(MinecraftServer server, LevelStem stem) {
            super(server, server.executor, server.storageSource,
                    new DerivedLevelData(server.getWorldData(), server.getWorldData().overworldData()),
                    ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID,
                            "locate_test")), stem, false, BiomeManager.obfuscateSeed(server.overworld().getSeed()),
                    List.of(), false, server.overworld().getRandomSequences());
            presence = new StructureCheck(getChunkSource().chunkScanner(), registryAccess(), getStructureManager(),
                    dimension(), stem.generator(), getChunkSource().randomState(), this, stem.generator().getBiomeSource(),
                    getSeed(), server.getFixerUpper());
            var options = server.getWorldData().worldGenOptions();
            manager = new StructureManager(this, options.withStructures(true), presence);
            disabled = new StructureManager(this, options.withStructures(false), presence);
        }

        @Override
        public StructureManager structureManager() {
            return enabled ? manager : disabled;
        }

        @Override
        public ChunkAccess getChunk(int x, int z, ChunkStatus status, boolean create) {
            if (status != ChunkStatus.STRUCTURE_STARTS) {
                return super.getChunk(x, z, status, create);
            }
            reads++;
            return chunks.computeIfAbsent(new ChunkPos(x, z), pos -> {
                var chunk = new ProtoChunk(pos, UpgradeData.EMPTY, this, palettedContainerFactory(), null);
                getChunkSource().getGenerator().createStructures(registryAccess(), getChunkSource().getGeneratorState(),
                        manager, chunk, getStructureManager(), dimension());
                presence.onStructureLoad(pos, chunk.getAllStarts());
                return chunk;
            });
        }

        Pair<BlockPos, Holder<Structure>> locate(HolderSet<Structure> structures, BlockPos origin, boolean skipKnown) {
            return getChunkSource().getGenerator().findNearestMapStructure(this, structures, origin, 4, skipKnown);
        }

        BlockPos target(Holder<Structure> structure) {
            var state = getChunkSource().getGeneratorState();
            var placement = (OnePerWorldPlacement) state.getPlacementsForStructure(structure).getFirst();
            return placement.getLocatePos(placement.target(state));
        }

        StructureStart start(BlockPos pos, Holder<Structure> structure) {
            return chunks.get(new ChunkPos(pos)).getStartForStructure(structure.value());
        }

        long count(Holder<Structure> structure) {
            return chunks.values().stream().filter(c -> c.getStartForStructure(structure.value()) != null).count();
        }
    }
}
