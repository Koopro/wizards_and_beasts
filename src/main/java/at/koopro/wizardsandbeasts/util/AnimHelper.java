package at.koopro.wizardsandbeasts.util;

import at.koopro.wizardsandbeasts.creature.profile.CreatureActivity;
import at.koopro.wizardsandbeasts.creature.profile.HasActivity;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;

import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiPredicate;
import java.util.function.Function;

/**
 * Factory methods for common GeckoLib AnimationController patterns.
 * Reduces per-entity animation boilerplate for standard movement behaviors.
 */
public final class AnimHelper {

    private AnimHelper() {}

    /**
     * Creates a movement controller that plays walkAnim when moving, idleAnim when still.
     */
    public static <T extends GeoEntity> AnimationController<T> movementController(
            String entityName,
            int transitionTicks,
            RawAnimation idleAnim,
            RawAnimation walkAnim) {
        return new AnimationController<>(entityName + "_movement", transitionTicks, state -> {
            if (state.isMoving()) {
                return state.setAndContinue(walkAnim);
            }
            return state.setAndContinue(idleAnim);
        });
    }

    /**
     * Creates a simple idle-only controller (for entities that don't walk).
     */
    public static <T extends GeoEntity> AnimationController<T> idleController(
            String entityName,
            int transitionTicks,
            RawAnimation idleAnim) {
        return new AnimationController<>(entityName + "_idle", transitionTicks,
                state -> state.setAndContinue(idleAnim));
    }

    /**
     * Builds a looping RawAnimation with the standard naming convention:
     * "animation.{entityName}.{animName}"
     */
    public static RawAnimation loop(String entityName, String animName) {
        return RawAnimation.begin().thenLoop("animation." + entityName + "." + animName);
    }

    /**
     * Builds a play-once RawAnimation with the standard naming convention:
     * "animation.{entityName}.{animName}"
     */
    public static RawAnimation playOnce(String entityName, String animName) {
        return RawAnimation.begin().thenPlay("animation." + entityName + "." + animName);
    }

    // ── activity ─────────────────────────────────────────────────────────────

    /**
     * Whether a rig's animation file defines a clip ({@code asset}, {@code clip}). Answers "no" until the client
     * installs the real lookup into GeckoLib's baked animations ({@code RigClips}), so nothing on a server, and
     * nothing before resources load, ever asks GeckoLib for a clip it may not have.
     */
    private static volatile BiPredicate<String, String> rigHasClip = (asset, clip) -> false;

    public static void installRigLookup(BiPredicate<String, String> lookup) {
        rigHasClip = lookup;
    }

    public static boolean rigHas(String asset, String clip) {
        return rigHasClip.test(asset, clip);
    }

    /** The activity each creature showed last frame, client side. Weak: a creature that leaves drops out. */
    private static final Map<Object, CreatureActivity> LAST_SEEN =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    /** The one-shot controller every generic creature registers its declared clips on. */
    public static final String ACTION_CONTROLLER = "beast_action";

    /**
     * Called by a movement controller every frame: when the creature's activity changed since the last frame, fire
     * the bridging one-shot ({@link CreatureActivity#bridge}) if the rig has it. The first sighting only records, so
     * a creature that loads in asleep does not lie down again. Unregistered triggers are a silent no-op in GeckoLib.
     */
    public static <T extends GeoEntity & HasActivity> void observe(T animatable, String asset) {
        observe(animatable, asset, ACTION_CONTROLLER);
    }

    /** {@link #observe(GeoEntity, String)} for a creature whose one-shots are on a controller of its own. */
    public static <T extends GeoEntity & HasActivity> void observe(T animatable, String asset, String actionController) {
        CreatureActivity now = animatable.activity();
        CreatureActivity before = LAST_SEEN.put(animatable, now);
        if (before == null) {
            return;
        }
        String clip = CreatureActivity.bridge(before, now);
        if (clip != null && rigHas(asset, clip)) {
            animatable.triggerAnim(actionController, clip);
        }
    }

    /** Looping clips by full name, made once each: the controller runs every frame. */
    private static final Map<String, RawAnimation> LOOPS = new ConcurrentHashMap<>();

    public static RawAnimation activityLoop(String asset, String clip) {
        return LOOPS.computeIfAbsent(asset + "." + clip, key -> loop(asset, clip));
    }

    /**
     * The movement controller for a creature that reports a {@link CreatureActivity}: the activity's own clip when
     * the rig has one, else a stand-in made from {@code idle} and {@code base} at another speed. With activity
     * {@code IDLE} it is exactly {@link #movementController}: {@code base} while moving, {@code idle} when still.
     *
     * @param base the rig's moving loop ({@code walk}, {@code fly}, {@code swim})
     */
    public static <T extends GeoEntity & HasActivity> AnimationController<T> activityController(
            String asset, int transitionTicks, String base) {
        return activityController(asset, transitionTicks, base, ACTION_CONTROLLER, beast -> null);
    }

    /**
     * {@link #activityController(String, int, String)} for a creature with its own one-shot controller and a state
     * that comes before anything it does on its feet.
     *
     * @param before the loop to play whatever its activity (an Augurey in the air flies), or {@code null}
     */
    public static <T extends GeoEntity & HasActivity> AnimationController<T> activityController(
            String asset, int transitionTicks, String base, String actionController,
            Function<T, @Nullable String> before) {
        return new AnimationController<>(asset + "_movement", transitionTicks, state -> {
            observe(state.animatable(), asset, actionController);
            String first = before.apply(state.animatable());
            if (first != null) {
                state.setControllerSpeed(1.0f);
                return state.setAndContinue(activityLoop(asset, first));
            }
            CreatureActivity.Loop loop = state.animatable().activity()
                    .loop(state.isMoving(), clip -> rigHas(asset, clip), base);
            state.setControllerSpeed((float) loop.speed());
            return state.setAndContinue(activityLoop(asset, loop.clip()));
        });
    }

    /**
     * For a creature with a movement controller of its own: the clip that shows what it is doing in place (asleep,
     * eating, drinking, on its guard), or {@code null} when it is moving, idle, or its rig has no such clip, and the
     * creature's own choice stands. Call it every frame, whatever it returns: it also bridges into and out of sleep.
     */
    public static <T extends GeoEntity & HasActivity> @Nullable RawAnimation dailyLife(
            T animatable, boolean moving, String asset, String actionController) {
        observe(animatable, asset, actionController);
        CreatureActivity activity = animatable.activity();
        if (moving || !activity.inPlace()) {
            return null;
        }
        String clip = activity.loop(false, name -> rigHas(asset, name), "idle").clip();
        return "idle".equals(clip) ? null : activityLoop(asset, clip);
    }

    /** Adds the bridges into and out of sleep ({@link CreatureActivity#bridge}) to a creature's one-shot controller. */
    public static <T extends GeoEntity> AnimationController<T> withSleepBridges(
            AnimationController<T> controller, String asset) {
        return controller.triggerableAnim("lie_down", playOnce(asset, "lie_down"))
                .triggerableAnim("wake", playOnce(asset, "wake"));
    }
}
