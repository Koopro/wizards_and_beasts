package at.koopro.wizardsandbeasts.datagen;

import at.koopro.wizardsandbeasts.heritage.Heritage;
import at.koopro.wizardsandbeasts.heritage.HeritageVariant;
import at.koopro.wizardsandbeasts.heritage.profession.ProfessionNode;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.common.data.LanguageProvider;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;

public class ModLanguageProvider extends LanguageProvider {
    public ModLanguageProvider(PackOutput output) {
        super(output, WizardsAndBeastsMod.MODID, "en_us");
    }

    @Override
    protected void addTranslations() {
        creativeTabs();
        at.koopro.wizardsandbeasts.registry.FurnitureBlocks.NAMES.forEach((id, name) ->
                add("block." + WizardsAndBeastsMod.MODID + "." + id, name));
        add("entity." + WizardsAndBeastsMod.MODID + ".seat", "Seat");
        add("entity." + WizardsAndBeastsMod.MODID + ".flying_book", "Flying Book");
        for (int i = 0; i < at.koopro.wizardsandbeasts.registry.FurnitureBlocks.PORTRAITS.size(); i++) {
            String id = at.koopro.wizardsandbeasts.registry.FurnitureBlocks.PORTRAITS.get(i);
            add("painting." + WizardsAndBeastsMod.MODID + "." + id + ".title",
                    at.koopro.wizardsandbeasts.registry.FurnitureBlocks.PORTRAIT_TITLES.get(i));
            add("painting." + WizardsAndBeastsMod.MODID + "." + id + ".author", "A Hogwarts portraitist");
        }
        at.koopro.wizardsandbeasts.registry.ArchitectureBlocks.PIECES.forEach(piece -> add(piece.block().get(), piece.name()));
        for (var f : at.koopro.wizardsandbeasts.registry.WoodFittings.WOODS) {
            String w = f.displayName();
            add(f.door().get(), w + " Door");
            add(f.trapdoor().get(), w + " Trapdoor");
            add(f.fence().get(), w + " Fence");
            add(f.gate().get(), w + " Fence Gate");
            add(f.button().get(), w + " Button");
            add(f.plate().get(), w + " Pressure Plate");
            add(f.sign().get(), w + " Sign");
            add(f.wallSign().get(), w + " Wall Sign");
            add(f.hangingSign().get(), w + " Hanging Sign");
            add(f.wallHangingSign().get(), w + " Wall Hanging Sign");
            add(f.shelf().get(), w + " Shelf");
            add(f.pottedSapling().get(), "Potted " + w + " Sapling");
        }
        for (var b : at.koopro.wizardsandbeasts.registry.WoodBoats.ALL) {
            add(b.boatItem().get(), b.displayName() + " Boat");
            add(b.chestBoatItem().get(), b.displayName() + " Boat with Chest");
            add(b.boat().get(), b.displayName() + " Boat");
            add(b.chestBoat().get(), b.displayName() + " Boat with Chest");
        }
        for (var d : at.koopro.wizardsandbeasts.registry.WoodFittings.DOORS) {
            add(d.door().get(), d.name() + " Door");
            add(d.trapdoor().get(), d.name() + " Trapdoor");
        }
        debugTools();
        elder();
        yew();
        holly();
        newWandwoods();
        wand();
        keybindings();
        containerTitles();
        debugEditorKeys();
        maraudersMapItems();
        currency();
        entities();
        dataConfiguredCreatures();
        bespokeCreatures();
        rowan();
        wizardingItems();
        trunkBlocks();
        wizardingBlocks();
        paintingVariants();
        unclassifiedCreatureGrade();
        heritageLore();
        professionTree();
        trunkArchetypes();
        trunkTiers();
        pocketDimensionBlocks();
        pocketConfiguratorGui();
        ministryOfMagic();
        hogwartsCastle();
        diagonAlley();
        hogsmeade();
        gringottsBank();
        modules();
        recipeViewer();
    }

    private void creativeTabs() {
        // Creative tab
        add("itemGroup." + WizardsAndBeastsMod.MODID + ".main", "Wizards & Beasts");
        add("generator.wizards_and_beasts.landscapes", "Wizarding Landscapes");
        add("biome.wizards_and_beasts.sea_cliffs", "Sea Cliffs");
        add("biome.wizards_and_beasts.rocky_isles", "Rocky Isles");
        add("biome.wizards_and_beasts.highland_heath", "Highland Heath");
        add("biome.wizards_and_beasts.highland_pinewood", "Highland Pinewood");
        add("biome.wizards_and_beasts.gorge", "Gorge");
        add("biome.wizards_and_beasts.gorge_woods", "Gorge Woods");
        add("biome.wizards_and_beasts.ancient_forest", "Ancient Forest");
        add("biome.wizards_and_beasts.forest_glade", "Forest Glade");
        add("biome.wizards_and_beasts.cauldron_mountain", "Cauldron Mountain");
        add("biome.wizards_and_beasts.hidden_valley", "Hidden Valley");
        add("biome.wizards_and_beasts.underground_lake", "Underground Lake");
        add("itemGroup." + WizardsAndBeastsMod.MODID + ".decorative_blocks", "Wizards & Beasts: Decorative Blocks");

    }

    private void debugTools() {
        // Debug tools
        add("item.wizards_and_beasts.debug_wand", "Debug Wand");
        add("item.wizards_and_beasts.debug_wand.desc", "Developer testing wand for debug actions.");

    }

    private void elder() {
        // Elder
        add("block.wizards_and_beasts.elder_log", "Elder Log");
        add("block.wizards_and_beasts.stripped_elder_log", "Stripped Elder Log");
        add("block.wizards_and_beasts.elder_wood", "Elder Wood");
        add("block.wizards_and_beasts.stripped_elder_wood", "Stripped Elder Wood");
        add("block.wizards_and_beasts.elder_planks", "Elder Planks");
        add("block.wizards_and_beasts.elder_slab", "Elder Slab");
        add("block.wizards_and_beasts.elder_stairs", "Elder Stairs");
        add("block.wizards_and_beasts.elder_leaves", "Elder Leaves");
        add("block.wizards_and_beasts.elder_sapling", "Elder Sapling");

    }

    private void yew() {
        // Yew
        add("block.wizards_and_beasts.yew_log", "Yew Log");
        add("block.wizards_and_beasts.stripped_yew_log", "Stripped Yew Log");
        add("block.wizards_and_beasts.yew_wood", "Yew Wood");
        add("block.wizards_and_beasts.stripped_yew_wood", "Stripped Yew Wood");
        add("block.wizards_and_beasts.yew_planks", "Yew Planks");
        add("block.wizards_and_beasts.yew_slab", "Yew Slab");
        add("block.wizards_and_beasts.yew_stairs", "Yew Stairs");
        add("block.wizards_and_beasts.yew_leaves", "Yew Leaves");
        add("block.wizards_and_beasts.yew_sapling", "Yew Sapling");

    }

    private void holly() {
        // Holly
        add("block.wizards_and_beasts.holly_log", "Holly Log");
        add("block.wizards_and_beasts.stripped_holly_log", "Stripped Holly Log");
        add("block.wizards_and_beasts.holly_wood", "Holly Wood");
        add("block.wizards_and_beasts.stripped_holly_wood", "Stripped Holly Wood");
        add("block.wizards_and_beasts.holly_planks", "Holly Planks");
        add("block.wizards_and_beasts.holly_slab", "Holly Slab");
        add("block.wizards_and_beasts.holly_stairs", "Holly Stairs");
        add("block.wizards_and_beasts.holly_leaves", "Holly Leaves");
        add("block.wizards_and_beasts.holly_sapling", "Holly Sapling");

    }


    /**
     * The five species that had wand-wood definitions and wandmaking recipes but no blocks.
     * Written out rather than looped to match the four above it; these keys are worth grepping.
     */
    private void newWandwoods() {
        // Ash
        add("block.wizards_and_beasts.ash_log", "Ash Log");
        add("block.wizards_and_beasts.stripped_ash_log", "Stripped Ash Log");
        add("block.wizards_and_beasts.ash_wood", "Ash Wood");
        add("block.wizards_and_beasts.stripped_ash_wood", "Stripped Ash Wood");
        add("block.wizards_and_beasts.ash_planks", "Ash Planks");
        add("block.wizards_and_beasts.ash_slab", "Ash Slab");
        add("block.wizards_and_beasts.ash_stairs", "Ash Stairs");
        add("block.wizards_and_beasts.ash_leaves", "Ash Leaves");
        add("block.wizards_and_beasts.ash_sapling", "Ash Sapling");

        // Blackthorn
        add("block.wizards_and_beasts.blackthorn_log", "Blackthorn Log");
        add("block.wizards_and_beasts.stripped_blackthorn_log", "Stripped Blackthorn Log");
        add("block.wizards_and_beasts.blackthorn_wood", "Blackthorn Wood");
        add("block.wizards_and_beasts.stripped_blackthorn_wood", "Stripped Blackthorn Wood");
        add("block.wizards_and_beasts.blackthorn_planks", "Blackthorn Planks");
        add("block.wizards_and_beasts.blackthorn_slab", "Blackthorn Slab");
        add("block.wizards_and_beasts.blackthorn_stairs", "Blackthorn Stairs");
        add("block.wizards_and_beasts.blackthorn_leaves", "Blackthorn Leaves");
        add("block.wizards_and_beasts.blackthorn_sapling", "Blackthorn Sapling");

        // Hawthorn
        add("block.wizards_and_beasts.hawthorn_log", "Hawthorn Log");
        add("block.wizards_and_beasts.stripped_hawthorn_log", "Stripped Hawthorn Log");
        add("block.wizards_and_beasts.hawthorn_wood", "Hawthorn Wood");
        add("block.wizards_and_beasts.stripped_hawthorn_wood", "Stripped Hawthorn Wood");
        add("block.wizards_and_beasts.hawthorn_planks", "Hawthorn Planks");
        add("block.wizards_and_beasts.hawthorn_slab", "Hawthorn Slab");
        add("block.wizards_and_beasts.hawthorn_stairs", "Hawthorn Stairs");
        add("block.wizards_and_beasts.hawthorn_leaves", "Hawthorn Leaves");
        add("block.wizards_and_beasts.hawthorn_sapling", "Hawthorn Sapling");

        // Walnut
        add("block.wizards_and_beasts.walnut_log", "Walnut Log");
        add("block.wizards_and_beasts.stripped_walnut_log", "Stripped Walnut Log");
        add("block.wizards_and_beasts.walnut_wood", "Walnut Wood");
        add("block.wizards_and_beasts.stripped_walnut_wood", "Stripped Walnut Wood");
        add("block.wizards_and_beasts.walnut_planks", "Walnut Planks");
        add("block.wizards_and_beasts.walnut_slab", "Walnut Slab");
        add("block.wizards_and_beasts.walnut_stairs", "Walnut Stairs");
        add("block.wizards_and_beasts.walnut_leaves", "Walnut Leaves");
        add("block.wizards_and_beasts.walnut_sapling", "Walnut Sapling");

        // Willow
        add("block.wizards_and_beasts.willow_log", "Willow Log");
        add("block.wizards_and_beasts.stripped_willow_log", "Stripped Willow Log");
        add("block.wizards_and_beasts.willow_wood", "Willow Wood");
        add("block.wizards_and_beasts.stripped_willow_wood", "Stripped Willow Wood");
        add("block.wizards_and_beasts.willow_planks", "Willow Planks");
        add("block.wizards_and_beasts.willow_slab", "Willow Slab");
        add("block.wizards_and_beasts.willow_stairs", "Willow Stairs");
        add("block.wizards_and_beasts.willow_leaves", "Willow Leaves");
        add("block.wizards_and_beasts.willow_sapling", "Willow Sapling");

    }

