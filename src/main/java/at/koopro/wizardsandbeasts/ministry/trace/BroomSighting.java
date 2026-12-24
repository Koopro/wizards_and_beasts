package at.koopro.wizardsandbeasts.ministry.trace;

import at.koopro.wizardsandbeasts.ministry.law.TraceService;
import at.koopro.wizardsandbeasts.util.PlayerScopedState;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.NullMarked;

import java.util.Optional;

/**
 * What a broom costs in law: nothing, until Muggles see it. No witch or wizard needs papers to fly (canon has a
 * Broom Regulatory Control and no broom licence), but the Statute of Secrecy covers a wizard overhead like any
 * other magic. One Muggle is a job for the Obliviators; a crowd, or an official looking on, puts a name to it.
 *
 * <p>Not underage magic: the Trace feels spells cast near a child, and Harry flew from Privet Drive to Grimmauld
 * Place without it stirring (<i>Order of the Phoenix</i> ch. 3). A rider nobody can see is seen by nobody, which is
 * why the Order Disillusioned him first.
 */
@NullMarked
public final class BroomSighting {

    /** The case file's name for it, resolved by {@link MinistryTrace#spellName}. */
    public static final String ACT = "broom_flight";

    /** One flight over a village is one sighting, not one every time somebody looks up. */
    public static final long REPEAT_TICKS = 6000L;

    private static final PlayerScopedState<Long> LAST = PlayerScopedState.create("broom_sighting");

    private BroomSighting() {}

    /** By day a rider is seen from as far off as a jinx; in the dark, only from close by. */
    public static SpellLaw law(boolean dark) {
        return new SpellLaw(LegalClass.UNRESTRICTED, dark ? 1 : 2, Optional.empty());
    }

    /**
     * Looks for Muggles who can see {@code flyer} in the air now, and files the sighting if there are any.
     *
     * @return whether a sighting was filed
     */
    public static boolean look(ServerPlayer flyer) {
        if (!TraceService.isActive() || flyer.isInvisible() || flyer.isSpectator()) {
            return false;
        }
        long now = MinistryTrace.now(flyer.level().getServer());
        Long last = LAST.get(flyer);
        if (last != null && now >= last && now - last < REPEAT_TICKS) {
            return false;
        }
        SpellLaw law = law(flyer.level().isDarkOutside());
        CastScene scene = CastSurvey.survey(flyer, law, now).ofFlight();
        if (!TraceRules.exposure(scene, law).breachesSecrecy()) {
            return false;
        }
        LAST.put(flyer, now);
        MinistryTrace.file(flyer, ACT, law, scene, now);
        return true;
    }
}
