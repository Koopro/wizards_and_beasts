package at.koopro.wizardsandbeasts.creature;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Set;

/**
 * Which creatures the mod claims are finished.
 *
 * <p>For most of the alpha this list was short: a dozen creatures were built and the rest wore a bulk-generated box rig.
 * The creature remake finished the last of those in December 2026, and since then every creature of the roster is on it.
 * The list stays because it is still a claim, checked file by file, and because a new creature should have to earn its
 * place: natural spawning, the creative-tab spawn eggs, the {@code /wandb beast creature list} report and
 * {@code documentation/KNOWN_ISSUES.md} all read it here.
 *
 * <h2>What "alpha" means here</h2>
 * A creature is on this list when all four hold:
 * <ol>
 *   <li>a hand-built rig with its clips, not a generated box rig;</li>
 *   <li>working AI beyond wander-and-look — either a bespoke entity class or a
 *       {@code CreatureDefinition} carrying real {@code abilities};</li>
 *   <li>a loot table, so killing it is not a no-op;</li>
 *   <li>a bestiary entry that names its {@code entityType}, so encountering it fills a page.</li>
 * </ol>
 *
 * <p>Adding an id here is therefore a claim about four separate things being true, not a label, and
 * {@code AlphaRosterAssetTest} checks all four against the files on disk rather than trusting it.
 *
 * <p>Being on it does not mean a creature is wild. A few never are; {@code WildHabits.NEVER_WILD} says why for each.
 */
@NullMarked
public final class AlphaRoster {

    /** The finished creatures. The first groups carry a note on their signature; the rest are listed by name. */
    public static final Set<String> SHIPPED = Set.of(
            // -- bespoke entity classes --
            "niffler",            // theft + pouch + bonding; wants gold most; digs in badlands
            "bowtruckle",         // lives in a tree and goes for the eyes of anyone who cuts it
            "mooncalf",           // burrowed until the full moon, when the herd gathers and dances
            "thestral",           // grazes, rideable, visible only to those who have seen death
            "inferius",           // a dead player's own body; drags you under, shrinks from fire, obeys who made it
            "phoenix",            // reborn from its ashes; loyal, weeps for its person, sheds feathers
            "unicorn",            // wary of all but the quiet and pure; groomed or found, never killed for hair
            // -- generic entity + CreatureDefinition abilities --
            "ghoul",              // attic haunt
            "hippogriff",         // bow to it; rideable, walks and flies; enrage + dive bomb
            "obscurus",           // tinted smoke-form aerial threat
            "werewolf",           // out only under a full moon; its bite carries the curse
            "basilisk",           // lethal gaze; boss threat
            "occamy",             // choranaptyxic: it resizes to fit the space, hitbox and all
            // -- Hogwarts; one signature each --
            "household_elf",      // serves whoever offers a hand, protects them, freed by clothes
            "peeves",             // throws and mocks, cannot be killed, fears the Bloody Baron
            "giant_squid",        // lifts the drowning out of the water, eats bread, sprays ink
            "three_headed_dog",   // guards a trapdoor; music sends it to sleep
            // -- the ten dragon breeds; one family, one shared kit, one standard --
            "common_welsh_green", // starter dragon, and the wild source of dragon heartstring
            "hungarian_horntail", // apex dragon
            "antipodean_opaleye",
            "chinese_fireball",
            "hebridean_black",
            "norwegian_ridgeback",
            "peruvian_vipertooth",
            "romanian_longhorn",
            "swedish_short_snout",
            "ukrainian_ironbelly",
            // -- the rest of the bestiary, remade between September and December 2026 --
            "abraxan", "acromantula", "aethonan", "ashwinder", "augurey", "billywig", "blast_ended_skrewt",
            "boggart", "bundimun", "centaur", "chimaera", "chizpurfle", "clabbert", "cornish_pixie", "crup",
            "demiguise", "diricawl", "doxy", "dugbog", "erkling", "erumpent", "fairy", "fire_crab", "flobberworm",
            "fwooper", "ghost", "giant", "glumbumble", "gnome", "golden_snidget", "granian", "graphorn", "griffin",
            "grindylow", "hidebehind", "hippocampus", "hodag", "horklump", "horned_serpent", "imp", "jarvey",
            "jobberknoll", "kappa", "kelpie", "knarl", "kneazle", "leprechaun", "lethifold", "lobalug",
            "mackled_malaclaw", "maledictus", "manticore", "matagot", "merperson", "moke", "murtlap", "nogtail",
            "nundu", "owl", "plimpy", "pogrebin", "porlock", "puffskein", "pukwudgie", "pygmy_puff", "qilin",
            "quintaped", "ramora", "red_cap", "reem", "rougarou", "runespoor", "salamander", "sea_serpent", "shrake",
            "snallygaster", "sphinx", "streeler", "swooping_evil", "tebo", "thunderbird", "toad", "troll",
            "wampus_cat", "yeti", "zouwu"
    );

    private AlphaRoster() {}

    /** True when {@code id} is a bare creature id (no namespace) on the alpha roster. */
    public static boolean isAlpha(String id) {
        return SHIPPED.contains(id);
    }

    /** True for this mod's creature ids on the alpha roster; false for anything from another mod. */
    public static boolean isAlpha(@Nullable Identifier id) {
        return id != null && WizardsAndBeastsMod.MODID.equals(id.getNamespace()) && isAlpha(id.getPath());
    }

    public static boolean isAlpha(EntityType<?> type) {
        return isAlpha(BuiltInRegistries.ENTITY_TYPE.getKey(type));
    }

    /** True when this creature may spawn naturally under the {@code ALPHA_ONLY} spawn setting. */
    public static boolean mayNaturallySpawnInAlphaSlice(EntityType<?> type) {
        Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        if (!WizardsAndBeastsMod.MODID.equals(id.getNamespace())) {
            return true;
        }
        return isAlpha(id.getPath());
    }
}