    private void wand() {
        // Wand
        add("item.wizards_and_beasts.wand", "Wand");
        add("item.wizards_and_beasts.wand.desc", "Channel and cast your selected spell.");
        add("item.wizards_and_beasts.phoenix_feather", "Phoenix Feather");
        add("item.wizards_and_beasts.phoenix_feather.desc", "Rare wand core material with bright magical affinity.");
        add("item.wizards_and_beasts.dragon_heartstring", "Dragon Heartstring");
        add("item.wizards_and_beasts.dragon_heartstring.desc", "Powerful wand core material with strong output.");
        add("item.wizards_and_beasts.unicorn_hair", "Unicorn Hair");
        add("item.wizards_and_beasts.unicorn_hair.desc", "Stable wand core material prized for consistency.");
        add("item.wizards_and_beasts.thestral_tail_hair", "Thestral Tail Hair");
        add("item.wizards_and_beasts.thestral_tail_hair.desc", "Unusual wand core tied to difficult magic.");
        add("item.wizards_and_beasts.veela_hair", "Veela Hair");
        add("item.wizards_and_beasts.veela_hair.desc", "Alluring but temperamental core known for swift casting.");
        add("item.wizards_and_beasts.troll_whisker", "Troll Whisker");
        add("item.wizards_and_beasts.troll_whisker.desc", "A stubborn core with brute force and rough control.");
        add("item.wizards_and_beasts.wampus_cat_hair", "Wampus Cat Hair");
        add("item.wizards_and_beasts.wampus_cat_hair.desc", "North American core linked to strong dueling focus.");
        add("item.wizards_and_beasts.thunderbird_tail_feather", "Thunderbird Tail Feather");
        add("item.wizards_and_beasts.thunderbird_tail_feather.desc", "Powerful long-range core with broad magical reach.");
        add("item.wizards_and_beasts.rougarou_hair", "Rougarou Hair");
        add("item.wizards_and_beasts.rougarou_hair.desc", "A Dark-leaning core: strong in the Dark Arts, slow to trust.");
        add("item.wizards_and_beasts.white_river_monster_spine", "White River Monster Spine");
        add("item.wizards_and_beasts.white_river_monster_spine.desc", "The longest reach of any core; heavy-handed and wild.");

    }

    private void keybindings() {
        // Keybindings
        add("key.categories.wizards_and_beasts.spells", "Wizards & Beasts Spells");
        add("key.wizards_and_beasts.spell_up", "Spell Slot Up");
        add("key.wizards_and_beasts.spell_right", "Spell Slot Right");
        add("key.wizards_and_beasts.spell_down", "Spell Slot Down");
        add("key.wizards_and_beasts.spell_left", "Spell Slot Left");
        add("key.wizards_and_beasts.spell_menu", "Spell Menu");
        add("key.wizards_and_beasts.skill_menu", "Skill Tree");
        add("key.wizards_and_beasts.apparate", "Apparate");
        add("key.wizards_and_beasts.legilimency", "Legilimency");
        add("key.wizards_and_beasts.obscurial_toggle", "Toggle Obscurial Form");
        add("key.wizards_and_beasts.obscurial_stress_vent", "Obscurial Stress Vent");
        add("screen.wizards_and_beasts.skill_tree.title", "Skills");
        add("screen.wizards_and_beasts.skill_tree.points", "Skill Points");
        add("screen.wizards_and_beasts.skill_tree.hint", "Drag to pan, click node to unlock");
        add("screen.wizards_and_beasts.skill_tree.level", "Level");
        add("screen.wizards_and_beasts.skill_tree.cost", "Cost");
        add("screen.wizards_and_beasts.skill_tree.prereq", "Prereq");
        add("screen.wizards_and_beasts.skill_tree.prereq_met", "Met");
        add("screen.wizards_and_beasts.skill_tree.prereq_missing", "Missing");
        add("screen.wizards_and_beasts.skill_tree.click_unlock", "Click to unlock");
        add("screen.wizards_and_beasts.skill_tree.cannot_unlock", "Cannot unlock yet");
        add("screen.wizards_and_beasts.skill_tree.earned", "Earned");
        add("screen.wizards_and_beasts.skill_tree.spent", "Spent");
        add("screen.wizards_and_beasts.skill_tree.progress", "Tree");
        add("screen.wizards_and_beasts.skill_tree.need_points", "Need");
        add("screen.wizards_and_beasts.skill_tree.unlocked", "Unlocked");
        add("screen.wizards_and_beasts.skill_tree.maxed", "Maxed");
        add("screen.wizards_and_beasts.skill_tree.control.zoom_in", "Zoom in");
        add("screen.wizards_and_beasts.skill_tree.control.zoom_out", "Zoom out");
        add("screen.wizards_and_beasts.skill_tree.control.recenter", "Back to your path");
        // The goblin and elf webs wear the same star-chart skin as the wizard one, so their
        // regions need constellation names too — without them the canvas drew the raw lang key
        // over the cluster.
        add("skilltree.region.goblin_craft.constellation", "Fornix");
        add("skilltree.region.elf_bond.constellation", "Vinculum");
        add("skilltree.region.sealed.tooltip", "Sealed — this constellation does not answer to your blood.");
        add("screen.wizards_and_beasts.skill_access_denied.title", "This path is closed to you");
        add("screen.wizards_and_beasts.skill_access_denied.ok", "All right");
        add("screen.wizards_and_beasts.skill_access_denied.no_type", "Choose your type first.");
        add("screen.wizards_and_beasts.skill_access_denied.muggle_like", "Muggles and non-wand users cannot open this skill tree.");
        add("screen.wizards_and_beasts.skill_access_denied.generic_error", "Unable to open this screen for your current state.");
        add("screen.wizards_and_beasts.goblin_skills.title", "Goblin Mastery");
        add("screen.wizards_and_beasts.goblin_skills.placeholder", "Goblin-specific progression screen (coming next).");
        add("screen.wizards_and_beasts.goblin_skills.section_ledger", "Guild Ledger");
        add("screen.wizards_and_beasts.goblin_skills.hint", "Metals, contracts, and vault craft disciplines.");
        add("screen.wizards_and_beasts.elf_skills.title", "House-Elf Arts");
        add("screen.wizards_and_beasts.elf_skills.placeholder", "House-elf specific progression screen (coming next).");
        add("screen.wizards_and_beasts.elf_skills.section_threads", "Binding Threads");
        add("screen.wizards_and_beasts.elf_skills.hint", "Service, household wards, and quiet magic disciplines.");

    }

    private void containerTitles() {
        // Container titles
        add("container.wizards_and_beasts.hermiones_bag", "Hermione's Bag");

    }

    private void debugEditorKeys() {
        // Debug editor keybindings
        add("key.categories.wizards_and_beasts.wardrobe", "Wizards & Beasts Wardrobe");
        add("key.wizards_and_beasts.hood_toggle", "Toggle Hood");
        add("message.wizards_and_beasts.hood_up", "Hood up.");
        add("message.wizards_and_beasts.hood_down", "Hood down.");
        add("tooltip.wizards_and_beasts.hood_up", "Hood up — press the hood key to lower it.");
        add("tooltip.wizards_and_beasts.hood_down", "Hood down — press the hood key to raise it.");
        add("key.categories.wizards_and_beasts.debug", "Wizards & Beasts Debug");
        add("key.wizards_and_beasts.debug_toggle", "Toggle Model Debug Editor");
        add("key.wizards_and_beasts.debug_export", "Export Debug Transforms");
        add("key.wizards_and_beasts.debug_model_mode", "Switch Vanilla/GeckoLib Mode");

    }

    private void maraudersMapItems() {
        // Marauder's Map items
        add("item.wizards_and_beasts.marauders_map", "Marauder's Map");
        add("item.wizards_and_beasts.marauders_map.desc", "A magical map that can track nearby movement.");
        add("item.wizards_and_beasts.parchment", "Parchment");
        add("item.wizards_and_beasts.parchment.desc", "Blank parchment used in wizarding crafting.");
        add("item.wizards_and_beasts.ink_bottle", "Ink Bottle");
        add("item.wizards_and_beasts.ink_bottle.desc", "A bottle of ink for writing magical notes.");
        add("item.wizards_and_beasts.torn_spell_page", "Torn Spell Page");
        add("item.wizards_and_beasts.potion_recipe_page", "Potion Recipe Page");
        add("item.wizards_and_beasts.potion_recipe_page.desc", "A leaf out of somebody's potions book.");
        add("item.wizards_and_beasts.torn_spell_page.desc", "A single leaf out of somebody else's spellbook.");
        add("item.wizards_and_beasts.broom", "Broom");
        add("item.wizards_and_beasts.broom.desc", "A flying broom for quick travel through the skies.");

    }

    private void currency() {
        // Currency
        add("item.wizards_and_beasts.knut", "Knut");
        add("item.wizards_and_beasts.knut.desc", "A small bronze wizarding coin.");
        add("item.wizards_and_beasts.sickle", "Sickle");
        add("item.wizards_and_beasts.sickle.desc", "A silver wizarding coin of medium value.");
        add("item.wizards_and_beasts.galleon", "Galleon");
        add("item.wizards_and_beasts.galleon.desc", "A gold wizarding coin of high value.");
        add("item.wizards_and_beasts.counterfeit_galleon", "Counterfeit Galleon");
        add("item.wizards_and_beasts.counterfeit_galleon.tooltip", "A counterfeit Galleon. Gringotts enchantments render this coin worthless - it will be refused by any legitimate vendor.");
        add("item.wizards_and_beasts.leprechaun_gold", "Leprechaun Gold");
        add("item.wizards_and_beasts.leprechaun_gold.desc", "Shimmering coinage that fades after a short while.");
        add("item.wizards_and_beasts.dragot", "Dragot");
        add("item.wizards_and_beasts.dragot.desc", "An alternative wizarding currency for regional trade.");

    }

