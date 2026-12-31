package at.koopro.wizardsandbeasts.entity;

import at.koopro.wizardsandbeasts.creature.bond.BondableBeast;
import at.koopro.wizardsandbeasts.creature.profile.CreatureActivity;
import at.koopro.wizardsandbeasts.creature.profile.HasActivity;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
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
 * Handles the AnimatableInstanceCache boilerplate, how long a wild beast stays, and what it is visibly doing
 * ({@link CreatureActivity}): written by the ecology goal on the server, read by the movement controller on the client.
 */
public abstract class GeoEntityBase extends PathfinderMob implements GeoEntity, HasActivity {

    /** How long a wild beast stays about once nobody is near it, in ticks: five minutes. */
    private static final int LINGER_TICKS = 6000;

    /** What it is visibly doing. One synced byte, sent only when it changes; not saved. */
    private static final EntityDataAccessor<Byte> DATA_ACTIVITY =
            SynchedEntityData.defineId(GeoEntityBase.class, EntityDataSerializers.BYTE);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    protected GeoEntityBase(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ACTIVITY, CreatureActivity.IDLE.id());
    }

    @Override
    public CreatureActivity activity() {
        return CreatureActivity.byId(entityData.get(DATA_ACTIVITY));
    }

    @Override
    public void setActivity(CreatureActivity activity) {
        entityData.set(DATA_ACTIVITY, activity.id());
    }

    /**
     * Whether it has a fighting goal of its own below its ecology. If so the ecology hands a fight over (it names the
     * target and stands aside) instead of biting for it.
     */
    public boolean fightsForItself() {
        return false;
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
