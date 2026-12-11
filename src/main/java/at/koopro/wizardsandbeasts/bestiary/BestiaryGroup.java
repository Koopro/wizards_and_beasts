package at.koopro.wizardsandbeasts.bestiary;

import net.minecraft.network.chat.Component;

import java.util.Locale;

/**
 * The field journal's eight tabs. A tab gathers related {@link BestiaryCategory categories} so the book has a
 * handful of sections a reader can hold in mind, rather than thirteen; the categories stay what the data says.
 *
 * <p>Pure, so the grouping is tested without a client: every category belongs to exactly one tab.
 */
public enum BestiaryGroup {
    DRAGONS(0x7A2E24, "hungarian_horntail"),
    AIR(0x5F7A8C, "hippogriff"),
    HOOF_AND_CLAW(0x8A7A4A, "unicorn"),
    SMALL(0x7A5A3A, "niffler"),
    WATER(0x2F6A6A, "grindylow"),
    SERPENTS_AND_SPIDERS(0x4F5A2A, "acromantula"),
    BEINGS_AND_SPIRITS(0x4A3F5E, "dementor"),
    OTHERS(0x8A5A7A, "fairy");

    private final int tabColour;
    private final String iconEntry;

    BestiaryGroup(int tabColour, String iconEntry) {
        this.tabColour = tabColour;
        this.iconEntry = iconEntry;
    }

    /** The tab's cloth colour, {@code 0xRRGGBB}. */
    public int tabColour() {
        return tabColour;
    }

    /** The Bestiary entry (path) whose icon marks the tab. */
    public String iconEntry() {
        return iconEntry;
    }

    public Component title() {
        return Component.translatable("bestiary.wizards_and_beasts.group." + name().toLowerCase(Locale.ROOT));
    }

    public static BestiaryGroup of(BestiaryCategory category) {
        return switch (category) {
            case DRAGON -> DRAGONS;
            case WINGED_BEAST, MAGICAL_BIRD -> AIR;
            case EQUINE, LARGE_BEAST, FELINE -> HOOF_AND_CLAW;
            case SMALL_CREATURE -> SMALL;
            case AQUATIC -> WATER;
            case SERPENTINE, ARACHNID -> SERPENTS_AND_SPIDERS;
            case SPECTRAL, CURSED_BEING -> BEINGS_AND_SPIRITS;
            case MAGICAL_CREATURE -> OTHERS;
        };
    }
}
