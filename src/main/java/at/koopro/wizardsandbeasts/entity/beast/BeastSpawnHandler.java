package at.koopro.wizardsandbeasts.entity.beast;

import at.koopro.wizardsandbeasts.Config;
import at.koopro.wizardsandbeasts.creature.AlphaRoster;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.registry.ModEntities;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Surface spawn placement for the wizarding beasts. Actual biome inclusion (weight,
 * pack size, which biomes) is data-driven via {@code neoforge:add_spawns} biome
 * modifiers under {@code data/wizards_and_beasts/neoforge/biome_modifier/}.
 *
 * <p>Placement here only governs <em>where on a column</em> a chosen spawn may land
 * and a light/solidity gate. All beasts are gated behind {@link Module#CREATURES}.
 */
public final class BeastSpawnHandler {

    /** Block light an Inferius still lies in, and how many may be within 32 blocks. */
    private static final int INFERI_LIGHT = 3;
    private static final int INFERI_TOGETHER = 6;

    private BeastSpawnHandler() {}

    public static void registerSpawnPlacements(RegisterSpawnPlacementsEvent event) {
        // Daytime surface dwellers.
        daySpawn(event, ModEntities.BOWTRUCKLE);
        daySpawn(event, ModEntities.CORNISH_PIXIE);
        daySpawn(event, ModEntities.AUGUREY);
        daySpawn(event, ModEntities.PHOENIX);
        daySpawn(event, ModEntities.STREELER);
        daySpawn(event, ModEntities.RUNESPOOR);
        // Nocturnal / dim dwellers.
        nightSpawn(event, ModEntities.MOONCALF);
        nightSpawn(event, ModEntities.THESTRAL);
        nightSpawn(event, ModEntities.HIDEBEHIND);

        // Phase 3 additions (generic CreatureDefinition pipeline).
        daySpawn(event, at.koopro.wizardsandbeasts.registry.ModCreatures.ENTITIES.get("golden_snidget"));
        daySpawn(event, at.koopro.wizardsandbeasts.registry.ModCreatures.ENTITIES.get("granian"));
        daySpawn(event, at.koopro.wizardsandbeasts.registry.ModCreatures.ENTITIES.get("yeti"));
        // Water creatures are placed in the water, not on the bank: both were registered as ground spawns, so a
        // river serpent and a sea-floor lobalug could only ever appear on dry land (Beast Renaissance D18).
        waterSpawn(event, at.koopro.wizardsandbeasts.registry.ModCreatures.ENTITIES.get("horned_serpent"));
        waterSpawn(event, at.koopro.wizardsandbeasts.registry.ModCreatures.ENTITIES.get("lobalug"));
        nightSpawn(event, at.koopro.wizardsandbeasts.registry.ModCreatures.ENTITIES.get("ghoul"));
        nightSpawn(event, at.koopro.wizardsandbeasts.registry.ModCreatures.ENTITIES.get("pukwudgie"));
        nightSpawn(event, at.koopro.wizardsandbeasts.registry.ModCreatures.ENTITIES.get("rougarou"));
        // A Matagot haunts wizarding buildings -- the Ministry's are the ones canon names -- rather
        // than woodland. It was spawning across every forest on the map, which is the one habitat the
        // lore rules out. It now wants wrought stone underfoot: the landmark block tags the map's own
        // discovery rules already use to decide that a player has built Hogwarts or the Ministry.
        //
        // Checked on the block below the spawn position, which the placement predicate already reads,
        // so this costs one tag lookup and no scan. "Standing on the castle's flagstones" is also the
        // more evocative reading of the rule than "somewhere within N blocks of them".
        registerAt(event, at.koopro.wizardsandbeasts.registry.ModCreatures.ENTITIES.get("matagot"), false,
                (level, pos) -> isWizardingStonework(level.getBlockState(pos.below())));
        at.koopro.wizardsandbeasts.creature.rules.SpawnConditionNotes.note("matagot", "wizarding_stonework");
        nightSpawn(event, at.koopro.wizardsandbeasts.registry.ModCreatures.ENTITIES.get("bundimun"));

        // Wand-core sources. Two of the three cores had no wild source at all, which left the
        // Wandmaker's Bench unusable even once it became craftable: only phoenix feathers dropped.
        daySpawn(event, at.koopro.wizardsandbeasts.registry.ModCreatures.ENTITIES.get("unicorn"));
        daySpawn(event, at.koopro.wizardsandbeasts.registry.ModCreatures.ENTITIES.get("common_welsh_green"));

        // The Demiguise keeps to deep jungle and dark forest, alone: the only wild source of its hair now that the hair
        // is shed and given rather than taken from a body. (The Niffler's placement is NifflerSpawnHandler's; its
        // badlands spawn lives in data/.../biome_modifier/spawn_niffler.json.)
        daySpawn(event, at.koopro.wizardsandbeasts.registry.ModCreatures.ENTITIES.get("demiguise"));
        // Two shipped alpha creatures that never appeared on their own: a Hippogriff herd on high meadows and windswept
        // hills (a herd is what its ecology is about), and the rare Occamy in jungle and bamboo, its canon range.
        daySpawn(event, at.koopro.wizardsandbeasts.registry.ModCreatures.ENTITIES.get("hippogriff"));
        daySpawn(event, at.koopro.wizardsandbeasts.registry.ModCreatures.ENTITIES.get("occamy"));
        // The basilisk has no biome spawn and the Chamber structure ships no spawn override: it wakes from the
        // Chamber heart (ChamberHeartBlockEntity) or the breeding ritual. This rule stays as the guard for any
        // structure override a datapack adds, so such an override can still wake only one per Chamber.
        var basilisk = at.koopro.wizardsandbeasts.registry.ModCreatures.ENTITIES.get("basilisk");
        registerAt(event, basilisk, false, (level, pos) -> at.koopro.wizardsandbeasts.chamber.ChamberBasilisk.mayWake(
                level.getLevel(), pos, at.koopro.wizardsandbeasts.chamber.ChamberBasilisk.ofType(basilisk.get())));
        at.koopro.wizardsandbeasts.creature.rules.SpawnConditionNotes.note("basilisk", "chamber_basilisk");
        // Acromantulas keep to the dark forest, in the dark. A spawn arrives in ones and twos (a rating-5 creature
        // may not arrive in bigger groups — CreatureEcologyDataTest) and each newcomer joins the colony it finds
        // (AcromantulaEntity#joinOrFoundColony), so a colony grows over time — to COLONY_CAP within 48 blocks.
        registerAt(event, at.koopro.wizardsandbeasts.registry.ModCreatures.ENTITIES.get("acromantula"), false,
                (level, pos) -> level.getEntitiesOfClass(at.koopro.wizardsandbeasts.entity.creature.AcromantulaEntity.class,
                        new net.minecraft.world.phys.AABB(pos).inflate(48)).size()
                        < at.koopro.wizardsandbeasts.entity.creature.AcromantulaEntity.COLONY_CAP);
        at.koopro.wizardsandbeasts.creature.rules.SpawnConditionNotes.note("acromantula", "colony_cap");
        // The Kelpie waits in rivers, one to a stretch of water: in the water, not on the bank (it comes out to
        // lure), and never within 48 blocks of another.
        var kelpie = at.koopro.wizardsandbeasts.registry.ModCreatures.ENTITIES.get("kelpie");
        event.register(kelpie.get(), SpawnPlacementTypes.IN_WATER, Heightmap.Types.OCEAN_FLOOR,
                (entityType, level, reason, pos, random) -> ModuleManager.isEnabled(Module.CREATURES)
                        && spawnsNaturally(entityType)
                        && level.getFluidState(pos).is(net.minecraft.tags.FluidTags.WATER)
                        && level.getFluidState(pos.above()).is(net.minecraft.tags.FluidTags.WATER)
                        && level.getEntitiesOfClass(at.koopro.wizardsandbeasts.entity.creature.KelpieEntity.class,
                                new net.minecraft.world.phys.AABB(pos).inflate(48)).isEmpty(),
                RegisterSpawnPlacementsEvent.Operation.OR);
        at.koopro.wizardsandbeasts.creature.rules.SpawnConditionNotes.note("kelpie", "module_creatures", "roster_setting", "in_deep_water", "kelpie_alone");
        // Inferi lie in black water underground, as they did in Voldemort's cave: no sky, hardly any light, and never more
        // than a handful together. Every other one is somebody who died (InferiusRising).
        var inferius = ModEntities.INFERIUS;
        event.register(inferius.get(), SpawnPlacementTypes.IN_WATER, Heightmap.Types.OCEAN_FLOOR,
                (entityType, level, reason, pos, random) -> ModuleManager.isEnabled(Module.CREATURES)
                        && spawnsNaturally(entityType)
                        && level.getDifficulty() != net.minecraft.world.Difficulty.PEACEFUL
                        && level.getFluidState(pos).is(net.minecraft.tags.FluidTags.WATER)
                        && level.getFluidState(pos.above()).is(net.minecraft.tags.FluidTags.WATER)
                        && level.getBrightness(net.minecraft.world.level.LightLayer.SKY, pos) == 0
                        && level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, pos) <= INFERI_LIGHT
                        && level.getEntitiesOfClass(at.koopro.wizardsandbeasts.entity.inferius.InferiusEntity.class,
                                new net.minecraft.world.phys.AABB(pos).inflate(32)).size() < INFERI_TOGETHER,
                RegisterSpawnPlacementsEvent.Operation.OR);
        at.koopro.wizardsandbeasts.creature.rules.SpawnConditionNotes.note("inferius", "module_creatures", "roster_setting", "in_deep_water", "inferi_in_the_dark");
        // Hogwarts' own. The three-headed dog keeps to bare heights and is very rare; the squid has deep water to itself;
        // house-elves and Peeves belong to wizarding buildings, so like the Matagot they want such stone underfoot.
        nightSpawn(event, at.koopro.wizardsandbeasts.registry.ModCreatures.ENTITIES.get("three_headed_dog"));
        var squid = at.koopro.wizardsandbeasts.registry.ModCreatures.ENTITIES.get("giant_squid");
        event.register(squid.get(), SpawnPlacementTypes.IN_WATER, Heightmap.Types.OCEAN_FLOOR,
                (entityType, level, reason, pos, random) -> ModuleManager.isEnabled(Module.CREATURES)
                        && spawnsNaturally(entityType)
                        && level.getFluidState(pos).is(net.minecraft.tags.FluidTags.WATER)
                        && level.getFluidState(pos.above(4)).is(net.minecraft.tags.FluidTags.WATER)
                        && ofType(level, squid.get(), pos, 96) == 0,
                RegisterSpawnPlacementsEvent.Operation.OR);
        at.koopro.wizardsandbeasts.creature.rules.SpawnConditionNotes.note("giant_squid", "module_creatures", "roster_setting", "alone_in_its_water");
        var elf = at.koopro.wizardsandbeasts.registry.ModCreatures.ENTITIES.get("household_elf");
        registerAt(event, elf, false, (level, pos) -> isWizardingStonework(level.getBlockState(pos.below()))
                && ofType(level, elf.get(), pos, 48) < 3);
        at.koopro.wizardsandbeasts.creature.rules.SpawnConditionNotes.note("household_elf", "wizarding_stonework", "few_elves");
        var peeves = at.koopro.wizardsandbeasts.registry.ModCreatures.ENTITIES.get("peeves");
        registerAt(event, peeves, false, (level, pos) -> isWizardingStonework(level.getBlockState(pos.below()))
                && ofType(level, peeves.get(), pos, 128) == 0);
        at.koopro.wizardsandbeasts.creature.rules.SpawnConditionNotes.note("peeves", "wizarding_stonework", "one_to_a_castle");
        // A werewolf is a person on any other night. It is only ever out under a full moon.
        register(event, at.koopro.wizardsandbeasts.registry.ModCreatures.ENTITIES.get("werewolf"), false,
                level -> at.koopro.wizardsandbeasts.heritage.werewolf.WerewolfRules.fullMoonNight(level.getLevel()));
        at.koopro.wizardsandbeasts.creature.rules.SpawnConditionNotes.note("werewolf", "full_moon");
    }

    /** How many of {@code type} are within {@code reach} blocks. */
    private static int ofType(net.minecraft.world.level.ServerLevelAccessor level, EntityType<?> type,
                              net.minecraft.core.BlockPos pos, double reach) {
        return level.getEntitiesOfClass(PathfinderMob.class, new net.minecraft.world.phys.AABB(pos).inflate(reach),
                mob -> mob.getType() == type).size();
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

    private static void daySpawn(RegisterSpawnPlacementsEvent event,
                                 DeferredHolder<EntityType<?>, ? extends EntityType<? extends PathfinderMob>> holder) {
        register(event, holder, true);
    }

    private static void nightSpawn(RegisterSpawnPlacementsEvent event,
                                   DeferredHolder<EntityType<?>, ? extends EntityType<? extends PathfinderMob>> holder) {
        register(event, holder, false);
    }

    private static void register(RegisterSpawnPlacementsEvent event,
                                 DeferredHolder<EntityType<?>, ? extends EntityType<? extends PathfinderMob>> holder,
                                 boolean daytime) {
        register(event, holder, daytime, level -> true);
    }

    private static void register(RegisterSpawnPlacementsEvent event,
                                 DeferredHolder<EntityType<?>, ? extends EntityType<? extends PathfinderMob>> holder,
                                 boolean daytime,
                                 java.util.function.Predicate<net.minecraft.world.level.ServerLevelAccessor> when) {
        registerAt(event, holder, daytime, (level, pos) -> when.test(level));
    }

    /**
     * Whether a block is part of somebody's wizarding architecture.
     *
     * <p>The five landmark tags are the map's: {@code MapDiscoveryRule.FromBlocks} counts these to
     * decide that a player has built Hogwarts or the Ministry, because this mod generates neither.
     * Reusing them here means one answer to "is this a magical building" rather than a second list
     * that could disagree with the map about what a castle is made of.
     */
    private static boolean isWizardingStonework(net.minecraft.world.level.block.state.BlockState state) {
        for (at.koopro.wizardsandbeasts.map.MapLandmarkTags.Group group
                : at.koopro.wizardsandbeasts.map.MapLandmarkTags.GROUPS) {
            if (state.is(group.tag())) {
                return true;
            }
        }
        return false;
    }

    /** As {@link #register}, for conditions that need the candidate position and not only the level. */
    private static void registerAt(RegisterSpawnPlacementsEvent event,
                                   DeferredHolder<EntityType<?>, ? extends EntityType<? extends PathfinderMob>> holder,
                                   boolean daytime,
                                   java.util.function.BiPredicate<
                                           net.minecraft.world.level.ServerLevelAccessor,
                                           net.minecraft.core.BlockPos> when) {
        // What the predicate below tests, written down beside it: a lambda cannot be read back (Creature Lab).
        at.koopro.wizardsandbeasts.creature.rules.SpawnConditionNotes.note(holder.getId().getPath(), "module_creatures", "roster_setting", "solid_ground",
                daytime ? "light_day" : "light_night");
        event.register(
                holder.get(),
                SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (entityType, level, spawnReason, pos, random) -> {
                    if (!ModuleManager.isEnabled(Module.CREATURES)) {
                        return false;
                    }
                    if (!spawnsNaturally(entityType) || !when.test(level, pos)) {
                        return false;
                    }
                    if (!level.getBlockState(pos.below()).isSolidRender()) {
                        return false;
                    }
                    return at.koopro.wizardsandbeasts.creature.rules.SpawnTime.fits(daytime, level, pos);
                },
                RegisterSpawnPlacementsEvent.Operation.OR);
    }

    /** A creature that lives in water: placed in water with water above it, by the roster gate, at any hour. */
    private static void waterSpawn(RegisterSpawnPlacementsEvent event,
                                   DeferredHolder<EntityType<?>, ? extends EntityType<? extends PathfinderMob>> holder) {
        at.koopro.wizardsandbeasts.creature.rules.SpawnConditionNotes.note(holder.getId().getPath(),
                "module_creatures", "roster_setting", "in_deep_water");
        event.register(holder.get(), SpawnPlacementTypes.IN_WATER, Heightmap.Types.OCEAN_FLOOR,
                (entityType, level, reason, pos, random) -> ModuleManager.isEnabled(Module.CREATURES)
                        && spawnsNaturally(entityType)
                        && level.getFluidState(pos).is(net.minecraft.tags.FluidTags.WATER)
                        && level.getFluidState(pos.above()).is(net.minecraft.tags.FluidTags.WATER),
                RegisterSpawnPlacementsEvent.Operation.OR);
    }
}
