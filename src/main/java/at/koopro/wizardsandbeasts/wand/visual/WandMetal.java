package at.koopro.wizardsandbeasts.wand.visual;

import com.mojang.serialization.Codec;
import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * The metal a wand's fittings are made of, read off how rare its wood is: an ordinary wand is bound in
 * pewter and leather, a rare wood earns silver, and a legendary wood -- or one of a wood's rare
 * constructions, the old ornamented wands -- is gilt. The rest are chosen at the restyle bench.
 *
 * <p>Drawn like an armour trim: the wand's metal parts are one sheet of key greys
 * ({@code textures/item/wand_metal.png}) and each metal is an 8-colour palette strip
 * ({@code textures/item/wand/palette/metal/<name>.png}); {@code WandPaletteTextures} builds the coloured sheet.
 * Every metal but pewter also casts the turned fittings (pommel cap, collar) in metal
 * ({@code wand_metal_fit.png}), so it shows even on a wand with no bands of its own.
 */
@NullMarked
public enum WandMetal implements StringRepresentable {
    PEWTER,
    SILVER,
    GOLD,
    // Added 2026-12-11 for the restyle bench; no wood earns these by rarity. Appended so saved ordinals keep meaning.
    COPPER,
    BRONZE,
    BLACK_IRON,
    ROSE_GOLD;

    public static final Codec<WandMetal> CODEC = StringRepresentable.fromEnum(WandMetal::values);
    public static final StreamCodec<ByteBuf, WandMetal> STREAM_CODEC =
            ByteBufCodecs.idMapper(i -> values()[Math.floorMod(i, values().length)], WandMetal::ordinal);

    /** The palette strip this metal is drawn with. */
    public Identifier palette() {
        return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID,
                "textures/item/wand/palette/metal/" + getSerializedName() + ".png");
    }

    /** Whether the turned fittings are cast in this metal too (pewter wands keep wooden ones). */
    public boolean castsFittings() {
        return this != PEWTER;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * @param rarity    the wood's {@code rarity} as written in its datapack file, or null for an unknown wood
     * @param rareIndex which of the wood's rare constructions the wand is, or -1
     */
    public static WandMetal of(@Nullable String rarity, int rareIndex) {
        if (rareIndex >= 0 || "legendary".equals(rarity)) {
            return GOLD;
        }
        return "rare".equals(rarity) ? SILVER : PEWTER;
    }
}
