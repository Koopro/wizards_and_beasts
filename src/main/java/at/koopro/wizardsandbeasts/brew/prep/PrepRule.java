package at.koopro.wizardsandbeasts.brew.prep;

import at.koopro.wizardsandbeasts.brew.process.PrepForm;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NullMarked;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * What each tool makes of one item ({@code data/<ns>/brew_prep/<name>.json}):
 * <pre>{@code {"item": "wizards_and_beasts:ginger_root", "knife": ["sliced", "chopped"]}}</pre>
 * A plain use gives the first form, a sneaking use the second. Vanilla items take rules too (oxeye daisy roots
 * chopped evenly, PA7).
 */
@NullMarked
public record PrepRule(Identifier item, List<PrepForm> knife, List<PrepForm> mortar, List<PrepForm> dagger) {

    public static final Codec<PrepRule> CODEC = RecordCodecBuilder.create(i -> i.group(
            Identifier.CODEC.fieldOf("item").forGetter(PrepRule::item),
            PrepForm.CODEC.listOf().optionalFieldOf("knife", List.of()).forGetter(PrepRule::knife),
            PrepForm.CODEC.listOf().optionalFieldOf("mortar", List.of()).forGetter(PrepRule::mortar),
            PrepForm.CODEC.listOf().optionalFieldOf("dagger", List.of()).forGetter(PrepRule::dagger)
    ).apply(i, PrepRule::new));

    public PrepRule {
        knife = List.copyOf(knife);
        mortar = List.copyOf(mortar);
        dagger = List.copyOf(dagger);
    }

    public List<PrepForm> forms(PrepTool tool) {
        return switch (tool) {
            case KNIFE -> knife;
            case MORTAR -> mortar;
            case DAGGER -> dagger;
        };
    }

    /** The form a use of {@code tool} makes: the first listed, or the second when sneaking and there is one. */
    public Optional<PrepForm> formFor(PrepTool tool, boolean sneaking) {
        List<PrepForm> forms = forms(tool);
        if (forms.isEmpty()) return Optional.empty();
        return Optional.of(sneaking && forms.size() > 1 ? forms.get(1) : forms.get(0));
    }

    /** Every form any tool makes of this item, by tool. */
    public Map<PrepTool, List<PrepForm>> all() {
        Map<PrepTool, List<PrepForm>> out = new EnumMap<>(PrepTool.class);
        for (PrepTool t : PrepTool.values()) {
            if (!forms(t).isEmpty()) out.put(t, forms(t));
        }
        return out;
    }
}
