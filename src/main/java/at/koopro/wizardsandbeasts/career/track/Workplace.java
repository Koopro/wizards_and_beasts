package at.koopro.wizardsandbeasts.career.track;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NullMarked;

import java.util.List;

/**
 * Where a career is worked from: the place whose board carries its contracts.
 *
 * @param location the place ({@code locations/<id>.json})
 * @param desks    the roles there that deal with this career, the one to ask for first; empty for whoever keeps the
 *                 place. A host without a role (a village trader) always counts
 */
@NullMarked
public record Workplace(Identifier location, List<String> desks) {

    public static final Codec<Workplace> CODEC = RecordCodecBuilder.create(i -> i.group(
            Identifier.CODEC.fieldOf("location").forGetter(Workplace::location),
            Codec.STRING.listOf().optionalFieldOf("desks", List.of()).forGetter(Workplace::desks)
    ).apply(i, Workplace::new));

    public Workplace {
        desks = List.copyOf(desks);
    }
}
