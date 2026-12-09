package at.koopro.wizardsandbeasts.heritage.werewolf;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.feedback.NoticeKind;
import at.koopro.wizardsandbeasts.feedback.PlayerFeedback;
import at.koopro.wizardsandbeasts.form.constraint.FormConstraintSet;
import at.koopro.wizardsandbeasts.form.control.FormSource;
import at.koopro.wizardsandbeasts.form.def.FormDefinition;
import at.koopro.wizardsandbeasts.form.sense.FormSenseService;
import at.koopro.wizardsandbeasts.form.state.FormState;
import at.koopro.wizardsandbeasts.heritage.HeritageAPI;
import at.koopro.wizardsandbeasts.heritage.TransformationState;
import at.koopro.wizardsandbeasts.heritage.data.PlayerHeritageData;
import at.koopro.wizardsandbeasts.particle.MagicSmoke;
import at.koopro.wizardsandbeasts.registry.ModSounds;
import at.koopro.wizardsandbeasts.spell.core.MagicColours;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import org.jspecify.annotations.NullMarked;

import java.util.Optional;

/**
 * The werewolf's body, on {@code FormController}.
 *
 * <p><b>Canon, strict (owner ruling 2026-12-02):</b> only the full moon changes a werewolf, and only moonset
 * gives the shape back. Nobody wills it in either direction, Wolfsbane included: the potion keeps the mind
 * (PoA ch. 18), not the shape. So every change for any cause but {@code MOON} is refused, unless it is an instant
 * one (death, admin, module off) that the controller never asks about.
 */
@NullMarked
public final class WerewolfFormSource implements FormSource {