    private void entities() {
        // Entities
        // "Teller" is only one of the four Gringotts roles it now spawns as; the registry id stays
        // goblin_teller because it is world-facing.
        add("entity.wizards_and_beasts.goblin_teller", "Gringotts Goblin");
        add("entity.wizards_and_beasts.niffler", "Niffler");
        add("item.wizards_and_beasts.goblin_teller_spawn_egg", "Goblin Teller Spawn Egg");
        add("item.wizards_and_beasts.niffler_spawn_egg", "Niffler Spawn Egg");
        add("item.wizards_and_beasts.goblin_teller_spawn_egg.desc", "Spawns a Goblin Teller for testing and encounters.");
        add("item.wizards_and_beasts.niffler_spawn_egg.desc", "Spawns a mischievous Niffler.");
    }

    private void dataConfiguredCreatures() {
        // Every data-configured creature: entity name derived from the manifest id.
        // Bestiary display names live in the hand-authored en_us; these cover name tags,
        // death messages and spawn-egg fallbacks.
        for (var spec : at.koopro.wizardsandbeasts.registry.ModCreatures.MANIFEST) {
            add("entity.wizards_and_beasts." + spec.id(), creatureName(spec.id()));
        }
        // Bespoke (not manifest-driven): three-headed multi-part entity, see RunespoorEntity.
        add("entity.wizards_and_beasts.runespoor", "Runespoor");
    }

    /** A creature's name from its id, except where the name has a hyphen or the id had to differ from it. */
    private static String creatureName(String id) {
        return switch (id) {
            case "household_elf" -> "House-Elf";   // house_elf is the player form's rig
            case "three_headed_dog" -> "Three-Headed Dog";
            default -> titleCase(id);
        };
    }

    private void bespokeCreatures() {
        // Bespoke (not manifest-driven): per-viewer facing-based visibility, see HidebehindEntity.
        add("entity.wizards_and_beasts.hidebehind", "Hidebehind");
        // Bespoke: the body of a dead player, see InferiusEntity.
        add("entity.wizards_and_beasts.inferius", "Inferius");
        add("entity.wizards_and_beasts.inferius.of", "Inferius of %s");

    }

    private void rowan() {
        // Rowan
        add("block.wizards_and_beasts.rowan_log", "Rowan Log");
        add("block.wizards_and_beasts.stripped_rowan_log", "Stripped Rowan Log");
        add("block.wizards_and_beasts.rowan_wood", "Rowan Wood");
        add("block.wizards_and_beasts.stripped_rowan_wood", "Stripped Rowan Wood");
        add("block.wizards_and_beasts.rowan_planks", "Rowan Planks");
        add("block.wizards_and_beasts.rowan_slab", "Rowan Slab");
        add("block.wizards_and_beasts.rowan_stairs", "Rowan Stairs");
        add("block.wizards_and_beasts.rowan_leaves", "Rowan Leaves");
        add("block.wizards_and_beasts.rowan_sapling", "Rowan Sapling");

    }

    private void wizardingItems() {
        // Wizarding World — items
        add("item.wizards_and_beasts.brew", "Brew");
        add("item.wizards_and_beasts.brew.desc", "A bottled brew infused with custom potion effects.");
        add("item.wizards_and_beasts.butterbeer", "Butterbeer");
        add("item.wizards_and_beasts.butterbeer.desc", "Sweet wizarding drink with a mild restorative kick.");
        add("item.wizards_and_beasts.conjured_spoiled_food", "Conjured Spoiled Food");
        add("item.wizards_and_beasts.conjured_spoiled_food.tooltip", "This food was conjured against Gamp's Law. It is inedible and will spoil if not disposed of.");
        add("item.wizards_and_beasts.pumpkin_juice", "Pumpkin Juice");
        add("item.wizards_and_beasts.pumpkin_juice.desc", "A hearty pumpkin drink to restore hunger.");
        add("item.wizards_and_beasts.chocolate_frog", "Chocolate Frog");
        add("item.wizards_and_beasts.chocolate_frog.desc", "A jumping confection loved by young witches and wizards.");
        add("item.wizards_and_beasts.famous_wizard_card", "Famous Wizard Card");
        add("item.wizards_and_beasts.famous_wizard_card.desc", "Collectible card featuring famous magical figures.");
        add("item.wizards_and_beasts.famous_wizard_card.blank", "Blank card");
        add("item.wizards_and_beasts.famous_wizard_card.number", "%s · No. %s of %s");
        for (at.koopro.wizardsandbeasts.card.CardRarity rarity
                : at.koopro.wizardsandbeasts.card.CardRarity.values()) {
            add(rarity.translationKey(), switch (rarity) {
                case COMMON -> "Common";
                case UNCOMMON -> "Uncommon";
                case RARE -> "Rare";
                case LEGENDARY -> "Legendary";
            });
        }
        // Generated from the roster rather than transcribed: a wizard added to WizardCards without
        // a name here would otherwise ship as a raw translation key on the card.
        for (at.koopro.wizardsandbeasts.card.WizardCard card
                : at.koopro.wizardsandbeasts.card.WizardCards.ALL) {
            add(card.nameKey(), card.name());
            add(card.achievementKey(), card.achievement());
        }
        add("item.wizards_and_beasts.bertie_botts_every_flavour_beans", "Bertie Bott's Every Flavour Beans");
        add("item.wizards_and_beasts.bertie_botts_every_flavour_beans.desc", "Candy beans with wildly unpredictable flavors.");
        add("item.wizards_and_beasts.droobles_best_blowing_gum", "Drooble's Best Blowing Gum");
        add("item.wizards_and_beasts.droobles_best_blowing_gum.desc", "Bubble gum that feels strangely buoyant.");
        add("item.wizards_and_beasts.firewhisky", "Firewhisky");
        add("item.wizards_and_beasts.firewhisky.desc", "Strong drink with power and side effects.");
        add("item.wizards_and_beasts.gillyweed", "Gillyweed");
        add("item.wizards_and_beasts.gillyweed.desc", "Aquatic herb that helps breathing underwater.");
        add("item.wizards_and_beasts.dirigible_plum", "Dirigible Plum");
        add("item.wizards_and_beasts.dirigible_plum.desc", "Odd fruit that can make you feel lighter.");
        add("item.wizards_and_beasts.treacle_tart", "Treacle Tart");
        add("item.wizards_and_beasts.treacle_tart.desc", "Sticky tart favored as a hearty wizarding dessert.");
        add("item.wizards_and_beasts.pumpkin_pasty", "Pumpkin Pasty");
        add("item.wizards_and_beasts.pumpkin_pasty.desc", "Warm pastry packed with sweetened pumpkin filling.");
        add("item.wizards_and_beasts.fizzing_whizzbee", "Fizzing Whizzbee");
        add("item.wizards_and_beasts.fizzing_whizzbee.desc", "Honey candy that gives you a light spring in your step.");
        add("item.wizards_and_beasts.peppermint_toad", "Peppermint Toad");
        add("item.wizards_and_beasts.peppermint_toad.desc", "Minty chocolate sweet that leaves you feeling quick on your feet.");
        add("item.wizards_and_beasts.blood_lollipop", "Blood-Flavoured Lollipop");
        add("item.wizards_and_beasts.blood_lollipop.desc", "From the shelf of unusual tastes. Vampires like them.");
        add("item.wizards_and_beasts.dittany", "Dittany");
        add("item.wizards_and_beasts.dittany.desc", "Healing herb used in restorative remedies.");
        add("item.wizards_and_beasts.occamy_eggshell", "Occamy Eggshell");
        add("item.wizards_and_beasts.occamy_eggshell.desc", "Rare alchemical material from magical creatures.");
        add("item.wizards_and_beasts.hidebehind_shadow_essence", "Hidebehind Shadow Essence");
        add("item.wizards_and_beasts.hidebehind_shadow_essence.desc", "A wisp of the creature's own concealment.");
        add("item.wizards_and_beasts.hidebehind_claw", "Hidebehind Claw");
        add("item.wizards_and_beasts.hidebehind_claw.desc", "Curved and vicious, built for a strike from behind.");
        add("item.wizards_and_beasts.ghoul_slime", "Ghoul Slime");
        add("item.wizards_and_beasts.ghoul_slime.desc", "Faintly damp residue from an attic-dwelling ghoul.");
        add("item.wizards_and_beasts.golden_snidget_feather", "Golden Snidget Feather");
        add("item.wizards_and_beasts.golden_snidget_feather.desc", "From a near-extinct, exquisitely fast bird.");
        add("item.wizards_and_beasts.granian_hair", "Granian Hair");
        add("item.wizards_and_beasts.granian_hair.desc", "Coarse hair from the fastest winged horse breed.");
        add("item.wizards_and_beasts.horned_serpent_gem", "Horned Serpent Gem");
        add("item.wizards_and_beasts.horned_serpent_gem.desc", "A softly glowing gem, once set in a serpent's brow.");
        add("item.wizards_and_beasts.pukwudgie_venom_sac", "Pukwudgie Venom Sac");
        add("item.wizards_and_beasts.pukwudgie_venom_sac.desc", "Potent poison, harvested with great care.");
        add("item.wizards_and_beasts.yeti_fur", "Yeti Fur");
        add("item.wizards_and_beasts.yeti_fur.desc", "Thick, frost-white fur from the Himalayan Yeti.");
        add("item.wizards_and_beasts.matagot_essence", "Matagot Essence");
        add("item.wizards_and_beasts.matagot_essence.desc", "A shimmering trace left behind by a splitting Matagot.");
        add("item.wizards_and_beasts.bezoar", "Bezoar");
        add("item.wizards_and_beasts.bezoar.desc", "A powerful antidote against many poisons.");
        add("item.wizards_and_beasts.demiguise_hair", "Demiguise Hair");
        add("item.wizards_and_beasts.demiguise_hair.desc", "Elusive material used in advanced wizarding craft.");
        add("item.wizards_and_beasts.mooncalf_dung", "Mooncalf Dung");
        add("item.wizards_and_beasts.mooncalf_dung.desc", "Useful fertilizer for magical plants.");
        add("item.wizards_and_beasts.erumpent_horn", "Erumpent Horn");
        add("item.wizards_and_beasts.erumpent_horn.desc", "Volatile horn fragment used as a throwable item.");
        add("item.wizards_and_beasts.mandrake", "Mandrake");
        add("item.wizards_and_beasts.mandrake.desc", "Magical plant ingredient with potent properties.");
        add("item.wizards_and_beasts.mandrake_seeds", "Mandrake Seeds");
        add("item.wizards_and_beasts.remembrall", "Remembrall");
        add("item.wizards_and_beasts.remembrall.desc", "A glass orb that helps recall forgotten things.");
        add("item.wizards_and_beasts.omnioculars", "Omnioculars");
        add("item.wizards_and_beasts.omnioculars.desc", "Magical binoculars for enhanced long-range viewing.");
        add("item.wizards_and_beasts.deluminator", "Deluminator");
        add("item.wizards_and_beasts.deluminator.desc", "Device that manipulates nearby light sources.");
        add("item.wizards_and_beasts.deluminator.stored_lights", "Stored Lights: %s/%s");
        add("item.wizards_and_beasts.time_turner", "Time-Turner");
        add("item.wizards_and_beasts.time_turner.desc", "Hold to wind it, one turn a second; let go to go back that many hours to where you stood.");
        add("item.wizards_and_beasts.sneakoscope", "Sneakoscope");
        add("item.wizards_and_beasts.sneakoscope.desc", "Spins and warns when trouble is nearby.");
        add("item.wizards_and_beasts.portkey", "Portkey");
        add("item.wizards_and_beasts.portkey.desc", "Sneak-use on a block to set it. Hold it with everyone who is coming: one journey, then it is spent.");
        add("item.wizards_and_beasts.portkey.unlinked", "Sneak-use on a block to link a destination.");
        add("item.wizards_and_beasts.portkey.linked", "Linked: %s, %s, %s");
    }

