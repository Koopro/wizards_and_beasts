package at.koopro.wizardsandbeasts.form.def;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.NullMarked;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * The art of a form: which GeckoLib rig draws it, which skins it comes in, which clip plays for which role.
 *
 * <p>{@code asset} names the files {@code geckolib/models/entity/<asset>.geo.json},
 * {@code geckolib/animations/entity/<asset>.animation.json} and, per variant,
 * {@code textures/entity/form/<asset>/<variant>.png}. Clip names are short ({@code "walk"}); the renderer
 * qualifies them to {@code animation.<asset>.<clip>}.
 *
 * @param asset       rig asset name
 * @param variants    skin variants, at least one; the first is the default
 * @param clips       role → clip name; {@code idle} and {@code walk} are required
 * @param firstPerson what the owner sees of their own body in first person
 * @param firstPersonPose where the arm sits in first person: tx, ty, tz, rotX, rotZ, scale; empty for the default
 *                        (tuned on the werewolf). A rig's own rest pose moves the shoulder, so a rig whose arm does not
 *                        read at the default carries its own.
 */
@NullMarked
public record FormRig(String asset, List<String> variants, Map<String, String> clips, FirstPerson firstPerson,
                      List<Float> firstPersonPose, java.util.Optional<VanillaBody> vanilla) {

    /**
     * Every role the renderer knows. A role outside this set would be a clip nothing ever plays, so the codec
     * refuses it rather than letting a typo load quietly.
     */
    public static final Set<String> ROLES = Set.of(
            "idle", "idle_alt", "walk", "run", "air", "swim", "sneak", "fly", "glide", "attack", "hurt");

    public static final List<String> REQUIRED_ROLES = List.of("idle", "walk");

    private static final Codec<FormRig> RAW = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("asset", "").forGetter(FormRig::asset),
            Codec.STRING.listOf().fieldOf("variants").forGetter(FormRig::variants),
            Codec.unboundedMap(Codec.STRING, Codec.STRING).fieldOf("clips").forGetter(FormRig::clips),
            FirstPerson.CODEC.optionalFieldOf("first_person", FirstPerson.ARMS).forGetter(FormRig::firstPerson),
            Codec.FLOAT.listOf().optionalFieldOf("first_person_pose", List.of()).forGetter(FormRig::firstPersonPose),
            VanillaBody.CODEC.optionalFieldOf("vanilla").forGetter(FormRig::vanilla)
    ).apply(i, FormRig::new));

    public static final Codec<FormRig> CODEC = RAW.comapFlatMap(FormRig::validate, Function.identity());

    public FormRig {
        variants = List.copyOf(variants);
        clips = Map.copyOf(clips);
        firstPersonPose = List.copyOf(firstPersonPose);
    }

    private static DataResult<FormRig> validate(FormRig rig) {
        if (rig.variants.isEmpty()) {
            return DataResult.error(() -> "rig '" + rig.asset + "' declares no variants");
        }
        if (rig.vanilla.isPresent()) {
            // A vanilla body animates itself (its own model's walk, sit, flap): no GeckoLib asset, no clips.
            for (String variant : rig.variants) {
                if (!rig.vanilla.get().variants().containsKey(variant)) {
                    return DataResult.error(() -> "vanilla rig '" + rig.vanilla.get().entity() + "' has no components for"
                            + " variant '" + variant + "'");
                }
            }
            return DataResult.success(rig);
        }
        if (rig.asset.isBlank()) {
            return DataResult.error(() -> "a rig needs an asset or a vanilla body");
        }
        for (String role : REQUIRED_ROLES) {
            if (!rig.clips.containsKey(role)) {
                return DataResult.error(() -> "rig '" + rig.asset + "' has no clip for the required role '"
                        + role + "'");
            }
        }
        if (!rig.firstPersonPose.isEmpty() && rig.firstPersonPose.size() != 6) {
            return DataResult.error(() -> "rig '" + rig.asset + "' first_person_pose needs 6 numbers "
                    + "(tx, ty, tz, rotX, rotZ, scale)");
        }
        for (String role : rig.clips.keySet()) {
            if (!ROLES.contains(role)) {
                return DataResult.error(() -> "rig '" + rig.asset + "' names an unknown role '" + role
                        + "'; known roles are " + ROLES);
            }
        }
        return DataResult.success(rig);
    }

    /** The clip for a role, qualified for GeckoLib, or empty when the form has none for it. */
    public Optional<String> clip(String role) {
        String clip = clips.get(role);
        return clip == null ? Optional.empty() : Optional.of(qualify(clip));
    }

    /** {@code animation.<asset>.<clip>}, the name GeckoLib looks a clip up by. */
    public String qualify(String clip) {
        return "animation." + asset + "." + clip;
    }

    /** The variant to draw: {@code wanted} if the rig has it, otherwise the default. */
    public String variantOrDefault(String wanted) {
        return variants.contains(wanted) ? wanted : variants.getFirst();
    }

    /**
     * A vanilla entity drawn as the body instead of a GeckoLib rig: Mojang's own animals, at their own size, with their
     * own animation (owner 2026-12-03, for the Patronus-pool Animagus). Each variant is the data components that set the
     * entity's coat ({@code {"minecraft:fox/variant": "snow"}}), parsed by each component's own codec.
     *
     * @param entity   the entity type
     * @param variants variant name → component id → component value
     */
    public record VanillaBody(net.minecraft.resources.Identifier entity,
                              Map<String, Map<net.minecraft.resources.Identifier, com.google.gson.JsonElement>> variants) {
        public static final Codec<VanillaBody> CODEC = RecordCodecBuilder.create(i -> i.group(
                net.minecraft.resources.Identifier.CODEC.fieldOf("entity").forGetter(VanillaBody::entity),
                Codec.unboundedMap(Codec.STRING, Codec.unboundedMap(net.minecraft.resources.Identifier.CODEC,
                                net.minecraft.util.ExtraCodecs.JSON))
                        .optionalFieldOf("variants", Map.of()).forGetter(VanillaBody::variants)
        ).apply(i, VanillaBody::new));

        public VanillaBody {
            variants = Map.copyOf(variants);
        }
    }

    /** What the owner sees of the form in first person. */
    public enum FirstPerson implements StringRepresentable {
        /** The form's own arm bones (paws, claws) where the hand would be. */
        ARMS("arms"),
        /** Nothing: the view is the form's eyes with no body in frame (a beetle, a smoke mass). */
        NONE("none");

        public static final Codec<FirstPerson> CODEC = StringRepresentable.fromEnum(FirstPerson::values);

        private final String serialized;

        FirstPerson(String serialized) {
            this.serialized = serialized;
        }

        @Override
        public String getSerializedName() {
            return serialized;
        }
    }
}
