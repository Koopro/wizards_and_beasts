package at.koopro.wizardsandbeasts.artefact.portrait;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import com.mojang.serialization.Codec;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.decoration.painting.Painting;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import io.netty.buffer.ByteBuf;
import java.util.Locale;

/**
 * The people of the wizarding portraits. Each belongs to one painting variant of the same name, and is drawn apart
 * from its canvas so that it can look about, nod off and walk out of the frame.
 *
 * <p>{@code neck} is the height of the neck on the sitter's own canvas in pixels from its top; {@code drop} how much
 * lower the sitter's neck is than a grown wizard's, in whoever's frame it stands.
 */
@NullMarked
public enum Sitter implements StringRepresentable {
    BEARDED_HEADMASTER(2, 3, 22, 0, 0.75f),
    STERN_WITCH(2, 2, 23, 0, 1.15f),
    GOBLIN_BANKER(2, 2, 21, 5, 1.3f),
    PORTLY_KNIGHT(2, 3, 22, 1, 0.85f),
    LADY_IN_ROSE(3, 4, 27, 1, 1.25f),
    SPECTACLED_SCHOLAR(2, 2, 20, 0, 1.0f),
    HOODED_DARK_WIZARD(2, 3, 20, 0, 0.65f),
    JOLLY_FRIAR(2, 2, 20, 1, 0.9f);

    public static final Codec<Sitter> CODEC = StringRepresentable.fromEnum(Sitter::values);
    public static final StreamCodec<ByteBuf, Sitter> STREAM_CODEC = ByteBufCodecs.idMapper(
            ByIdMap.continuous(Sitter::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO), Sitter::ordinal);

    private final int width;
    private final int height;
    private final int neck;
    private final int drop;
    private final float pitch;

    Sitter(int width, int height, int neck, int drop, float pitch) {
        this.width = width;
        this.height = height;
        this.neck = neck;
        this.drop = drop;
        this.pitch = pitch;
    }

    public static @Nullable Sitter of(Painting painting) {
        return painting.getVariant().unwrapKey().map(key -> {
            if (key.identifier().getNamespace().equals(WizardsAndBeastsMod.MODID)) {
                for (Sitter sitter : values()) {
                    if (key.identifier().getPath().equals(sitter.variant())) {
                        return sitter;
                    }
                }
            }
            return null;
        }).orElse(null);
    }

    /** The painting variant's path. */
    public String variant() {
        return "portrait_" + getSerializedName();
    }

    /** Canvas size in blocks. */
    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public int neck() {
        return neck;
    }

    public int drop() {
        return drop;
    }

    /** How high the voice is. */
    public float pitch() {
        return pitch;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