    private void trunkBlocks() {
        // All trunks + Newt's Case are placed blocks now — block.* keys.
        add("block.wizards_and_beasts.enchanted_trunk", "Enchanted Trunk");
        add("block.wizards_and_beasts.expanded_trunk", "Expanded Trunk");
        add("block.wizards_and_beasts.masters_trunk", "Master's Trunk");
        add("block.wizards_and_beasts.moodys_trunk", "Moody's Seven-Lock Trunk");
        add("block.wizards_and_beasts.newts_case_item", "Newt's Case");
        add("item.wizards_and_beasts.ministry_license_scroll", "Ministry License Scroll");
        add("item.wizards_and_beasts.trunk_access_mode.sealed", "Sealed to the owner. None may enter uninvited.");
        add("item.wizards_and_beasts.trunk_access_mode.keyed", "Entry granted to those holding a Sympathetic Key.");
        add("item.wizards_and_beasts.trunk_access_mode.open", "Unguarded. Any witch or wizard may enter.");
        add("item.wizards_and_beasts.enchanted_trunk.desc",
                "Undetectable Extension Charm focus. Use to enter or leave the bound pocket; sneak-use cycles archetype and access.");
        add("item.wizards_and_beasts.invisibility_cloak", "Invisibility Cloak");
        add("item.wizards_and_beasts.invisibility_cloak.desc", "Wear in the Back slot to blend from sight.");
        add("item.wizards_and_beasts.deathly_hallow_cloak", "Deathly Hallow Cloak");
        add("item.wizards_and_beasts.deathly_hallow_cloak.desc", "Legendary cloak that completely hides you from other players.");
        add("item.wizards_and_beasts.peruvian_instant_darkness_powder", "Peruvian Instant Darkness Powder");
        add("item.wizards_and_beasts.peruvian_instant_darkness_powder.desc", "Throwable powder that creates sudden visual disruption.");
        add("item.wizards_and_beasts.decoy_detonator", "Decoy Detonator");
        add("item.wizards_and_beasts.decoy_detonator.desc", "Thrown prank tool that distracts nearby targets.");
        add("item.wizards_and_beasts.extendable_ears", "Extendable Ears");
        add("item.wizards_and_beasts.extendable_ears.desc", "Magical ears used for sneaky long-range listening.");
        add("item.wizards_and_beasts.floo_powder", "Floo Powder");
        // No `.desc` here. Floo Powder's description is three tooltip lines that spell out the order
        // of the ritual (name the cold hearth, then light it, then step into the flames in front), and
        // it lives with the rest of the Floo prose in the hand-authored en_us.json. processResources
        // lets main win on conflict, so a copy here would not change what a player reads — it would
        // only be a second place to edit that silently does nothing.
        add("gamps_law.wizards_and_beasts.food_conjuration", "Gamp's Law forbids conjuring food from nothing. Magic can only duplicate what already exists.");
        add("gamps_law.wizards_and_beasts.currency_conjuration", "The goblins of Gringotts have long ensured that wizarding coin cannot be conjured. This spell yields only worthless imitation.");
        add("gamps_law.wizards_and_beasts.life_creation", "To create life is beyond the reach of magic. Even the darkest wizard cannot overrule this law.");
        add("gamps_law.wizards_and_beasts.love_conjuration", "Love cannot be conjured. What this magic can imitate is obsession, and obsession is not love.");
        add("gamps_law.wizards_and_beasts.information_genesis", "Magic cannot conjure knowledge that has no source in the world.");

    }

    private void wizardingBlocks() {
        // Wizarding World — blocks
        add("block.wizards_and_beasts.devils_snare", "Devil's Snare");
        add("block.wizards_and_beasts.mandrake_crop", "Mandrake");
        add("block.wizards_and_beasts.mallowsweet", "Mallowsweet");
        add("block.wizards_and_beasts.gryffindor_banner", "Gryffindor Banner");
        add("block.wizards_and_beasts.slytherin_banner", "Slytherin Banner");
        add("block.wizards_and_beasts.ravenclaw_banner", "Ravenclaw Banner");
        add("block.wizards_and_beasts.hufflepuff_banner", "Hufflepuff Banner");
        add("block.wizards_and_beasts.floating_candle", "Floating Candle");
        add("block.wizards_and_beasts.brass_cauldron", "Brass Cauldron");
        add("block.wizards_and_beasts.wizarding_copper_cauldron", "Copper Cauldron");
        add("block.wizards_and_beasts.pewter_cauldron", "Pewter Cauldron");
        add("block.wizards_and_beasts.floo_grate", "Floo Grate");
        add("block.wizards_and_beasts.spell_teacher", "Study Lectern");
        add("block.wizards_and_beasts.unlit_torch", "Unlit Torch");
        add("block.wizards_and_beasts.unlit_wall_torch", "Unlit Wall Torch");
        add("block.wizards_and_beasts.unlit_copper_torch", "Unlit Copper Torch");
        add("block.wizards_and_beasts.unlit_copper_wall_torch", "Unlit Copper Wall Torch");
        add("block.wizards_and_beasts.unlit_soul_torch", "Unlit Soul Torch");
        add("block.wizards_and_beasts.unlit_soul_wall_torch", "Unlit Soul Wall Torch");
        add("block.wizards_and_beasts.unlit_lantern", "Unlit Lantern");
        add("block.wizards_and_beasts.unlit_copper_lantern", "Unlit Copper Lantern");
        add("block.wizards_and_beasts.unlit_soul_lantern", "Unlit Soul Lantern");
        add("block.wizards_and_beasts.unlit_glowstone", "Unlit Glowstone");

        add("entity.wizards_and_beasts.wizarding_thrown", "Thrown wizarding item");
        add("subtitles.wizards_and_beasts.broom_crash", "Broom crashes");
        add("ui.wizards_and_beasts.type_selection.coming_soon", "Coming Soon (Alpha)");
        add("message.wizards_and_beasts.type_selection.coming_soon", "\u00A7cThis type is coming soon in alpha.");

    }

    private void paintingVariants() {
        // Moving portraits (painting variants)
        add("painting.wizards_and_beasts.portrait_fat_lady.title", "The Fat Lady");
        add("painting.wizards_and_beasts.portrait_fat_lady.author", "Hogwarts");
        add("painting.wizards_and_beasts.portrait_gryffindor_common.title", "Gryffindor Common Room Portrait");
        add("painting.wizards_and_beasts.portrait_gryffindor_common.author", "Hogwarts");
        add("painting.wizards_and_beasts.portrait_slytherin_common.title", "Slytherin Dungeon Portrait");
        add("painting.wizards_and_beasts.portrait_slytherin_common.author", "Hogwarts");
        add("painting.wizards_and_beasts.portrait_ravenclaw_common.title", "Ravenclaw Tower Portrait");
        add("painting.wizards_and_beasts.portrait_ravenclaw_common.author", "Hogwarts");
        add("painting.wizards_and_beasts.portrait_hufflepuff_common.title", "Hufflepuff Cellar Portrait");
        add("painting.wizards_and_beasts.portrait_hufflepuff_common.author", "Hogwarts");
        add("painting.wizards_and_beasts.portrait_black_family.title", "The Black Family");
        add("painting.wizards_and_beasts.portrait_black_family.author", "Unknown");
        add("painting.wizards_and_beasts.portrait_sir_cadogan.title", "Sir Cadogan");
        add("painting.wizards_and_beasts.portrait_sir_cadogan.author", "Hogwarts");

    }

    private void unclassifiedCreatureGrade() {
        // Shown in place of the X-glyph grade for creatures with no Ministry classification.
        add("bestiary.wizards_and_beasts.rating.unclassified", "Unclassified");

    }

    private void heritageLore() {
        // Heritage lore. The enums stay the authoring surface; the runtime resolves these keys.
        for (Heritage heritage : Heritage.values()) {
            add(heritage.getDescriptionTranslationKey(), heritage.getDescription());
        }
        for (HeritageVariant variant : HeritageVariant.values()) {
            add(variant.getDescriptionTranslationKey(), variant.getDescription());
        }

    }

    private void professionTree() {
        // Profession tree
        for (ProfessionNode node : ProfessionNode.values()) {
            add(node.getTranslationKey(), node.getDisplayName());
            add(node.getDescriptionTranslationKey(), node.getDescription());
        }
        add("screen.wizards_and_beasts.profession_tree.title", "Professions");
        add("screen.wizards_and_beasts.profession_tree.points", "Profession Points");

    }

    private void trunkArchetypes() {
        // Trunk archetypes
        add("trunk.archetype.wizards_and_beasts.scamander_sanctuary", "Scamander's Sanctuary");
        add("trunk.archetype.wizards_and_beasts.field_camp", "Field Camp");
        add("trunk.archetype.wizards_and_beasts.ministry_standard", "Ministry Standard");
        add("trunk.archetype.wizards_and_beasts.safehouse", "Safehouse");
        add("trunk.archetype.wizards_and_beasts.astronomers_retreat", "Astronomer's Retreat");

    }

    private void trunkTiers() {
        // Trunk tiers
        add("trunk.tier.wizards_and_beasts.tier_1", "Standard Extension");
        add("trunk.tier.wizards_and_beasts.tier_2", "Greater Extension");
        add("trunk.tier.wizards_and_beasts.tier_3", "Archmaster Extension");

    }

    private void pocketDimensionBlocks() {
        // Pocket dimension blocks
        add("block.wizards_and_beasts.warding_stone", "Warding Stone");
        add("block.wizards_and_beasts.pocket_configurator", "Expansion Focus");

    }

