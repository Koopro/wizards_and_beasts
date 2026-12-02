package at.koopro.wizardsandbeasts.brew.process;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * The state an ingredient is in when it goes into the pot. A data component on the same item, not a new item.
 *
 * <p>Every form but {@link #RAW} and {@link #MOONPICKED} comes from a tool used in the world:
 * <ul>
 *   <li>knife: {@link #CHOPPED} (daisy roots "chopped evenly", PA7), {@link #SLICED} (caterpillars, PA7),
 *       {@link #SKINNED} (shrivelfigs, PA7), {@link #SHREDDED} (boomslang skin, CS10);</li>
 *   <li>mortar and pestle: {@link #CRUSHED} (snake fangs, PS8; scarab beetles, GF27), {@link #POWDERED}
 *       (bicorn horn, CS10; moonstone, OP12);</li>
 *   <li>silver dagger: {@link #CRUSHED} with more juice (the Prince's sopophorous bean, HBP9) and
 *       {@link #JUICED} (leech juice, PA7).</li>
 * </ul>
 * {@link #MOONPICKED} is fluxweed "picked at the full moon" (CS10): set when the herb is gathered, never by a tool.
 */
public enum PrepForm implements StringRepresentable {
    RAW, CHOPPED, SLICED, SKINNED, SHREDDED, CRUSHED, POWDERED, JUICED, MOONPICKED;

    public static final Codec<PrepForm> CODEC = StringRepresentable.fromEnum(PrepForm::values);

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
