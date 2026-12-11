package at.koopro.wizardsandbeasts.wand.visual;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.NullMarked;

import java.util.Locale;

/**
 * What a wand's set stones and glass are: the McGonagall-style glass pommel, the crowned grip's stone, the gem
 * inlay. Looks only, chosen at the restyle bench; a wand nobody restyled shows clear glass.
 *
 * <p>Drawn like an armour trim (see {@link WandMetal}): the stones are one sheet of key greys
 * ({@code textures/item/wand_crystal.png}) and each crystal an 8-colour palette strip
 * ({@code textures/item/wand/palette/crystal/<name>.png}).
 */
@NullMarked
public enum WandCrystal implements StringRepresentable {
    GLASS(0xC3E0E5),
    AMETHYST(0x9772CC),
    EMERALD(0x45A877),
    RUBY(0xBD3D52),
    SAPPHIRE(0x4A70C2),
    MOONSTONE(0xC5CFDB),
    JET(0x3C3C49);

    public static final WandCrystal DEFAULT = GLASS;
    public static final Codec<WandCrystal> CODEC = StringRepresentable.fromEnum(WandCrystal::values);
    public static final StreamCodec<ByteBuf, WandCrystal> STREAM_CODEC =
            ByteBufCodecs.idMapper(i -> values()[Math.floorMod(i, values().length)], WandCrystal::ordinal);

    private final int swatch;

    WandCrystal(int swatch) {
        this.swatch = swatch;
    }

    /** RGB for the bench's swatch: the palette's bright middle. */
    public int swatch() {
        return swatch;
    }

    /** The palette strip this crystal is drawn with. */
    public Identifier palette() {
        return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID,
                "textures/item/wand/palette/crystal/" + getSerializedName() + ".png");
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
