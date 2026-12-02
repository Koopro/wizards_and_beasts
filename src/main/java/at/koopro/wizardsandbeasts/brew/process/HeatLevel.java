package at.koopro.wizardsandbeasts.brew.process;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * How hot the pot is. The potion burner's dial has these four stops (film: gas Bunsen burners, Studio Tour);
 * vanilla heat under a pot gives a fixed level (campfire low, fire medium, lava and magma high).
 */
public enum HeatLevel implements StringRepresentable {
    OFF, LOW, MEDIUM, HIGH;

    public static final Codec<HeatLevel> CODEC = StringRepresentable.fromEnum(HeatLevel::values);

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public boolean isOn() {
        return this != OFF;
    }
}