    private void pocketConfiguratorGui() {
        // Pocket configurator GUI
        add("gui.wizards_and_beasts.pocket_configurator.title", "Expansion Focus");
        add("gui.wizards_and_beasts.pocket_configurator.size", "Size");
        add("gui.wizards_and_beasts.pocket_configurator.biome", "Biome");
        add("gui.wizards_and_beasts.pocket_configurator.apply", "Apply");

    }

    private void ministryOfMagic() {
        // Ministry of Magic
        add("block.wizards_and_beasts.ministry_black_marble", "Ministry Black Marble");
        add("block.wizards_and_beasts.ministry_black_marble_slab", "Ministry Black Marble Slab");
        add("block.wizards_and_beasts.ministry_black_marble_stairs", "Ministry Black Marble Stairs");
        add("block.wizards_and_beasts.ministry_black_marble_wall", "Ministry Black Marble Wall");
        add("block.wizards_and_beasts.ministry_black_marble_pillar", "Ministry Marble Pillar");
        add("block.wizards_and_beasts.ministry_black_marble_tiles", "Ministry Marble Tiles");
        add("block.wizards_and_beasts.ministry_black_marble_tiles_slab", "Ministry Marble Tiles Slab");
        add("block.wizards_and_beasts.ministry_black_marble_tiles_stairs", "Ministry Marble Tiles Stairs");
        add("block.wizards_and_beasts.ministry_gilded_black_marble", "Gilded Black Marble");
        add("block.wizards_and_beasts.ministry_gilded_black_marble_slab", "Gilded Black Marble Slab");
        add("block.wizards_and_beasts.ministry_gilded_black_marble_stairs", "Gilded Black Marble Stairs");
        add("block.wizards_and_beasts.ministry_gilded_black_marble_wall", "Gilded Black Marble Wall");
        add("block.wizards_and_beasts.ministry_gilded_trim", "Ministry Gilded Trim");
        add("block.wizards_and_beasts.ministry_dark_tile", "Ministry Dark Tile");
        add("block.wizards_and_beasts.ministry_dark_tile_slab", "Ministry Dark Tile Slab");
        add("block.wizards_and_beasts.ministry_dark_tile_stairs", "Ministry Dark Tile Stairs");
        add("block.wizards_and_beasts.ministry_floor_tile", "Ministry Floor Tile");
        add("block.wizards_and_beasts.ministry_floor_tile_slab", "Ministry Floor Tile Slab");
        add("block.wizards_and_beasts.ministry_wall_panel", "Ministry Wall Panel");

    }

    private void hogwartsCastle() {
        // Hogwarts Castle
        add("block.wizards_and_beasts.hogwarts_stone", "Hogwarts Stone");
        add("block.wizards_and_beasts.hogwarts_stone_slab", "Hogwarts Stone Slab");
        add("block.wizards_and_beasts.hogwarts_stone_stairs", "Hogwarts Stone Stairs");
        add("block.wizards_and_beasts.hogwarts_stone_wall", "Hogwarts Stone Wall");
        add("block.wizards_and_beasts.hogwarts_stone_bricks", "Hogwarts Stone Bricks");
        add("block.wizards_and_beasts.hogwarts_stone_bricks_slab", "Hogwarts Stone Bricks Slab");
        add("block.wizards_and_beasts.hogwarts_stone_bricks_stairs", "Hogwarts Stone Bricks Stairs");
        add("block.wizards_and_beasts.hogwarts_stone_bricks_wall", "Hogwarts Stone Bricks Wall");
        add("block.wizards_and_beasts.hogwarts_cracked_stone_bricks", "Cracked Hogwarts Stone Bricks");
        add("block.wizards_and_beasts.hogwarts_mossy_stone_bricks", "Mossy Hogwarts Stone Bricks");
        add("block.wizards_and_beasts.hogwarts_mossy_stone_bricks_slab", "Mossy Hogwarts Stone Bricks Slab");
        add("block.wizards_and_beasts.hogwarts_mossy_stone_bricks_stairs", "Mossy Hogwarts Stone Bricks Stairs");
        add("block.wizards_and_beasts.hogwarts_mossy_stone_bricks_wall", "Mossy Hogwarts Stone Bricks Wall");
        add("block.wizards_and_beasts.hogwarts_stone_pillar", "Hogwarts Stone Pillar");
        add("block.wizards_and_beasts.hogwarts_dark_stone", "Hogwarts Dark Stone");
        add("block.wizards_and_beasts.hogwarts_dark_stone_slab", "Hogwarts Dark Stone Slab");
        add("block.wizards_and_beasts.hogwarts_dark_stone_stairs", "Hogwarts Dark Stone Stairs");
        add("block.wizards_and_beasts.hogwarts_dark_stone_wall", "Hogwarts Dark Stone Wall");
        add("block.wizards_and_beasts.hogwarts_flagstone", "Hogwarts Flagstone");
        add("block.wizards_and_beasts.hogwarts_flagstone_slab", "Hogwarts Flagstone Slab");
        add("block.wizards_and_beasts.hogwarts_floor_tile", "Hogwarts Floor Tile");
        add("block.wizards_and_beasts.hogwarts_floor_tile_slab", "Hogwarts Floor Tile Slab");
        add("block.wizards_and_beasts.enchanted_ceiling_tile", "Enchanted Ceiling Tile");

    }

    private void diagonAlley() {
        // Diagon Alley
        add("block.wizards_and_beasts.diagon_brick", "Diagon Alley Brick");
        add("block.wizards_and_beasts.diagon_brick_slab", "Diagon Alley Brick Slab");
        add("block.wizards_and_beasts.diagon_brick_stairs", "Diagon Alley Brick Stairs");
        add("block.wizards_and_beasts.diagon_brick_wall", "Diagon Alley Brick Wall");
        add("block.wizards_and_beasts.diagon_brick_tiles", "Diagon Brick Tiles");
        add("block.wizards_and_beasts.diagon_brick_tiles_slab", "Diagon Brick Tiles Slab");
        add("block.wizards_and_beasts.diagon_brick_tiles_stairs", "Diagon Brick Tiles Stairs");
        add("block.wizards_and_beasts.diagon_worn_brick", "Worn Diagon Brick");
        add("block.wizards_and_beasts.diagon_worn_brick_slab", "Worn Diagon Brick Slab");
        add("block.wizards_and_beasts.diagon_worn_brick_stairs", "Worn Diagon Brick Stairs");
        add("block.wizards_and_beasts.diagon_worn_brick_wall", "Worn Diagon Brick Wall");
        add("block.wizards_and_beasts.diagon_cobblestone", "Diagon Cobblestone");
        add("block.wizards_and_beasts.diagon_cobblestone_slab", "Diagon Cobblestone Slab");
        add("block.wizards_and_beasts.diagon_cobblestone_stairs", "Diagon Cobblestone Stairs");
        add("block.wizards_and_beasts.diagon_cobblestone_wall", "Diagon Cobblestone Wall");
        add("block.wizards_and_beasts.diagon_shopfront_wood", "Diagon Shopfront Wood");
        add("block.wizards_and_beasts.diagon_shopfront_wood_slab", "Diagon Shopfront Wood Slab");
        add("block.wizards_and_beasts.diagon_shopfront_wood_stairs", "Diagon Shopfront Wood Stairs");
        add("block.wizards_and_beasts.diagon_shopfront_planks", "Diagon Shopfront Planks");
        add("block.wizards_and_beasts.diagon_shopfront_planks_slab", "Diagon Shopfront Planks Slab");
        add("block.wizards_and_beasts.diagon_shopfront_planks_stairs", "Diagon Shopfront Planks Stairs");
        add("block.wizards_and_beasts.diagon_painted_wood_green", "Painted Wood (Green)");
        add("block.wizards_and_beasts.diagon_painted_wood_green_slab", "Painted Wood Slab (Green)");
        add("block.wizards_and_beasts.diagon_painted_wood_green_stairs", "Painted Wood Stairs (Green)");
        add("block.wizards_and_beasts.diagon_painted_wood_purple", "Painted Wood (Purple)");
        add("block.wizards_and_beasts.diagon_painted_wood_purple_slab", "Painted Wood Slab (Purple)");
        add("block.wizards_and_beasts.diagon_painted_wood_purple_stairs", "Painted Wood Stairs (Purple)");
        add("block.wizards_and_beasts.diagon_street_stone", "Diagon Street Stone");
        add("block.wizards_and_beasts.diagon_street_stone_slab", "Diagon Street Stone Slab");
        add("block.wizards_and_beasts.diagon_street_stone_pressure_plate", "Diagon Street Stone Pressure Plate");

    }

    private void hogsmeade() {
        // Hogsmeade
        add("block.wizards_and_beasts.hogsmeade_stone", "Hogsmeade Stone");
        add("block.wizards_and_beasts.hogsmeade_stone_slab", "Hogsmeade Stone Slab");
        add("block.wizards_and_beasts.hogsmeade_stone_stairs", "Hogsmeade Stone Stairs");
        add("block.wizards_and_beasts.hogsmeade_stone_wall", "Hogsmeade Stone Wall");
        add("block.wizards_and_beasts.hogsmeade_stone_bricks", "Hogsmeade Stone Bricks");
        add("block.wizards_and_beasts.hogsmeade_stone_bricks_slab", "Hogsmeade Stone Bricks Slab");
        add("block.wizards_and_beasts.hogsmeade_stone_bricks_stairs", "Hogsmeade Stone Bricks Stairs");
        add("block.wizards_and_beasts.hogsmeade_stone_bricks_wall", "Hogsmeade Stone Bricks Wall");
        add("block.wizards_and_beasts.hogsmeade_worn_stone", "Worn Hogsmeade Stone");
        add("block.wizards_and_beasts.hogsmeade_worn_stone_slab", "Worn Hogsmeade Stone Slab");
        add("block.wizards_and_beasts.hogsmeade_worn_stone_stairs", "Worn Hogsmeade Stone Stairs");
        add("block.wizards_and_beasts.hogsmeade_worn_stone_wall", "Worn Hogsmeade Stone Wall");
        add("block.wizards_and_beasts.three_broomsticks_timber", "Three Broomsticks Timber");
        add("block.wizards_and_beasts.three_broomsticks_timber_slab", "Three Broomsticks Timber Slab");
        add("block.wizards_and_beasts.three_broomsticks_timber_stairs", "Three Broomsticks Timber Stairs");
        add("block.wizards_and_beasts.three_broomsticks_planks", "Three Broomsticks Planks");
        add("block.wizards_and_beasts.three_broomsticks_planks_slab", "Three Broomsticks Planks Slab");
        add("block.wizards_and_beasts.three_broomsticks_planks_stairs", "Three Broomsticks Planks Stairs");
        add("block.wizards_and_beasts.honeydukes_pastel_pink", "Honeydukes Pastel Pink");
        add("block.wizards_and_beasts.honeydukes_pastel_pink_slab", "Honeydukes Pastel Pink Slab");
        add("block.wizards_and_beasts.honeydukes_pastel_pink_stairs", "Honeydukes Pastel Pink Stairs");
        add("block.wizards_and_beasts.honeydukes_pastel_yellow", "Honeydukes Pastel Yellow");
        add("block.wizards_and_beasts.honeydukes_pastel_yellow_slab", "Honeydukes Pastel Yellow Slab");
        add("block.wizards_and_beasts.honeydukes_pastel_yellow_stairs", "Honeydukes Pastel Yellow Stairs");
        add("block.wizards_and_beasts.hogsmeade_roof_tile", "Hogsmeade Roof Tile");
        add("block.wizards_and_beasts.hogsmeade_roof_tile_slab", "Hogsmeade Roof Tile Slab");
        add("block.wizards_and_beasts.hogsmeade_roof_tile_stairs", "Hogsmeade Roof Tile Stairs");
        add("block.wizards_and_beasts.hogsmeade_chimney_brick", "Hogsmeade Chimney Brick");
        add("block.wizards_and_beasts.hogsmeade_chimney_brick_slab", "Hogsmeade Chimney Brick Slab");
        add("block.wizards_and_beasts.hogsmeade_chimney_brick_stairs", "Hogsmeade Chimney Brick Stairs");
        add("block.wizards_and_beasts.hogsmeade_chimney_brick_wall", "Hogsmeade Chimney Brick Wall");

    }