    public static final Identifier FORM = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "werewolf");

    public static final WerewolfFormSource INSTANCE = new WerewolfFormSource();

    private WerewolfFormSource() {}

    @Override
    public String id() {
        return "werewolf";
    }

    @Override
    public boolean owns(Identifier form, FormDefinition definition) {
        return FORM.equals(form);
    }

    @Override
    public Optional<Component> refuseEnter(ServerPlayer player, Identifier form, FormState.Cause cause) {
        if (!WerewolfRules.isWerewolf(player)) {
            return Optional.of(Component.translatable("message.wizards_and_beasts.werewolf.not_a_werewolf"));
        }
        if (cause != FormState.Cause.MOON) {
            return Optional.of(Component.translatable("message.wizards_and_beasts.werewolf.only_the_moon"));
        }
        if (!WerewolfConfig.enableForcedTransform) {
            return Optional.of(Component.translatable("message.wizards_and_beasts.werewolf.change_disabled"));
        }
        return Optional.empty();
    }

    @Override
    public Optional<Component> refuseLeave(ServerPlayer player, Identifier form, FormState.Cause cause) {
        return cause == FormState.Cause.MOON
                ? Optional.empty()
                : Optional.of(Component.translatable("message.wizards_and_beasts.werewolf.only_the_dawn"));
    }

    @Override
    public FormConstraintSet extraConstraints(ServerPlayer player) {
        // The wolf's hands come from the definition; a werewolf never leaves by will, medicated or not.
        return WerewolfState.isLossOfControl(WerewolfState.data(player))
                ? FormConstraintSet.FERAL
                : FormConstraintSet.of(at.koopro.wizardsandbeasts.form.constraint.FormConstraint.NO_VOLUNTARY_EXIT);
    }

    // ── the change ──────────────────────────────────────────────────────────────────────────────────────────

    @Override
    public void onShiftIn(ServerPlayer player, FormDefinition definition, FormState.Cause cause) {
        PlayerHeritageData data = WerewolfState.data(player);
        data.setTransformationState(TransformationState.TRANSITIONING);
        WerewolfState.clearExposure(data);
        // Control goes at the onset, not at the landing: the throes are the one window in which a player could
        // otherwise drink, cast or eat their way out of a change that has already started.
        WerewolfTransformService.setLossOfControl(player, data, WerewolfConfig.enableLossOfControl);
        HeritageAPI.syncTransformation(player);
        if (player.level() instanceof ServerLevel level) {
            level.playSound(null, player.blockPosition(), ModSounds.WEREWOLF_TRANSFORM.get(),
                    SoundSource.PLAYERS, 1.0f, 0.8f);
            MagicSmoke.burst(level, player.getX(), player.getY() + 1.0, player.getZ(), MagicColours.DARK_MAGIC,
                    12, 0.4, 0.8);
            level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, player.getX(), player.getY() + 1.0,
                    player.getZ(), 12, 0.4, 0.6, 0.4, 0.05);
        }
        PlayerFeedback.actionBar(player,
                Component.translatable("message.wizards_and_beasts.werewolf.change_begins"));
    }

    @Override
    public void whileShifting(ServerPlayer player, FormDefinition definition, FormState state) {
        if (state.phase() != FormState.Phase.SHIFTING_IN || !(player.level() instanceof ServerLevel level)
                || level.getGameTime() % 4L != 0L) {
            return;
        }
        level.sendParticles(ParticleTypes.CRIT, player.getX(), player.getY() + 1.0, player.getZ(),
                4, 0.35, 0.6, 0.35, 0.08);
    }

    @Override
    public void onEntered(ServerPlayer player, FormDefinition definition, FormState.Cause cause) {
        PlayerHeritageData data = WerewolfState.data(player);
        data.setTransformationState(TransformationState.TRANSFORMED);
        if (WerewolfEquipment.stripForTransformation(player) > 0) {
            WerewolfState.setStripped(data, true);
            PlayerFeedback.actionBar(player,
                    Component.translatable("message.wizards_and_beasts.werewolf.equipment_shed"));
        }
        WerewolfAttributes.apply(player);
        boolean medicated = WerewolfRules.hasWolfsbane(player);
        boolean feral = WerewolfConfig.enableLossOfControl && !medicated;
        WerewolfTransformService.setLossOfControl(player, data, feral);
        HeritageAPI.applyStats(player);
        HeritageAPI.syncTransformation(player);
        FormSenseService.apply(player, WerewolfRules.sensesFor(player));
        if (cause.instant() || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        level.playSound(null, player.blockPosition(), ModSounds.WEREWOLF_HOWL.get(),
                SoundSource.PLAYERS, 1.2f, 0.85f);
        level.sendParticles(ParticleTypes.CRIT, player.getX(), player.getY() + 1.0, player.getZ(),
                40, 0.6, 0.9, 0.6, 0.15);
        if (feral) {
            player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 100, 0, true, false, true));
            PlayerFeedback.toast(player, NoticeKind.WARN,
                    Component.translatable("message.wizards_and_beasts.werewolf.feral.title"),
                    Component.translatable("message.wizards_and_beasts.werewolf.feral.body"));
        } else {
            PlayerFeedback.toast(player, NoticeKind.WARN,
                    Component.translatable("message.wizards_and_beasts.werewolf.transform_wolfsbane"),
                    Component.translatable("message.wizards_and_beasts.werewolf.wolfsbane.body"));
        }
    }

    @Override
    public void onLeft(ServerPlayer player, FormDefinition definition, FormState.Cause cause) {
        PlayerHeritageData data = WerewolfState.data(player);
        if (cause == FormState.Cause.DEATH || cause == FormState.Cause.ADMIN) {
            WerewolfState.clearAll(data);
        } else {
            WerewolfState.setStripped(data, false);
            WerewolfState.clearExposure(data);
        }
        WerewolfTransformService.setLossOfControl(player, data, false);
        FeralController.release(player);
        WerewolfAttributes.remove(player);
        FormSenseService.clear(player);
        data.setTransformationState(TransformationState.NORMAL);
        HeritageAPI.applyStats(player);
        HeritageAPI.syncTransformation(player);
        if (cause != FormState.Cause.MOON || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        level.playSound(null, player.blockPosition(), ModSounds.WEREWOLF_REVERT.get(),
                SoundSource.PLAYERS, 0.9f, 1.0f);
        level.sendParticles(ParticleTypes.POOF, player.getX(), player.getY() + 1.0, player.getZ(),
                24, 0.5, 0.8, 0.5, 0.02);
        // Lupin the morning after: the night costs the body.
        if (WerewolfConfig.postTransformDebuffTicks > 0) {
            int ticks = WerewolfConfig.postTransformDebuffTicks;
            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 0, false, true, true));
            player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 0, false, true, true));
            player.addEffect(new MobEffectInstance(MobEffects.HUNGER, ticks, 0, false, true, true));
        }
        PlayerFeedback.actionBar(player, Component.translatable("message.wizards_and_beasts.werewolf.revert"));
    }
}
