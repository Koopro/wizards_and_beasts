package at.koopro.wizardsandbeasts.client.map.ink;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/** What grows on a stretch of country, as the pen shows it from far off. */
public enum MapGrowth implements StringRepresentable {
    BARE,
    TREES,
    PINES,
    /** A tree here and there, grass between. */
    OPEN_TREES,
    TUFTS,
    REEDS,
    DUNES,
    MUSHROOMS,
    SPIRES;

    public static final Codec<MapGrowth> CODEC = StringRepresentable.fromEnum(MapGrowth::values);

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