    private void gringottsBank() {
        // Gringotts Bank
        add("block.wizards_and_beasts.gringotts_white_marble", "Gringotts White Marble");
        add("block.wizards_and_beasts.gringotts_white_marble_slab", "Gringotts White Marble Slab");
        add("block.wizards_and_beasts.gringotts_white_marble_stairs", "Gringotts White Marble Stairs");
        add("block.wizards_and_beasts.gringotts_white_marble_wall", "Gringotts White Marble Wall");
        add("block.wizards_and_beasts.gringotts_white_marble_pillar", "Gringotts Marble Pillar");
        add("block.wizards_and_beasts.gringotts_white_marble_tiles", "Gringotts Marble Tiles");
        add("block.wizards_and_beasts.gringotts_white_marble_tiles_slab", "Gringotts Marble Tiles Slab");
        add("block.wizards_and_beasts.gringotts_white_marble_tiles_stairs", "Gringotts Marble Tiles Stairs");
        add("block.wizards_and_beasts.gringotts_pale_marble", "Gringotts Pale Marble");
        add("block.wizards_and_beasts.gringotts_pale_marble_slab", "Gringotts Pale Marble Slab");
        add("block.wizards_and_beasts.gringotts_pale_marble_stairs", "Gringotts Pale Marble Stairs");
        add("block.wizards_and_beasts.gringotts_pale_marble_wall", "Gringotts Pale Marble Wall");
        add("block.wizards_and_beasts.gringotts_gold_trim", "Gringotts Gold Trim");
        add("block.wizards_and_beasts.gringotts_iron_vault_stone", "Iron Vault Stone");
        add("block.wizards_and_beasts.gringotts_iron_vault_stone_slab", "Iron Vault Stone Slab");
        add("block.wizards_and_beasts.gringotts_iron_vault_stone_stairs", "Iron Vault Stone Stairs");
        add("block.wizards_and_beasts.gringotts_iron_vault_stone_wall", "Iron Vault Stone Wall");
        add("block.wizards_and_beasts.gringotts_vault_bricks", "Vault Bricks");
        add("block.wizards_and_beasts.gringotts_vault_bricks_slab", "Vault Bricks Slab");
        add("block.wizards_and_beasts.gringotts_vault_bricks_stairs", "Vault Bricks Stairs");
        add("block.wizards_and_beasts.gringotts_vault_bricks_wall", "Vault Bricks Wall");
        add("block.wizards_and_beasts.gringotts_goblin_stonework", "Goblin Stonework");
        add("block.wizards_and_beasts.gringotts_goblin_stonework_slab", "Goblin Stonework Slab");
        add("block.wizards_and_beasts.gringotts_goblin_stonework_stairs", "Goblin Stonework Stairs");
        add("block.wizards_and_beasts.gringotts_goblin_stonework_wall", "Goblin Stonework Wall");
        add("block.wizards_and_beasts.gringotts_counting_floor", "Counting House Floor");
        add("block.wizards_and_beasts.gringotts_counting_floor_slab", "Counting House Floor Slab");
    }

