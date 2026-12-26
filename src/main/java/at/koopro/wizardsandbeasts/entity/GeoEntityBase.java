package at.koopro.wizardsandbeasts.entity;

import at.koopro.wizardsandbeasts.creature.bond.BondableBeast;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Base class for GeckoLib-animated PathfinderMob entities.
 * Handles the AnimatableInstanceCache boilerplate, and how long a wild beast stays.
 */
public abstract class GeoEntityBase extends PathfinderMob implements GeoEntity {

    /** How long a wild beast stays about once nobody is near it, in ticks: five minutes. */
    private static final int LINGER_TICKS = 6000;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    protected GeoEntityBase(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    /**
     * A wild beast out of reach is let go, but not in a hurry. By the default rule anything more than 32 blocks away
     * was gone in about a minute, which is a player walking round one hill; now it takes five minutes, or real distance.
     */
    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayerSqr) {
        double reach = getType().getCategory().getDespawnDistance();
        return distanceToClosestPlayerSqr > reach * reach || getNoActionTime() > LINGER_TICKS;
    }

    /** Somebody's companion is not wildlife: it never leaves, and it does not use up the wild beasts' spawn budget. */
    @Override
    public boolean requiresCustomPersistence() {
        return super.requiresCustomPersistence() || (this instanceof BondableBeast beast && beast.bondOwner() != null);
    }

    /**
     * The game refuses to spawn a mob whose body touches water unless the mob says otherwise, so every river and sea
     * beast was turned away at the last check, however well its place suited it.
     */
    @Override
    public boolean checkSpawnObstruction(LevelReader level) {
        return SpawnPlacements.getPlacementType(getType()) == SpawnPlacementTypes.IN_WATER
                ? level.isUnobstructed(this) : super.checkSpawnObstruction(level);
    }
}
