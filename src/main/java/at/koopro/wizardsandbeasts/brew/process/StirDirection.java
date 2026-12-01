package at.koopro.wizardsandbeasts.brew.process;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/** Which way a stir goes. In the world a plain use stirs clockwise and a sneaking use anticlockwise. */
public enum StirDirection implements StringRepresentable {
    CLOCKWISE, ANTICLOCKWISE;

    public static final Codec<StirDirection> CODEC = StringRepresentable.fromEnum(StirDirection::values);

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
