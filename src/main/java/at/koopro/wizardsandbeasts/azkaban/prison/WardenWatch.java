package at.koopro.wizardsandbeasts.azkaban.prison;

import at.koopro.wizardsandbeasts.azkaban.structure.blueprint.AzkabanBlueprint;
import at.koopro.wizardsandbeasts.effect.ModEffects;
import at.koopro.wizardsandbeasts.entity.spell.ProtegoShieldEntity;
import at.koopro.wizardsandbeasts.feedback.PlayerFeedback;
import at.koopro.wizardsandbeasts.item.wand.WandItem;
import at.koopro.wizardsandbeasts.wand.stat.WandCore;
import at.koopro.wizardsandbeasts.wand.stat.WandFlexibility;
import at.koopro.wizardsandbeasts.wand.stat.WandLength;
import at.koopro.wizardsandbeasts.wand.stat.WandWood;
import at.koopro.wizardsandbeasts.network.spell.SpellCueS2CPayload;
import at.koopro.wizardsandbeasts.registry.ModSounds;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import at.koopro.wizardsandbeasts.spell.protego.ProtegoWardManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/**
 * The eyes of Azkaban's warden. Whoever is out of their cell and in his sight is called to stop; whoever is still in
 * his sight a moment later is stunned and goes back. He sees what is before him, not far in that light, and hears steps
 * close by. An animal is an animal to him, as Sirius Black was to the Dementors.
 *
 * <p>Between two watches at the desk he goes to look out of the gate ({@link Rounds}). That is when the locker behind
 * his chair can be reached.
 *
 * <p>A human warden is this mod's own: the known guards are Dementors, and Aurors after the war.
 */
@NullMarked
public final class WardenWatch extends Goal {

    private static final String ROLE = "wizards_and_beasts:azkaban_warden";
    private static final String KEY = "azkaban.wizards_and_beasts.sentence.warden.";
    private static final int LOOK_EVERY = 5;
    /** Once called, somebody is followed this far. */
    private static final double FOLLOWED = 20.0;
    /** From the Stunner to the cell. */
    private static final int TAKEN_AFTER = 25;

    private final SettlementNpcEntity warden;
    private final Rounds rounds = new Rounds();
    private @Nullable ServerPlayer seen;
    /** The call, for whom it was, and when they were last in sight. */
    private @Nullable ServerPlayer called;
    private long calledAt;
    private long lastSeen;
    private long stunnedAt = -1L;

    public WardenWatch(SettlementNpcEntity warden) {
        this.warden = warden;
        setFlags(EnumSet.noneOf(Flag.class));
    }

    /** His way from the desk to the gate and back; a goal of its own, because listening to a visitor stops it. */
    public Goal rounds() {
        return rounds;
    }

