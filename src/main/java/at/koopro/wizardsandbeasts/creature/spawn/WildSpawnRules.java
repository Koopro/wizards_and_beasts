package at.koopro.wizardsandbeasts.creature.spawn;

import at.koopro.wizardsandbeasts.creature.CreatureDefinition;
import at.koopro.wizardsandbeasts.creature.CreatureDefinitionRegistry;
import at.koopro.wizardsandbeasts.creature.Temperament;
import at.koopro.wizardsandbeasts.creature.rules.SpawnTime;
import at.koopro.wizardsandbeasts.creature.spawn.WildHabits.Habit;
import at.koopro.wizardsandbeasts.creature.spawn.WildHabits.Place;
import at.koopro.wizardsandbeasts.map.MapLandmarkTags;
import at.koopro.wizardsandbeasts.registry.ModDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.phys.AABB;

/**
 * Asks the world whether a beast may appear on a spot, by its {@link Habit}.
 *
 * <p>The cheap questions come first and the head count last: the game asks this many times every twenty seconds, and
 * nearly all of it ends at the rarity roll.
 */
public final class WildSpawnRules {

    /** Stored sky light from here up counts as open sky; tree crowns pass, caves do not. */
    static final int OPEN_SKY = 8;
    /** How far from a flame a fireside beast may lie. */
    private static final int FIRE_REACH = 3;
    /** Water under a deep-water beast. */
    private static final int DEPTH = 5;
    /** How far below the top of the water still counts as "near the surface". */
    private static final int TOP_LAYER = 4;

    /** Set by the dev-only probe to ask what can come at all: no rarity roll, no distance from spawn. */
    static boolean surely;

    private WildSpawnRules() {}

    /** Everything a habit asks for. The rarity roll applies to the natural draw alone. */
    public static boolean allows(Habit habit, EntityType<?> type, ServerLevelAccessor level, EntitySpawnReason reason, BlockPos pos) {
        ServerLevel world = level.getLevel();
        // Inside the suitcase the biome is borrowed plains, and what lives there is what its owner put in.
        if (world.dimension() == ModDimensions.EXTENSION_REALM) {
            return false;
        }
        if (reason == EntitySpawnReason.NATURAL && !surely
                && !habit.rarity().comes(world.getSeed(), world.getGameTime(), habit.id(), pos.getX(), pos.getZ())) {
            return false;
        }
        if (world.getDifficulty() == Difficulty.PEACEFUL && hostile(type)) {
            return false;
        }
        return farEnough(world, pos, habit.far())
                && fits(habit.place(), level, pos)
                && near(level, type, pos, habit.apart()) < habit.together();
    }

    /** Whether the spot is the kind of place, at the kind of hour. */
    public static boolean fits(Place place, ServerLevelAccessor level, BlockPos pos) {
        return switch (place) {
            case DAY -> openGround(level, pos) && SpawnTime.fits(true, level, pos);
            case NIGHT -> openGround(level, pos) && SpawnTime.fits(false, level, pos);
            case ANY -> openGround(level, pos);
            case UNDERGROUND -> solidBelow(level, pos)
                    && level.getBrightness(LightLayer.SKY, pos) == 0
                    && level.getBrightness(LightLayer.BLOCK, pos) <= SpawnTime.LIGHT_LINE;
            case STONEWORK -> isWizardingStonework(level.getBlockState(pos.below())) && SpawnTime.fits(false, level, pos);
            case FIRESIDE -> solidBelow(level, pos) && besideFire(level, pos);
            case WATER_TOP -> nearSurface(level, pos);
            case DEEP_WATER -> nearSurface(level, pos) && water(level, pos.below(DEPTH));
            case WATER_BED -> water(level, pos) && water(level, pos.above())
                    && pos.getY() == level.getHeight(Heightmap.Types.OCEAN_FLOOR, pos.getX(), pos.getZ());
        };
    }

    /** How many of {@code type} are within {@code reach} blocks. */
    public static int near(ServerLevelAccessor level, EntityType<?> type, BlockPos pos, double reach) {
        return level.getEntitiesOfClass(PathfinderMob.class, new AABB(pos).inflate(reach),
                mob -> mob.getType() == type).size();
    }

    private static boolean solidBelow(LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isSolidRender();
    }

    private static boolean openGround(LevelReader level, BlockPos pos) {
        return solidBelow(level, pos) && level.getBrightness(LightLayer.SKY, pos) >= OPEN_SKY;
    }

    private static boolean water(LevelReader level, BlockPos pos) {
        return level.getFluidState(pos).is(FluidTags.WATER);
    }

    /**
     * One layer only: water here and just above, and none over that. A beast allowed at any depth would be drawn in
     * every layer of a lake, so far more often than one on land.
     */
    private static boolean nearSurface(LevelReader level, BlockPos pos) {
        return water(level, pos) && water(level, pos.above()) && !water(level, pos.above(2))
                && pos.getY() >= level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()) - TOP_LAYER;
    }

    private static boolean besideFire(LevelReader level, BlockPos pos) {
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-FIRE_REACH, -1, -FIRE_REACH), pos.offset(FIRE_REACH, 1, FIRE_REACH))) {
            BlockState state = level.getBlockState(at);
            if (state.is(BlockTags.FIRE) || state.getFluidState().is(FluidTags.LAVA)) {
                return true;
            }
        }
        return false;
    }

    private static boolean farEnough(ServerLevel level, BlockPos pos, int far) {
        if (far <= 0 || surely) {
            return true;
        }
        LevelData.RespawnData spawn = level.getRespawnData();
        if (spawn.dimension() != level.dimension()) {
            return true;
        }
        double dx = spawn.pos().getX() - pos.getX();
        double dz = spawn.pos().getZ() - pos.getZ();
        return dx * dx + dz * dz >= (double) far * far;
    }

    private static boolean hostile(EntityType<?> type) {
        CreatureDefinition definition = CreatureDefinitionRegistry.get(BuiltInRegistries.ENTITY_TYPE.getKey(type));
        return definition != null && definition.temperament() == Temperament.HOSTILE;
    }

    /**
     * Whether a block is part of somebody's wizarding architecture.
     *
     * <p>The landmark tags are the map's: {@code MapDiscoveryRule.FromBlocks} counts these to decide that a player has
     * built Hogwarts or the Ministry. Reusing them means one answer to "is this a magical building" rather than a
     * second list that could disagree with the map about what a castle is made of.
     */
    public static boolean isWizardingStonework(BlockState state) {
        for (MapLandmarkTags.Group group : MapLandmarkTags.GROUPS) {
            if (state.is(group.tag())) {
                return true;
            }
        }
        return false;
    }
}
