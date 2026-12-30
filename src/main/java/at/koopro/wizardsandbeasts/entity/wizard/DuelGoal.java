package at.koopro.wizardsandbeasts.entity.wizard;

import at.koopro.wizardsandbeasts.spell.cast.CastAnimationSync;
import at.koopro.wizardsandbeasts.spell.core.Spell;
import at.koopro.wizardsandbeasts.spell.core.Spells;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/**
 * A wizard's duel: keep casting distance, never stand still, raise the wand before each spell so it can be seen
 * coming, stand and hold while two wands are locked, Apparate away from somebody with a sword, and back off while the wand is out of hand.
 */
@NullMarked
final class DuelGoal extends Goal {

    private static final double NEAR = 6.0;
    private static final double FAR = 15.0;
    private static final double SWORD_REACH = 3.2;
    /** The wand goes up this long before the spell leaves it: the opponent's time to shield or step aside. */
    private static final int WINDUP = 12;
    private static final int BLINK_COOLDOWN = 160;
    private static final int CLOSE_IN_COOLDOWN = 40;
    /** Arm's length, and the ticks between two blows. */
    private static final double BLOW_REACH = 2.4;
    private static final int BLOW_COOLDOWN = 25;
    /** How often a weak nerve looks round for company. */
    private static final int NERVE_CHECK = 10;

    private final DuellingWizardEntity wizard;
    private @Nullable String spellId;
    private int windup;
    private int cooldown;
    private int blinkCooldown;
    private int blowCooldown;
    private boolean running;
    private int side = 1;
    private int sideTicks;

    DuelGoal(DuellingWizardEntity wizard) {
        this.wizard = wizard;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity target = wizard.getTarget();
        return target != null && target.isAlive();
    }

    @Override
    public void start() {
        cooldown = 15 + wizard.getRandom().nextInt(15);
        wizard.setStance(DuellingWizardEntity.Stance.READY);
    }

    @Override
    public void stop() {
        running = false;
        loseSpell();
        wizard.setStance(DuellingWizardEntity.Stance.IDLE);
        wizard.getNavigation().stop();
        wizard.setXxa(0.0f);
        wizard.setZza(0.0f);
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        LivingEntity target = wizard.getTarget();
        WizardNpcType kind = wizard.kind();
        if (target == null || kind == null || !(wizard.level() instanceof ServerLevel level)) {
            return;
        }
        if (blinkCooldown > 0) {
            blinkCooldown--;
        }
        if (blowCooldown > 0) {
            blowCooldown--;
        }
        if (wizard.silenced()) {
            // The spell is lost with the breath it needed.
            loseSpell();
            wizard.setStance(DuellingWizardEntity.Stance.IDLE);
            if (wizard.incapacitated()) {
                wizard.getNavigation().stop();
                return;
            }
        }
        wizard.getLookControl().setLookAt(target, 60.0f, 60.0f);
        double distance = wizard.distanceTo(target);
        boolean sees = wizard.getSensing().hasLineOfSight(target);

        if (!wizard.armed()) {
            loseSpell();
            // The next spell is thought of while the hand is empty, or the one who disarmed them casts first again.
            cooldown = Math.max(0, cooldown - 1);
            wizard.setStance(DuellingWizardEntity.Stance.IDLE);
            retreat(target, distance);
            return;
        }
        if (wizard.holdsClash()) {
            // The wand is busy: no step, no other spell. The breath after it is short.
            loseSpell();
            cooldown = 20;
            wizard.setStance(DuellingWizardEntity.Stance.CASTING);
            wizard.getNavigation().stop();
            wizard.getMoveControl().strafe(0.0f, 0.0f);
            return;
        }
        if (wizard.closesInOn(target)) {
            loseSpell();
            wizard.setStance(DuellingWizardEntity.Stance.READY);
            if (distance > 4.0 && blinkCooldown == 0) {
                blinkCooldown = CLOSE_IN_COOLDOWN;
                WizardCasting.blink(level, wizard, target.position(), 1.2, 3.0);
            } else if (distance > 2.5) {
                wizard.getNavigation().moveTo(target, 1.2);
            } else {
                wizard.getNavigation().stop();
            }
            return;
        }
        if (wizard.tickCount % NERVE_CHECK == 0) {
            running = wizard.runs();
        }
        boolean brawls = kind.manner().melee() > 0.0f;
        if (running) {
            retreat(target, distance);
            if (kind.manner().nerve() != WizardNpcType.Nerve.NEVER || distance < NEAR) {
                // Too frightened, or too close, to aim.
                loseSpell();
                wizard.setStance(DuellingWizardEntity.Stance.IDLE);
                return;
            }
        } else if (brawls && distance < FAR) {
            closeToBlows(level, target, distance, kind.manner().melee());
            if (distance < BLOW_REACH + 1.0) {
                return;
            }
        } else if (distance < SWORD_REACH && blinkCooldown == 0 && !wizard.silenced() && wizard.apparates()) {
            blinkCooldown = BLINK_COOLDOWN;
            if (WizardCasting.blink(level, wizard, target.position(), 8.0, 13.0)) {
                loseSpell();
                cooldown = Math.max(cooldown, 15);
                return;
            }
        }
        if (!running && !(brawls && distance < FAR)) {
            move(target, distance, sees);
        }
        if (wizard.silenced()) {
            return;
        }
        if (spellId != null) {
            if (--windup <= 0) {
                Spell spell = Spells.byId(spellId);
                spellId = null;
                wizard.setStance(DuellingWizardEntity.Stance.READY);
                if (sees && WizardCasting.castable(spell)) {
                    WizardCasting.cast(level, wizard, target, spell, kind.power());
                } else {
                    CastAnimationSync.wizardStops(wizard);
                }
            }
            return;
        }
        if (--cooldown <= 0 && sees && distance <= WizardCasting.RANGE) {
            Spell spell = WizardCasting.choose(wizard.getRandom(), kind, target);
            // Jittered, so a squad does not fire in volleys.
            cooldown = kind.castInterval() + wizard.getRandom().nextInt(Math.max(1, kind.castInterval() / 2));
            if (spell != null) {
                spellId = spell.getId();
                windup = WINDUP;
                CastAnimationSync.wizardGathers(wizard, spellId);
                wizard.setStance(DuellingWizardEntity.Stance.CASTING);
            }
        }
    }

