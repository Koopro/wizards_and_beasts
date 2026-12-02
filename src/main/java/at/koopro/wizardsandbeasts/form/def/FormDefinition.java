package at.koopro.wizardsandbeasts.form.def;

import at.koopro.wizardsandbeasts.animagus.AnimagusFlight;
import at.koopro.wizardsandbeasts.form.constraint.FormConstraint;
import at.koopro.wizardsandbeasts.form.constraint.FormConstraintSet;
import at.koopro.wizardsandbeasts.form.sense.FormSense;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NullMarked;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Everything about one form a player can take, in one datapack file:
 * {@code data/<ns>/heritage_form/<id>.json}.
 *
 * <p>Replaces the eight stores a form used to be spread across ({@code FormRegistry}, {@code SizeProfileRegistry},
 * {@code TransformationConfigRegistry}, {@code HeritageFormBridge}, {@code HeritageAppearanceRegistry},
 * {@code AnimagusFormRegistry}, {@code AnimagusForms}, {@code PlayerFormRig}). Anything a reader needs to know
 * about a form is a field here or a tag on its id; no reader compares form ids to string literals.
 *
 * @param kind        condition, Animagus or rage
 * @param rig         the art
 * @param body        collision box, eye height, draw scale
 * @param attributes  attribute id → amount added (ADD_VALUE) while in the form
 * @param constraints what the form's hands cannot do; a source may add more (a feral werewolf)
 * @param senses      senses the form lends
 * @param flight      flight physics, for a form that flies
 * @param shift       how the change plays; empty for a form that only ever appears instantly
 * @param hideNametag whether the player's name is hidden from others while in the form
 * @param provenance  where the look and the rules come from
 */
@NullMarked
public record FormDefinition(
        FormKind kind,
        FormRig rig,
        FormBody body,
        Map<Identifier, Double> attributes,
        Set<FormConstraint> constraints,
        Set<FormSense> senses,
        Optional<AnimagusFlight> flight,
        Optional<FormShift> shift,
        boolean hideNametag,
        Provenance provenance) {

    public static final String DIRECTORY = "heritage_form";

    public static final Codec<FormDefinition> CODEC = RecordCodecBuilder.<FormDefinition>create(i -> i.group(
            FormKind.CODEC.fieldOf("kind").forGetter(FormDefinition::kind),
            FormRig.CODEC.fieldOf("rig").forGetter(FormDefinition::rig),
            FormBody.CODEC.fieldOf("body").forGetter(FormDefinition::body),
            Codec.unboundedMap(Identifier.CODEC, Codec.DOUBLE).optionalFieldOf("attributes", Map.of())
                    .forGetter(FormDefinition::attributes),
            enumSet(FormConstraint.class, FormConstraint::values).optionalFieldOf("constraints", Set.of())
                    .forGetter(FormDefinition::constraints),
            enumSet(FormSense.class, FormSense::values).optionalFieldOf("senses", Set.of())
                    .forGetter(FormDefinition::senses),
            AnimagusFlight.CODEC.optionalFieldOf("flight").forGetter(FormDefinition::flight),
            FormShift.CODEC.optionalFieldOf("shift").forGetter(FormDefinition::shift),
            Codec.BOOL.optionalFieldOf("hide_nametag", true).forGetter(FormDefinition::hideNametag),
            Provenance.CODEC.fieldOf("provenance").forGetter(FormDefinition::provenance)
    ).apply(i, FormDefinition::new));

    public FormDefinition {
        attributes = Map.copyOf(attributes);
        constraints = constraints.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(constraints));
        senses = senses.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(senses));
    }

    /** The form's own constraint set, before any source adds to it. */
    public FormConstraintSet constraintSet() {
        return FormConstraintSet.copyOf(constraints);
    }

    public boolean flies() {
        return flight.isPresent();
    }

    /**
     * A set of enum constants written in lower case ({@code "no_item_use"}). Unknown names fail the load with the
     * list of valid ones, so a typo is an error at {@code /reload}, not a rule that silently never applies.
     */
    static <E extends Enum<E>> Codec<Set<E>> enumSet(Class<E> type, Supplier<E[]> values) {
        Codec<E> one = Codec.STRING.comapFlatMap(name -> {
            for (E value : values.get()) {
                if (value.name().equalsIgnoreCase(name)) {
                    return DataResult.success(value);
                }
            }
            return DataResult.error(() -> "unknown " + type.getSimpleName() + " '" + name + "'; known: "
                    + List.of(values.get()).stream().map(v -> v.name().toLowerCase(Locale.ROOT)).toList());
        }, value -> value.name().toLowerCase(Locale.ROOT));
        return one.listOf().xmap(list -> list.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(list)),
                set -> set.stream().sorted().toList());
    }

    /**
     * Where a form's look and rules come from, per the canon-first rule. Free text, shown in admin views.
     *
     * @param look  the source the art follows (usually a film scene)
     * @param rules the source the behaviour follows (usually a book chapter)
     * @param tier  {@code canon}, {@code secondary} (Pottermore glossary, wiki) or {@code game}
     */
    public record Provenance(String look, String rules, String tier) {
        public static final Codec<Provenance> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("look").forGetter(Provenance::look),
                Codec.STRING.fieldOf("rules").forGetter(Provenance::rules),
                Codec.STRING.optionalFieldOf("tier", "canon").forGetter(Provenance::tier)
        ).apply(i, Provenance::new));
    }
}
