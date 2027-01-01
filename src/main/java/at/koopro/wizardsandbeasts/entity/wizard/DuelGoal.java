package at.koopro.wizardsandbeasts.entity.wizard;

import at.koopro.wizardsandbeasts.spell.cast.CastAnimationSync;
import at.koopro.wizardsandbeasts.spell.core.Spell;
import at.koopro.wizardsandbeasts.spell.core.Spells;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/**
 * A wizard's duel: keep the distance their style asks for, never stand still, raise the wand before each spell so it
 * can be seen coming (the heavier the spell, the longer), take turns with friends, lift a hex or wake a friend, stand
 * and hold while two wands are locked, Apparate away from somebody with a sword, and back off while the wand is out of
 * hand.
 */
@NullMarked
final class DuelGoal extends Goal {

    /** Somebody with a blow rather than a spell closes in from here. */
    private static final double BRAWL_FROM = 15.0;
    private static final double SWORD_REACH = 3.2;
    /** The breath after a spell was struck out of the hand. */
    private static final int FLINCH = 15;
    /** Two friends do not raise their wands against the same one within this long. */
    private static final int IN_TURN = 16;
    /** One counter-spell, for oneself or a friend, every this many ticks. */
    private static final int HELP_COOLDOWN = 200;
    /** How far somebody looks for something to step behind, and how long before the next spell they come out again. */
    private static final double COVER = 6.0;
    private static final int OUT_OF_COVER = 14;
    private static final int BLINK_COOLDOWN = 160;
    private static final int CLOSE_IN_COOLDOWN = 40;
    /** Arm's length, and the ticks between two blows. */
    private static final double BLOW_REACH = 2.4;
    private static final int BLOW_COOLDOWN = 25;
    /** How often a weak nerve looks round for company. */
    private static final int NERVE_CHECK = 10;

    private final DuellingWizardEntity wizard;
    private @Nullable String spellId;
    /** Whom the spell being raised is meant to help; null for a spell at the opponent. */
    private @Nullable DuellingWizardEntity patient;
    private int helpCooldown;
    private @Nullable Vec3 cover;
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
        if (helpCooldown > 0) {
            helpCooldown--;
        }
        if (wizard.flinched() && spellId != null) {
            // Whoever is quicker than the other's wind-up takes the spell from them.
            loseSpell();
            cooldown = Math.max(cooldown, FLINCH);
            wizard.setStance(DuellingWizardEntity.Stance.READY);
        }
        WizardNpcType.Style style = kind.manner().style();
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
            if (kind.manner().nerve() != WizardNpcType.Nerve.NEVER || distance < style.near()) {
                // Too frightened, or too close, to aim.
                loseSpell();
                wizard.setStance(DuellingWizardEntity.Stance.IDLE);
                return;
            }
        } else if (brawls && distance < BRAWL_FROM) {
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
        if (!running && !(brawls && distance < BRAWL_FROM)) {
            move(target, distance, sees, style);
        }
        if (wizard.silenced()) {
            return;
        }
        if (spellId != null) {
            if (--windup <= 0) {
                send(level, target, kind, sees, style);
            }
            return;
        }
        if (--cooldown <= 0) {
            think(target, kind, sees && distance <= WizardCasting.RANGE);
        }
    }

    /** Decides on the next spell and raises the wand for it. */
    private void think(LivingEntity target, WizardNpcType kind, boolean inReach) {
        if (helpCooldown == 0) {
            DuellingWizardEntity friend = WizardCasting.hexed(wizard) ? wizard : wizard.friendInNeed();
            if (friend != null) {
                helpCooldown = HELP_COOLDOWN;
                if (wizard.getRandom().nextFloat() < kind.manner().wits()) {
                    patient = friend;
                    raise(WizardCasting.remedy(friend), DuelTactics.LIGHT_WINDUP);
                    return;
                }
            }
        }
        if (!inReach) {
            return;
        }
        if (wizard.friendIsCasting(target, IN_TURN)) {
            cooldown = 4 + wizard.getRandom().nextInt(8);
            return;
        }
        Spell spell = WizardCasting.choose(wizard.getRandom(), kind, target, wizard);
        if (spell == null) {
            cooldown = 10; // nothing to send at a shield: look again when it may have fallen
            return;
        }
        raise(spell.getId(), DuelTactics.windup(WizardCasting.traits(spell)));
        // Jittered, so a squad does not fire in volleys.
        cooldown = kind.castInterval() + wizard.getRandom().nextInt(Math.max(1, kind.castInterval() / 2));
    }

    private void raise(String id, int ticks) {
        spellId = id;
        windup = ticks;
        cover = null;
        wizard.raisedWand();
        CastAnimationSync.wizardGathers(wizard, id);
        wizard.setStance(DuellingWizardEntity.Stance.CASTING);
    }

    private void send(ServerLevel level, LivingEntity target, WizardNpcType kind, boolean sees, WizardNpcType.Style style) {
        Spell spell = Spells.byId(spellId);
        DuellingWizardEntity friend = patient;
        spellId = null;
        patient = null;
        wizard.setStance(DuellingWizardEntity.Stance.READY);
        if (friend != null) {
            if (friend.isAlive() && (friend == wizard || wizard.hasLineOfSight(friend))) {
                WizardCasting.help(level, wizard, friend);
            } else {
                CastAnimationSync.wizardStops(wizard);
            }
            cooldown = 15;
        } else if (sees && WizardCasting.castable(spell)) {
            WizardCasting.cast(level, wizard, target, spell, kind.power());
            if (style == WizardNpcType.Style.LURKING) {
                cover = findCover(level, target);
            }
        } else {
            CastAnimationSync.wizardStops(wizard);
        }
    }

    /** Somewhere near to stand where {@code target} does not see them; null when a few tries find none. */
    private @Nullable Vec3 findCover(ServerLevel level, LivingEntity target) {
        for (int i = 0; i < 6; i++) {
            Vec3 spot = WizardCasting.standingSpot(level, wizard.position(), 1.5, COVER, wizard);
            if (spot != null && level.clip(new ClipContext(target.getEyePosition(), spot.add(0.0, 1.2, 0.0),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, target)).getType() == HitResult.Type.BLOCK) {
                return spot;
            }
        }
        return null;
    }

    /** The spell being raised is not going to be sent. */
    private void loseSpell() {
        if (spellId != null) {
            CastAnimationSync.wizardStops(wizard);
        }
        spellId = null;
        patient = null;
        windup = 0;
    }

    private void move(LivingEntity target, double distance, boolean sees, WizardNpcType.Style style) {
        if (cover != null) {
            if (cooldown > OUT_OF_COVER && distance > style.near() / 2.0) {
                if (wizard.getNavigation().isDone() && wizard.position().distanceToSqr(cover) > 1.0) {
                    wizard.getNavigation().moveTo(cover.x, cover.y, cover.z, 1.3);
                }
                return;
            }
            cover = null;
        }
        if (!sees || distance > style.far()) {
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
        wizard.getMoveControl().strafe(distance < style.near() ? -0.6f : distance > style.far() - 3.0 ? 0.35f : 0.0f,
                side * style.stride());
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
        if (distance < BRAWL_FROM + 4.0 && (wizard.getNavigation().isDone() || wizard.tickCount % 30 == 0)) {
            Vec3 away = DefaultRandomPos.getPosAway(wizard, 12, 5, target.position());
            if (away != null) {
                wizard.getNavigation().moveTo(away.x, away.y, away.z, 1.35);
            }
        }
    }
}
