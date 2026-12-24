package at.koopro.wizardsandbeasts.knockturn;

import at.koopro.wizardsandbeasts.ministry.trace.MinistryTrace;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.registry.ModSounds;
import at.koopro.wizardsandbeasts.spell.core.Spell;
import at.koopro.wizardsandbeasts.spell.core.SpellCategory;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * The tattooist's rune: the first hostile spell each day to reach whoever wears it goes out on their skin. Asked where a
 * spell has found its victim and before anything of it is applied, after the Shield Charm has had its turn.
 *
 * <p>An Unforgivable Curse is not stopped: there is no counter-curse to the worst of them (<i>Goblet of Fire</i> ch. 14),
 * and three days of ink are no answer to the other two.
 */
@NullMarked
public final class InkWard {

    /** Three days. */
    public static final long TICKS = 3 * 24000L;

    private InkWard() {}

    static long day(ServerPlayer player) {
        return Math.floorDiv(player.level().getGameTime(), 24000L);
    }

    public static boolean inked(ServerPlayer player) {
        return player.getData(ModAttachments.KNOCKTURN.get()).wardUntil() > player.level().getGameTime();
    }

    /** Whether {@code spell} dies on {@code victim}'s skin. Uses the day's one spell up when it does. */
    public static boolean fizzles(@Nullable LivingEntity victim, @Nullable Entity caster, @Nullable Spell spell) {
        if (!(victim instanceof ServerPlayer player) || spell == null || caster == victim
                || spell.getCategory() != SpellCategory.COMBAT && spell.getCategory() != SpellCategory.DARK_ARTS
                || !inked(player) || MinistryTrace.isUnforgivable(spell.getId(), spell.getCategory())) {
            return false;
        }
        KnockturnRecord record = player.getData(ModAttachments.KNOCKTURN.get());
        long day = day(player);
        if (record.wardDay() == day) {
            return false;
        }
        player.setData(ModAttachments.KNOCKTURN.get(), record.wardSpent(day));
        player.level().sendParticles(ParticleTypes.SQUID_INK, player.getX(), player.getY() + 1.1, player.getZ(), 14,
                0.25, 0.4, 0.25, 0.02);
        player.level().playSound(null, player.blockPosition(), ModSounds.SPELL_CAST_DEFENSE.get(), SoundSource.PLAYERS,
                0.7f, 0.7f);
        player.displayClientMessage(Component.translatable("knockturn.wizards_and_beasts.ink.took")
                .withStyle(ChatFormatting.DARK_AQUA), true);
        return true;
    }
}
