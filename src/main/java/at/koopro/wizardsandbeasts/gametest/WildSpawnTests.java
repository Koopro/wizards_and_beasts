package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.creature.spawn.WildCategory;
import at.koopro.wizardsandbeasts.creature.spawn.WildHabits;
import at.koopro.wizardsandbeasts.creature.spawn.WildHabits.Habit;
import at.koopro.wizardsandbeasts.creature.spawn.WildHabits.Place;
import at.koopro.wizardsandbeasts.creature.spawn.WildSpawnRules;
import at.koopro.wizardsandbeasts.entity.beast.MooncalfEntity;
import at.koopro.wizardsandbeasts.entity.creature.GenericBeastEntity;
import at.koopro.wizardsandbeasts.registry.ModCreatures;
import at.koopro.wizardsandbeasts.registry.ModDimensions;
import at.koopro.wizardsandbeasts.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.EventHooks;

import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.check;

/** Beasts turning up on their own: their spawn budget, their biomes, the places they accept and how long they stay. */
public final class WildSpawnTests {

    private static final int Y = 2;

    private WildSpawnTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.add("wild_beasts_have_a_budget_of_their_own",
                "wild spawns: every wild beast is in the mod's own category and has a placement that suits its place",
                WildSpawnTests::ownBudget);
        tests.add("wild_every_beast_has_a_biome",
                "wild spawns: every habit reaches at least one loaded biome, and no beast is left in the animals' list",
                WildSpawnTests::biomes);
        tests.add("wild_beasts_linger_and_companions_stay",
                "wild spawns: a beast nearby is not deleted within a minute, and an owned one never is",
                WildSpawnTests::staying);
        tests.addAlone("wild_a_place_must_suit",
                "wild spawns: open ground, water surface, water bed and fireside are told apart",
                WildSpawnTests::places);
        tests.addAlone("wild_no_crowds",
                "wild spawns: a place with enough of a kind takes no more, and the suitcase takes none at all",
                WildSpawnTests::crowds);
        tests.addAlone("wild_every_land_beast_passes_the_last_check",
                "wild spawns: with room and solid ground, the game's last check lets every land beast in",
                WildSpawnTests::lastCheck);
    }

    private static EntityType<?> type(String id) {
        return BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.fromNamespaceAndPath("wizards_and_beasts", id));
    }

    private static void ownBudget(GameTestHelper helper) {
        Set<String> wrong = new TreeSet<>();
        for (Habit habit : WildHabits.all()) {
            EntityType<?> type = type(habit.id());
            boolean inWater = SpawnPlacements.getPlacementType(type) == SpawnPlacementTypes.IN_WATER;
            if (type.getCategory() != WildCategory.WILD || !SpawnPlacements.hasPlacement(type)
                    || inWater != habit.place().inWater()) {
                wrong.add(habit.id() + " " + type.getCategory() + (inWater ? " in water" : ""));
            }
        }
        check(helper, wrong.isEmpty(), () -> "wrong category or placement: " + wrong);
        check(helper, WildCategory.WILD.getMaxInstancesPerChunk() == 10 && WildCategory.WILD.isPersistent()
                        && WildCategory.WILD.isFriendly(), () -> "the wild category lost its numbers");
        check(helper, type("inferius").getCategory() == MobCategory.MONSTER, () -> "the Inferius is a monster, not an animal");
        helper.succeed();
    }

    private static void biomes(GameTestHelper helper) {
        Set<EntityType<?>> wild = new HashSet<>();
        Set<String> misplaced = new TreeSet<>();
        helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME).listElements().forEach(biome -> {
            var settings = biome.value().getMobSettings();
            settings.getMobs(WildCategory.WILD).unwrap().forEach(entry -> wild.add(entry.value().type()));
            settings.getMobs(MobCategory.CREATURE).unwrap().forEach(entry -> {
                Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(entry.value().type());
                if (ModCreatures.ROSTER.contains(id.getPath()) && "wizards_and_beasts".equals(id.getNamespace())) {
                    misplaced.add(id.getPath() + " in " + biome.key().identifier());
                }
            });
        });
        Set<String> homeless = new TreeSet<>();
        for (Habit habit : WildHabits.all()) {
            if (!wild.contains(type(habit.id()))) {
                homeless.add(habit.id());
            }
        }
        check(helper, homeless.isEmpty(), () -> "no biome holds " + homeless);
        check(helper, misplaced.isEmpty(), () -> "still among the animals: " + misplaced);
        helper.succeed();
    }

    private static void staying(GameTestHelper helper) {
        MooncalfEntity calf = helper.spawn(ModEntities.MOONCALF.get(), new BlockPos(1, Y, 1));
        calf.setNoAi(true);
        calf.setNoActionTime(1200);
        check(helper, !calf.removeWhenFarAway(60 * 60), () -> "a beast 60 blocks off was let go after a minute");
        calf.setNoActionTime(6001);
        check(helper, calf.removeWhenFarAway(60 * 60), () -> "a beast nobody came near for five minutes stayed for good");
        calf.setNoActionTime(0);
        check(helper, calf.removeWhenFarAway(130 * 130), () -> "a beast out of range was kept");
        check(helper, !calf.requiresCustomPersistence(), () -> "a wild beast counts as somebody's");
        calf.bondState().setOwner(UUID.randomUUID());
        check(helper, calf.requiresCustomPersistence(), () -> "an owned beast would use up the wild beasts' budget");
        calf.discard();
        helper.succeed();
    }

    private static void places(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        WizardTestSupport.forceChunks(helper, new BlockPos(-1, Y - 1, -1), new BlockPos(15, Y + 5, 8));
        WizardTestSupport.openTheSky(helper, new BlockPos(-1, Y, -1), new BlockPos(15, Y, 8));
        for (int x = 0; x <= 14; x++) {
            for (int z = 0; z <= 4; z++) {
                helper.setBlock(new BlockPos(x, Y - 1, z), Blocks.STONE);
            }
        }
        // a glass tank, four of water deep
        for (int x = 8; x <= 12; x++) {
            for (int z = 0; z <= 4; z++) {
                boolean wall = x == 8 || x == 12 || z == 0 || z == 4;
                for (int y = Y; y < Y + 4; y++) {
                    helper.setBlock(new BlockPos(x, y, z), wall ? Blocks.GLASS : Blocks.WATER);
                }
            }
        }
        BlockPos ground = helper.absolutePos(new BlockPos(2, Y, 2));
        BlockPos farGround = helper.absolutePos(new BlockPos(6, Y, 2));
        BlockPos bed = helper.absolutePos(new BlockPos(10, Y, 2));
        BlockPos middle = bed.above();
        BlockPos top = bed.above(2);
        whenTheSkyIsOpen(helper, () -> {
            check(helper, WildSpawnRules.fits(Place.ANY, level, ground), () -> "open ground was refused");
            check(helper, !WildSpawnRules.fits(Place.UNDERGROUND, level, ground), () -> "open ground passed for a cave");
            check(helper, !WildSpawnRules.fits(Place.STONEWORK, level, ground), () -> "bare stone passed for a castle");
            check(helper, !(WildSpawnRules.fits(Place.DAY, level, ground) && WildSpawnRules.fits(Place.NIGHT, level, ground)),
                    () -> "a day place and a night place at once");
            check(helper, !WildSpawnRules.fits(Place.FIRESIDE, level, farGround), () -> "a fireside without a fire");
            check(helper, WildSpawnRules.fits(Place.WATER_BED, level, bed) && !WildSpawnRules.fits(Place.WATER_BED, level, middle),
                    () -> "the bed of the water is not told from the middle");
            check(helper, WildSpawnRules.fits(Place.WATER_TOP, level, top) && !WildSpawnRules.fits(Place.WATER_TOP, level, middle)
                    && !WildSpawnRules.fits(Place.WATER_TOP, level, bed), () -> "the top layer of the water is not one layer");
            check(helper, !WildSpawnRules.fits(Place.DEEP_WATER, level, top), () -> "four blocks of water passed for the deep");
            check(helper, !WildSpawnRules.fits(Place.ANY, level, top), () -> "water passed for ground");

            // The last check the game makes: a body in water used to be refused, so no water beast ever came.
            GenericBeastEntity plimpy = ModCreatures.ENTITIES.get("plimpy").get().create(level, EntitySpawnReason.NATURAL);
            check(helper, plimpy != null, () -> "no plimpy");
            plimpy.snapTo(top.getX() + 0.5, top.getY(), top.getZ() + 0.5, 0, 0);
            check(helper, plimpy.checkSpawnObstruction(level), () -> "a water beast was refused for being in the water");
            GenericBeastEntity toad = ModCreatures.ENTITIES.get("toad").get().create(level, EntitySpawnReason.NATURAL);
            check(helper, toad != null, () -> "no toad");
            toad.snapTo(top.getX() + 0.5, top.getY(), top.getZ() + 0.5, 0, 0);
            check(helper, !toad.checkSpawnObstruction(level), () -> "a land beast may appear inside water");

            helper.setBlock(new BlockPos(3, Y, 3), Blocks.FIRE);
            check(helper, WildSpawnRules.fits(Place.FIRESIDE, level, ground), () -> "a flame beside it was not seen");
            helper.setBlock(new BlockPos(3, Y, 3), Blocks.AIR);
        }, ground, farGround, top.above(2));
    }

    private static void crowds(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        WizardTestSupport.forceChunks(helper, new BlockPos(-1, Y - 1, -1), new BlockPos(15, Y + 5, 8));
        WizardTestSupport.openTheSky(helper, new BlockPos(-1, Y, -1), new BlockPos(15, Y, 8));
        for (int x = 0; x <= 6; x++) {
            for (int z = 0; z <= 6; z++) {
                helper.setBlock(new BlockPos(x, Y - 1, z), Blocks.STONE);
            }
        }
        Habit toads = WildHabits.of("toad").orElseThrow();
        EntityType<?> type = type("toad");
        BlockPos pos = helper.absolutePos(new BlockPos(3, Y, 3));
        whenTheSkyIsOpen(helper, () -> {
            check(helper, WildSpawnRules.allows(toads, type, level, EntitySpawnReason.SPAWNER, pos), () -> "a first toad was refused");
            for (int i = 0; i < toads.together(); i++) {
                helper.spawn(ModCreatures.ENTITIES.get("toad").get(), new BlockPos(1 + i, Y, 1)).setNoAi(true);
            }
            check(helper, !WildSpawnRules.allows(toads, type, level, EntitySpawnReason.SPAWNER, pos),
                    () -> "there is room for more toads than the table says");
            ServerLevel suitcase = level.getServer().getLevel(ModDimensions.EXTENSION_REALM);
            check(helper, suitcase == null || !WildSpawnRules.allows(toads, type, suitcase, EntitySpawnReason.SPAWNER, pos),
                    () -> "a wild beast may appear inside a suitcase");
        }, pos);
    }

    /** Runs {@code then} and succeeds, once the light engine, on its own thread, has let the sky down to each of {@code at}. */
    private static void whenTheSkyIsOpen(GameTestHelper helper, Runnable then, BlockPos... at) {
        helper.startSequence()
                .thenWaitUntil(WizardTestSupport.inRealTime(() -> {
                    for (BlockPos pos : at) {
                        check(helper, helper.getLevel().canSeeSky(pos), () -> "setup: no open sky over " + pos.toShortString());
                    }
                }))
                .thenExecute(then)
                .thenSucceed();
    }

    /** What the game itself asks after the habit has said yes. The mobs are only asked, never added to the level. */
    private static void lastCheck(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        WizardTestSupport.forceChunks(helper, new BlockPos(-1, Y - 1, -1), new BlockPos(15, Y + 10, 15));
        for (int x = 0; x <= 14; x++) {
            for (int z = 0; z <= 14; z++) {
                helper.setBlock(new BlockPos(x, Y - 1, z), Blocks.STONE);
                for (int y = Y; y <= Y + 9; y++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                }
            }
        }
        BlockPos pos = helper.absolutePos(new BlockPos(7, Y, 7));
        double x = pos.getX() + 0.5;
        double z = pos.getZ() + 0.5;
        helper.runAfterDelay(20, () -> {
            Set<String> problems = new TreeSet<>();
            for (Habit habit : WildHabits.all()) {
                if (habit.place().inWater()) {
                    continue;
                }
                EntityType<?> type = type(habit.id());
                if (!SpawnPlacements.isSpawnPositionOk(type, level, pos)) {
                    problems.add(habit.id() + ": position");
                }
                if (!level.noCollision(type.getSpawnAABB(x, pos.getY(), z))) {
                    problems.add(habit.id() + ": collision");
                }
                if (!(type.create(level, EntitySpawnReason.NATURAL) instanceof Mob mob)) {
                    problems.add(habit.id() + ": not a mob");
                    continue;
                }
                mob.snapTo(x, pos.getY(), z, 0, 0);
                if (!EventHooks.checkSpawnPosition(mob, level, EntitySpawnReason.NATURAL)) {
                    problems.add(habit.id() + ": last check");
                }
            }
            check(helper, problems.isEmpty(), () -> "refused: " + problems);
            helper.succeed();
        });
    }
}
