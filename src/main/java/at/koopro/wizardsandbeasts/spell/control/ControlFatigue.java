package at.koopro.wizardsandbeasts.spell.control;

import at.koopro.wizardsandbeasts.effect.ModEffects;
import at.koopro.wizardsandbeasts.entity.wizard.DuellingWizardEntity;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.spell.control.ControlFatigueRules.Fatigue;
import at.koopro.wizardsandbeasts.spell.control.ControlFatigueRules.Track;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.NullMarked;

/**
 * Applies {@link ControlFatigueRules} to wizards on both sides of a duel, players and not. Creatures are left out:
 * theirs is {@code MagicResistance}, and holding a beast down is what a Stunner is for.
 */
@NullMarked
public final class ControlFatigue {

    private ControlFatigue() {}

    /** The ticks a spell's {@code effect} holds {@code who} when it would hold for {@code ticks}; remembers it. */
    public static int lay(LivingEntity who, Holder<MobEffect> effect, int ticks) {
        boolean fall = effect.is(ModEffects.STUPEFY.getId()) || effect.is(ModEffects.PETRIFICUS_TOTALUS.getId());
        boolean hex = effect.is(ModEffects.LANGLOCK.getId()) || effect.is(ModEffects.IMPEDIMENTA.getId());
        if (!fall && !hex || who.level().isClientSide()
                || !(who instanceof Player) && !(who instanceof DuellingWizardEntity)) {
            return ticks;
        }
        var running = who.getEffect(effect);
        if (running != null && ticks >= 0) {
            // One more Stunner into somebody already down changes nothing and is not held against the next.
            return running.isInfiniteDuration() ? ticks : Math.min(ticks, running.getDuration());
        }
        long now = who.level().getGameTime();
        Fatigue before = who.getData(ModAttachments.CONTROL_FATIGUE.get());
        Track track = fall ? before.falls() : before.hexes();
        int held = ControlFatigueRules.held(ticks, track.recent(now));
        Track after = track.after(now, Math.max(0, held));
        who.setData(ModAttachments.CONTROL_FATIGUE.get(),
                fall ? new Fatigue(after, before.hexes()) : new Fatigue(before.falls(), after));
        return held;
    }

    /** How often {@code who} was stunned or bound lately. */
    public static int recentFalls(LivingEntity who) {
        return who.getData(ModAttachments.CONTROL_FATIGUE.get()).falls().recent(who.level().getGameTime());
    }
}