    /** The spell being raised is not going to be sent. */
    private void loseSpell() {
        if (spellId != null) {
            CastAnimationSync.wizardStops(wizard);
        }
        spellId = null;
        windup = 0;
    }

    private void move(LivingEntity target, double distance, boolean sees) {
        if (!sees || distance > FAR) {
            if (wizard.tickCount % 10 == 0 || wizard.getNavigation().isDone()) {
                wizard.getNavigation().moveTo(target, 1.15);
            }
            return;
        }
        wizard.getNavigation().stop();
        if (--sideTicks <= 0) {
            sideTicks = 25 + wizard.getRandom().nextInt(35);
            side = wizard.getRandom().nextBoolean() ? 1 : -1;
        }
        if (wizard.horizontalCollision) {
            side = -side;
        }
        wizard.getMoveControl().strafe(distance < NEAR ? -0.6f : distance > FAR - 3.0 ? 0.35f : 0.0f, side * 0.45f);
        wizard.setYRot(wizard.getYHeadRot());
    }

    /** Walks up to them, spell or no spell, and strikes when in reach. */
    private void closeToBlows(ServerLevel level, LivingEntity target, double distance, float damage) {
        if (distance > BLOW_REACH - 0.6) {
            if (wizard.tickCount % 5 == 0 || wizard.getNavigation().isDone()) {
                wizard.getNavigation().moveTo(target, 1.15);
            }
        } else {
            wizard.getNavigation().stop();
        }
        if (distance <= BLOW_REACH && blowCooldown == 0 && !wizard.incapacitated()) {
            blowCooldown = BLOW_COOLDOWN;
            wizard.strike(level, target, damage);
        }
    }

    private void retreat(LivingEntity target, double distance) {
        if (distance < FAR + 4.0 && (wizard.getNavigation().isDone() || wizard.tickCount % 30 == 0)) {
            Vec3 away = DefaultRandomPos.getPosAway(wizard, 12, 5, target.position());
            if (away != null) {
                wizard.getNavigation().moveTo(away.x, away.y, away.z, 1.35);
            }
        }
    }
}
