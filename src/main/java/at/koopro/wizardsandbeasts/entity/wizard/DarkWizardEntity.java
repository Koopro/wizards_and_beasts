package at.koopro.wizardsandbeasts.entity.wizard;

import at.koopro.wizardsandbeasts.entity.inferius.InferiusEntity;
import at.koopro.wizardsandbeasts.entity.inferius.InferiusRising;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.registry.ModEntities;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * A Death Eater or another Dark wizard. They go for Aurors and for any wizard who is not one of their own; somebody
 * as deep in the Dark Arts as they are ({@link InferiusRising#isDarkWizard}) is left in peace until they strike first.
 *
 * <p>They have no spawn of their own in the world: the Auror Office's posted cases bring them
 * ({@code MinistryCasework}), sometimes with an escort that Disapparates once its leader is gone.
 */
@NullMarked
public class DarkWizardEntity extends DuellingWizardEntity implements Enemy {

    private static final int INFERI_RAISED = 2;
    /** Hurt below this share of health, a corpse-caller raises the dead. */
    private static final float INFERI_AT = 0.8f;

    private @Nullable UUID leader;
    private boolean calledInferi;

    public DarkWizardEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    @Override
    public WizardNpcType.Side side() {
        return WizardNpcType.Side.DARK;
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, AurorEntity.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Player.class, true,
                (player, level) -> !(player instanceof ServerPlayer wizard) || !InferiusRising.isDarkWizard(wizard)));
    }

    /** Stands with this leader, and leaves when they are gone. */
    public void follow(UUID leader) {
        this.leader = leader;
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (leader != null && tickCount > 40 && tickCount % 20 == 0) {
            Entity led = level.getEntity(leader);
            if (led == null || !led.isAlive()) {
                WizardCasting.crack(level, position());
                discard();
            }
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean hurt = super.hurtServer(level, source, amount);
        WizardNpcType kind = kind();
        if (hurt && !calledInferi && isAlive() && kind != null && kind.callsInferi()
                && getHealth() < getMaxHealth() * INFERI_AT && ModuleManager.isEnabled(Module.CREATURES)) {
            calledInferi = true;
            for (int i = 0; i < INFERI_RAISED; i++) {
                raiseInferius(level);
            }
        }
        return hurt;
    }

    private void raiseInferius(ServerLevel level) {
        InferiusEntity body = ModEntities.INFERIUS.get().create(level, EntitySpawnReason.MOB_SUMMONED);
        Vec3 at = body == null ? null : WizardCasting.standingSpot(level, position(), 1.5, 4.0, body);
        if (at == null) {
            return;
        }
        body.snapTo(at.x, at.y, at.z, getRandom().nextFloat() * 360.0f, 0.0f);
        body.setMaster(getUUID());
        body.startRising();
        level.addFreshEntity(body);
    }

    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        return super.considersEntityAsAlly(other) || other instanceof InferiusEntity;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.storeNullable("Leader", UUIDUtil.CODEC, leader);
        output.putBoolean("CalledInferi", calledInferi);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        leader = input.read("Leader", UUIDUtil.CODEC).orElse(null);
        calledInferi = input.getBooleanOr("CalledInferi", false);
    }

    /**
     * Makes a freshly spawned culprit the wizard a case describes, with the wizards who stand by them.
     *
     * @param kind   the kind to be, or empty to stay whoever was drawn
     * @param escort kinds that Apparate in beside them
     */
    public void becomeCulprit(ServerLevel level, java.util.Optional<Identifier> kind, List<Identifier> escort) {
        kind.ifPresent(this::become);
        for (Identifier id : escort) {
            DarkWizardEntity companion = ModEntities.DARK_WIZARD.get().create(level, EntitySpawnReason.EVENT);
            Vec3 at = companion == null ? null
                    : WizardCasting.standingSpot(level, position(), 1.5, 5.0, companion);
            if (at == null) {
                continue;
            }
            companion.snapTo(at.x, at.y, at.z, getRandom().nextFloat() * 360.0f, 0.0f);
            companion.become(id);
            companion.finalizeSpawn(level, level.getCurrentDifficultyAt(companion.blockPosition()),
                    EntitySpawnReason.EVENT, null);
            companion.follow(getUUID());
            companion.setPersistenceRequired();
            level.addFreshEntity(companion);
        }
    }
}
