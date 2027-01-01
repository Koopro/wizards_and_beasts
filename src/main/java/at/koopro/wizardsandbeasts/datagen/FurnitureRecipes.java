package at.koopro.wizardsandbeasts.datagen;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * What the furniture and the table-top clutter are made of. A table, so that a new piece is one line and the test can
 * read it: every piece is either in {@link #ALL} or in {@link #NOT_CRAFTED}, never forgotten.
 *
 * <p>Ids without a prefix are vanilla; {@code wb:} marks ours.
 */
final class FurnitureRecipes {

    /** A shaped recipe: rows of the grid, and {@code 'K=id'} for each letter in them. */
    record Shaped(String id, int count, List<String> rows, List<String> keys) {}

    static final List<Shaped> ALL = new ArrayList<>();

    /** Pieces that are found, earned or owned by somebody, and so have no recipe on purpose. */
    static final Set<String> NOT_CRAFTED = Set.of(
            // Money comes out of Gringotts.
            "galleon_pile", "sickle_pile", "knut_pile", "mixed_coin_pile", "galleon_stacks", "sickle_stacks",
            "knut_stacks", "coin_pouch",
            // Ministry and Hall of Prophecy property.
            "ministry_seal_press", "ministry_evidence_case", "ministry_map_stand", "ministry_trophy_display",
            "ministry_wand_balance", "ministry_memo", "ministry_clerk_desk", "ministry_incubator",
            "ministry_broom_bench", "prophecy_shelf", "prophecy_shelf_banded",
            // Won.
            "golden_trophy_cup", "silver_trophy_cup",
            // Live animals.
            "owl_cage_snowy", "owl_cage_barn", "owl_cage_tawny", "spider_cage",
            // Packed by a wandmaker.
            "wand_boxes", "wand_boxes_pale",
            // Magic nobody makes at a workbench, and Knockturn goods.
            "enchanted_mirror", "dark_mirror", "glowing_runestone", "knockturn_throne", "shrunken_heads",
            "hanging_shrunken_head");

    private static final String PLANKS = "P=wb:walnut_planks";
    private static final String SLAB = "S=wb:walnut_slab";
    private static final String STICK = "T=stick";

    static {
        // -- Seats, tables, shelves --
        make("academy_chair", 1, "P  |PWP|T T", PLANKS, "W=red_wool", STICK);
        make("academy_desk", 1, "SSS|PIP|P P", SLAB, PLANKS, "I=ink_sac");
        make("refectory_table", 2, "SSS|L L", SLAB, "L=wb:walnut_log");
        make("refectory_bench", 2, "SSS|T T", SLAB, STICK);
        make("round_table", 1, "SSS| P | S ", SLAB, PLANKS);
        make("side_table", 1, "SS|TT", SLAB, STICK);
        make("library_bookshelf", 2, "SSS|BBB|SSS", SLAB, "B=book");
        make("library_bookshelf_sparse", 2, "SSS|B B|SSS", SLAB, "B=book");
        make("library_ladder", 3, "T T|TST|T T", STICK, SLAB);
        armchair("reading_armchair", "green");
        armchair("wingback_armchair_crimson", "red");
        armchair("wingback_armchair_azure", "blue");
        armchair("wingback_armchair_plum", "purple");
        make("ministry_leather_chair", 1, "L  |PLP|T T", PLANKS, "L=leather", STICK);
        rack("oak", "oak_planks");
        rack("oxblood", "red_dye");
        rack("ink", "ink_sac");
        rack("leather", "leather");

        // -- Storage --
        make("walnut_wardrobe", 1, "PPP|PCP|PPP", PLANKS, "C=chest");
        make("chest_of_drawers", 1, "PPP|NBN|PPP", PLANKS, "N=gold_nugget", "B=barrel");
        make("display_case", 1, "GGG|GWG|PPP", "G=glass", "W=red_wool", PLANKS);
        make("storage_crate", 1, "PTP|TCT|PTP", PLANKS, STICK, "C=chest");
        make("ministry_filing_cabinet", 1, "III|ICI|III", "I=iron_ingot", "C=chest");
        make("luggage", 1, "LLL|LCL|N N", "L=leather", "C=chest", "N=gold_nugget");
        make("apothecary_cabinet", 1, "PPP|BCB|PPP", PLANKS, "B=glass_bottle", "C=chest");
        make("potion_workbench", 1, "BBB|SSS|P P", "B=glass_bottle", SLAB, PLANKS);
        make("potion_rack", 1, "BBB|SSS", "B=glass_bottle", SLAB);
        make("broom_barrel", 1, " T |TBT", STICK, "B=barrel");

        // -- Cloth --
        for (String[] bed : new String[][] {{"crimson", "red"}, {"emerald", "green"}, {"azure", "blue"},
                {"amber", "orange"}, {"ivory", "white"}}) {
            make("four_poster_bed_" + bed[0], 1, "PWP|PBP|P P", PLANKS, "W=" + bed[1] + "_wool",
                    "B=" + bed[1] + "_bed");
        }
        make("curtain_crimson", 2, "TTT|W W|W W", STICK, "W=red_wool");
        make("curtain_emerald", 2, "TTT|W W|W W", STICK, "W=green_wool");
        make("curtain_azure", 2, "TTT|W W|W W", STICK, "W=blue_wool");
        ring("academy_carpet", 8, "red_carpet", "gold_nugget");
        ring("gringotts_carpet", 8, "red_carpet", "gold_ingot");
        ring("library_carpet", 8, "green_carpet", "brown_dye");
        ring("ministry_carpet", 8, "green_carpet", "gold_nugget");
        ring("dormitory_carpet", 8, "blue_carpet", "gold_nugget");
        ring("knockturn_carpet", 8, "purple_carpet", "green_dye");

        // -- Glass, light and clocks --
        ring("leaded_glass_pane", 8, "glass_pane", "iron_nugget");
        ring("crimson_leaded_glass_pane", 8, "red_stained_glass_pane", "iron_nugget");
        ring("azure_leaded_glass_pane", 8, "blue_stained_glass_pane", "iron_nugget");
        ring("emerald_leaded_glass_pane", 8, "green_stained_glass_pane", "iron_nugget");
        ring("amber_leaded_glass_pane", 8, "orange_stained_glass_pane", "iron_nugget");
        ring("violet_leaded_glass_pane", 8, "purple_stained_glass_pane", "iron_nugget");
        make("floating_candles", 1, "CCC", "C=wb:floating_candle");
        make("iron_wall_sconce", 1, "C|I", "C=candle", "I=iron_ingot");
        make("ministry_leaf_sconce", 1, "C|G|L", "C=candle", "G=gold_ingot", "L=oak_leaves");
        make("candelabra", 1, "CCC|NGN| G ", "C=candle", "N=gold_nugget", "G=gold_ingot");
        make("globe_lamp", 1, " G |GTG| I ", "G=glass", "T=torch", "I=iron_ingot");
        cross("magical_lantern", "lantern", "amethyst_shard");
        cross("warm_lantern", "lantern", "copper_ingot");
        cross("green_flame_lantern", "soul_lantern", "green_dye");
        cross("magical_wall_clock", "clock", "wb:walnut_planks");
        make("grandfather_clock", 1, "PCP|PGP|PPP", PLANKS, "C=clock", "G=glass");

        // -- Ornaments --
        make("academy_notice_board", 1, "PPP|RRR|PPP", PLANKS, "R=wb:parchment");
        ring("ministry_gilt_plaque", 1, "gold_nugget", "dark_oak_planks");
        make("ministry_gilt_bars", 16, "GGG|GGG", "G=gold_ingot");
        make("spire_finial", 1, "G|I|I", "G=gold_ingot", "I=iron_ingot");
        make("desk_globe", 1, " N |NMN| P ", "N=gold_nugget", "M=map", PLANKS);
        cross("heraldic_shield", "shield", "gold_nugget");
        statue("owl_statue", "feather");
        statue("gargoyle_statue", "flint");
        statue("wizard_statue", "amethyst_shard");
        cross("ruby_crystal_cluster", "red_dye", "amethyst_shard");
        cross("emerald_crystal_cluster", "green_dye", "amethyst_shard");
        cross("sapphire_crystal_cluster", "blue_dye", "amethyst_shard");
        cross("moonstone_crystal_cluster", "wb:moonstone", "amethyst_shard");

        // -- Table-top clutter --
        make("gringotts_scales", 1, "NIN|B B| I ", "N=gold_nugget", "I=gold_ingot", "B=bowl");
        make("gringotts_scales_silver", 1, "NIN|B B| I ", "N=iron_nugget", "I=iron_ingot", "B=bowl");
        make("enchanted_quill", 1, "Q|A|I", "Q=wb:quill", "A=amethyst_shard", "I=ink_sac");
        make("enchanted_quill_raven", 1, "Q|A|I", "Q=wb:quill", "A=amethyst_shard", "I=black_dye");
        make("enchanted_quill_peacock", 1, "Q|A|I", "Q=wb:quill", "A=amethyst_shard", "I=cyan_dye");
        make("potion_bottles", 1, "D|B|B", "D=red_dye", "B=glass_bottle");
        make("potion_bottles_dark", 1, "D|B|B", "D=black_dye", "B=glass_bottle");
        make("potion_bottles_bright", 1, "D|B|B", "D=yellow_dye", "B=glass_bottle");
        make("specimen_jars", 1, "E|B|B", "E=spider_eye", "B=glass_bottle");
        make("specimen_jars_murky", 1, "E|B|B", "E=fermented_spider_eye", "B=glass_bottle");
        make("book_stack", 1, "B|B|B", "B=book");
        make("book_stack_leather", 1, "L|B|B", "L=leather", "B=book");
        make("book_stack_bright", 1, "L|B|B", "L=yellow_dye", "B=book");
        make("scroll_pile", 1, "R|R|R", "R=wb:parchment");
        make("scroll_pile_sealed", 1, "H|R|R", "H=honeycomb", "R=wb:parchment");
        pot("bubbling_pot_pewter", "iron_ingot", "iron_nugget");
        pot("bubbling_pot_brass", "copper_ingot", "gold_nugget");
        pot("bubbling_pot_copper", "copper_ingot", "copper_nugget");
        make("crystal_ball", 1, "G|A|N", "G=glass", "A=amethyst_shard", "N=gold_ingot");
        make("crystal_ball_smoky", 1, "G|A|N", "G=tinted_glass", "A=amethyst_shard", "N=gold_ingot");
        make("hourglass", 1, "NNN|GDG|NNN", "N=gold_nugget", "G=glass", "D=sand");
        make("hourglass_silver", 1, "NNN|GDG|NNN", "N=iron_nugget", "G=glass", "D=sand");
        make("orrery", 1, "NCN|CAC| I ", "N=gold_nugget", "C=copper_ingot", "A=amethyst_shard", "I=gold_ingot");
        make("orrery_silver", 1, "NCN|CAC| I ", "N=iron_nugget", "C=copper_ingot", "A=amethyst_shard",
                "I=iron_ingot");
        make("butterbeer_tankards", 1, "M|M", "M=wb:empty_butterbeer_mug");
        make("firewhisky_bottles", 1, "F|B|B", "F=wb:firewhisky", "B=glass_bottle");
        make("daily_prophet_stack", 1, "N|N|N", "N=wb:daily_prophet");
        make("quibbler_stack", 1, "N|N|N", "N=wb:the_quibbler");
        make("dress_form_black", 1, "WWW|WSW| T ", "W=black_wool", "S=armor_stand", STICK);
        make("dress_form_green", 1, "WWW|WSW| T ", "W=green_wool", "S=armor_stand", STICK);
        make("dress_form_plum", 1, "WWW|WSW| T ", "W=purple_wool", "S=armor_stand", STICK);
        make("quaffle_crate", 1, "LLL|S S|SSS", "L=leather", SLAB);
        make("bludger_crate", 1, "LLL|S S|SSS", "L=iron_ingot", SLAB);
        make("wizard_chess", 1, "QFQ|SSS", "Q=quartz", "F=flint", SLAB);
        make("desk_set", 1, "QIR|SSS", "Q=wb:quill", "I=ink_sac", "R=wb:parchment", SLAB);
        make("herb_bundle_lavender", 1, "R|H|H", "R=string", "H=wb:lavender");
        make("herb_bundle_wolfsbane", 1, "R|H|H", "R=string", "H=wb:aconite");
        // No garlic grows here; its nearest wild relation does.
        make("herb_bundle_garlic", 1, "R|H|H", "R=string", "H=allium");
    }

    private FurnitureRecipes() {}

    private static void make(String id, int count, String grid, String... keys) {
        ALL.add(new Shaped(id, count, List.of(grid.split("[|]")), List.of(keys)));
    }

    private static void armchair(String id, String colour) {
        make(id, 1, "W  |WWW|P P", "W=" + colour + "_wool", PLANKS);
    }

    private static void rack(String id, String trim) {
        make("wand_rack_" + id, 1, "T T|SXS", STICK, SLAB, "X=" + trim);
    }

    private static void ring(String id, int count, String around, String middle) {
        make(id, count, "###|#X#|###", "#=" + around, "X=" + middle);
    }

    private static void cross(String id, String middle, String around) {
        make(id, 1, " # |#X#| # ", "#=" + around, "X=" + middle);
    }

    private static void statue(String id, String token) {
        make(id, 1, " # |#X#|###", "#=wb:hogwarts_stone", "X=" + token);
    }

    private static void pot(String id, String metal, String rivet) {
        make(id, 1, "M M|MSM|NCN", "M=" + metal, "S=slime_ball", "N=" + rivet, "C=campfire");
    }
}
