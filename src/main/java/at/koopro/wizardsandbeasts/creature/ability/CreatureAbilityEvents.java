package at.koopro.wizardsandbeasts.creature.ability;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.entity.creature.GenericBeastEntity;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.VanillaGameEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.jspecify.annotations.NullMarked;

/** What reaches a creature's abilities from outside the creature: music it hears, and a death that cannot take. */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class CreatureAbilityEvents {

    /** The furthest any {@link LulledByMusic} may listen; its codec allows no more. */
    private static final double EARSHOT = 48.0;

    private CreatureAbilityEvents() {}

    /** Fires for every game event in the world, so it says no by identity before it looks at anything. */
    @SubscribeEvent
    public static void onGameEvent(VanillaGameEvent event) {
        if (isMusic(event.getVanillaEvent()) && event.getLevel() instanceof ServerLevel level) {
            music(level, event.getEventPosition());
        }
    }

    static boolean isMusic(Holder<GameEvent> event) {
        return event.is(GameEvent.NOTE_BLOCK_PLAY.key()) || event.is(GameEvent.JUKEBOX_PLAY.key())
                || event.is(GameEvent.INSTRUMENT_PLAY.key());
    }

    /** A note sounds at {@code at}: every creature in range that music sends to sleep hears it. Returns how many. */
    public static int music(ServerLevel level, Vec3 at) {
        if (!ModuleManager.isEnabled(Module.CREATURES)) {
            return 0;
        }
        int lulled = 0;
        for (GenericBeastEntity beast : level.getEntitiesOfClass(GenericBeastEntity.class,
                new AABB(at, at).inflate(EARSHOT), b -> b.hasAbility(CreatureAbility.Type.LULLED_BY_MUSIC))) {
            LulledByMusic ear = beast.abilityOf(LulledByMusic.class);
            if (ear != null && beast.position().distanceTo(at) <= ear.range() && ear.hear(beast)) {
                lulled++;
            }
        }
        return lulled;
    }

    /** A poltergeist was never alive: whatever would kill it only drives it off. {@code /kill} and the void still work. */
    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof GenericBeastEntity beast) || !(beast.level() instanceof ServerLevel)
                || !ModuleManager.isEnabled(Module.CREATURES)
                || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        PoltergeistMischief mischief = beast.abilityOf(PoltergeistMischief.class);
        if (mischief != null) {
            event.setCanceled(true);
            beast.setHealth(beast.getMaxHealth());
            mischief.vanish(beast);
        }
    }
}