    @Override
    public boolean canUse() {
        return ROLE.equals(warden.roleId());
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void stop() {
        forget();
    }

    @Override
    public void tick() {
        if (!(warden.level() instanceof ServerLevel level)) {
            return;
        }
        long now = level.getGameTime();
        ServerPlayer prisoner = seen;
        if (prisoner != null && (prisoner.isRemoved() || !AzkabanSentences.wanted(prisoner))) {
            forget();
            return;
        }
        if (prisoner != null && stunnedAt >= 0L) {
            face(prisoner);
            if (now - stunnedAt >= TAKEN_AFTER) {
                forget();
                AzkabanSentences.wardenTakes(prisoner);
            }
            return;
        }
        if (unable()) {
            forget();
            return;
        }
        if (prisoner == null) {
            if (now % LOOK_EVERY == 0) {
                look(level, now);
            }
            return;
        }
        face(prisoner);
        if (warden.distanceTo(prisoner) > FOLLOWED || !warden.hasLineOfSight(prisoner)) {
            forget();
            return;
        }
        lastSeen = now;
        if (now - calledAt >= SentenceRules.WARDEN_GRACE) {
            stun(level, prisoner, now);
        }
    }

    private void look(ServerLevel level, long now) {
        for (ServerPlayer player : level.players()) {
            if (AzkabanSentences.wanted(player) && notices(player)) {
                seen = player;
                warden.getNavigation().stop();
                draw(true);
                // Ducking behind a pillar and out again is no new call.
                if (called != player || now - lastSeen > SentenceRules.WARNING_LASTS) {
                    called = player;
                    calledAt = now;
                    warden.say(player, Component.translatable(KEY + "halt"));
                    PlayerFeedback.actionBar(player, Component.translatable(KEY + "seen"));
                    level.playSound(null, warden.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.NEUTRAL, 1.5f, 0.8f);
                }
                lastSeen = now;
                return;
            }
        }
    }

    /** Whether somebody he is not looking for yet catches his eye or his ear. */
    boolean notices(ServerPlayer player) {
        double distance = warden.distanceTo(player);
        if (AzkabanSentences.isAnimal(player) || distance > SentenceRules.WARDEN_SEES_WALKING
                || !warden.hasLineOfSight(player)) {
            return false;
        }
        if (distance <= SentenceRules.WARDEN_HEARS && !player.isCrouching()
                && player.getKnownMovement().horizontalDistanceSqr() > 1.0e-4) {
            return true;
        }
        Vec3 to = player.position().subtract(warden.position()).multiply(1.0, 0.0, 1.0).normalize();
        return SentenceRules.wardenSees(distance, player.isCrouching(), player.isInvisible(),
                Vec3.directionFromRotation(0.0f, warden.getYHeadRot()).dot(to));
    }

    private void stun(ServerLevel level, ServerPlayer prisoner, long now) {
        Vec3 wand = warden.getEyePosition().add(warden.getLookAngle().scale(0.7)).subtract(0.0, 0.25, 0.0);
        Vec3 to = prisoner.getBoundingBox().getCenter();
        SpellCueS2CPayload.send(level, "wizards_and_beasts:stupefy", SpellCueS2CPayload.Stage.LINE, wand,
                to.subtract(wand), warden.getId());
        level.playSound(null, warden.blockPosition(), ModSounds.SPELL_CAST_COMBAT.get(), SoundSource.NEUTRAL, 0.8f, 1.0f);
        ProtegoShieldEntity shield = ProtegoWardManager.findProtector(prisoner, warden, wand);
        if (shield != null) {
            // A wand from the locker, and quick with it: the next one comes as soon as this one did.
            shield.absorbDamage(level, SentenceRules.WARDEN_STUNNER, wand, false);
            calledAt = now;
            return;
        }
        prisoner.addEffect(new MobEffectInstance(ModEffects.STUPEFY, TAKEN_AFTER + 10));
        stunnedAt = now;
    }

    private void forget() {
        if (seen != null) {
            draw(false);
        }
        seen = null;
        stunnedAt = -1L;
    }

    private void face(ServerPlayer prisoner) {
        warden.getNavigation().stop();
        warden.getLookControl().setLookAt(prisoner, 40.0f, 40.0f);
    }

    private void draw(boolean out) {
        warden.setItemSlot(EquipmentSlot.MAINHAND, out ? WandItem.createWand(WandWood.YEW, WandCore.DRAGON_HEARTSTRING,
                WandLength.STANDARD, WandFlexibility.UNYIELDING) : ItemStack.EMPTY);
    }

    /** A Stunner of the prisoner's own works on him as on anybody. */
    private boolean unable() {
        return warden.hasEffect(ModEffects.STUPEFY) || warden.hasEffect(ModEffects.PETRIFICUS_TOTALUS);
    }

    /** A watch at the desk, a look out of the gate, and back. */
    private final class Rounds extends Goal {

        /** Ticks after which he takes a post he cannot get to as reached, so that a blocked way does not end his rounds. */
        private static final int LONGEST_WAY = 20 * 20;

        private boolean atGate;
        private int underway;
        private int left = SentenceRules.WARDEN_AT_DESK;

        private Rounds() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return WardenWatch.this.canUse() && warden.hasHome();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void stop() {
            warden.getNavigation().stop();
        }

        @Override
        public void tick() {
            if (seen != null || unable()) {
                return;
            }
            Vec3 post = Vec3.atBottomCenterOf(post(warden.getHomePosition(), atGate));
            double away = warden.position().distanceToSqr(post);
            if (away > 0.1 && ++underway < LONGEST_WAY) {
                if (away < 4.0) {
                    // A path counts as walked a block short of its end: the last step is taken without one.
                    warden.getNavigation().stop();
                    warden.getMoveControl().setWantedPosition(post.x, post.y, post.z, 0.6);
                } else if (warden.getNavigation().isDone()) {
                    warden.getNavigation().moveTo(post.x, post.y, post.z, 0.6);
                }
                return;
            }
            warden.getNavigation().stop();
            // Only the time at a post counts, not the way there.
            if (--left <= 0) {
                atGate = !atGate;
                underway = 0;
                left = atGate ? SentenceRules.WARDEN_AT_GATE : SentenceRules.WARDEN_AT_DESK;
                // His keys: whoever creeps about behind him hears that he is on his way.
                warden.level().playSound(null, warden.blockPosition(), SoundEvents.CHAIN_STEP, SoundSource.NEUTRAL, 1.0f, 1.3f);
                return;
            }
            Vec3 out = Vec3.directionFromRotation(0.0f, atGate ? AzkabanBlueprint.GATE_YAW : AzkabanBlueprint.WARDEN_YAW)
                    .scale(4.0).add(warden.getEyePosition());
            warden.getLookControl().setLookAt(out.x, out.y, out.z);
        }
    }

    /** Where he stands: his own place behind the desk, or before the gate. The island is always drawn the same way round. */
    static BlockPos post(BlockPos desk, boolean gate) {
        int[] from = AzkabanBlueprint.WARDEN;
        int[] to = AzkabanBlueprint.GATE_POST;
        return gate ? desk.offset(to[0] - from[0], to[1] - from[1], to[2] - from[2]) : desk;
    }
}
