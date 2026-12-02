package at.koopro.wizardsandbeasts.form.def;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.jspecify.annotations.NullMarked;

import java.util.function.Function;

/**
 * The physical body of a form in blocks: the collision box, the eye height and the scale the rig is drawn at.
 *
 * <p>The box is exact for every form ({@code PlayerBoxOverrides}), never derived from {@code Attributes.SCALE}.
 * Deriving it from a uniform scale is what made a goblin render about twice as wide as it collided: a uniform
 * scale cannot make a wide, low box.
 *
 * @param width  collision box width
 * @param height collision box height
 * @param eye    eye height, below {@code height}
 * @param scale  draw scale of the rig; 1.0 when the rig is authored at true size
 */
@NullMarked
public record FormBody(float width, float height, float eye, float scale) {

    private static final Codec<FormBody> RAW = RecordCodecBuilder.create(i -> i.group(
            Codec.FLOAT.fieldOf("width").forGetter(FormBody::width),
            Codec.FLOAT.fieldOf("height").forGetter(FormBody::height),
            Codec.FLOAT.fieldOf("eye").forGetter(FormBody::eye),
            Codec.FLOAT.optionalFieldOf("scale", 1.0f).forGetter(FormBody::scale)
    ).apply(i, FormBody::new));

    public static final Codec<FormBody> CODEC = RAW.comapFlatMap(FormBody::validate, Function.identity());

    private static DataResult<FormBody> validate(FormBody body) {
        if (body.width <= 0 || body.height <= 0 || body.scale <= 0) {
            return DataResult.error(() -> "body width, height and scale must be positive: " + body);
        }
        if (body.eye <= 0 || body.eye > body.height) {
            return DataResult.error(() -> "eye height must lie inside the box (0, height]: " + body);
        }
        return DataResult.success(body);
    }
}
