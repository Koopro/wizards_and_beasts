package at.koopro.wizardsandbeasts.entity.wizard;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * Knockturn Alley's warlock for the length of one wager ({@code knockturn.WagerDuels}). He fights one person: nobody else
 * is a target, and nobody else can hurt him. His spells never finish that one, and beaten he gives up instead of dying.
 * Never saved: with the duel gone, so is he.
 */
@NullMarked
public class WagerWarlockEntity extends DuellingWizardEntity {

    /** The spells leave this much health: one more after that and the duel is lost ({@code WagerDuels.BEATEN}). */
    private static final float SPARED_HEALTH = 3.0f;
    /** Hard difficulty multiplies a mob's magic by this much after the spell has been tempered. */
    private static final float HARD_DIFFICULTY = 1.5f;

    private @Nullable UUID opponent;
    private boolean yielded;
    private boolean fouled;

    public WagerWarlockEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.xpReward = 0;
    }

    @Override
    public WizardNpcType.Side side() {
        return WizardNpcType.Side.DUELLIST;
    }

    /** Names the one person he fights. */
    public void takeOn(UUID opponent) {
        this.opponent = opponent;
        setPersistenceRequired();
    }

    public boolean yielded() {
        return yielded;
    }

    public boolean fouled() {
        return fouled;
    }

    /** An Unforgivable Curse reached him: the wager is off, however it left him. */
    public void foul() {
        fouled = true;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return target.getUUID().equals(opponent) && !yielded && super.canAttack(target);
    }

    /** The lane is three blocks wide; a step out of it through the air would end on somebody's roof. */
    @Override
    public boolean apparates() {
        return false;
    }

    @Override
    public float temper(LivingEntity victim, float damage) {
        return !victim.getUUID().equals(opponent) ? 0.0f : Math.max(0.0f, Math.min(damage,
                (victim.getHealth() + victim.getAbsorptionAmount() - SPARED_HEALTH) / HARD_DIFFICULTY));
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && (yielded || source.getEntity() == null || !source.getEntity().getUUID().equals(opponent))) {
            return false;
        }
        return super.hurtServer(level, source, amount);
    }

    @Override
    public void die(DamageSource source) {
        if (!level().isClientSide() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            setHealth(1.0f);
            yielded = true;
            setTarget(null);
            return;
        }
        super.die(source);
    }
}
