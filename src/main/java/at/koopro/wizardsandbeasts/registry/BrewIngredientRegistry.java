package at.koopro.wizardsandbeasts.registry;

import at.koopro.wizardsandbeasts.brew.prep.PrepTool;
import at.koopro.wizardsandbeasts.brew.prep.PrepToolItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The canon potion ingredients and the brewing tools (brewing remake P2; sources and cites in
 * documentation/lore/BREWING_CANON.md §D). Ingredients are plain items now; Herbology crops come later (owner
 * 2026-12-01). A prepared ingredient is the same item with a {@code prep_form} component.
 */
@NullMarked
public final class BrewIngredientRegistry {

    /** Plants: crops later. */
    public static final List<String> PLANTS = List.of(
            "asphodel", "wormwood", "aconite", "valerian_root", "sopophorous_bean", "fluxweed", "knotgrass",
            "hellebore_syrup", "shrivelfig", "ginger_root", "dried_nettles", "wiggentree_bark", "pomegranate",
            "lavender", "squill_bulb", "rue", "thyme");
    /** Animal parts: the apothecary, the store cupboard, and creature harvest. */
    public static final List<String> ANIMAL = List.of(
            "lacewing_flies", "leech", "bicorn_horn", "boomslang_skin", "snake_fang", "horned_slug", "porcupine_quill",
            "rat_spleen", "caterpillar", "scarab_beetle", "armadillo_bile", "salamander_blood", "griffin_claw",
            "ashwinder_egg", "murtlap_tentacle", "flobberworm_mucus", "horklump_juice", "jobberknoll_feather");
    public static final List<String> MINERALS = List.of("moonstone", "pearl_dust");

    private static final Map<String, DeferredItem<Item>> INGREDIENTS = new LinkedHashMap<>();

    static {
        List<String> all = new ArrayList<>(PLANTS);
        all.addAll(ANIMAL);
        all.addAll(MINERALS);
        for (String id : all) INGREDIENTS.put(id, ModItems.ITEMS.registerSimpleItem(id));
    }

    public static final DeferredItem<PrepToolItem> POTION_KNIFE = tool(PrepTool.KNIFE);
    public static final DeferredItem<PrepToolItem> MORTAR_AND_PESTLE = tool(PrepTool.MORTAR);
    public static final DeferredItem<PrepToolItem> SILVER_DAGGER = tool(PrepTool.DAGGER);
    /** Stirs a pot (P4). A wand stirs too. */
    public static final DeferredItem<Item> LADLE =
            ModItems.ITEMS.registerItem("ladle", props -> new Item(props.stacksTo(1)));
    /** PS5's "glass or crystal phials": bottles a brew (P4). */
    public static final DeferredItem<Item> CRYSTAL_PHIAL = ModItems.ITEMS.registerSimpleItem("crystal_phial");

    private BrewIngredientRegistry() {
    }

    private static DeferredItem<PrepToolItem> tool(PrepTool tool) {
        return ModItems.ITEMS.registerItem(tool.item(), props -> new PrepToolItem(tool, props.stacksTo(1)));
    }

    /** Ingredient items in registration order (plants, animal parts, minerals). */
    public static Map<String, DeferredItem<Item>> ingredients() {
        return Collections.unmodifiableMap(INGREDIENTS);
    }

    public static List<DeferredItem<? extends Item>> tools() {
        return List.of(POTION_KNIFE, MORTAR_AND_PESTLE, SILVER_DAGGER, LADLE, CRYSTAL_PHIAL);
    }

    /** Forces class loading so the DeferredRegister entries exist before registration fires. */
    public static void init() {
    }
}
