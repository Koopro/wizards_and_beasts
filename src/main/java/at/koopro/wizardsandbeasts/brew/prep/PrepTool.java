package at.koopro.wizardsandbeasts.brew.prep;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * The three tools that prepare ingredients in the world (owner 2026-12-01: preparation happens in the world).
 *
 * <p>Each has a beat: hold use, and let go inside the window. Cutting is quick, grinding takes longer, and the
 * silver dagger sits between (documentation/lore/BREWING_CANON.md §B).
 *
 * @param item     the tool's item id path
 * @param windowLo first tick of the good window
 * @param windowHi last tick of the good window
 */
public enum PrepTool implements StringRepresentable {
    KNIFE("potion_knife", 14, 22),
    MORTAR("mortar_and_pestle", 24, 36),
    DAGGER("silver_dagger", 18, 26);

    public static final Codec<PrepTool> CODEC = StringRepresentable.fromEnum(PrepTool::values);

    private final String item;
    private final int windowLo;
    private final int windowHi;

    PrepTool(String item, int windowLo, int windowHi) {
        this.item = item;
        this.windowLo = windowLo;
        this.windowHi = windowHi;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String item() {
        return item;
    }

    public int windowLo() {
        return windowLo;
    }

    public int windowHi() {
        return windowHi;
    }
}
