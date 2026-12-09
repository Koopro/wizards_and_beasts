package at.koopro.wizardsandbeasts.heritage;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A magical people: who a character is born among, what their body is, and how their magic comes to them.
 *
 * <p>Not a character class. A heritage carries <b>no</b> flat bonus for being what it is — Wizardkind, the baseline,
 * carries nothing at all. The only numbers here describe bodies canon describes as physically different: a giant's
 * size and hide, a centaur's frame, the small stature of goblins and house-elves. Everything else a heritage means is
 * a trait with a name ({@link HeritageTraits}), shown to the player in words.
 *
 * <p>Lycanthropy and the Obscurus are not heritages: they happen to a witch or wizard. See {@link MagicalCondition}.
 */
public enum Heritage {
    WIZARDKIND("wizardkind", "Wizardkind",
            "Born with the gift of magic, wielders of wands and ancient knowledge. "
                    + "The most numerous of the magical peoples, organised into ministries and governed by the International Confederation of Wizards.",
            true, MagicSource.WAND, 0, 0, 0, SizeCategory.NORMAL, 0xFFAA88FF, true),

    GOBLIN("goblin", "Goblin",
            "An ancient people of mettle and mathematics, reviled by outdated wand law yet indispensable to wizarding commerce. "
                    + "They remember every slight of wand legislation and forge some of the subtlest magical metalwork in Europe.",
            false, MagicSource.INNATE, -2, 0, 0, SizeCategory.SMALL, 0xFF887744, false),

    HOUSE_ELF("house_elf", "House-Elf",
            "A magical species bound by generations-old compulsions until given proper clothing; their domestic magic is so potent it can slip wards that stop adult wizards cold. "
                    + "A freed elf such as Dobby proved how fiercely loyal — and dangerous — independence can be.",
            false, MagicSource.INNATE, -4, 0, 0, SizeCategory.SMALL, 0xFF88AACC, false),

    VEELA("veela", "Veela",
            "Golden-haired beings whose dance can bewitch the unwary and whose anger may yield blazing, birdlike fury. "
                    + "Diplomatic treaties count their allure among the hazards of international tournaments.",
            // Open since the heritage remake P4a (owner 2026-12-02): the part-Veela lineages, wand users like Fleur.
            true, MagicSource.HYBRID, 0, 0, 0, SizeCategory.NORMAL, 0xFFFFCCEE, true),

    GIANT("giant", "Giant",
            "Colossal near-human folk once common across Europe, driven into the mountains by wizards and dwindled by their own bloody feuds. "
                    + "One Stunner will not drop them; it takes several at once (Order of the Phoenix, ch. 31).",
            // Wand use is decided per lineage: a half-giant is raised and trained as a witch or wizard — Hagrid keeps
            // his broken wand in his umbrella, Madame Maxime heads Beauxbatons — while full giants and clan wardens
            // carry no_wand (documentation/lore/CANON_AUDIT.md C-5).
            // Open since the heritage remake P4a: the half-giant lineage only (Hagrid, Madame Maxime).
            true, MagicSource.HYBRID, 20, 0, 6, SizeCategory.LARGE, 0xFF667744, true),

    CENTAUR("centaur", "Centaur",
            "Proud half-equine forest-dwellers who scorn being servants of humans yet read futures in the wheeling stars. "
                    + "The centaurs of the Forbidden Forest kept their own chief, their own law, and answered insult with arrows.",
            false, MagicSource.INNATE, 6, 0.03, 0, SizeCategory.LARGE, 0xFF886633, false),

    VAMPIRE("vampire", "Vampire",
            "Undead predators spoken of in earnest Ministry pamphlets alongside more theatrical Muggle tales; they move among polite society only where dusk and diplomacy allow. "
                    + "Their strength is matched by traditions of daylight and superstitions they cannot wholly dismiss.",
            true, MagicSource.HYBRID, 0, 0, 0, SizeCategory.NORMAL, 0xFF330055, false),

    MERPEOPLE("merpeople", "Merpeople",
            "Selkies of Scottish lochs, merrows of Irish seas and sirens of warm Greek waters share a love of deep water and a disdain for surface Ministry classification. "
                    + "The Hogwarts lake selkies keep their own chieftainess, their own law, and a song that only sounds right below the surface.",
            false, MagicSource.INNATE, 0, 0, 0, SizeCategory.NORMAL, 0xFF2288AA, false);

    private static final Map<String, Heritage> BY_ID = new HashMap<>();

    static {
        for (Heritage type : values()) {
            BY_ID.put(type.id, type);
        }
    }

    private final String id;
    private final String displayName;
    private final String description;
    private final boolean canUseWand;
    private final MagicSource magicSource;
    private final double baseHealth;
    private final double baseSpeed;
    private final double baseArmor;
    private final SizeCategory sizeCategory;
    private final int color;
    private final boolean alphaAvailable;
    private List<HeritageVariant> subtypes;

    Heritage(String id, String displayName, String description,
            boolean canUseWand, MagicSource magicSource,
            double baseHealth, double baseSpeed, double baseArmor,
            SizeCategory sizeCategory, int color, boolean alphaAvailable) {
        this.id = id;
        this.displayName = displayName;
        this.description = description;
        this.canUseWand = canUseWand;
        this.magicSource = magicSource;
        this.baseHealth = baseHealth;
        this.baseSpeed = baseSpeed;
        this.baseArmor = baseArmor;
        this.sizeCategory = sizeCategory;
        this.color = color;
        this.alphaAvailable = alphaAvailable;
    }

    public String getId() { return id; }
    public String getDisplayName() { return displayName; }

    /**
     * Authoring-time English prose. This is the source {@link
     * at.koopro.wizardsandbeasts.datagen.ModLanguageProvider} emits as the value of
     * {@link #getDescriptionTranslationKey()}; runtime consumers must resolve the key instead so
     * the text stays translatable. Mirrors
     * {@link at.koopro.wizardsandbeasts.heritage.profession.ProfessionNode#getDescription()}.
     */
    public String getDescription() { return description; }

    public boolean canUseWand() { return canUseWand; }
    public MagicSource getMagicSource() { return magicSource; }
    public double getBaseHealth() { return baseHealth; }
    public double getBaseSpeed() { return baseSpeed; }
    public double getBaseArmor() { return baseArmor; }
    public SizeCategory getSizeCategory() { return sizeCategory; }
    public int getColor() { return color; }
    public boolean isAlphaAvailable() { return alphaAvailable; }

    public String getTranslationKey() {
        return "type." + WizardsAndBeastsMod.MODID + "." + id;
    }

    /** Lang key holding {@link #getDescription()}; same {@code .desc} shape as {@code ProfessionNode}. */
    public String getDescriptionTranslationKey() {
        return getTranslationKey() + ".desc";
    }

    public List<HeritageVariant> getSubtypes() {
        if (subtypes == null) {
            subtypes = new ArrayList<>();
            for (HeritageVariant sub : HeritageVariant.values()) {
                if (sub.getParentHeritage() == this) {
                    subtypes.add(sub);
                }
            }
        }
        return subtypes;
    }

    @Nullable
    public static Heritage byId(String id) {
        return BY_ID.get(id);
    }
}
