package at.koopro.wizardsandbeasts.brew.polyjuice;

import at.koopro.wizardsandbeasts.item.brew.BrewItem;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * The colour a Polyjuice bottle turns once somebody's hair is in it.
 *
 * <h2>Canon</h2>
 * <p>The potion is thick dark mud until the last ingredient goes in. Then it froths and changes colour, and the
 * colour "varies depending on the person supplying the last ingredient" (CS12, HP Lexicon). The colour belongs to
 * the person, not to their hair: Harry's hair is black and his potion is gold. So the colour is looked up for the
 * donor. It is never sampled from a skin.
 *
 * <h2>Known donors, then everybody else</h2>
 * <ol>
 *   <li><b>{@link #CANON}</b>: the colours the books name, keyed by the donor's name. A player called
 *       {@code HarryPotter} or {@code Harry_Potter} gets Harry's gold.</li>
 *   <li><b>{@link #PALETTE}</b>: everybody else gets one shade picked by their UUID. The same person always gets the
 *       same shade, on every client and after every restart, because nothing is random and nothing is stored.</li>
 * </ol>
 *
 * <h2>Why nothing new is stored on the bottle</h2>
 * <p>The colour is worked out from the sample that is already on the stack ({@link PolyjuiceSample}). So every
 * bottle that already carries a hair, in any old save, turns its donor's colour without a migration. Only the
 * palette decides, and the palette is code that ships with both sides.
 *
 * <h2>Only Polyjuice</h2>
 * <p>Amortentia reuses the same sample component to mean "aimed at". {@link #liquidColour} checks the brew id first,
 * so an aimed Amortentia keeps its own mother-of-pearl colour.
 */
@NullMarked
public final class PolyjuiceEssence {

    /**
     * One colour from the books, with where it is written.
     *
     * @param settled false when the sources disagree and the colour is a provisional decision rather than canon.
     *                Such a shade may be changed later without that counting as a canon fix
     */
    public record Shade(int rgb, String source, boolean settled) {}

    private static final Shade CRABBE = new Shade(0x4E3A22,
            "CS12: \"a dark, murky brown\" as quoted on fan sites; the HP Lexicon says \"sickly yellow\". "
                    + "Provisional (owner 2026-12-05): brown kept until the book text is checked",
            false);

    /**
     * Colours named in the books, by normalised donor name ({@link #normalise}).
     *
     * <p>Only colours with a citation go here. Millicent Bulstrode, Reg Cattermole, Albert Runcorn and Bellatrix
     * Lestrange were all used as donors, but no reliable source gives their potion a colour.
     *
     * <p>Crabbe is the one shade that is <b>not settled</b> ({@link Shade#settled()}): sources disagree, and brown
     * is a provisional decision, not established canon.
     */
    public static final Map<String, Shade> CANON = Map.of(
            "harrypotter", new Shade(0xFFD23C, "DH4: \"a clear, bright gold\"", true),
            "gregorygoyle", new Shade(0x8F8A3E, "CS12: \"the khaki colour of a bogey\"", true),
            "goyle", new Shade(0x8F8A3E, "CS12: \"the khaki colour of a bogey\"", true),
            "vincentcrabbe", CRABBE,
            "crabbe", CRABBE,
            "mafaldahopkirk", new Shade(0xDF73FF, "DH12: \"a pleasant heliotrope colour\"", true),
            "hopkirk", new Shade(0xDF73FF, "DH12: \"a pleasant heliotrope colour\"", true));

    /**
     * Shades for everybody canon does not name. Fan extrapolation: the books say only that the colour depends on the
     * person.
     *
     * <p>Kept clear of the canon shades, so gold stays Harry's, and clear of the mud, so a bottle with a hair in it
     * always looks changed. Twelve, so two players in the same room rarely share one.
     */
    public static final List<Integer> PALETTE = List.of(
            0x3E8C84, // teal
            0xC4566E, // rose
            0x5468B4, // periwinkle
            0x6FA03A, // moss
            0xB4582E, // rust
            0x7A3F80, // plum
            0x86BCE0, // sky
            0xD8B878, // sand
            0x2F9E6A, // jade
            0xE07A5F, // coral
            0x4A4FA8, // indigo
            0xB8D86A  // pale lime
    );

    private PolyjuiceEssence() {}

    /** The colour of a bottle holding this person's hair. 24-bit RGB. */
    public static int colourOf(UUID donor, String donorName) {
        Shade canon = CANON.get(normalise(donorName));
        if (canon != null) {
            return canon.rgb();
        }
        return PALETTE.get(paletteIndex(donor, PALETTE.size()));
    }

    /**
     * What colour the liquid in this bottle is. 24-bit RGB.
     *
     * <p>Polyjuice with a hair in it takes the donor's colour. Everything else, including Polyjuice still waiting for
     * a hair and an aimed Amortentia, keeps {@code brewColour}.
     *
     * @param brewId     the bottle's {@code brew_id}, or null for a bare bottle
     * @param sample     the bottle's sample; {@link PolyjuiceSample#NONE} when it has none
     * @param brewColour the brew's own colour, used whenever the donor does not decide
     */
    public static int liquidColour(@Nullable String brewId, PolyjuiceSample sample, int brewColour) {
        if (!BrewItem.POLYJUICE.equals(brewId) || !sample.isPresent()) {
            return brewColour & 0xFFFFFF;
        }
        return colourOf(sample.id().orElseThrow(), sample.name());
    }

    /**
     * Reads the sample only for Polyjuice. The tint source calls this for every brew bottle on screen every frame,
     * and every other brew answers without parsing anything.
     */
    public static int liquidColour(ItemStack stack, @Nullable String brewId, int brewColour) {
        if (!BrewItem.POLYJUICE.equals(brewId)) {
            return brewColour & 0xFFFFFF;
        }
        return liquidColour(brewId, PolyjuiceSample.read(stack), brewColour);
    }

    /** {@code "Harry_Potter"}, {@code "harry potter"} and {@code "HarryPotter"} all become {@code "harrypotter"}. */
    static String normalise(String name) {
        StringBuilder out = new StringBuilder(name.length());
        for (char c : name.toLowerCase(Locale.ROOT).toCharArray()) {
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')) {
                out.append(c);
            }
        }
        return out.toString();
    }

    /**
     * A stable index from a UUID.
     *
     * <p>Spelled out rather than {@code UUID.hashCode()}, so the shade cannot change under anybody's feet. The mix
     * is MurmurHash3's 64-bit finaliser, which spreads offline-mode UUIDs too: those differ only in a few bits.
     */
    static int paletteIndex(UUID id, int size) {
        long h = id.getMostSignificantBits() ^ Long.rotateLeft(id.getLeastSignificantBits(), 32);
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return (int) Math.floorMod(h, (long) size);
    }
}