    /** "hungarian_horntail" -> "Hungarian Horntail". */
    private static String titleCase(String id) {
        StringBuilder out = new StringBuilder(id.length());
        for (String word : id.split("_")) {
            if (!out.isEmpty()) {
                out.append(' ');
            }
            out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return out.toString();
    }

    /**
     * Module display names and the message shown when a switched-off module's content is used.
     *
     * <p>These arrived with the module content gating pass and were written straight into the
     * hand-maintained en_us. They belong here: datagen is the convention for keys this mod introduces,
     * and it keeps them next to the enum they describe.</p>
     */
    /**
     * Recipe-viewer category text.
     *
     * <p>The Wandmaker's Bench category reuses the block's own name rather than coining a second one. Only
     * brewing needs a title of its own, and it carries Wizarding World terminology, so the English value
     * is a marked placeholder for Christian rather than something invented here. The tier line beneath it
     * is mechanical UI and is written normally.</p>
     */
    private void recipeViewer() {
        add("gui.wizards_and_beasts.jei.cauldron_brewing", "Cauldron Brewing");
        add("gui.wizards_and_beasts.jei.cauldron_brewing.tier", "Requires: %s");
    }

    private void modules() {
        add("message.wizards_and_beasts.module.content_disabled", "%s is switched off here.");
        add("module.wizards_and_beasts.apparition.name", "Apparition");
        add("module.wizards_and_beasts.wands.name", "Wands");
        add("module.wizards_and_beasts.wands_and_spells.name", "Wands & Spells");
        add("module.wizards_and_beasts.skill_trees.name", "Skill Trees");
        add("module.wizards_and_beasts.proficiency.name", "Spell Proficiency");
        add("module.wizards_and_beasts.dark_arts.name", "The Dark Arts");
        add("module.wizards_and_beasts.player_abilities.name", "Player Abilities");
        add("module.wizards_and_beasts.creatures.name", "Magical Creatures");
        add("module.wizards_and_beasts.bestiary.name", "Bestiary");
        add("module.wizards_and_beasts.broom_flight.name", "Broom Flight");
        add("module.wizards_and_beasts.pocket_dimensions.name", "Pocket Dimensions");
        add("module.wizards_and_beasts.owls.name", "O.W.L.s");
        add("module.wizards_and_beasts.floo_network.name", "Floo Network");
        add("module.wizards_and_beasts.azkaban.name", "Azkaban");
        add("module.wizards_and_beasts.character_sheet.name", "Character Sheet");
        add("module.wizards_and_beasts.player_stats.name", "Player Stats");
        add("module.wizards_and_beasts.structures.name", "Structures");
        add("module.wizards_and_beasts.handbook.name", "Ministry Handbook");
        add("module.wizards_and_beasts.ministry.name", "Ministry of Magic");
        add("module.wizards_and_beasts.chamber_of_secrets.name", "Chamber of Secrets");
        add("module.wizards_and_beasts.settlements.name", "Settlements");
        add("module.wizards_and_beasts.knight_bus.name", "Knight Bus");
        add("module.wizards_and_beasts.gringotts.name", "Gringotts");
        add("module.wizards_and_beasts.gringotts.desc", "Wizarding currency, vault balances and the vault commands. The decorative bank blocks belong to Structures.");
        add("module.wizards_and_beasts.wandwood.name", "Wandwood");
        add("module.wizards_and_beasts.wandwood.desc", "The elder, holly, rowan and yew trees and every block cut from them.");
        add("module.wizards_and_beasts.magizoology.name", "Magizoology");
        add("module.wizards_and_beasts.magizoology.desc", "Beast drops, magical herbs and brewed potions — what the creatures leave behind, rather than the creatures themselves.");
        add("module.wizards_and_beasts.wizarding_food.name", "Wizarding Food");
        add("module.wizards_and_beasts.wizarding_food.desc", "Butterbeer, Chocolate Frogs, Every Flavour Beans and the rest of the sweet trolley.");
        add("module.wizards_and_beasts.artefacts.name", "Magical Artefacts");
        add("module.wizards_and_beasts.artefacts.desc", "Portable gear that is neither wand nor broom nor Dark artefact: the Marauder's Map, Time-Turner, cloaks and the Deluminator.");
        add("module.wizards_and_beasts.furnishings.name", "Furnishings");
        add("module.wizards_and_beasts.furnishings.desc", "House banners, cauldrons, floating candles and magical plants.");
        add("module.wizards_and_beasts.scholarship.name", "Scholarship");
        add("module.wizards_and_beasts.scholarship.desc", "Parchment, ink and the lore tomes that grant Knowledge and O.W.L. credit.");

        // --- Wizarding armour: robes, hats and masks ---------------------------
        add("itemGroup.wizards_and_beasts.apparel", "Wizards & Beasts: Robes & Hats");
        add("item.wizards_and_beasts.student_robe_chest", "Student Robe");
        add("item.wizards_and_beasts.student_robe_chest.desc", "Standard Hogwarts school robe. Plain black, no house colours.");
        add("item.wizards_and_beasts.student_robe_legs", "Student Trousers");
        add("item.wizards_and_beasts.student_robe_legs.desc", "School-issue trousers, cut for the robe worn over them.");
        add("item.wizards_and_beasts.student_robe_boots", "Student Shoes");
        add("item.wizards_and_beasts.student_robe_boots.desc", "Scuffed black school shoes. They have seen every staircase in the castle.");
        add("item.wizards_and_beasts.wizard_hat", "Wizard's Hat");
        add("item.wizards_and_beasts.wizard_hat.desc", "A tall pointed hat. Keeps the rain off; stops very little else.");
        add("item.wizards_and_beasts.auror_robe_chest", "Auror's Robe");
        add("item.wizards_and_beasts.auror_robe_chest.desc", "Dragonhide-lined duelling robe, issued by Magical Law Enforcement.");
        add("item.wizards_and_beasts.auror_robe_legs", "Auror's Trousers");
        add("item.wizards_and_beasts.auror_robe_legs.desc", "Reinforced field trousers cut for long pursuits.");
        add("item.wizards_and_beasts.auror_robe_boots", "Auror's Boots");
        add("item.wizards_and_beasts.auror_robe_boots.desc", "Heavy boots that hold their footing through an Apparition.");
        add("item.wizards_and_beasts.death_eater_robe_chest", "Death Eater's Robe");
        add("item.wizards_and_beasts.death_eater_robe_chest.desc", "Hooded black robe, the enchantments worked into it older than their wearer.");
        add("item.wizards_and_beasts.wizard_robe_chest", "Everyday Robe");
        add("item.wizards_and_beasts.wizard_robe_chest.desc", "A working wizard's robe, worn open over waistcoat and shirt, a sash at the waist.");
        add("item.wizards_and_beasts.scholar_gown_chest", "Scholar's Gown");
        add("item.wizards_and_beasts.scholar_gown_chest.desc", "A floor-length teaching gown with a velvet yoke and the hood lined in the faculty colour.");
        add("item.wizards_and_beasts.winter_uniform_chest", "Winter School Uniform");
        add("item.wizards_and_beasts.winter_uniform_chest.desc", "The school robe worn open over a knitted V-neck jumper, the house colours round the V, shirt and tie beneath.");
        add("item.wizards_and_beasts.summer_uniform_chest", "Summer School Uniform");
        add("item.wizards_and_beasts.summer_uniform_chest.desc", "A white shirt and the house tie under a knitted sweater vest, the house colours round its V.");
        add("item.wizards_and_beasts.dress_robes_chest", "Dress Robes");
        add("item.wizards_and_beasts.dress_robes_chest.desc", "Formal robes for a ball: to the floor, velvet lapels on a white shirt and a black bow tie.");
        add("wardrobe.wizards_and_beasts.rank.summer_uniform_chest.1", "Prefect");
        add("wardrobe.wizards_and_beasts.rank.dress_robes_chest.1", "Decorated");
        add("wardrobe.wizards_and_beasts.rank.quidditch_robes.1", "Captain");
        add("livery.wizards_and_beasts.dress_bottle_green", "Bottle Green");
        add("livery.wizards_and_beasts.dress_midnight", "Midnight");
        add("livery.wizards_and_beasts.dress_burgundy", "Burgundy");
        add("livery.wizards_and_beasts.dress_black", "Black");
        add("livery.wizards_and_beasts.dress_periwinkle", "Periwinkle");
        add("livery.wizards_and_beasts.dress_acid", "Acid Green");
        add("livery.wizards_and_beasts.hat_black", "Black");
        add("livery.wizards_and_beasts.hat_forest", "Forest");
        add("livery.wizards_and_beasts.hat_midnight", "Midnight");
        add("livery.wizards_and_beasts.hat_burgundy", "Burgundy");
        add("item.wizards_and_beasts.shopkeeper_chest", "Shopkeeper's Clothes");
        add("item.wizards_and_beasts.shopkeeper_chest.desc", "Shirt sleeves, a waistcoat and tie, and a bib apron to the knee with a pocket for the takings.");
        add("item.wizards_and_beasts.field_coat_chest", "Magizoologist's Field Coat");
        add("item.wizards_and_beasts.field_coat_chest.desc", "A long coat worn open over a waistcoat and bow tie, the collar turned up against the weather.");
        add("item.wizards_and_beasts.potioneer_coat_chest", "Potioneer's Coat");
        add("item.wizards_and_beasts.potioneer_coat_chest.desc", "Black and buttoned close from throat to hem, under a dragonhide apron splashed at the hem.");
        add("wardrobe.wizards_and_beasts.rank.shopkeeper_chest.1", "Master of the trade");
        add("wardrobe.wizards_and_beasts.rank.field_coat_chest.1", "Field researcher");
        add("wardrobe.wizards_and_beasts.rank.potioneer_coat_chest.1", "Potions master");
        add("livery.wizards_and_beasts.mungo_lime", "St Mungo's Lime");
        add("livery.wizards_and_beasts.shield_blue", "Shield Blue");
        add("livery.wizards_and_beasts.apron_canvas", "Canvas Apron");
        add("livery.wizards_and_beasts.apron_leather", "Leather Apron");
        add("livery.wizards_and_beasts.apron_green", "Green Baize Apron");
        add("livery.wizards_and_beasts.apron_parlour", "Parlour Pink");
        add("livery.wizards_and_beasts.field_peacock", "Peacock Blue");
        add("livery.wizards_and_beasts.potioneer_black", "Potioneer's Black");
        add("livery.wizards_and_beasts.potioneer_bottle", "Bottle Green");
        add("item.wizards_and_beasts.ritual_robe_chest", "Ritual Robe");
        add("item.wizards_and_beasts.ritual_robe_chest.desc", "Closed to the floor under a deep cowl, runes worked round the hem, a cord at the waist.");
        add("wardrobe.wizards_and_beasts.rank.ritual_robe_chest.1", "Adept");
        add("livery.wizards_and_beasts.blighted", "Blighted");
        add("livery.wizards_and_beasts.ritual_black", "Ritual Black");
        add("livery.wizards_and_beasts.ritual_crimson", "Ritual Crimson");
        add("livery.wizards_and_beasts.ritual_ash", "Ritual Ash");
        add("message.wizards_and_beasts.fit.trousers", "Cut with trousers.");
        add("message.wizards_and_beasts.fit.skirt", "Cut with a skirt.");
        add("tooltip.wizards_and_beasts.fit.trousers", "Trousers (sneak and use to change)");
        add("tooltip.wizards_and_beasts.fit.skirt", "Skirt (sneak and use to change)");
        add("item.wizards_and_beasts.waistcoat_suit_chest", "Waistcoat and Shirt");
        add("item.wizards_and_beasts.waistcoat_suit_chest.desc", "A waistcoat buttoned over a shirt and tie; trousers or a skirt.");
        add("livery.wizards_and_beasts.suit_tweed", "Tweed");
        add("livery.wizards_and_beasts.suit_charcoal", "Charcoal");
        add("livery.wizards_and_beasts.suit_plum", "Plum");
        add("livery.wizards_and_beasts.suit_conductor", "Conductor purple");
        add("livery.wizards_and_beasts.conductor_purple", "Knight Bus");
        add("item.wizards_and_beasts.conductor_cap", "Conductor's Cap");
        add("item.wizards_and_beasts.conductor_cap.desc", "Purple, peaked and a little too big. The badge says whose it is.");
        add("item.wizards_and_beasts.knit_jumper_chest", "Knitted Jumper");
        add("item.wizards_and_beasts.knit_jumper_chest.desc", "A chunky hand-knitted jumper with cables down the front, the kind a family knits for Christmas.");
        add("livery.wizards_and_beasts.knit_maroon", "Maroon");
        add("livery.wizards_and_beasts.knit_forest", "Forest");
        add("livery.wizards_and_beasts.knit_navy", "Navy");
        add("livery.wizards_and_beasts.knit_mustard", "Mustard");
        add("livery.wizards_and_beasts.knit_festive", "Festive");
        add("item.wizards_and_beasts.wizengamot_robe_chest", "Wizengamot Robe");
        add("item.wizards_and_beasts.wizengamot_robe_chest.desc", "The plum robes of the court, with the elaborately worked silver W on the left breast.");
        add("livery.wizards_and_beasts.wizengamot_plum", "Wizengamot Plum");
        add("item.wizards_and_beasts.founder_robe_chest", "Founder's Robe");
        add("item.wizards_and_beasts.founder_robe_chest.desc", "A surcoat a thousand years old in cut: a broad belt, a fur-trimmed shoulder cape, an embroidered hem.");
        add("item.wizards_and_beasts.wizard_ring", "Wizard's Ring");
        add("item.wizards_and_beasts.wizard_ring.desc", "A band on the right hand with a stone on the back of it.");
        add("livery.wizards_and_beasts.ring_gold_ruby", "Gold and Ruby");
        add("livery.wizards_and_beasts.ring_silver_sapphire", "Silver and Sapphire");
        add("livery.wizards_and_beasts.ring_gold_signet", "Gold Signet");
        add("item.wizards_and_beasts.fur_mantle", "Fur Mantle");
        add("item.wizards_and_beasts.fur_mantle.desc", "A fur mantle round the shoulders, clasped at the throat; worn over any robe.");
        add("livery.wizards_and_beasts.fur_ermine", "Ermine");
        add("livery.wizards_and_beasts.fur_sable", "Sable");
        add("item.wizards_and_beasts.hood", "Hood");
        add("item.wizards_and_beasts.hood.desc", "A hood on its own with a short shoulder cape, worn up.");
        add("livery.wizards_and_beasts.hood_grey", "Grey");
        add("livery.wizards_and_beasts.hood_brown", "Brown");
        add("livery.wizards_and_beasts.hood_black", "Black");
        add("livery.wizards_and_beasts.hood_green", "Green");
        add("item.wizards_and_beasts.bobble_hat", "Bobble Hat");
        add("item.wizards_and_beasts.bobble_hat.desc", "A knitted winter hat with a turned-up band and a bobble.");
        add("item.wizards_and_beasts.prefect_badge", "Prefect Badge");
        add("item.wizards_and_beasts.prefect_badge.desc", "A prefect's badge, worn on the robe.");
        add("livery.wizards_and_beasts.badge_prefect", "Prefect");
        add("item.wizards_and_beasts.head_badge", "Head Badge");
        add("item.wizards_and_beasts.head_badge.desc", "The Head Boy's or Head Girl's badge.");
        add("livery.wizards_and_beasts.badge_head", "Head");
        add("item.wizards_and_beasts.captain_badge", "Captain Badge");
        add("item.wizards_and_beasts.captain_badge.desc", "The Quidditch captain's badge.");
        add("livery.wizards_and_beasts.badge_captain", "Captain");
        add("item.wizards_and_beasts.spew_badge", "S.P.E.W. Badge");
        add("item.wizards_and_beasts.spew_badge.desc", "The Society for the Promotion of Elfish Welfare, two Sickles to join.");
        add("livery.wizards_and_beasts.badge_spew", "S.P.E.W.");
        add("livery.wizards_and_beasts.cloak_black", "Black");
        add("livery.wizards_and_beasts.cloak_forest", "Forest");
        add("livery.wizards_and_beasts.cloak_burgundy", "Burgundy");
        add("livery.wizards_and_beasts.cloak_midnight", "Midnight");
        add("livery.wizards_and_beasts.coat_charcoal", "Charcoal");
        add("livery.wizards_and_beasts.robe_plum", "Plum");
        add("livery.wizards_and_beasts.robe_russet", "Russet");
        add("livery.wizards_and_beasts.robe_ash", "Ash grey");
        add("livery.wizards_and_beasts.robe_midnight", "Midnight");
        add("wardrobe.wizards_and_beasts.rank.waistcoat_suit_chest.1", "With a pocket watch");
        add("wardrobe.wizards_and_beasts.rank.wizengamot_robe_chest.1", "Chief Warlock");
        add("wardrobe.wizards_and_beasts.rank.founder_robe_chest.1", "Founder");
        add("item.wizards_and_beasts.travel_coat_chest", "Travelling Coat");
        add("item.wizards_and_beasts.travel_coat_chest.desc", "A buttoned canvas duster to the knee under a short shoulder cape.");
        add("item.wizards_and_beasts.healer_coat_chest", "Healer's Coat");
        add("item.wizards_and_beasts.healer_coat_chest.desc", "A light coat with the ward's colour down the front and a short apron.");
        add("item.wizards_and_beasts.ministry_robe_chest", "Ministry Robe");
        add("item.wizards_and_beasts.ministry_robe_chest.desc", "A tailored robe with a standing collar and the department's sash.");
        add("item.wizards_and_beasts.master_mantle_chest", "Master's Mantle");
        add("item.wizards_and_beasts.master_mantle_chest.desc", "A heavy robe under a fur mantle, a brocade panel down the front.");
        add("livery.wizards_and_beasts.canvas_umber", "Umber canvas");
        add("livery.wizards_and_beasts.field_olive", "Field olive");
        add("livery.wizards_and_beasts.field_umber", "Field umber");
        add("livery.wizards_and_beasts.knit_umber", "Umber");
        add("livery.wizards_and_beasts.knit_moss", "Moss");
        add("livery.wizards_and_beasts.ward_green", "Green ward");
        add("livery.wizards_and_beasts.ward_crimson", "Crimson ward");
        add("livery.wizards_and_beasts.ministry_plum", "Ministry plum");
        add("livery.wizards_and_beasts.ministry_charcoal", "Ministry charcoal");
        add("livery.wizards_and_beasts.auror_field", "Field brown");
        add("livery.wizards_and_beasts.auror_hit", "Hit Wizard burgundy");
        add("livery.wizards_and_beasts.ministry_teal", "Obliviator teal");
        add("livery.wizards_and_beasts.ministry_moss", "Ministry moss");
        add("livery.wizards_and_beasts.ministry_maroon", "Ministry maroon");
        add("livery.wizards_and_beasts.robe_peacock", "Peacock");
        add("livery.wizards_and_beasts.dress_rose", "Rose");
        add("livery.wizards_and_beasts.fur_rose", "Rose");
        add("livery.wizards_and_beasts.suit_pinstripe", "Pinstripe");
        add("livery.wizards_and_beasts.master_crimson", "Crimson");
        add("livery.wizards_and_beasts.master_midnight", "Midnight");
        add("livery.wizards_and_beasts.master_umber", "Umber");
        add("wardrobe.wizards_and_beasts.rank.healer_coat_chest.1", "Healer");
        add("wardrobe.wizards_and_beasts.rank.healer_coat_chest.2", "Senior Healer");
        add("wardrobe.wizards_and_beasts.rank.ministry_robe_chest.1", "Head of Office");
        add("wardrobe.wizards_and_beasts.rank.ministry_robe_chest.2", "Head of Department");
        add("wardrobe.wizards_and_beasts.rank.ministry_robe_chest.3", "Council of the Ministry");
        add("item.wizards_and_beasts.school_cape", "School Cape");
        add("item.wizards_and_beasts.school_cape.desc", "A knee-length school cape. Stitched in a house's colours, its crest is worn large on the back.");
        add("item.wizards_and_beasts.travel_cloak", "Travelling Cloak");
        add("item.wizards_and_beasts.travel_cloak.desc", "A long, heavy wool cloak, closed at the throat with a silver fastening.");
        add("item.wizards_and_beasts.leather_belt", "Leather Belt");
        add("item.wizards_and_beasts.leather_belt.desc", "A plain leather belt with two pouches at the hips.");
        add("item.wizards_and_beasts.duty_belt", "Auror Duty Belt");
        add("item.wizards_and_beasts.duty_belt.desc", "Three phial loops across the front and a wand holster on the wand side.");
        add("item.wizards_and_beasts.snatcher_armband", "Snatcher's Armband");
        add("item.wizards_and_beasts.snatcher_armband.desc", "Red cloth, knotted on the left arm. Those who wear it are paid by the head.");
        add("item.wizards_and_beasts.poacher_pack", "Poacher's Pack");
        add("item.wizards_and_beasts.poacher_pack.desc", "Canvas and old leather, with a snare hung at the side. It smells of something that was alive.");
        add("livery.wizards_and_beasts.snatcher_red", "Snatcher red");
        add("livery.wizards_and_beasts.poacher_canvas", "Worn canvas");
        add("item.wizards_and_beasts.wayfarer_pack", "Wayfarer's Pack");
        add("item.wizards_and_beasts.wayfarer_pack.desc", "Bedroll, kettle and lantern, all strapped to one back. Nobody carries this much who has a home to put it in.");
        add("livery.wizards_and_beasts.wayfarer_leather", "Road leather");
        add("item.wizards_and_beasts.pedlar_tray", "Pedlar's Tray");
        add("item.wizards_and_beasts.pedlar_tray.desc", "A wooden tray on a neck strap, with everything on it that no shop window would show.");
        add("livery.wizards_and_beasts.tray_wares", "Odds and ends");
        add("livery.wizards_and_beasts.tray_heads", "Shrunken heads");
        add("livery.wizards_and_beasts.tray_amulets", "Amulets");
        add("item.wizards_and_beasts.scarf", "Scarf");
        add("item.wizards_and_beasts.scarf.desc", "A knitted scarf. Stitched in a house's colours, it carries that house's stripes.");
        add("item.wizards_and_beasts.gloves", "Gloves");
        add("item.wizards_and_beasts.gloves.desc", "Gauntlet gloves worn over the cuffs; dragonhide unless stitched otherwise.");
        add("item.wizards_and_beasts.professor_hat", "Professor's Hat");
        add("item.wizards_and_beasts.professor_hat.desc", "A tall, flat-topped hat with a buckled band in the faculty colour.");
        add("item.wizards_and_beasts.travel_hat", "Travelling Hat");
        add("item.wizards_and_beasts.travel_hat.desc", "A wide, dipped brim against the weather.");
        add("livery.wizards_and_beasts.leather_brown", "Brown leather");
        add("livery.wizards_and_beasts.leather_black", "Black leather");
        add("livery.wizards_and_beasts.dragonhide", "Dragonhide");
        add("livery.wizards_and_beasts.umber", "Umber");
        add("livery.wizards_and_beasts.school_plain", "Plain school livery");
        add("livery.wizards_and_beasts.house_lion", "Gryffindor");
        add("livery.wizards_and_beasts.house_serpent", "Slytherin");
        add("livery.wizards_and_beasts.house_eagle", "Ravenclaw");
        add("livery.wizards_and_beasts.house_badger", "Hufflepuff");
        add("livery.wizards_and_beasts.auror_office", "Auror Office");
        add("livery.wizards_and_beasts.dark_order", "The Dark Order");
        add("livery.wizards_and_beasts.slate", "Slate");
        add("livery.wizards_and_beasts.moss", "Moss");
        add("livery.wizards_and_beasts.faculty", "Faculty");
        add("livery.wizards_and_beasts.faculty_potions", "Faculty of Potions");
        add("livery.wizards_and_beasts.gown_plum", "Plum");
        add("wardrobe.wizards_and_beasts.rank.winter_uniform_chest.1", "Senior student (Year 4-7)");
        add("wardrobe.wizards_and_beasts.rank.winter_uniform_chest.2", "Graduate");
        add("wardrobe.wizards_and_beasts.rank.winter_uniform_chest.3", "Formal");
        add("wardrobe.wizards_and_beasts.rank.student_robe_chest.1", "Senior student (Year 4-7)");
        add("wardrobe.wizards_and_beasts.rank.student_robe_chest.2", "Graduate");
        add("wardrobe.wizards_and_beasts.rank.student_robe_chest.3", "Formal");
        add("wardrobe.wizards_and_beasts.rank.auror_robe_chest.1", "Auror");
        add("wardrobe.wizards_and_beasts.rank.auror_robe_chest.2", "Senior Auror");
        add("wardrobe.wizards_and_beasts.rank.auror_robe_chest.3", "Elite Auror");
        add("wardrobe.wizards_and_beasts.rank.death_eater_robe_chest.1", "Officer");
        add("wardrobe.wizards_and_beasts.rank.scholar_gown_chest.1", "Professor");
        add("command.wizards_and_beasts.outfit.stamped", "Stitched %s in %s, rank %s.");
        add("command.wizards_and_beasts.outfit.not_a_cut", "Hold a robe body: %s cannot be stitched in a livery.");
        add("command.wizards_and_beasts.outfit.unknown_livery", "No livery named %s.");
        add("command.wizards_and_beasts.outfit.livery_refuses_cut", "The %s livery is not made for %s.");
        add("command.wizards_and_beasts.outfit.bad_rank", "Rank must be between 0 and 3.");
        add("item.wizards_and_beasts.death_eater_robe_legs", "Death Eater's Trousers");
        add("item.wizards_and_beasts.death_eater_robe_legs.desc", "Dark-woven trousers that shrug off a glancing curse.");
        add("item.wizards_and_beasts.death_eater_robe_boots", "Death Eater's Boots");
        add("item.wizards_and_beasts.death_eater_robe_boots.desc", "Black boots that fall silent on stone.");
        add("item.wizards_and_beasts.death_eater_mask", "Death Eater's Mask");
        add("item.wizards_and_beasts.death_eater_mask.desc", "Wrought silver, moulded to no face in particular. That is the point of it.");
        add("item.wizards_and_beasts.death_eater_mask_1", "Death Eater's Mask: Serpent");
        add("item.wizards_and_beasts.death_eater_mask_1.desc", "Scaled silver drawn into a coil across the brow.");
        add("item.wizards_and_beasts.death_eater_mask_2", "Death Eater's Mask: Skull");
        add("item.wizards_and_beasts.death_eater_mask_2.desc", "Hollow-eyed and grinning, beaten thin as a leaf.");
        add("item.wizards_and_beasts.death_eater_mask_3", "Death Eater's Mask: Filigree");
        add("item.wizards_and_beasts.death_eater_mask_3.desc", "Fine silver lacework, and no less cold for the craftsmanship.");
        add("item.wizards_and_beasts.death_eater_mask_4", "Death Eater's Mask: Horned");
        add("item.wizards_and_beasts.death_eater_mask_4.desc", "Twin spurs of silver swept back from the temples.");
        add("item.wizards_and_beasts.death_eater_mask_5", "Death Eater's Mask: Weeping");
        add("item.wizards_and_beasts.death_eater_mask_5.desc", "Runnels chased down both cheeks. Nobody asks who for.");
    }
}

