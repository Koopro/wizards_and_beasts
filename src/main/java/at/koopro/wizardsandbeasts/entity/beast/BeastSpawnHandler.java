package at.koopro.wizardsandbeasts.entity.beast;

import at.koopro.wizardsandbeasts.Config;
import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.chamber.ChamberBasilisk;
import at.koopro.wizardsandbeasts.creature.AlphaRoster;
import at.koopro.wizardsandbeasts.creature.rules.SpawnConditionNotes;
import at.koopro.wizardsandbeasts.creature.rules.SpawnTime;
import at.koopro.wizardsandbeasts.creature.spawn.WildHabits;
import at.koopro.wizardsandbeasts.creature.spawn.WildHabits.Habit;
import at.koopro.wizardsandbeasts.creature.spawn.WildSpawnRules;
import at.koopro.wizardsandbeasts.entity.inferius.InferiusEntity;
import at.koopro.wizardsandbeasts.heritage.werewolf.WerewolfRules;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.registry.ModCreatures;
import at.koopro.wizardsandbeasts.registry.ModEntities;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;

/**
 * Gives every beast its spawn placement. Which biomes a beast lives in, with what weight and in what group, is data
 * ({@code neoforge:add_spawns} under {@code data/wizards_and_beasts/neoforge/biome_modifier/}); the place, the hour and
 * the rarity come from {@link WildHabits}. All beasts are gated behind {@link Module#CREATURES} and the
 * {@code creatureNaturalSpawns} setting.
 */
public final class BeastSpawnHandler {

    /** Block light an Inferius still lies in, and how many may be within 32 blocks. */
    private static final int INFERI_LIGHT = 3;
    private static final int INFERI_TOGETHER = 6;

    private BeastSpawnHandler() {}

    public static void registerSpawnPlacements(RegisterSpawnPlacementsEvent event) {
        for (Habit habit : WildHabits.all()) {
            place(event, BuiltInRegistries.ENTITY_TYPE.getValue(
                    Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, habit.id())), habit);
        }
        placeBasilisk(event);
        placeInferi(event);
    }

    private static <T extends Entity> void place(RegisterSpawnPlacementsEvent event, EntityType<T> type, Habit habit) {
        boolean inWater = habit.place().inWater();
        // A werewolf is a person on any other night.
        boolean fullMoonOnly = "werewolf".equals(habit.id());
        event.register(type,
                inWater ? SpawnPlacementTypes.IN_WATER : SpawnPlacementTypes.ON_GROUND,
                inWater ? Heightmap.Types.OCEAN_FLOOR : Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (entityType, level, reason, pos, random) -> ModuleManager.isEnabled(Module.CREATURES)
                        && spawnsNaturally(entityType)
                        && (!fullMoonOnly || WerewolfRules.fullMoonNight(level.getLevel()))
                        && WildSpawnRules.allows(habit, entityType, level, reason, pos),
                RegisterSpawnPlacementsEvent.Operation.OR);
        // What the predicate tests, written down beside it: a lambda cannot be read back (Creature Lab).
        SpawnConditionNotes.note(habit.id(), "module_creatures", "roster_setting");
        SpawnConditionNotes.note(habit.id(), habit.place().conditions().toArray(String[]::new));
        if (fullMoonOnly) {
            SpawnConditionNotes.note(habit.id(), "full_moon");
        }
        SpawnConditionNotes.note(habit.id(), habit.rarity().condition(), "room_for_its_kind");
        if (habit.far() > 0) {
            SpawnConditionNotes.note(habit.id(), "far_from_spawn");
        }
    }

    /**
     * The basilisk has no biome spawn and the Chamber structure ships no spawn override: it wakes from the Chamber heart
     * ({@code ChamberHeartBlockEntity}) or the breeding ritual. This rule is the guard for any structure override a
     * datapack adds, so such an override can still wake only one per Chamber.
     */
    private static void placeBasilisk(RegisterSpawnPlacementsEvent event) {
        var basilisk = ModCreatures.ENTITIES.get("basilisk");
        event.register(basilisk.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (entityType, level, reason, pos, random) -> ModuleManager.isEnabled(Module.CREATURES)
                        && spawnsNaturally(entityType)
                        && level.getBlockState(pos.below()).isSolidRender()
                        && SpawnTime.fits(false, level, pos)
                        && ChamberBasilisk.mayWake(level.getLevel(), pos, ChamberBasilisk.ofType(basilisk.get())),
                RegisterSpawnPlacementsEvent.Operation.OR);
        SpawnConditionNotes.note("basilisk", "module_creatures", "roster_setting", "solid_ground", "light_night", "chamber_basilisk");
    }

    /**
     * Inferi lie in black water underground, as they did in Voldemort's cave: no sky, hardly any light, and never more
     * than a handful together. Every other one is somebody who died (InferiusRising).
     */
    private static void placeInferi(RegisterSpawnPlacementsEvent event) {
        event.register(ModEntities.INFERIUS.get(), SpawnPlacementTypes.IN_WATER, Heightmap.Types.OCEAN_FLOOR,
                (entityType, level, reason, pos, random) -> ModuleManager.isEnabled(Module.CREATURES)
                        && spawnsNaturally(entityType)
                        && level.getDifficulty() != Difficulty.PEACEFUL
                        && (reason != EntitySpawnReason.NATURAL || WildHabits.Rarity.UNCOMMON.comes(level.getLevel().getSeed(),
                                level.getLevel().getGameTime(), "inferius", pos.getX(), pos.getZ()))
                        && level.getFluidState(pos).is(FluidTags.WATER)
                        && level.getFluidState(pos.above()).is(FluidTags.WATER)
                        && level.getBrightness(LightLayer.SKY, pos) == 0
                        && level.getBrightness(LightLayer.BLOCK, pos) <= INFERI_LIGHT
                        && level.getEntitiesOfClass(InferiusEntity.class, new AABB(pos).inflate(32)).size() < INFERI_TOGETHER,
                RegisterSpawnPlacementsEvent.Operation.OR);
        SpawnConditionNotes.note("inferius", "module_creatures", "roster_setting", "in_deep_water", "inferi_in_the_dark",
                WildHabits.Rarity.UNCOMMON.condition());
    }

    /**
     * The roster gate: whether this creature is allowed to appear on its own under the current
     * {@code creatureNaturalSpawns} setting.
     *
     * <p>Read here rather than at registration time because the placement predicate is what runs per
     * spawn attempt; deciding at registration would freeze the answer for the session and make the
     * config need a restart. It is a cheap set lookup either way.
     */
    public static boolean spawnsNaturally(EntityType<?> entityType) {
        return switch (Config.creatureNaturalSpawns) {
            case NONE -> false;
            case ALL -> true;
            case ALPHA_ONLY -> AlphaRoster.mayNaturallySpawnInAlphaSlice(entityType);
        };
    }
}
