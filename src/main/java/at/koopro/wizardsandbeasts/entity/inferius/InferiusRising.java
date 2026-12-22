package at.koopro.wizardsandbeasts.entity.inferius;

import at.koopro.wizardsandbeasts.Config;
import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.corruption.DarkCorruptionService;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.registry.ModEntities;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * Who comes back as an {@link InferiusEntity}: a player killed by an Inferius, or by a Dark wizard.
 *
 * <p>The player respawns as ever and loses nothing extra; what gets up is only the body they left. A Dark wizard is
 * somebody whose Dark corruption has reached the strong band of their standing (the same line the character sheet
 * draws). The body obeys that wizard; one made by an Inferius obeys whoever that Inferius obeys.
 *
 * <p>One body to a person: while one of theirs is still walking within {@link #SAME_BODY_RADIUS}, dying again there
 * adds no second. Without that, somebody respawning beside their own corpse would fill the place with themselves.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class InferiusRising {

    public static final double SAME_BODY_RADIUS = 64.0;

    private InferiusRising() {}

    /** Last of all listeners: anything that saves the player cancels the death before this asks. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer victim) {
            raise(victim, event.getSource());
        }
    }

    /** Raises the victim's body if whoever killed them can. @return the Inferius, or {@code null} if nothing rises */
    public static @Nullable InferiusEntity raise(ServerPlayer victim, DamageSource source) {
        ServerLevel level = victim.level();
        LivingEntity killer = killer(victim, source);
        if (killer == null || !canRaise(killer) || !ModuleManager.isEnabled(Module.CREATURES)
                || level.getDifficulty() == Difficulty.PEACEFUL || victim.getY() < level.getMinY()
                || walks(level, victim)) {
            return null;
        }
        InferiusEntity body = ModEntities.INFERIUS.get().create(level, EntitySpawnReason.CONVERSION);
        if (body == null) {
            return null;
        }
        body.snapTo(victim.getX(), victim.getY(), victim.getZ(), victim.getYRot(), 0);
        body.setYBodyRot(victim.getYRot());
        body.setYHeadRot(victim.getYRot());
        body.ofPlayer(victim.getUUID(), victim.getGameProfile().name());
        body.setMaster(masterOf(killer));
        body.startRising();
        return level.addFreshEntity(body) ? body : null;
    }

    /** The killer named by the blow, or the Inferius that was holding a victim the water then drowned. */
    private static @Nullable LivingEntity killer(ServerPlayer victim, DamageSource source) {
        Entity named = source.getEntity();
        if (named instanceof LivingEntity living) {
            return living == victim ? null : living;
        }
        return victim.getLastHurtByMob() instanceof InferiusEntity holder ? holder : null;
    }

    private static boolean canRaise(LivingEntity killer) {
        return killer instanceof InferiusEntity || killer instanceof ServerPlayer player && isDarkWizard(player);
    }

    public static boolean isDarkWizard(ServerPlayer player) {
        return DarkCorruptionService.get(player)
                >= DarkCorruptionService.MAX * Config.standingStrongThresholdPercent / 100.0f;
    }

    private static @Nullable UUID masterOf(LivingEntity killer) {
        return killer instanceof InferiusEntity inferius ? inferius.master() : killer.getUUID();
    }

    private static boolean walks(ServerLevel level, ServerPlayer victim) {
        return !level.getEntitiesOfClass(InferiusEntity.class, victim.getBoundingBox().inflate(SAME_BODY_RADIUS),
                body -> body.isAlive() && victim.getUUID().equals(body.corpseOf())).isEmpty();
    }
}
