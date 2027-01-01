package at.koopro.wizardsandbeasts.datagen;

import java.util.Set;

import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.ModelProvider;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.data.models.model.TexturedModel;
import net.minecraft.core.Direction;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplate;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;
import software.bernie.geckolib.renderer.internal.GeckolibItemSpecialRenderer;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.item.AnimatedItem;
import at.koopro.wizardsandbeasts.block.location.DiagonAlleyBlocks;
import at.koopro.wizardsandbeasts.block.location.GringottsBlocks;
import at.koopro.wizardsandbeasts.block.location.HogwartsBlocks;
import at.koopro.wizardsandbeasts.block.location.HogsmeadeBlocks;
import at.koopro.wizardsandbeasts.block.location.LocationBlockHelper;
import at.koopro.wizardsandbeasts.block.location.MinistryBlocks;
import at.koopro.wizardsandbeasts.registry.ModBlocks;
import at.koopro.wizardsandbeasts.registry.WoodSet;
import at.koopro.wizardsandbeasts.registry.ArmorItemRegistry;
import at.koopro.wizardsandbeasts.registry.CanonItemRegistry;
import at.koopro.wizardsandbeasts.registry.BroomItemRegistry;
import at.koopro.wizardsandbeasts.registry.ConsumableItemRegistry;
import at.koopro.wizardsandbeasts.registry.CurrencyItemRegistry;
import at.koopro.wizardsandbeasts.registry.DarkArtefactItemRegistry;
import at.koopro.wizardsandbeasts.registry.LoreItemRegistry;
import at.koopro.wizardsandbeasts.registry.MiscItemRegistry;
import at.koopro.wizardsandbeasts.registry.TrinketItemRegistry;
import at.koopro.wizardsandbeasts.registry.WandItemRegistry;

public class ModModelProvider extends ModelProvider {

    /**
     * Canon stubs that carry a hand-authored cuboid model in {@code src/main/resources}
     * rather than a flat sprite.
     *
     * <p>The models and their box-UV textures are built by {@code tools/item_models_3d.py};
     * this is the half of that contract datagen owns. It has to be stated rather than
     * discovered because a data provider has no view of the resource tree — and the failure
     * mode of getting it wrong is silent: {@code src/generated/resources} is a second
     * resource root, so an item that is both declared here and flat-generated ends up with
     * two model files and the game loads whichever {@code processResources} copied first.
     * The tool re-derives this list on every run and refuses to finish if the two disagree.
     */
    private static final Set<String> HAND_MODELLED_CANON = Set.of(
            "acromantula_venom", "advanced_potion_making", "auto_answer_quill", "beaters_bat",
            "beginners_guide_to_transfiguration", "blood_replenishing_potion", "brass_scales",
            "broomstick_servicing_kit", "chocolate_bar", "da_galleon",
            "daily_prophet", "dragon_hide_gloves", "dungbomb",
            "elixir_of_life", "essence_of_dittany", "exploding_snap", "fainting_fancies",
            "fantastic_beasts_and_where_to_find_them", "fever_fudge", "filibusters_fireworks",
            "flesh_eating_slug_repellent", "gubraithian_fire", "headless_hat",
            "magical_draughts_and_potions", "memory_vial", "moste_potente_potions",
            "mrs_skowers_mess_remover",
            "murtlap_essence", "nosebleed_nougat", "one_thousand_magical_herbs_and_fungi",
            "probity_probe", "puking_pastilles", "punching_telescope", "quick_quotes_quill",
            "quidditch_robes", "quidditch_through_the_ages", "quill", "revealer",
            "secrecy_sensor", "secrets_of_the_darkest_art",
            "shield_cloak", "shield_gloves", "shield_hat", "shrunken_head", "skiving_snackbox",
            "sorting_hat", "spellotape", "sword_of_gryffindor",
            "tales_of_beedle_the_bard", "telescope", "the_quibbler", "ton_tongue_toffee",
            "triwizard_cup", "u_no_poo", "unfogging_the_future", "vanishing_cabinet",
            "wildfire_whiz_bangs", "wizarding_wireless", "wizards_chess_set"
    );

    /**
     * Flat sprites of things that fit in a palm -- an egg, a medallion, a frog -- whose art fills the
     * whole 16-pixel canvas. At vanilla's sprite scale they were held as large as a spellbook (equipment
     * audit, 2026-11-15), so they get about the size the 3D {@code small} hold class gives a stone.
     */
    private static final Set<String> SMALL_IN_HAND = Set.of(
            "chocolate_frog", "golden_egg", "goblet_of_fire", "tomb_medallion", "golden_snitch");

    /** {@code item/generated} at a palm-sized hold; slots, frames and the head keep vanilla's. */
    private static final ModelTemplate SMALL_FLAT_ITEM = ExtendedModelTemplateBuilder.builder()
            .parent(Identifier.withDefaultNamespace("item/generated"))
            .requiredTextureSlot(TextureSlot.LAYER0)
            .transform(net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,
                    t -> t.rotation(0, -90, 25).translation(1.13f, 3.2f, 1.13f).scale(0.4f))
            .transform(net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                    t -> t.rotation(0, 0, 0).translation(0, 2.5f, 1).scale(0.35f))
            .transform(net.minecraft.world.item.ItemDisplayContext.GROUND,
                    t -> t.rotation(0, 0, 0).translation(0, 2, 0).scale(0.35f))
            .build();

    /** A flat item model, palm-sized in hand when it is one of {@link #SMALL_IN_HAND}. */
    private static void flat(ItemModelGenerators itemModels, Item item) {
        String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath();
        itemModels.generateFlatItem(item, SMALL_IN_HAND.contains(id) ? SMALL_FLAT_ITEM : ModelTemplates.FLAT_ITEM);
    }

    public ModModelProvider(PackOutput output) {
        super(output, WizardsAndBeastsMod.MODID);
    }

    /**
     * Blocks whose blockstate, models and item model are hand-written in {@code src/main/resources}
     * (the deco tools and the Diagon passage blocks). The provider validates that every known block
     * has a blockstate it generated, so these are left out of that check, or {@code runData} fails.
     */
    static Set<Block> handAuthoredBlocks() {
        Set<Block> blocks = new java.util.HashSet<>();
        at.koopro.wizardsandbeasts.registry.DecoBlocks.ALL.forEach(block -> blocks.add(block.get()));
        at.koopro.wizardsandbeasts.registry.FurnitureBlocks.ALL.forEach(block -> blocks.add(block.get()));
        // Wand box and stand: multipart velvet and open lid, built by tools/wand_kit/box/boxkit.py.
        at.koopro.wizardsandbeasts.registry.WandDisplayBlocks.blocks().forEach(block -> blocks.add(block.get()));
        blocks.add(ModBlocks.LEAKY_CAULDRON_DOOR.get());
        blocks.add(ModBlocks.DIAGON_ARCHWAY.get());
        blocks.add(ModBlocks.DIAGON_ARCHWAY_MOVING.get());
        blocks.add(ModBlocks.PORTRAIT_HOLE.get());
        blocks.add(ModBlocks.STORY_MARK.get());
        blocks.add(ModBlocks.STAIRCASE_PIVOT.get());
        blocks.add(ModBlocks.DEATH_VEIL.get());
        blocks.add(ModBlocks.FLOO_GRATE.get());
        blocks.add(ModBlocks.FLOO_POWDER_POT.get());
        blocks.add(at.koopro.wizardsandbeasts.animagus.ritual.RitualItems.RITUAL_PHIAL.get());
        // Bench, burner and its four flame heights are hand-built (tools/brew_burner_model.py).
        blocks.add(ModBlocks.POTION_BURNER.get());
        return blocks;
    }

    @Override
    protected java.util.stream.Stream<? extends net.minecraft.core.Holder<Block>> getKnownBlocks() {
        Set<Block> skip = handAuthoredBlocks();
        return super.getKnownBlocks().filter(holder -> !skip.contains(holder.value()));
    }

    @Override
    protected java.util.stream.Stream<? extends net.minecraft.core.Holder<Item>> getKnownItems() {
        Set<Block> skip = handAuthoredBlocks();
        // Brewing ingredients and tools: sprites, models and the prep_form select are written by tools/brew_sprites.py.
        Set<Item> handWritten = new java.util.HashSet<>();
        at.koopro.wizardsandbeasts.registry.BrewIngredientRegistry.ingredients().values().forEach(i -> handWritten.add(i.get()));
        at.koopro.wizardsandbeasts.registry.BrewIngredientRegistry.tools().forEach(i -> handWritten.add(i.get()));
        // Animagus ritual items: tools/animagus_ritual_sprites.py.
        at.koopro.wizardsandbeasts.animagus.ritual.RitualItems.items().forEach(i -> handWritten.add(i.get()));
        // Its items/ definition is hand-written: it is tinted by its wood.
        handWritten.add(WandItemRegistry.WAND_BLANK.get());
        return super.getKnownItems().filter(holder -> !(holder.value() instanceof net.minecraft.world.item.BlockItem item
                && skip.contains(item.getBlock())) && !handWritten.contains(holder.value()));
    }

    @Override
    protected void registerModels(BlockModelGenerators blockModels, ItemModelGenerators itemModels) {
        itemModels.generateFlatItem(WandItemRegistry.DEBUG_WAND.get(), ModelTemplates.FLAT_ITEM);
        itemModels.declareCustomModelItem(WandItemRegistry.WAND.get());
        flatOrGeo(itemModels, BroomItemRegistry.BROOM_ITEM.get(), ModelTemplates.FLAT_HANDHELD_ITEM);
        flatOrGeo(itemModels, BroomItemRegistry.CLEANSWEEP_SEVEN.get(), ModelTemplates.FLAT_HANDHELD_ITEM);
        flatOrGeo(itemModels, BroomItemRegistry.COMET_260.get(), ModelTemplates.FLAT_HANDHELD_ITEM);
        flatOrGeo(itemModels, BroomItemRegistry.NIMBUS_2000.get(), ModelTemplates.FLAT_HANDHELD_ITEM);
        flatOrGeo(itemModels, BroomItemRegistry.NIMBUS_2001.get(), ModelTemplates.FLAT_HANDHELD_ITEM);
        flatOrGeo(itemModels, BroomItemRegistry.FIREBOLT.get(), ModelTemplates.FLAT_HANDHELD_ITEM);
        flatOrGeo(itemModels, BroomItemRegistry.FIREBOLT_SUPREME.get(), ModelTemplates.FLAT_HANDHELD_ITEM);
        flatOrGeo(itemModels, BroomItemRegistry.OAKSHAFT_79.get(), ModelTemplates.FLAT_HANDHELD_ITEM);
        iconInSlotModelInHand(itemModels, BroomItemRegistry.BROOM_POLISH.get());
        itemModels.generateFlatItem(BroomItemRegistry.ENCHANTED_TWIG_BUNDLE.get(), ModelTemplates.FLAT_ITEM);
        // Broom fittings: flat sprites from tools/item_icons.py, looped so a new fitting cannot be forgotten here.
        for (var fitting : BroomItemRegistry.FITTINGS.values()) {
            itemModels.generateFlatItem(fitting.get(), ModelTemplates.FLAT_ITEM);
        }
        itemModels.generateFlatItem(at.koopro.wizardsandbeasts.travel.TravelItems.COURIER_PARCEL.get(), ModelTemplates.FLAT_ITEM);
        iconInSlotModelInHand(itemModels, MiscItemRegistry.MARAUDERS_MAP.get());
        iconInSlotModelInHand(itemModels, MiscItemRegistry.DELUMINATOR.get());
        itemModels.generateFlatItem(MiscItemRegistry.BLINDFOLD.get(), ModelTemplates.FLAT_ITEM);
        // Recovered tomb treasure (treasure/): flat sprites from tools/canon_sprites.py.
        itemModels.generateFlatItem(CurrencyItemRegistry.ANCIENT_GOBLET.get(), ModelTemplates.FLAT_ITEM);
        flatOrGeo(itemModels, CurrencyItemRegistry.WARDED_AMULET.get());
        itemModels.generateFlatItem(CurrencyItemRegistry.SEALED_CASKET.get(), ModelTemplates.FLAT_ITEM);
        flat(itemModels, CurrencyItemRegistry.TOMB_MEDALLION.get());
        itemModels.generateFlatItem(MiscItemRegistry.DUELLING_DUMMY.get(), ModelTemplates.FLAT_ITEM);

        // Worn armour — robes, hats and masks. Flat inventory sprites only; the worn layer is
        // an equipment asset, not an item model, and is not authored yet.
        // Worn armour — flat inventory sprites. Looped over the registry's own roster rather
        // than listed, so adding a piece cannot fail datagen by being forgotten here. The worn
        // layer is an equipment asset, not an item model, and is unrelated to these.
        for (var piece : ArmorItemRegistry.ALL) {
            itemModels.generateFlatItem(piece.get(), ModelTemplates.FLAT_ITEM);
        }

        // Catalogued canon stubs. Looped rather than listed so adding one to
        // CanonItemRegistry cannot fail datagen by being forgotten here; the ones that have
        // grown a real cuboid model keep it for the hand and show their flat icon in slots.
        for (var stub : CanonItemRegistry.ALL) {
            if (HAND_MODELLED_CANON.contains(stub.getId().getPath())) {
                iconInSlotModelInHand(itemModels, stub.get());
            } else {
                flatOrGeo(itemModels, stub.get());
            }
        }
        // All trunks + Newt's Case are now blocks — their item models come from the block-model
        // generation in generateWizardingWorld().

        itemModels.generateFlatItem(WandItemRegistry.PHOENIX_FEATHER.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(WandItemRegistry.DRAGON_HEARTSTRING.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(WandItemRegistry.UNICORN_HAIR.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(WandItemRegistry.THESTRAL_TAIL_HAIR.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(WandItemRegistry.VEELA_HAIR.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(WandItemRegistry.TROLL_WHISKER.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(WandItemRegistry.WAMPUS_CAT_HAIR.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(WandItemRegistry.THUNDERBIRD_TAIL_FEATHER.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(WandItemRegistry.ROUGAROU_HAIR.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(WandItemRegistry.WHITE_RIVER_MONSTER_SPINE.get(), ModelTemplates.FLAT_ITEM);
        iconInSlotModelInHand(itemModels, ConsumableItemRegistry.HIDEBEHIND_SHADOW_ESSENCE.get());
        itemModels.generateFlatItem(ConsumableItemRegistry.HIDEBEHIND_CLAW.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ConsumableItemRegistry.GHOUL_SLIME.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ConsumableItemRegistry.GOLDEN_SNIDGET_FEATHER.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ConsumableItemRegistry.GRANIAN_HAIR.get(), ModelTemplates.FLAT_ITEM);
        iconInSlotModelInHand(itemModels, ConsumableItemRegistry.HORNED_SERPENT_GEM.get());
        iconInSlotModelInHand(itemModels, ConsumableItemRegistry.PUKWUDGIE_VENOM_SAC.get());
        itemModels.generateFlatItem(ConsumableItemRegistry.YETI_FUR.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ConsumableItemRegistry.MATAGOT_ESSENCE.get(), ModelTemplates.FLAT_ITEM);

        itemModels.generateFlatItem(MiscItemRegistry.TORN_SPELL_PAGE.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(MiscItemRegistry.POTION_RECIPE_PAGE.get(), ModelTemplates.FLAT_ITEM);
        iconInSlotModelInHand(itemModels, MiscItemRegistry.PARCHMENT.get());
        iconInSlotModelInHand(itemModels, MiscItemRegistry.INK_BOTTLE.get());

        // Spawn eggs: 1.21.10 removed minecraft:item/template_spawn_egg, so every egg is a plain
        // flat item with its own generated texture (textures/item/<id>_spawn_egg.png).
        itemModels.generateFlatItem(MiscItemRegistry.GOBLIN_TELLER_SPAWN_EGG.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(MiscItemRegistry.NIFFLER_SPAWN_EGG.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(MiscItemRegistry.BOWTRUCKLE_SPAWN_EGG.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(MiscItemRegistry.CORNISH_PIXIE_SPAWN_EGG.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(MiscItemRegistry.THESTRAL_SPAWN_EGG.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(MiscItemRegistry.PHOENIX_SPAWN_EGG.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(MiscItemRegistry.AUGUREY_SPAWN_EGG.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(MiscItemRegistry.MOONCALF_SPAWN_EGG.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(MiscItemRegistry.STREELER_SPAWN_EGG.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(MiscItemRegistry.RUNESPOOR_SPAWN_EGG.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(MiscItemRegistry.HIDEBEHIND_SPAWN_EGG.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(MiscItemRegistry.INFERIUS_SPAWN_EGG.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(MiscItemRegistry.AUROR_SPAWN_EGG.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(MiscItemRegistry.DARK_WIZARD_SPAWN_EGG.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(MiscItemRegistry.SNATCHER_SPAWN_EGG.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(MiscItemRegistry.POACHER_SPAWN_EGG.get(), ModelTemplates.FLAT_ITEM);
        for (var egg : at.koopro.wizardsandbeasts.registry.ModCreatures.SPAWN_EGGS.values()) {
            itemModels.generateFlatItem(egg.get(), ModelTemplates.FLAT_ITEM);
        }
        iconInSlotModelInHand(itemModels, MiscItemRegistry.MINISTRY_HANDBOOK.get());

        iconInSlotModelInHand(itemModels, CurrencyItemRegistry.KNUT.get());
        iconInSlotModelInHand(itemModels, CurrencyItemRegistry.SICKLE.get());
        iconInSlotModelInHand(itemModels, CurrencyItemRegistry.GALLEON.get());
        itemModels.generateFlatItem(CurrencyItemRegistry.LEPRECHAUN_GOLD.get(), net.minecraft.client.data.models.model.ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(CurrencyItemRegistry.DRAGOT.get(), net.minecraft.client.data.models.model.ModelTemplates.FLAT_ITEM);

        // Only the model: the items/ definition is hand-written (it carries a mod tint source, see the brew below), and
        // getKnownItems leaves the blank out so that none is generated beside it.
        itemModels.createFlatItemModel(WandItemRegistry.WAND_BLANK.get(), ModelTemplates.FLAT_HANDHELD_ITEM);
        for (var tool : java.util.List.of(WandItemRegistry.CARVING_KNIFE, WandItemRegistry.LATHE_CHISEL,
                WandItemRegistry.BORING_BRACE, WandItemRegistry.CORE_TONGS, WandItemRegistry.VARNISH_POT)) {
            itemModels.generateFlatItem(tool.get(), ModelTemplates.FLAT_HANDHELD_ITEM);
        }
        iconInSlotModelInHand(itemModels, MiscItemRegistry.BESTIARY.get());
        itemModels.generateFlatItem(CurrencyItemRegistry.COUNTERFEIT_GALLEON.get(), net.minecraft.client.data.models.model.ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ConsumableItemRegistry.CONJURED_SPOILED_FOOD.get(), net.minecraft.client.data.models.model.ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(TrinketItemRegistry.MINISTRY_LICENSE_SCROLL.get(), net.minecraft.client.data.models.model.ModelTemplates.FLAT_ITEM);
        iconInSlotModelInHand(itemModels, DarkArtefactItemRegistry.RESURRECTION_STONE.get());
        iconInSlotModelInHand(itemModels, DarkArtefactItemRegistry.RIDDLES_DIARY.get());
        flatOrGeo(itemModels, DarkArtefactItemRegistry.MARVOLO_GAUNTS_RING.get());
        iconInSlotModelInHand(itemModels, DarkArtefactItemRegistry.SLYTHERINS_LOCKET.get());
        iconInSlotModelInHand(itemModels, DarkArtefactItemRegistry.HUFFLEPUFFS_CUP.get());
        iconInSlotModelInHand(itemModels, DarkArtefactItemRegistry.RAVENCLAWS_DIADEM.get());
        flatOrGeo(itemModels, DarkArtefactItemRegistry.PHILOSOPHERS_STONE.get());
        iconInSlotModelInHand(itemModels, TrinketItemRegistry.PENSIEVE.get());
        iconInSlotModelInHand(itemModels, TrinketItemRegistry.TWO_WAY_MIRROR.get());
        iconInSlotModelInHand(itemModels, TrinketItemRegistry.HAND_OF_GLORY.get());
        iconInSlotModelInHand(itemModels, TrinketItemRegistry.DARK_MARK_BRAND.get());
        iconInSlotModelInHand(itemModels, TrinketItemRegistry.HERMIONES_BEADED_BAG.get());
        iconInSlotModelInHand(itemModels, TrinketItemRegistry.FOE_GLASS.get());
        iconInSlotModelInHand(itemModels, TrinketItemRegistry.BLOOD_PACT_VIAL.get());

        // Lore tomes — hand-authored item models exist; declare so datagen validation passes.
        iconInSlotModelInHand(itemModels, LoreItemRegistry.A_HISTORY_OF_MAGIC.get());
        iconInSlotModelInHand(itemModels, LoreItemRegistry.HOGWARTS_A_HISTORY.get());
        iconInSlotModelInHand(itemModels, LoreItemRegistry.RISE_AND_FALL_OF_THE_DARK_ARTS.get());

        for (WoodSet woodSet : ModBlocks.ALL_WOOD_SETS) {
            generateWoodSet(blockModels, woodSet);
        }

        generateWizardingWorld(blockModels, itemModels);
        generateLocationBlocks(blockModels);
        generateArchitecture(blockModels);
        generateWoodFittings(blockModels, itemModels);
    }

    /**
     * The flat 16x16 icon wherever an item is <em>looked at</em> — inventory slot, dropped on the
     * ground, item frame, shelf — and its hand-written cuboid {@code models/item/<id>.json} in hand.
     *
     * <p>Vanilla's spyglass and trident do exactly this, through the same
     * {@link ItemModelGenerators#createFlatModelDispatch}. These items used to show the cuboid
     * everywhere, so every slot held a tiny tilted box and the drawn icon was never seen. The flat
     * model is written as {@code <id>_inventory} because {@code <id>} is the cuboid, which lives in
     * {@code src/main/resources} and is not ours to overwrite.
     */
    private static void iconInSlotModelInHand(ItemModelGenerators itemModels, Item item) {
        if (item instanceof AnimatedItem) {
            iconInSlotGeoInHand(itemModels, item, flatIcon(itemModels, item, "_inventory"));
            return;
        }
        Identifier icon = ModelTemplates.FLAT_ITEM.create(ModelLocationUtils.getModelLocation(item, "_inventory"),
                TextureMapping.layer0(item), itemModels.modelOutput);
        itemModels.itemModelOutput.accept(item, ItemModelGenerators.createFlatModelDispatch(
                ItemModelUtils.plainModel(icon), ItemModelUtils.plainModel(ModelLocationUtils.getModelLocation(item))));
    }

    /**
     * The slot/hand split for an {@code AnimatedItem}: {@code icon} in slots, the GeckoLib model in
     * hand. The special model's {@code base} contributes only display transforms, so it is
     * {@code models/item/<id>_held.json}: transforms computed by {@code tools/item_geo.py} from the
     * geo itself. It used to be whatever sat at {@code models/item/<id>.json} — a flat sprite or an
     * old cuboid — whose transforms assumed a model standing on y 0, while GeckoLib draws geo y 0 at
     * the centre of the item cube, so every geo item rendered eight units high.
     */
    private static void iconInSlotGeoInHand(ItemModelGenerators itemModels, Item item, Identifier icon) {
        String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath();
        if (FLAT_IN_HAND.contains(id)) {
            flatInHandGeoOnDisplays(itemModels, item, icon, id);
            return;
        }
        itemModels.itemModelOutput.accept(item, ItemModelGenerators.createFlatModelDispatch(
                "standard_book_of_spells".equals(id) ? spellBookCovers(icon) : ItemModelUtils.plainModel(icon),
                ItemModelUtils.specialModel(ModelLocationUtils.getModelLocation(item, "_held"),
                        new GeckolibItemSpecialRenderer.Unbaked())));
    }

    /**
     * A spell textbook's cover in slots: one flat model per shipped book ({@code models/item/spell_books/<id>},
     * hand-written in src/main, drawn by {@code tools/spell_book_icons.py}), chosen by the stack's {@code spell_book}
     * component; a page with one spell, or a pack's own book, keeps the plain Standard Book of Spells icon.
     */
    private static net.minecraft.client.renderer.item.ItemModel.Unbaked spellBookCovers(Identifier fallback) {
        java.util.List<net.minecraft.client.renderer.item.SelectItemModel.SwitchCase<String>> cases = new java.util.ArrayList<>();
        for (String book : at.koopro.wizardsandbeasts.spell.learning.book.SpellBooks.SHIPPED) {
            cases.add(ItemModelUtils.when(at.koopro.wizardsandbeasts.spell.learning.book.SpellBooks.canonical(book),
                    ItemModelUtils.plainModel(Identifier.fromNamespaceAndPath(
                            at.koopro.wizardsandbeasts.WizardsAndBeastsMod.MODID, "item/spell_books/" + book))));
        }
        return ItemModelUtils.select(new net.minecraft.client.renderer.item.properties.select.ComponentContents<>(
                at.koopro.wizardsandbeasts.registry.ModDataComponents.SPELL_BOOK.get()),
                ItemModelUtils.plainModel(fallback), cases);
    }

    /**
     * Items held the way vanilla holds a snowball or a slime ball (owner, 2026-11-25: "like Mojang would do it"):
     * the flat sprite in slots, on the ground, in frames <em>and in hand</em>. Their GeckoLib model -- one cube,
     * vanilla style -- is left to the contexts nobody holds: display entities ({@code none}) and the head.
     */
    private static final Set<String> FLAT_IN_HAND = Set.of("quaffle", "bludger", "golden_snitch");

    private static void flatInHandGeoOnDisplays(ItemModelGenerators itemModels, Item item, Identifier icon, String id) {
        Identifier hand = SMALL_IN_HAND.contains(id) ? flatIcon(itemModels, item, "_hand", SMALL_FLAT_ITEM) : icon;
        itemModels.itemModelOutput.accept(item, ItemModelUtils.select(
                new net.minecraft.client.renderer.item.properties.select.DisplayContext(),
                ItemModelUtils.specialModel(ModelLocationUtils.getModelLocation(item, "_held"),
                        new GeckolibItemSpecialRenderer.Unbaked()),
                ItemModelUtils.when(java.util.List.of(net.minecraft.world.item.ItemDisplayContext.GUI,
                        net.minecraft.world.item.ItemDisplayContext.GROUND, net.minecraft.world.item.ItemDisplayContext.FIXED,
                        net.minecraft.world.item.ItemDisplayContext.ON_SHELF), ItemModelUtils.plainModel(icon)),
                ItemModelUtils.when(java.util.List.of(net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
                        net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,
                        net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_LEFT_HAND,
                        net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_RIGHT_HAND), ItemModelUtils.plainModel(hand))));
    }

    private static Identifier flatIcon(ItemModelGenerators itemModels, Item item, String suffix) {
        return flatIcon(itemModels, item, suffix, ModelTemplates.FLAT_ITEM);
    }

    private static Identifier flatIcon(ItemModelGenerators itemModels, Item item, String suffix, ModelTemplate template) {
        return template.create(ModelLocationUtils.getModelLocation(item, suffix),
                TextureMapping.layer0(item), itemModels.modelOutput);
    }

    /** A flat item, or — once it is an {@code AnimatedItem} — that flat model in slots. */
    private static void flatOrGeo(ItemModelGenerators itemModels, Item item) {
        flatOrGeo(itemModels, item, ModelTemplates.FLAT_ITEM);
    }

    /**
     * {@link #flatOrGeo(ItemModelGenerators, Item)} with a chosen flat template — the brooms are
     * {@code FLAT_HANDHELD_ITEM}. Every flat item model is generated here: a hand-written copy in
     * src/main would be identical and silently win over this one.
     */
    private static void flatOrGeo(ItemModelGenerators itemModels, Item item, ModelTemplate template) {
        if (item instanceof AnimatedItem) {
            iconInSlotGeoInHand(itemModels, item, flatIcon(itemModels, item, "", template));
        } else if (template == ModelTemplates.FLAT_ITEM) {
            flat(itemModels, item);
        } else {
            itemModels.generateFlatItem(item, template);
        }
    }

    /**
     * The same generators, but every block model they write is cut out.
     *
     * <p>Vanilla's cross, crop, torch and lantern templates carry no render type: vanilla gives its own
     * saplings and torches {@code cutout} from a hard-coded table in {@code ItemBlockRenderTypes}, and a
     * block missing from that table renders {@code SOLID}. So every mod sapling, crop, torch and lantern
     * built from those templates drew its transparent pixels as opaque colour: a mandrake crop was four
     * green walls, mallowsweet a pink-and-green box (seen in a real client, 2026-11-05). NeoForge reads
     * {@code render_type} from the model, so this adds it to each block model on its way out, and the
     * vanilla template code stays the single source of the geometry.
     */
    private static BlockModelGenerators cutout(BlockModelGenerators blockModels) {
        return new BlockModelGenerators(blockModels.blockStateOutput, blockModels.itemModelOutput,
                (id, instance) -> blockModels.modelOutput.accept(id, !id.getPath().startsWith("block/") ? instance : () -> {
                    com.google.gson.JsonObject json = instance.get().getAsJsonObject().deepCopy();
                    json.addProperty("render_type", "minecraft:cutout");
                    return json;
                }));
    }

    private void generateWizardingWorld(BlockModelGenerators blockModels, ItemModelGenerators itemModels) {
        TextureMapping cobwebCross = TextureMapping.cross(Identifier.withDefaultNamespace("block/cobweb"));
        cutout(blockModels).createCrossBlockWithDefaultItem(ModBlocks.DEVILS_SNARE.get(),
                BlockModelGenerators.PlantType.NOT_TINTED, cobwebCross);

        cutout(blockModels).createCropBlock(ModBlocks.MANDRAKE_CROP.get(), BlockStateProperties.AGE_7,
                new int[] { 0, 1, 1, 2, 2, 2, 2, 3 });

        cutout(blockModels).createCrossBlockWithDefaultItem(ModBlocks.MALLOWSWEET.get(), BlockModelGenerators.PlantType.NOT_TINTED);

        createAcromantulaWeb(blockModels, ModBlocks.ACROMANTULA_WEB.get());

        createHouseBanner(blockModels, ModBlocks.GRYFFINDOR_BANNER.get());
        createHouseBanner(blockModels, ModBlocks.SLYTHERIN_BANNER.get());
        createHouseBanner(blockModels, ModBlocks.RAVENCLAW_BANNER.get());
        createHouseBanner(blockModels, ModBlocks.HUFFLEPUFF_BANNER.get());

        createVanishingCabinet(blockModels, ModBlocks.VANISHING_CABINET.get());
        createMirrorOfErised(blockModels, ModBlocks.MIRROR_OF_ERISED.get());

        TextureMapping torchCross = TextureMapping.cross(Identifier.withDefaultNamespace("block/torch"));
        // The placed candle used to draw the vanilla torch cross, so the block in the world
        // was a plain torch and floating_candle.png only ever showed up on the item. Pointing
        // the cross at our own sprite fixed the wrong texture but not the wrong shape: a
        // cross is two flat billboards, which is right for a sapling and wrong for a candle
        // — in world it read as a paper cut-out, and the item was that same sheet extruded
        // into a wafer. It is a real candle now, wax and flame.
        propBlock(blockModels, ModBlocks.FLOATING_CANDLE.get(), floatingCandleModel(),
                floatingCandleTexture(), false);
        cutout(blockModels).createCrossBlock(ModBlocks.DELUMINATOR_LIGHT.get(), BlockModelGenerators.PlantType.NOT_TINTED, torchCross);
        // These were emitting TexturedModel.LEAVES — a full cube — so every unlit torch
        // rendered as a solid block with the torch sprite tiled over all six faces.
        // createNormalTorch emits the real torch/wall-torch models (and the flat item
        // model) from the same texture, exactly as vanilla does for its own torches.
        cutout(blockModels).createNormalTorch(ModBlocks.UNLIT_TORCH.get(), ModBlocks.UNLIT_WALL_TORCH.get());
        cutout(blockModels).createNormalTorch(ModBlocks.UNLIT_SOUL_TORCH.get(), ModBlocks.UNLIT_SOUL_WALL_TORCH.get());
        cutout(blockModels).createNormalTorch(ModBlocks.UNLIT_COPPER_TORCH.get(), ModBlocks.UNLIT_COPPER_WALL_TORCH.get());

        // A cube-shaped cauldron gave no sign there was anything in it, which is the entire
        // point of a cauldron. These get a real footed vessel with an open rim, so the brew
        // surface is visible down inside it.
        ExtendedModelTemplate cauldron = cauldronModel();
        // Each pot's item is the placed P0 pot, carried empty, with the pot's own mark (p0PotItemModel; pewter approved
        // first, the other six after it, 2026-12-09). Block state and block model (break particles; the placed pot is
        // drawn by its rig) stay as they were. Own item textures: the old <pot>_side/_top stay as they are, because
        // tools/brew_pot_assets.py recolours pewter's into five other pots' faces.
        java.util.Map<Block, PotMark> marks = new java.util.LinkedHashMap<>();
        marks.put(ModBlocks.PEWTER_CAULDRON.get(), PotMark.PLAIN);
        marks.put(ModBlocks.BRASS_CAULDRON.get(), PotMark.BANDED_BASE);
        marks.put(ModBlocks.WIZARDING_COPPER_CAULDRON.get(), PotMark.FLARED_LIP);
        marks.put(ModBlocks.SILVER_CAULDRON.get(), PotMark.TALL_EARS);
        marks.put(ModBlocks.GOLD_CAULDRON.get(), PotMark.DOUBLE_LIP);
        marks.put(ModBlocks.IMPORTED_CAULDRON.get(), PotMark.THIN_PATCHED);
        marks.put(ModBlocks.SELF_STIRRING_CAULDRON.get(), PotMark.LADLE);
        for (var entry : marks.entrySet()) {
            Block pot = entry.getKey();
            PotMark mark = entry.getValue();
            propBlockState(blockModels, pot, cauldron, sideTop(pot, "_side"), false);
            TextureMapping textures = new TextureMapping()
                    .put(TextureSlot.PARTICLE, TextureMapping.getBlockTexture(pot, "_item_side"))
                    .put(TextureSlot.SIDE, TextureMapping.getBlockTexture(pot, "_item_side"))
                    .put(TextureSlot.TOP, TextureMapping.getBlockTexture(pot, "_item_top"))
                    .put(TextureSlot.INSIDE, TextureMapping.getBlockTexture(pot, "_item_inside"));
            if (mark.hasDetail()) {
                textures.put(DETAIL, TextureMapping.getBlockTexture(pot, "_item_detail"));
            }
            blockModels.registerSimpleItemModel(pot, p0PotItemModel(mark).createWithSuffix(pot, "_item", textures,
                    blockModels.modelOutput));
        }
        // The collapsible pot is carried folded (it only folds empty, WizardingCauldronBlock#fold), so its item is
        // the folded pot, not a small open one; placed, it is the same open pot as the others.
        Block collapsible = ModBlocks.COLLAPSIBLE_CAULDRON.get();
        propBlockState(blockModels, collapsible, cauldron, sideTop(collapsible, "_side"), false);
        blockModels.registerSimpleItemModel(collapsible, foldedCauldronModel().createWithSuffix(collapsible, "_folded",
                new TextureMapping()
                        .put(TextureSlot.PARTICLE, TextureMapping.getBlockTexture(collapsible, "_folded_side"))
                        .put(TextureSlot.SIDE, TextureMapping.getBlockTexture(collapsible, "_folded_side"))
                        .put(TextureSlot.TOP, TextureMapping.getBlockTexture(collapsible, "_folded_top")),
                blockModels.modelOutput));

        eggshellBlock(blockModels);
        propBlock(blockModels, ModBlocks.SPELL_TEACHER.get(), lecternModel(),
                sideTop(ModBlocks.SPELL_TEACHER.get(), "")
                        .put(TextureSlot.FRONT, modLoc("block/examination_desk_paper")), true);
        // Walnut frame, an ash handle (the wand woods' own planks and stripped log), birch-twig bristles.
        propBlock(blockModels, ModBlocks.BROOM_RACK.get(), broomRackModel(), new TextureMapping()
                .put(TextureSlot.PARTICLE, modLoc("block/walnut_planks"))
                .put(TextureSlot.SIDE, modLoc("block/walnut_planks"))
                .put(TextureSlot.END, modLoc("block/stripped_ash_log"))
                .put(TextureSlot.TEXTURE, modLoc("block/broom_rack_bristles")), true);

        java.util.List<net.minecraft.world.item.Item> wizardingItems = java.util.List.of(
                ConsumableItemRegistry.BEZOAR.get(), ConsumableItemRegistry.MOONCALF_DUNG.get(),
                ConsumableItemRegistry.ERUMPENT_HORN.get(), ConsumableItemRegistry.MANDRAKE.get(),
                ConsumableItemRegistry.BABY_MANDRAKE.get(), MiscItemRegistry.EARMUFFS.get(),
                TrinketItemRegistry.PORTKEY.get(), TrinketItemRegistry.PERUVIAN_DARKNESS_POWDER.get(), TrinketItemRegistry.DECOY_DETONATOR.get(),
                TrinketItemRegistry.EXTENDABLE_EARS.get(), MiscItemRegistry.FLOO_POWDER.get());
        for (net.minecraft.world.item.Item item : wizardingItems) {
            flatOrGeo(itemModels, item);
        }

        // Dittany and the wizard card moved off generateFlatItem: both now ship a hand-written
        // cuboid model from tools/item_models_3d.py, and leaving them in the flat list would emit
        // a second, competing models/item/<id>.json into the generated pack.
        // The Sneakoscope ships a hand-written items/ definition: a minecraft:range_dispatch over
        // eight pre-rotated spin frames, driven by SneakoscopeSpinProperty. generateFlatItem would
        // emit a competing single-model items/sneakoscope.json over the top of it.
        itemModels.declareCustomModelItem(TrinketItemRegistry.SNEAKOSCOPE.get());

        // The hair ships a hand-written items/ definition: a range_dispatch over
        // minecraft:use_duration through the fade frames. generateFlatItem would emit a
        // competing single-model items/demiguise_hair.json over the top of it.
        itemModels.declareCustomModelItem(ConsumableItemRegistry.DEMIGUISE_HAIR.get());

        iconInSlotModelInHand(itemModels, ConsumableItemRegistry.DITTANY.get());
        itemModels.declareCustomModelItem(ConsumableItemRegistry.FAMOUS_WIZARD_CARD.get());

        // Same reason, for the two that grew a cuboid model in tools/item_models_3d.py: the
        // Remembrall and the Omnioculars are objects you look *into*, which a flat sprite
        // cannot show. Both were already emitting a model into each resource root before
        // that, so declaring them also settles which one the game loads.
        flatOrGeo(itemModels, TrinketItemRegistry.REMEMBRALL.get());
        iconInSlotModelInHand(itemModels, TrinketItemRegistry.OMNI_OCULARS.get());

        // The brew ships a hand-written items/ definition: the same slot/hand dispatch as
        // iconInSlotModelInHand, but both branches carry a wizards_and_beasts:brew tint source,
        // which is what paints the liquid the colour of whatever brew is in the bottle (the icon's
        // liquid is its own greyscale layer1, so the glass stays untinted). It cannot be generated here — the tint source's MapCodec is registered
        // from client mod-bus code that runData never fires, so datagen has no way to serialise it. The
        // declaration stays so datagen does not emit a competing flat model; src/main wins the merge.
        itemModels.declareCustomModelItem(ConsumableItemRegistry.BREW.get());
        // Consumables use custom item models so they can point at vanilla textures while art is pending.
        iconInSlotModelInHand(itemModels, ConsumableItemRegistry.BUTTERBEER.get());
        itemModels.generateFlatItem(ConsumableItemRegistry.EMPTY_BUTTERBEER_MUG.get(),
                net.minecraft.client.data.models.model.ModelTemplates.FLAT_ITEM);
        iconInSlotModelInHand(itemModels, ConsumableItemRegistry.PUMPKIN_JUICE.get());
        flat(itemModels, ConsumableItemRegistry.CHOCOLATE_FROG.get());
        iconInSlotModelInHand(itemModels, ConsumableItemRegistry.BERTIE_BOTTS_EVERY_FLAVOUR_BEANS.get());
        iconInSlotModelInHand(itemModels, ConsumableItemRegistry.DROOBLES_BEST_BLOWING_GUM.get());
        iconInSlotModelInHand(itemModels, ConsumableItemRegistry.FIREWHISKY.get());
        itemModels.generateFlatItem(ConsumableItemRegistry.GILLYWEED.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ConsumableItemRegistry.DIRIGIBLE_PLUM.get(), ModelTemplates.FLAT_ITEM);
        iconInSlotModelInHand(itemModels, ConsumableItemRegistry.TREACLE_TART.get());
        iconInSlotModelInHand(itemModels, ConsumableItemRegistry.PUMPKIN_PASTY.get());
        itemModels.generateFlatItem(ConsumableItemRegistry.FIZZING_WHIZZBEE.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ConsumableItemRegistry.PEPPERMINT_TOAD.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ConsumableItemRegistry.BLOOD_LOLLIPOP.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ConsumableItemRegistry.CHOCOLATE_RASPBERRY_ICE_CREAM.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ConsumableItemRegistry.STRAWBERRY_PEANUT_BUTTER_ICE_CREAM.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ConsumableItemRegistry.ICE_CREAM_SUNDAE.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ConsumableItemRegistry.PET_CAGE.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ConsumableItemRegistry.PET_BASKET.get(), ModelTemplates.FLAT_ITEM);
        iconInSlotModelInHand(itemModels, DarkArtefactItemRegistry.INVISIBILITY_CLOAK.get());
        iconInSlotModelInHand(itemModels, DarkArtefactItemRegistry.DEATHLY_HALLOW_CLOAK.get());
        iconInSlotModelInHand(itemModels, TrinketItemRegistry.TIME_TURNER.get());

        // Same cube problem as the torches. All three are real LanternBlocks, so they
        // carry the HANGING property to dispatch on, and get both the standing and
        // hanging variants built from the 16x48 lantern texture layout.
        createLanternWithoutItem(cutout(blockModels), ModBlocks.UNLIT_LANTERN.get());
        createLanternWithoutItem(cutout(blockModels), ModBlocks.UNLIT_SOUL_LANTERN.get());
        createLanternWithoutItem(cutout(blockModels), ModBlocks.UNLIT_COPPER_LANTERN.get());
        blockModels.createTrivialBlock(ModBlocks.UNLIT_GLOWSTONE.get(), TexturedModel.LEAVES);

        blockModels.createTrivialBlock(ModBlocks.WARDING_STONE.get(), TexturedModel.CUBE);
        // The Chamber's working parts wear vanilla stone so they read as the wall they stand in; open, they are not
        // drawn at all (their getRenderShape), so one model per block serves every state.
        chamberBlock(blockModels, ModBlocks.CHAMBER_SEAL.get(), Identifier.withDefaultNamespace("block/stone_bricks"));
        chamberBlock(blockModels, ModBlocks.SETTLEMENT_POST.get(),
                Identifier.fromNamespaceAndPath(at.koopro.wizardsandbeasts.WizardsAndBeastsMod.MODID, "block/hogsmeade_worn_stone"));
        chamberBlock(blockModels, ModBlocks.CHAMBER_GATE.get(), Identifier.withDefaultNamespace("block/dark_prismarine"));
        chamberBlock(blockModels, ModBlocks.CHAMBER_HEART.get(),
                Identifier.withDefaultNamespace("block/gilded_blackstone"));
        blockModels.createTrivialBlock(ModBlocks.POCKET_CONFIGURATOR.get(), TexturedModel.CUBE);

        // Placed trunks. TrunkBlock has carried a FACING property all along, but with one
        // sprite on all six faces there was nothing to orient — the lid and the lock now
        // give it meaning.
        ExtendedModelTemplate trunk = trunkModel();
        for (Block chest : java.util.List.of(ModBlocks.ENCHANTED_TRUNK.get(), ModBlocks.EXPANDED_TRUNK.get(),
                ModBlocks.MASTERS_TRUNK.get(), ModBlocks.MOODYS_TRUNK.get())) {
            propBlock(blockModels, chest, trunk, sideFrontTop(chest), true);
        }
        propBlock(blockModels, ModBlocks.NEWTS_CASE.get(), caseModel(), sideFrontTop(ModBlocks.NEWTS_CASE.get()), true);

        // Tents render entirely through GeoBlockRenderer (RenderShape.INVISIBLE), so these models are never
        // drawn — they exist so the blocks have a blockstate at all (no "Missing model for variant" spam)
        // and so break/step particles pick up the tent texture.
        blockModels.createTrivialBlock(ModBlocks.TENT_CANVAS.get(), TexturedModel.LEAVES);
        blockModels.createNonTemplateModelBlock(ModBlocks.TENT_PART.get(), ModBlocks.TENT_CANVAS.get());
        itemModels.declareCustomModelItem(ModBlocks.TENT_CANVAS_ITEM.get());
        blockModels.createTrivialBlock(ModBlocks.TENT_GRAND.get(), TexturedModel.LEAVES);

        blockModels.createTrivialBlock(ModBlocks.WANDMAKERS_BENCH.get(), TexturedModel.LEAVES);
        propBlock(blockModels, ModBlocks.EXAMINATION_DESK.get(), deskModel(),
                sideTop(ModBlocks.EXAMINATION_DESK.get(), "")
                        .put(TextureSlot.FRONT, TextureMapping.getBlockTexture(ModBlocks.EXAMINATION_DESK.get(), "_paper"))
                        .put(TextureSlot.BACK, TextureMapping.getBlockTexture(ModBlocks.EXAMINATION_DESK.get(), "_ink")),
                false);
    }

    // --- Architecture (ArchitectureBlocks: each piece says what it is) ---

    private void generateArchitecture(BlockModelGenerators blockModels) {
        for (var piece : at.koopro.wizardsandbeasts.registry.ArchitectureBlocks.PIECES) {
            Block block = piece.block().get();
            Block base = piece.base().get();
            switch (piece.shape()) {
                case CUBE -> blockModels.createTrivialCube(block);
                case PILLAR -> blockModels.woodProvider(block).log(block);
                case SLAB -> blockModels.familyWithExistingFullBlock(base).slab(block);
                case STAIRS -> blockModels.familyWithExistingFullBlock(base).stairs(block);
                case WALL -> blockModels.familyWithExistingFullBlock(base).wall(block);
            }
        }
    }

    // --- Wood fittings and location doors (WoodFittings) ---

    private void generateWoodFittings(BlockModelGenerators blockModels, ItemModelGenerators itemModels) {
        for (var f : at.koopro.wizardsandbeasts.registry.WoodFittings.WOODS) {
            Block planks = f.wood().planks().get();
            blockModels.familyWithExistingFullBlock(planks).fence(f.fence().get()).fenceGate(f.gate().get())
                    .button(f.button().get()).pressurePlate(f.plate().get());
            cutout(blockModels).createDoor(f.door().get());
            cutout(blockModels).createOrientableTrapdoor(f.trapdoor().get());
            blockModels.createParticleOnlyBlock(f.sign().get(), planks);
            blockModels.createParticleOnlyBlock(f.wallSign().get(), planks);
            itemModels.generateFlatItem(f.signItem().get(), ModelTemplates.FLAT_ITEM);
            blockModels.createHangingSign(f.wood().strippedLog().get(), f.hangingSign().get(), f.wallHangingSign().get());
            blockModels.createShelf(f.shelf().get(), f.wood().strippedLog().get());
            cutout(blockModels).createPlantWithDefaultItem(f.wood().sapling().get(), f.pottedSapling().get(),
                    BlockModelGenerators.PlantType.NOT_TINTED);
        }
        for (var b : at.koopro.wizardsandbeasts.registry.WoodBoats.ALL) {
            itemModels.generateFlatItem(b.boatItem().get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(b.chestBoatItem().get(), ModelTemplates.FLAT_ITEM);
        }
        for (var d : at.koopro.wizardsandbeasts.registry.WoodFittings.DOORS) {
            cutout(blockModels).createDoor(d.door().get());
            cutout(blockModels).createOrientableTrapdoor(d.trapdoor().get());
        }
    }

    // --- Location decorative block datagen ---

    private void generateLocationBlocks(BlockModelGenerators blockModels) {
        // Ministry of Magic
        genVariants(blockModels, MinistryBlocks.MINISTRY_BLACK_MARBLE);
        genPillar(blockModels, MinistryBlocks.MINISTRY_BLACK_MARBLE_PILLAR);
        genStairs(blockModels, MinistryBlocks.MINISTRY_BLACK_MARBLE_TILES);
        genVariants(blockModels, MinistryBlocks.MINISTRY_GILDED_BLACK_MARBLE);
        genBlock(blockModels, MinistryBlocks.MINISTRY_GILDED_TRIM);
        genStairs(blockModels, MinistryBlocks.MINISTRY_DARK_TILE);
        genSlab(blockModels, MinistryBlocks.MINISTRY_FLOOR_TILE);
        genBlock(blockModels, MinistryBlocks.MINISTRY_WALL_PANEL);

        // Hogwarts Castle
        genVariants(blockModels, HogwartsBlocks.HOGWARTS_STONE);
        genVariants(blockModels, HogwartsBlocks.HOGWARTS_STONE_BRICKS);
        genBlock(blockModels, HogwartsBlocks.HOGWARTS_CRACKED_STONE_BRICKS);
        genVariants(blockModels, HogwartsBlocks.HOGWARTS_MOSSY_STONE_BRICKS);
        genPillar(blockModels, HogwartsBlocks.HOGWARTS_STONE_PILLAR);
        genVariants(blockModels, HogwartsBlocks.HOGWARTS_DARK_STONE);
        genSlab(blockModels, HogwartsBlocks.HOGWARTS_FLAGSTONE);
        genSlab(blockModels, HogwartsBlocks.HOGWARTS_FLOOR_TILE);
        genBlock(blockModels, HogwartsBlocks.ENCHANTED_CEILING_TILE);

        // Diagon Alley
        genVariants(blockModels, DiagonAlleyBlocks.DIAGON_BRICK);
        genStairs(blockModels, DiagonAlleyBlocks.DIAGON_BRICK_TILES);
        genVariants(blockModels, DiagonAlleyBlocks.DIAGON_WORN_BRICK);
        genVariants(blockModels, DiagonAlleyBlocks.DIAGON_COBBLESTONE);
        genStairs(blockModels, DiagonAlleyBlocks.DIAGON_SHOPFRONT_WOOD);
        genStairs(blockModels, DiagonAlleyBlocks.DIAGON_SHOPFRONT_PLANKS);
        genStairs(blockModels, DiagonAlleyBlocks.DIAGON_PAINTED_WOOD_GREEN);
        genStairs(blockModels, DiagonAlleyBlocks.DIAGON_PAINTED_WOOD_PURPLE);
        // Diagon Street Stone: base + slab + pressure plate
        blockModels.family(DiagonAlleyBlocks.DIAGON_STREET_STONE.get())
                .slab(DiagonAlleyBlocks.DIAGON_STREET_STONE_SLAB.get())
                .pressurePlate(DiagonAlleyBlocks.DIAGON_STREET_STONE_PRESSURE_PLATE.get());

        // Hogsmeade
        genVariants(blockModels, HogsmeadeBlocks.HOGSMEADE_STONE);
        genVariants(blockModels, HogsmeadeBlocks.HOGSMEADE_STONE_BRICKS);
        genVariants(blockModels, HogsmeadeBlocks.HOGSMEADE_WORN_STONE);
        genStairs(blockModels, HogsmeadeBlocks.THREE_BROOMSTICKS_TIMBER);
        genStairs(blockModels, HogsmeadeBlocks.THREE_BROOMSTICKS_PLANKS);
        genStairs(blockModels, HogsmeadeBlocks.HONEYDUKES_PASTEL_PINK);
        genStairs(blockModels, HogsmeadeBlocks.HONEYDUKES_PASTEL_YELLOW);
        genStairs(blockModels, HogsmeadeBlocks.HOGSMEADE_ROOF_TILE);
        genVariants(blockModels, HogsmeadeBlocks.HOGSMEADE_CHIMNEY_BRICK);

        // Gringotts Bank
        genVariants(blockModels, GringottsBlocks.GRINGOTTS_WHITE_MARBLE);
        genPillar(blockModels, GringottsBlocks.GRINGOTTS_WHITE_MARBLE_PILLAR);
        genStairs(blockModels, GringottsBlocks.GRINGOTTS_WHITE_MARBLE_TILES);
        genVariants(blockModels, GringottsBlocks.GRINGOTTS_PALE_MARBLE);
        genBlock(blockModels, GringottsBlocks.GRINGOTTS_GOLD_TRIM);
        genVariants(blockModels, GringottsBlocks.GRINGOTTS_IRON_VAULT_STONE);
        genVariants(blockModels, GringottsBlocks.GRINGOTTS_VAULT_BRICKS);
        genVariants(blockModels, GringottsBlocks.GRINGOTTS_GOBLIN_STONEWORK);
        genSlab(blockModels, GringottsBlocks.GRINGOTTS_COUNTING_FLOOR);
    }

    private void genVariants(BlockModelGenerators b, LocationBlockHelper.VariantSet s) {
        b.family(s.base().get()).slab(s.slab().get()).stairs(s.stairs().get()).wall(s.wall().get());
    }

    private void genStairs(BlockModelGenerators b, LocationBlockHelper.StairSet s) {
        b.family(s.base().get()).slab(s.slab().get()).stairs(s.stairs().get());
    }

    private void genSlab(BlockModelGenerators b, LocationBlockHelper.SlabSet s) {
        b.family(s.base().get()).slab(s.slab().get());
    }

    private void genBlock(BlockModelGenerators b, LocationBlockHelper.BlockEntry e) {
        b.createTrivialBlock(e.block().get(), TexturedModel.CUBE);
    }

    // Uses woodProvider so the RotatedPillarBlock gets correct axis-rotation blockstate
    // with separate top (end) and side textures — same mechanism as logs.
    private void genPillar(BlockModelGenerators b, LocationBlockHelper.PillarEntry e) {
        b.woodProvider(e.block().get()).log(e.block().get());
    }

    // --- Wood set datagen ---

    private void generateWoodSet(BlockModelGenerators blockModels, WoodSet woodSet) {
        Block log = woodSet.log().get();
        Block strippedLog = woodSet.strippedLog().get();
        Block wood = woodSet.wood().get();
        Block strippedWood = woodSet.strippedWood().get();
        Block planks = woodSet.planks().get();
        Block slab = woodSet.slab().get();
        Block stairs = woodSet.stairs().get();
        Block leaves = woodSet.leaves().get();

        blockModels.woodProvider(log).log(log).wood(wood);
        blockModels.woodProvider(strippedLog).log(strippedLog).wood(strippedWood);

        blockModels.family(planks).slab(slab).stairs(stairs);

        blockModels.createTrivialBlock(leaves, TexturedModel.LEAVES);

    }

    // --- Prop geometry -------------------------------------------------------------
    //
    // These blocks are furniture, but every one of them used to render as a plain 16-cubed
    // cube with a single sprite on all six faces — a trunk's flank was stretched over its
    // lid, and the fireplace's hearth opening appeared on the back. The geometry is built
    // here rather than hand-written as JSON on purpose: a hand-authored model in
    // src/main/resources silently *wins* over the generated one (build.gradle:161 adds
    // src/generated as a second resource root and :164 excludes duplicates, main first),
    // while ModelProvider still demands a generated blockstate for every block. Keeping
    // both sides in datagen leaves exactly one source of truth.
    //
    // Faces with no explicit uv() inherit vanilla's automatic, world-aligned UVs, so each
    // element samples the part of the texture that sits at its own height.

    private static Identifier modLoc(String path) {
        return Identifier.fromNamespaceAndPath(at.koopro.wizardsandbeasts.WizardsAndBeastsMod.MODID, path);
    }

    private static ExtendedModelTemplateBuilder prop(TextureSlot... slots) {
        ExtendedModelTemplateBuilder builder = ExtendedModelTemplateBuilder.builder()
                .parent(Identifier.withDefaultNamespace("block/block"));
        for (TextureSlot slot : slots) {
            builder.requiredTextureSlot(slot);
        }
        return builder;
    }

    /**
     * Body, lid and crown, long and low like the placed trunk. This is the <em>inventory icon</em>: a placed trunk is
     * {@link net.minecraft.world.level.block.RenderShape#INVISIBLE} and drawn by its GeckoLib rig
     * ({@code tools/trunk_model.py}), whose lid opens; this keeps the same outline in the hand.
     */
    private static ExtendedModelTemplate trunkModel() {
        return prop(TextureSlot.PARTICLE, TextureSlot.SIDE, TextureSlot.FRONT, TextureSlot.TOP)
                .element(e -> e.from(1, 0, 3).to(15, 7, 13)
                        .textureAll(TextureSlot.SIDE)
                        .face(Direction.NORTH, f -> f.texture(TextureSlot.FRONT))
                        .face(Direction.DOWN, f -> f.texture(TextureSlot.SIDE).cullface(Direction.DOWN)))
                .element(e -> e.from(1, 7, 3).to(15, 10, 13)
                        .textureAll(TextureSlot.SIDE)
                        .face(Direction.NORTH, f -> f.texture(TextureSlot.FRONT))
                        .face(Direction.UP, f -> f.texture(TextureSlot.TOP)))
                .element(e -> e.from(2, 10, 4).to(14, 11, 12)
                        .textureAll(TextureSlot.TOP))
                .build();
    }

    /** Newt's Case as its icon: a suitcase lying flat, lower and shallower than a trunk. */
    private static ExtendedModelTemplate caseModel() {
        return prop(TextureSlot.PARTICLE, TextureSlot.SIDE, TextureSlot.FRONT, TextureSlot.TOP)
                .element(e -> e.from(1, 0, 4).to(15, 4, 12)
                        .textureAll(TextureSlot.SIDE)
                        .face(Direction.NORTH, f -> f.texture(TextureSlot.FRONT))
                        .face(Direction.DOWN, f -> f.texture(TextureSlot.SIDE).cullface(Direction.DOWN)))
                .element(e -> e.from(1, 4, 4).to(15, 7, 12)
                        .textureAll(TextureSlot.SIDE)
                        .face(Direction.NORTH, f -> f.texture(TextureSlot.FRONT))
                        .face(Direction.UP, f -> f.texture(TextureSlot.TOP)))
                .build();
    }

    /**
     * Footed vessel with a raised rim. This is the <em>inventory icon</em>, not the placed block.
     *
     * <p>A placed cauldron is {@link net.minecraft.world.level.block.RenderShape#INVISIBLE} and drawn
     * by its GeckoLib rig, which is what gives it a hollow inside and therefore a real empty state.
     * This model survives because the block item still needs a shape in the hand and the inventory,
     * and break and step particles still sample it.
     *
     * <p>It used to carry {@code tintindex 0} on the opening, painted by a block colour handler. Both
     * are gone: the tinted face was the pot's <em>lid</em>, invisible to anyone not standing directly
     * over the block, so it could never do the job it was added for.
     */
    private static ExtendedModelTemplate cauldronModel() {
        // The same silhouette as the placed rig (tools/cauldron_model.py): splayed feet, a bowl,
        // the widest belly, a shoulder, a pinched neck and a flared lip -- so the item in the hand
        // is the pot on the floor, not a box. Solid here: an icon has no inside to look into.
        ExtendedModelTemplateBuilder builder = prop(TextureSlot.PARTICLE, TextureSlot.SIDE, TextureSlot.TOP);
        float[][] feet = { { 2, 2 }, { 12, 2 }, { 2, 12 }, { 12, 12 } };
        for (float[] foot : feet) {
            builder.element(e -> e.from(foot[0], 0, foot[1]).to(foot[0] + 2, 4, foot[1] + 2)
                    .textureAll(TextureSlot.SIDE));
        }
        // {y0, y1, inset}: each layer a square inset from the block's edge.
        float[][] layers = { { 3, 6, 2 }, { 6, 9, 1 }, { 9, 11, 2 }, { 11, 12, 3 } };
        for (float[] l : layers) {
            builder.element(e -> e.from(l[2], l[0], l[2]).to(16 - l[2], l[1], 16 - l[2])
                    .textureAll(TextureSlot.SIDE));
        }
        // Lip as four walls rather than a slab: a slab would cap the pot and hide the brew.
        float[][] rim = {
                { 2, 2, 14, 4 },   // north
                { 2, 12, 14, 14 }, // south
                { 2, 4, 4, 12 },   // west
                { 12, 4, 14, 12 }, // east
        };
        for (float[] r : rim) {
            builder.element(e -> e.from(r[0], 12, r[1]).to(r[2], 13, r[3])
                    .textureAll(TextureSlot.SIDE));
        }
        builder.element(e -> e.from(4, 11.5F, 4).to(12, 12, 12)
                .textureAll(TextureSlot.SIDE)
                .face(Direction.UP, f -> f.texture(TextureSlot.TOP)));
        return builder.build();
    }

    /**
     * Each pot's own sign on its item, the P0 pot otherwise unchanged, so the eight read as one family (owner-approved
     * list, cauldron visual consistency 2026-12-09). The same words name the marks in {@code tools/brew_cauldron_rig.py}
     * {@code ITEM_POTS}, which paints each pot's sheets.
     */
    enum PotMark {
        /** Pewter: the student pot, the reference the others vary. */
        PLAIN,
        /** Brass ("steady"): a wider base, and a studded band standing proud round the belly's foot. */
        BANDED_BASE,
        /** Copper ("fast"): the lip flared a pixel further out; verdigris creeping up from the foot (texture). */
        FLARED_LIP,
        /** Silver (pure brews): the ring handles rise above the rim; a polished lip and belly streak (texture). */
        TALL_EARS,
        /** Solid gold ("heat holds", the pot Hagrid would not buy): a second studded rim round the shoulder, a thick
         * base on shorter feet. */
        DOUBLE_LIP,
        /** Imported (GF5, Percy: foreign bottoms are too thin and leak): a one-pixel lip, a dent pushed into the north
         * wall, and a riveted pewter patch on the west one. */
        THIN_PATCHED,
        /** Self-stirring (Shingleton, PS16): the oak ladle leaning out of the pot, as on the placed pot, and its gold
         * glints. */
        LADLE;

        /** Whether its item has a fourth sheet for what the mark adds. */
        boolean hasDetail() {
            return this == BANDED_BASE || this == DOUBLE_LIP || this == THIN_PATCHED || this == LADLE;
        }
    }

    /** What a {@link PotMark} adds: a band, a collar, the patch, oak and glints. */
    static final TextureSlot DETAIL = TextureSlot.create("detail");

    /**
     * A pot's item as the placed P0 pot (owner-approved sheet, docs/development/brewing_p0_look.png; the rig is
     * {@code tools/brew_cauldron_rig.py} {@code build()}), carried empty: the same parts at the same pixels, so the pot
     * in the hand is the pot on the floor. Three iron feet, a base, a square belly, a neck pinched in one pixel under a
     * rolled two-pixel lip, and a ring handle out of each side. Open and dark inside: an item is an empty pot, and a
     * brew colour would say it was full. Pewter is exactly that ({@link PotMark#PLAIN}, approved 2026-12-09); every
     * other pot adds its own {@link PotMark}.
     *
     * <p>Faces sample their own position, so the SIDE sheet is read in bands by height and TOP as a plan; every face
     * looking into the pot takes INSIDE, the floor takes TOP's dark middle, and the ears, which stand outside the block,
     * take one pixel. What a mark adds samples DETAIL. Textures from {@code tools/brew_cauldron_rig.py}
     * {@code paint_item}, in the placed pot's own ramp.
     */
    private static ExtendedModelTemplate p0PotItemModel(PotMark mark) {
        ExtendedModelTemplateBuilder builder = mark.hasDetail()
                ? prop(TextureSlot.PARTICLE, TextureSlot.SIDE, TextureSlot.TOP, TextureSlot.INSIDE, DETAIL)
                : prop(TextureSlot.PARTICLE, TextureSlot.SIDE, TextureSlot.TOP, TextureSlot.INSIDE);
        int footTop = mark == PotMark.DOUBLE_LIP ? 5 : 6;
        int baseInset = mark == PotMark.BANDED_BASE || mark == PotMark.DOUBLE_LIP ? 1 : 2;
        int[][] feet = { { 2, 6 }, { 12, 6 }, { 7, 12 } };
        for (int[] foot : feet) {
            builder.element(e -> e.from(foot[0], 0, foot[1]).to(foot[0] + 2, footTop, foot[1] + 2)
                    .textureAll(TextureSlot.SIDE));
        }
        builder.element(e -> e.from(baseInset, footTop, baseInset).to(16 - baseInset, 8, 16 - baseInset)
                .textureAll(TextureSlot.SIDE)
                // Both faces of the floor: TOP's dark middle only, so the lip's ring tones do not draw a light seam
                // where it meets the wall.
                .face(Direction.UP, f -> f.texture(TextureSlot.TOP).uvs(3, 3, 13, 13))
                .face(Direction.DOWN, f -> f.texture(TextureSlot.TOP).uvs(3, 3, 13, 13)));
        // Belly walls, the pinched neck, the rolled lip: each a square ring, its inward faces dark.
        if (mark == PotMark.THIN_PATCHED) {
            dentedFrontWall(builder);
            ring(builder, 1, 1, 8, 14, Direction.NORTH);
        } else {
            ring(builder, 1, 1, 8, 14);
        }
        ring(builder, 2, 1, 14, 15);
        switch (mark) {
            case FLARED_LIP -> ring(builder, 0, 3, 15, 16);
            case THIN_PATCHED -> ring(builder, 1, 1, 15, 16);
            default -> ring(builder, 1, 2, 15, 16);
        }
        // Ring handles: a post a pixel off the wall, tied to it at the top (and, rising above the rim, at the bottom).
        float[][] ears = mark == PotMark.TALL_EARS
                ? new float[][] { { -1, 11, 0, 18 }, { 0, 11, 1, 12 }, { 0, 17, 1, 18 },
                        { 16, 11, 17, 18 }, { 15, 11, 16, 12 }, { 15, 17, 16, 18 } }
                : new float[][] { { -1, 11, 0, 14 }, { 0, 13, 1, 14 }, { 16, 11, 17, 14 }, { 15, 13, 16, 14 } };
        // A flared lip reaches the column the ears' pixel of TOP sits in; the ears take the lip's own side tone then.
        TextureSlot earSheet = mark == PotMark.FLARED_LIP ? TextureSlot.SIDE : TextureSlot.TOP;
        float[] earUv = mark == PotMark.FLARED_LIP ? new float[] { 4, 0, 5, 1 } : new float[] { 0, 4, 1, 5 };
        for (float[] ear : ears) {
            builder.element(e -> {
                e.from(ear[0], ear[1], 7).to(ear[2], ear[3], 9).textureAll(earSheet);
                for (Direction d : Direction.values()) {
                    e.face(d, f -> f.texture(earSheet).uvs(earUv[0], earUv[1], earUv[2], earUv[3]));
                }
            });
        }
        switch (mark) {
            case BANDED_BASE -> detailRing(builder, 0, 8, 9);
            case DOUBLE_LIP -> detailRing(builder, 0, 12, 13);
            case THIN_PATCHED -> builder.element(e -> {
                // Percy's patch, a half pixel proud of the west wall beside the handle: the slot shows the west (lit)
                // and south sides, a frame the north, where the dent is, so each place a player meets the item shows
                // one of the two. On the south side, in the slot's shade, it did not read (client shot 2026-12-09).
                e.from(0.5F, 9, 9).to(1, 13, 14).textureAll(DETAIL);
                for (Direction d : Direction.values()) {
                    e.face(d, f -> f.texture(DETAIL).uvs(0, 0, 5, 4));
                }
            });
            case LADLE -> {
                // The ladle as on the placed pot (rig bone `ladle`, leaning): its bowl on the floor, the handle out
                // over the rim; and three glints over it.
                builder.element(e -> e.from(8, 8, 6).to(11, 9, 9).textureAll(DETAIL)
                        .face(Direction.UP, f -> f.texture(DETAIL).uvs(0, 0, 3, 3)));
                builder.element(e -> e.from(9, 9, 7).to(10, 22, 8)
                        .rotation(r -> r.singleAxis(Direction.Axis.Z, -22.5F).origin(9.5F, 9, 7.5F))
                        .textureAll(DETAIL)
                        .face(Direction.NORTH, f -> f.texture(DETAIL).uvs(2, 0, 3, 7))
                        .face(Direction.SOUTH, f -> f.texture(DETAIL).uvs(4, 0, 5, 7))
                        .face(Direction.EAST, f -> f.texture(DETAIL).uvs(6, 0, 7, 7))
                        .face(Direction.WEST, f -> f.texture(DETAIL).uvs(8, 0, 9, 7))
                        .face(Direction.UP, f -> f.texture(DETAIL).uvs(1, 1, 2, 2)));
                float[][] glints = { { 4, 18, 4 }, { 13, 20, 10 }, { 6, 21, 12 } };
                for (float[] g : glints) {
                    builder.element(e -> {
                        e.from(g[0], g[1], g[2]).to(g[0] + 1, g[1] + 1, g[2] + 1).textureAll(DETAIL);
                        for (Direction d : Direction.values()) {
                            e.face(d, f -> f.texture(DETAIL).uvs(0, 8, 1, 9));
                        }
                    });
                }
            }
            default -> { }
        }
        // From client shots (2026-12-09). The slot turned half round from a block's 225: the two north feet stand in
        // front, as on the P0 sheet; at 225 the lone south foot stood in the middle and read as a goblet's stem at
        // 16 px. The first-person hand lowered and smaller: at a block's transform only the lip showed, a grey box.
        // Ground, frame, shelf and third person keep the block's own transforms (the whole pot reads in all four).
        return builder
                .transform(net.minecraft.world.item.ItemDisplayContext.GUI,
                        t -> t.rotation(30, 45, 0).translation(0, 0, 0).scale(0.625F))
                .transform(net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,
                        t -> t.rotation(0, 45, 0).translation(0, 4, 0).scale(0.32F))
                .transform(net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
                        t -> t.rotation(0, 225, 0).translation(0, 4, 0).scale(0.32F))
                .build();
    }

    /**
     * A square ring {@code width} thick whose outer edge is {@code outer} in from the block's (north, south, west, east
     * pieces, as the rig), from {@code y0} to {@code y1}; its top takes TOP, its inward faces INSIDE. {@code skip}
     * leaves out pieces another method builds.
     */
    private static void ring(ExtendedModelTemplateBuilder builder, int outer, int width, int y0, int y1,
                             Direction... skip) {
        int o = outer, e2 = 16 - outer, w = width;
        // {x0, z0, x1, z1, the side facing into the pot}
        Object[][] pieces = {
                { o, o, e2, o + w, Direction.SOUTH, Direction.NORTH },
                { o, e2 - w, e2, e2, Direction.NORTH, Direction.SOUTH },
                { o, o + w, o + w, e2 - w, Direction.EAST, Direction.WEST },
                { e2 - w, o + w, e2, e2 - w, Direction.WEST, Direction.EAST },
        };
        java.util.List<Direction> skipped = java.util.List.of(skip);
        for (Object[] p : pieces) {
            if (skipped.contains((Direction) p[5])) {
                continue;
            }
            builder.element(e -> e.from((int) p[0], y0, (int) p[1]).to((int) p[2], y1, (int) p[3])
                    .textureAll(TextureSlot.SIDE)
                    .face(Direction.UP, f -> f.texture(TextureSlot.TOP))
                    .face((Direction) p[4], f -> f.texture(TextureSlot.INSIDE)));
        }
    }

    /** A one-pixel band proud of the belly, all round, in DETAIL (brass's base band, gold's second rim). */
    private static void detailRing(ExtendedModelTemplateBuilder builder, int outer, int y0, int y1) {
        int o = outer, e2 = 16 - outer;
        float[][] pieces = { { o, o, e2, o + 1 }, { o, e2 - 1, e2, e2 }, { o, o + 1, o + 1, e2 - 1 },
                { e2 - 1, o + 1, e2, e2 - 1 } };
        for (float[] p : pieces) {
            builder.element(e -> {
                e.from(p[0], y0, p[1]).to(p[2], y1, p[3]).textureAll(DETAIL);
                for (Direction d : Direction.values()) {
                    e.face(d, f -> f.texture(DETAIL).uvs(0, 0, 16, 1));
                }
            });
        }
    }

    /**
     * The imported pot's front wall with a dent: a two-by-two patch of the thin wall pushed a pixel into the pot right
     * of the centre, the wall whole round it.
     */
    private static void dentedFrontWall(ExtendedModelTemplateBuilder builder) {
        int[][] pieces = {
                { 1, 8, 1, 10, 14, 2 }, { 12, 8, 1, 15, 14, 2 },     // either side of the dent
                { 10, 8, 1, 12, 10, 2 }, { 10, 12, 1, 12, 14, 2 },   // under and over it
                { 10, 10, 2, 12, 12, 3 },                            // the dent itself, a pixel in
        };
        for (int[] p : pieces) {
            builder.element(e -> e.from(p[0], p[1], p[2]).to(p[3], p[4], p[5])
                    .textureAll(TextureSlot.SIDE)
                    .face(Direction.UP, f -> f.texture(TextureSlot.TOP))
                    .face(Direction.SOUTH, f -> f.texture(TextureSlot.INSIDE)));
        }
    }

    /**
     * The collapsible pot folded flat (PS5 sign, "Collapsible"; the folded look is ours, from the owner-approved P0
     * sheet, docs/development/brewing_p0_look.png): the wall telescoped into three nested rings, 14, 12 and 10 px
     * across, each one pixel higher than the one outside it, on a floor plate, with the bail handle's stub out to the
     * west. Three pixels tall in all, so a carried pot reads as a flat stepped tray, never as a small open pot.
     *
     * <p>Display: the slot and the hand lift it toward the middle (the disc sits on the model floor, five pixels
     * under the centre a block's transforms are built around); a frame stands it on its rim, face out and brought
     * forward of the backing, since lying flat it would be a three-pixel strip seen edge on; a shelf lays it down
     * flat like any block, where its stepped edge is what reads (stood up at shelf scale it was a dark square).
     * Textures from {@code tools/brew_cauldron_rig.py} in the placed pot's own collapsible ramp.
     */
    private static ExtendedModelTemplate foldedCauldronModel() {
        ExtendedModelTemplateBuilder builder = prop(TextureSlot.PARTICLE, TextureSlot.SIDE, TextureSlot.TOP);
        builder.element(e -> e.from(2, 0, 2).to(14, 1, 14)
                .textureAll(TextureSlot.SIDE)
                .face(Direction.UP, f -> f.texture(TextureSlot.TOP)));
        int[][] rings = { { 14, 0 }, { 12, 1 }, { 10, 2 } };   // {size, y}
        for (int[] ring : rings) {
            float s = ring[0], y = ring[1], o = 8 - s / 2;
            float[][] walls = {
                    { o, o, o + s, o + 1 },                     // north
                    { o, o + s - 1, o + s, o + s },             // south
                    { o, o + 1, o + 1, o + s - 1 },             // west
                    { o + s - 1, o + 1, o + s, o + s - 1 },     // east
            };
            for (float[] w : walls) {
                builder.element(e -> e.from(w[0], y, w[1]).to(w[2], y + 1, w[3])
                        .textureAll(TextureSlot.SIDE)
                        .face(Direction.UP, f -> f.texture(TextureSlot.TOP)));
            }
        }
        builder.element(e -> e.from(0, 0, 7).to(1, 1, 9)
                .textureAll(TextureSlot.SIDE)
                .face(Direction.UP, f -> f.texture(TextureSlot.TOP)));
        return builder
                .transform(net.minecraft.world.item.ItemDisplayContext.GUI,
                        t -> t.rotation(30, 225, 0).translation(0, 2.5F, 0).scale(0.8F))
                .transform(net.minecraft.world.item.ItemDisplayContext.GROUND,
                        t -> t.rotation(0, 0, 0).translation(0, 3, 0).scale(0.3F))
                .transform(net.minecraft.world.item.ItemDisplayContext.FIXED,
                        t -> t.rotation(-90, 0, 0).translation(0, 0, -7).scale(0.75F))
                .transform(net.minecraft.world.item.ItemDisplayContext.ON_SHELF,
                        t -> t.rotation(0, 180, 0).translation(0, 0, 0).scale(1.0F))
                .transform(net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                        t -> t.rotation(75, 45, 0).translation(0, 2.5F, 1.5F).scale(0.375F))
                .transform(net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_LEFT_HAND,
                        t -> t.rotation(75, 45, 0).translation(0, 2.5F, 1.5F).scale(0.375F))
                .transform(net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,
                        t -> t.rotation(0, 45, 0).translation(0, 3, 0).scale(0.4F))
                .transform(net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
                        t -> t.rotation(0, 225, 0).translation(0, 3, 0).scale(0.4F))
                .build();
    }

    /**
     * The O.W.L. examination desk at vanilla's level of prop detail (a lectern, a grindstone): a top with
     * an apron under its edge, four legs tied by low stretchers, and on the top an exam paper and an
     * inkwell with its quill. It was a slab on four posts, which read as any table.
     *
     * <p>Paper (FRONT) and ink (BACK) are {@code tools/prop_parts.py}'s; the wood is the desk's own.
     */
    private static ExtendedModelTemplate deskModel() {
        ExtendedModelTemplateBuilder builder =
                prop(TextureSlot.PARTICLE, TextureSlot.SIDE, TextureSlot.TOP, TextureSlot.FRONT, TextureSlot.BACK)
                        .element(e -> e.from(0, 13, 0).to(16, 15, 16)
                                .textureAll(TextureSlot.SIDE)
                                .face(Direction.UP, f -> f.texture(TextureSlot.TOP)))
                        // Apron: a frame just under the top's edge, set in by one.
                        .element(e -> e.from(1, 11, 1).to(15, 13, 15)
                                .textureAll(TextureSlot.SIDE));
        float[][] legs = { { 1, 1 }, { 13, 1 }, { 1, 13 }, { 13, 13 } };
        for (float[] leg : legs) {
            builder.element(e -> e.from(leg[0], 0, leg[1]).to(leg[0] + 2, 11, leg[1] + 2)
                    .textureAll(TextureSlot.SIDE)
                    .face(Direction.DOWN, f -> f.texture(TextureSlot.SIDE).cullface(Direction.DOWN)));
        }
        // Stretchers: low rails between the legs, front-back on both sides and one across the back.
        builder.element(e -> e.from(1.5F, 2, 3).to(2.5F, 3, 13).textureAll(TextureSlot.SIDE));
        builder.element(e -> e.from(13.5F, 2, 3).to(14.5F, 3, 13).textureAll(TextureSlot.SIDE));
        builder.element(e -> e.from(3, 2, 13.5F).to(13, 3, 14.5F).textureAll(TextureSlot.SIDE));
        // Exam paper lying on the top, a hair above it so it never z-fights.
        builder.element(e -> e.from(3, 15, 4).to(10, 15.1F, 12)
                .face(Direction.UP, f -> f.texture(TextureSlot.FRONT).uvs(0, 0, 16, 16)));
        // Inkwell, and the quill standing in it.
        builder.element(e -> e.from(11, 15, 4).to(13, 17, 6).textureAll(TextureSlot.BACK));
        builder.element(e -> e.from(11.75F, 16, 4.75F).to(12.25F, 21, 5.25F)
                .textureAll(TextureSlot.FRONT));
        return builder.build();
    }

    /**
     * Broom rack, authored facing north: two posts on foot blocks with caps, two rails along the south
     * edge with a pair of pegs on the top one, and a broom held on the pegs (an ash handle and a bundle
     * of twigs bound with a band). Walnut frame, ash handle, its own bristles texture.
     */
    private static ExtendedModelTemplate broomRackModel() {
        ExtendedModelTemplateBuilder builder = prop(TextureSlot.PARTICLE, TextureSlot.SIDE, TextureSlot.END,
                TextureSlot.TEXTURE);
        for (float x : new float[] { 1, 13 }) {
            builder.element(e -> e.from(x - 0.5F, 0, 12).to(x + 2.5F, 1, 16)
                    .textureAll(TextureSlot.SIDE)
                    .face(Direction.DOWN, f -> f.texture(TextureSlot.SIDE).cullface(Direction.DOWN)));
            builder.element(e -> e.from(x, 1, 13).to(x + 2, 15, 15).textureAll(TextureSlot.SIDE));
            builder.element(e -> e.from(x - 0.5F, 15, 12.5F).to(x + 2.5F, 16, 15.5F).textureAll(TextureSlot.SIDE));
        }
        for (float y : new float[] { 3, 12 }) {
            builder.element(e -> e.from(3, y, 13.5F).to(13, y + 2, 14.5F).textureAll(TextureSlot.SIDE));
        }
        // Pegs out of the top rail, either side of the handle.
        for (float x : new float[] { 5.5F, 9.5F }) {
            builder.element(e -> e.from(x, 12.5F, 11.5F).to(x + 1, 13.5F, 13.5F).textureAll(TextureSlot.SIDE));
        }
        return builder
                .element(e -> e.from(7, 4, 11).to(9, 16, 13).textureAll(TextureSlot.END))
                .element(e -> e.from(5.5F, 0, 9.5F).to(10.5F, 5, 14.5F)
                        .textureAll(TextureSlot.TEXTURE)
                        .face(Direction.DOWN, f -> f.texture(TextureSlot.TEXTURE).cullface(Direction.DOWN)))
                // The binding round the top of the bristles.
                .element(e -> e.from(6.5F, 4, 10.5F).to(9.5F, 5.5F, 13.5F).textureAll(TextureSlot.SIDE))
                .build();
    }

    /**
     * Spell teacher, a lectern at vanilla's prop detail: a stepped foot, a column with a collar at
     * each end, the reading desk tilted toward the reader, and an open book lying on it (two pages
     * either side of a spine, tilted with the desk). Pages are the exam paper texture.
     *
     * <p>-22.5 is the sign vanilla's own lectern desk uses. A positive X rotation raises the
     * north edge, which tilts the reading surface away from the reader.
     */
    private static ExtendedModelTemplate lecternModel() {
        return prop(TextureSlot.PARTICLE, TextureSlot.SIDE, TextureSlot.TOP, TextureSlot.FRONT)
                .element(e -> e.from(3, 0, 3).to(13, 1, 13)
                        .textureAll(TextureSlot.SIDE)
                        .face(Direction.DOWN, f -> f.texture(TextureSlot.SIDE).cullface(Direction.DOWN)))
                .element(e -> e.from(4, 1, 4).to(12, 2, 12).textureAll(TextureSlot.SIDE))
                .element(e -> e.from(6, 2, 6).to(10, 10, 10).textureAll(TextureSlot.SIDE))
                .element(e -> e.from(5, 3, 5).to(11, 4, 11).textureAll(TextureSlot.SIDE))
                .element(e -> e.from(5, 9, 5).to(11, 10, 11).textureAll(TextureSlot.SIDE))
                .element(e -> e.from(2, 10, 2).to(14, 12, 14)
                        .rotation(r -> r.singleAxis(Direction.Axis.X, -22.5F).origin(8, 11, 8))
                        .textureAll(TextureSlot.SIDE)
                        .face(Direction.UP, f -> f.texture(TextureSlot.TOP)))
                // The open book: two pages and the spine between them.
                .element(e -> e.from(3, 12, 3.5F).to(7.75F, 12.75F, 12.5F)
                        .rotation(r -> r.singleAxis(Direction.Axis.X, -22.5F).origin(8, 11, 8))
                        .textureAll(TextureSlot.FRONT))
                .element(e -> e.from(8.25F, 12, 3.5F).to(13, 12.75F, 12.5F)
                        .rotation(r -> r.singleAxis(Direction.Axis.X, -22.5F).origin(8, 11, 8))
                        .textureAll(TextureSlot.FRONT))
                .element(e -> e.from(7.75F, 12, 3.5F).to(8.25F, 12.5F, 12.5F)
                        .rotation(r -> r.singleAxis(Direction.Axis.X, -22.5F).origin(8, 11, 8))
                        .textureAll(TextureSlot.SIDE))
                .build();
    }

    /**
     * Emits a custom-geometry model, its blockstate (rotated to follow HORIZONTAL_FACING
     * when the block has that property) and the matching item model.
     *
     * <p>Unlike {@code createTrivialBlock}, neither {@code createHorizontallyRotatedBlock}
     * nor a raw {@link MultiVariantGenerator} registers an item model, and every block here
     * has a {@code BlockItem} — without the explicit call datagen fails with
     * "Missing item model definitions for: [...]".
     */
    /**
     * The Occamy eggshell, which is the one prop whose block and item want different art.
     *
     * <p>{@link #propBlock} points the item model at the block model, which is right for a cauldron
     * or a lectern — you want to see the thing you are about to place. It is wrong here: the shell
     * ships a hand-drawn 16x16 inventory sprite of a whole silver egg, and pointing the item at a
     * 6x5 sub-cube would leave that art with no consumer at all. So the block takes the two new
     * block textures and the item keeps its sprite.
     */
    private void eggshellBlock(BlockModelGenerators blockModels) {
        Block block = ModBlocks.OCCAMY_EGGSHELL.get();
        Identifier model = eggshellModel().create(block, sideTop(block, ""), blockModels.modelOutput);
        blockModels.blockStateOutput.accept(
                MultiVariantGenerator.dispatch(block, BlockModelGenerators.plainVariant(model))
                        .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        blockModels.registerSimpleFlatItemModel(block.asItem());
    }

    /** A full cube of one vanilla texture for every state of a block that has no item. */
    private static void chamberBlock(BlockModelGenerators blockModels, Block block, Identifier texture) {
        Identifier model = ModelTemplates.CUBE_ALL.create(block, TextureMapping.cube(texture), blockModels.modelOutput);
        blockModels.blockStateOutput.accept(
                MultiVariantGenerator.dispatch(block, BlockModelGenerators.plainVariant(model)));
    }

    private void propBlock(BlockModelGenerators blockModels, Block block,
                           ExtendedModelTemplate template, TextureMapping mapping, boolean rotated) {
        blockModels.registerSimpleItemModel(block, propBlockState(blockModels, block, template, mapping, rotated));
    }

    /** {@link #propBlock} without the item model, for a block whose item looks different from the placed block. */
    private static Identifier propBlockState(BlockModelGenerators blockModels, Block block,
                                             ExtendedModelTemplate template, TextureMapping mapping, boolean rotated) {
        Identifier model = template.create(block, mapping, blockModels.modelOutput);
        MultiVariantGenerator generator =
                MultiVariantGenerator.dispatch(block, BlockModelGenerators.plainVariant(model));
        blockModels.blockStateOutput.accept(
                rotated ? generator.with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING) : generator);
        return model;
    }

    /**
     * One half of a hanging banner: a single quad a half-pixel off the back face.
     *
     * <p>In game this quad is never drawn — {@code HouseBannerBlock} is {@code RenderShape.INVISIBLE}
     * and {@code HouseBannerRenderer} draws the waving cloth instead. The model stays because break
     * particles take their sprite from it, and it still shows the banner in a model viewer.
     *
     * <p>The cloth's outline — inset sides, swallowtail hem, the gap either side of the
     * hanging rod — is alpha in the texture, not geometry, so this stays one element and the
     * model needs {@code render_type: cutout} to honour it. The quad spans the full block
     * width because the texture's own transparent margins do the insetting; narrowing the
     * element instead would squeeze the sprite and bend the emblem.
     *
     * <p>Authored facing north, the face {@link BlockModelGenerators#ROTATION_HORIZONTAL_FACING}
     * leaves unrotated, which also matches the identity entry of {@code Shapes.rotateHorizontal}
     * used for the block's shape.
     */
    private static ExtendedModelTemplate bannerHalfModel() {
        return prop(TextureSlot.PARTICLE, TextureSlot.TEXTURE)
                .renderType("minecraft:cutout")
                .element(e -> e.from(0, 0, 15.5F).to(16, 16, 16)
                        .textureAll(TextureSlot.TEXTURE))
                .build();
    }

    /**
     * Banners are two blocks tall, so the halves are separate models chosen by
     * {@code DOUBLE_BLOCK_HALF} and then rotated as one by facing — chaining the two
     * dispatches gives the full 4x2 product.
     *
     * <p>The item is a flat sprite rather than the block model: half a banner in the hand
     * would be meaningless, so {@code <block>_item} is a whole banner drawn small.
     */
    private void createHouseBanner(BlockModelGenerators blockModels, Block block) {
        Identifier upper = bannerHalfModel().createWithSuffix(block, "_top",
                bannerTexture(block, "_top"), blockModels.modelOutput);
        Identifier lower = bannerHalfModel().createWithSuffix(block, "_bottom",
                bannerTexture(block, "_bottom"), blockModels.modelOutput);

        blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
                .with(PropertyDispatch.initial(BlockStateProperties.DOUBLE_BLOCK_HALF)
                        .select(DoubleBlockHalf.LOWER, BlockModelGenerators.plainVariant(lower))
                        .select(DoubleBlockHalf.UPPER, BlockModelGenerators.plainVariant(upper)))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));

        blockModels.registerSimpleItemModel(block,
                blockModels.createFlatItemModelWithBlockTexture(block.asItem(), block, "_item"));
    }

    /**
     * Lower half of a Vanishing Cabinet, authored facing north: a plinth a little proud of the body, and the body
     * whose north face is the lower half of the two doors.
     */
    private static ExtendedModelTemplate cabinetLowerModel() {
        return prop(TextureSlot.PARTICLE, TextureSlot.SIDE, TextureSlot.FRONT, TextureSlot.TOP)
                .element(e -> e.from(1, 0, 2).to(15, 2, 16)
                        .textureAll(TextureSlot.SIDE)
                        .face(Direction.UP, f -> f.texture(TextureSlot.TOP))
                        .face(Direction.DOWN, f -> f.texture(TextureSlot.TOP).cullface(Direction.DOWN)))
                .element(e -> e.from(1.5F, 2, 2.5F).to(14.5F, 16, 16)
                        .textureAll(TextureSlot.SIDE)
                        .face(Direction.NORTH, f -> f.texture(TextureSlot.FRONT)))
                .build();
    }

    /** Upper half: the rest of the doors under a cornice that overhangs them as the plinth does. */
    private static ExtendedModelTemplate cabinetUpperModel() {
        return prop(TextureSlot.PARTICLE, TextureSlot.SIDE, TextureSlot.FRONT, TextureSlot.TOP)
                .element(e -> e.from(1.5F, 0, 2.5F).to(14.5F, 13, 16)
                        .textureAll(TextureSlot.SIDE)
                        .face(Direction.NORTH, f -> f.texture(TextureSlot.FRONT)))
                .element(e -> e.from(1, 13, 2).to(15, 15, 16)
                        .textureAll(TextureSlot.SIDE)
                        .face(Direction.UP, f -> f.texture(TextureSlot.TOP))
                        .face(Direction.DOWN, f -> f.texture(TextureSlot.TOP)))
                .build();
    }

    /**
     * The Vanishing Cabinet: two halves chosen by {@code DOUBLE_BLOCK_HALF}, rotated as one by facing (as the
     * banners are). No item model here -- the item keeps its own icon and hand model from the canon-stub loop.
     */
    private void createVanishingCabinet(BlockModelGenerators blockModels, Block block) {
        Identifier side = TextureMapping.getBlockTexture(block, "_side");
        Identifier top = TextureMapping.getBlockTexture(block, "_top");
        TextureMapping lowerTextures = new TextureMapping()
                .put(TextureSlot.PARTICLE, side).put(TextureSlot.SIDE, side).put(TextureSlot.TOP, top)
                .put(TextureSlot.FRONT, TextureMapping.getBlockTexture(block, "_front_bottom"));
        TextureMapping upperTextures = lowerTextures.copyAndUpdate(TextureSlot.FRONT,
                TextureMapping.getBlockTexture(block, "_front_top"));
        Identifier lower = cabinetLowerModel().createWithSuffix(block, "_bottom", lowerTextures, blockModels.modelOutput);
        Identifier upper = cabinetUpperModel().createWithSuffix(block, "_upper", upperTextures, blockModels.modelOutput);

        blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
                .with(PropertyDispatch.initial(BlockStateProperties.DOUBLE_BLOCK_HALF)
                        .select(DoubleBlockHalf.LOWER, BlockModelGenerators.plainVariant(lower))
                        .select(DoubleBlockHalf.UPPER, BlockModelGenerators.plainVariant(upper)))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
    }

    /**
     * Lower half of the Mirror of Erised, authored facing north: two clawed feet, the side posts, the bottom rail and
     * the glass, whose north face is the mirror and south face its wooden back.
     */
    private static ExtendedModelTemplate erisedLowerModel() {
        ExtendedModelTemplateBuilder builder = prop(TextureSlot.PARTICLE, TextureSlot.SIDE, TextureSlot.FRONT, TextureSlot.END);
        for (float x : new float[] { 2, 11 }) {
            builder.element(e -> e.from(x, 0, 6).to(x + 3, 2, 11)
                    .textureAll(TextureSlot.SIDE)
                    .face(Direction.DOWN, f -> f.texture(TextureSlot.SIDE).cullface(Direction.DOWN)));
        }
        for (float x : new float[] { 1, 13 }) {
            builder.element(e -> e.from(x, 2, 7).to(x + 2, 16, 9).textureAll(TextureSlot.SIDE));
        }
        return builder
                .element(e -> e.from(3, 2, 7).to(13, 4, 9).textureAll(TextureSlot.SIDE))
                .element(e -> e.from(3, 4, 7.5F).to(13, 16, 8.5F)
                        .textureAll(TextureSlot.SIDE)
                        .face(Direction.NORTH, f -> f.texture(TextureSlot.FRONT))
                        .face(Direction.SOUTH, f -> f.texture(TextureSlot.END)))
                .build();
    }

    /** Upper half: the rest of the glass between the posts, the top rail, and a crest over it. */
    private static ExtendedModelTemplate erisedUpperModel() {
        ExtendedModelTemplateBuilder builder = prop(TextureSlot.PARTICLE, TextureSlot.SIDE, TextureSlot.FRONT, TextureSlot.END);
        for (float x : new float[] { 1, 13 }) {
            builder.element(e -> e.from(x, 0, 7).to(x + 2, 12, 9).textureAll(TextureSlot.SIDE));
        }
        return builder
                .element(e -> e.from(1, 12, 7).to(15, 14, 9).textureAll(TextureSlot.SIDE))
                .element(e -> e.from(4, 14, 7.25F).to(12, 16, 8.75F).textureAll(TextureSlot.SIDE))
                .element(e -> e.from(3, 0, 7.5F).to(13, 12, 8.5F)
                        .textureAll(TextureSlot.SIDE)
                        .face(Direction.NORTH, f -> f.texture(TextureSlot.FRONT))
                        .face(Direction.SOUTH, f -> f.texture(TextureSlot.END)))
                .build();
    }

    /**
     * The Mirror of Erised: two halves by {@code DOUBLE_BLOCK_HALF}, rotated as one by facing, as the cabinet. The
     * item keeps its animated hand model and flat icon from the canon-stub loop.
     */
    private void createMirrorOfErised(BlockModelGenerators blockModels, Block block) {
        Identifier frame = TextureMapping.getBlockTexture(block, "_frame");
        TextureMapping lowerTextures = new TextureMapping()
                .put(TextureSlot.PARTICLE, frame).put(TextureSlot.SIDE, frame)
                .put(TextureSlot.END, TextureMapping.getBlockTexture(block, "_back"))
                .put(TextureSlot.FRONT, TextureMapping.getBlockTexture(block, "_glass_bottom"));
        TextureMapping upperTextures = lowerTextures.copyAndUpdate(TextureSlot.FRONT,
                TextureMapping.getBlockTexture(block, "_glass_top"));
        Identifier lower = erisedLowerModel().createWithSuffix(block, "_bottom", lowerTextures, blockModels.modelOutput);
        Identifier upper = erisedUpperModel().createWithSuffix(block, "_upper", upperTextures, blockModels.modelOutput);

        blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
                .with(PropertyDispatch.initial(BlockStateProperties.DOUBLE_BLOCK_HALF)
                        .select(DoubleBlockHalf.LOWER, BlockModelGenerators.plainVariant(lower))
                        .select(DoubleBlockHalf.UPPER, BlockModelGenerators.plainVariant(upper)))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
    }

    /**
     * A single Occamy shell: one small cuboid, six pixels across and five tall.
     *
     * <p>It used to borrow the <em>item</em> sprite for all six faces, and that was wrong twice
     * over. The item sprite is a whole egg drawn in an inventory frame, so the placed block was an
     * egg decal smeared across a cuboid rather than a broken shell on the ground; and because the
     * template declared no render type, the sprite's transparent corners came back as opaque black
     * under the default {@code solid} pass. The shell now has its own two block textures — a curved
     * silver wall and a hole seen from above — drawn by {@code tools/block_textures.py}.
     *
     * <p>UVs are stated rather than left to the auto-mapper. A {@code from/to} of 5-11 makes vanilla
     * sample the matching 6x5 <em>window</em> of the texture, which crops a 16x16 sprite down to
     * whatever happens to sit in that corner; {@code 0-16} puts the whole authored face on the face.
     *
     * <p>The underside takes the wall texture, not the top: a shell resting on the ground is closed
     * underneath, and the hole belongs on the one face you can see into.
     */
    private static ExtendedModelTemplate eggshellModel() {
        // An opened half-shell, not a box (owner, 2026-11-05: "a small grey box, hard to read"): a
        // rounded base, four thin walls broken off at different heights so the rim is jagged and the
        // inside shows, and two fragments on the ground beside it. The base's top face takes the
        // TOP texture -- the dark inside of the shell.
        ExtendedModelTemplateBuilder builder = prop(TextureSlot.PARTICLE, TextureSlot.SIDE, TextureSlot.TOP)
                .renderType("minecraft:cutout")
                .element(e -> e.from(6, 0, 6).to(10, 1, 10)
                        .textureAll(TextureSlot.SIDE)
                        .face(Direction.UP, f -> f.texture(TextureSlot.TOP)));
        // {x0, z0, x1, z1, height}: the broken walls, each a different height.
        float[][] walls = {
                { 5, 5, 11, 6, 5 },   // north, the tall shard
                { 5, 10, 11, 11, 3 }, // south, low
                { 5, 6, 6, 10, 4 },   // west
                { 10, 6, 11, 10, 2 }, // east, broken down to the base
        };
        for (float[] w : walls) {
            builder.element(e -> e.from(w[0], 1, w[1]).to(w[2], 1 + w[4], w[3])
                    .textureAll(TextureSlot.SIDE));
        }
        builder.element(e -> e.from(12, 0, 8).to(14, 1, 10).textureAll(TextureSlot.SIDE));
        builder.element(e -> e.from(3, 0, 3).to(4, 1, 5).textureAll(TextureSlot.SIDE));
        return builder.build();
    }

    /**
     * A candle: a square wax column with the flame as two crossed quads above the wick.
     *
     * <p>Geometry follows {@code minecraft:block/template_candle}, but the UVs are read off
     * our own sprite rather than vanilla's packing. {@code floating_candle.png} draws the
     * candle centred in a 16x16 frame — flame on rows 0-4, wick on row 5, wax on rows 6-15,
     * all within columns 6-9 — so the wax box is 4 wide and 10 tall and each part samples the
     * rows it is actually drawn on. That one-texel-per-unit correspondence is why the model
     * needs no new art: the existing eight-frame animation keeps flickering, because the
     * flame quads sample the rows the animation moves.
     */
    private static ExtendedModelTemplate floatingCandleModel() {
        return prop(TextureSlot.PARTICLE, TextureSlot.ALL)
                .renderType("minecraft:cutout")
                .element(e -> e.from(6, 0, 6).to(10, 10, 10)
                        .face(Direction.NORTH, f -> f.texture(TextureSlot.ALL).uvs(6, 6, 10, 16))
                        .face(Direction.SOUTH, f -> f.texture(TextureSlot.ALL).uvs(6, 6, 10, 16))
                        .face(Direction.EAST, f -> f.texture(TextureSlot.ALL).uvs(6, 6, 10, 16))
                        .face(Direction.WEST, f -> f.texture(TextureSlot.ALL).uvs(6, 6, 10, 16))
                        .face(Direction.UP, f -> f.texture(TextureSlot.ALL).uvs(6, 6, 10, 10))
                        .face(Direction.DOWN, f -> f.texture(TextureSlot.ALL).uvs(6, 12, 10, 16)
                                .cullface(Direction.DOWN)))
                // Unshaded, or the two halves of the flame land on different brightnesses and
                // the cross seam becomes the most visible thing about it.
                .element(e -> e.from(6, 10, 8).to(10, 16, 8).shade(false)
                        .rotation(r -> r.origin(8, 10, 8).singleAxis(Direction.Axis.Y, 45F))
                        .face(Direction.NORTH, f -> f.texture(TextureSlot.ALL).uvs(6, 0, 10, 6))
                        .face(Direction.SOUTH, f -> f.texture(TextureSlot.ALL).uvs(6, 0, 10, 6)))
                .element(e -> e.from(6, 10, 8).to(10, 16, 8).shade(false)
                        .rotation(r -> r.origin(8, 10, 8).singleAxis(Direction.Axis.Y, -45F))
                        .face(Direction.NORTH, f -> f.texture(TextureSlot.ALL).uvs(6, 0, 10, 6))
                        .face(Direction.SOUTH, f -> f.texture(TextureSlot.ALL).uvs(6, 0, 10, 6)))
                .build();
    }

    private static TextureMapping floatingCandleTexture() {
        Identifier texture = Identifier.fromNamespaceAndPath(
                WizardsAndBeastsMod.MODID, "block/floating_candle");
        return new TextureMapping()
                .put(TextureSlot.ALL, texture)
                .put(TextureSlot.PARTICLE, texture);
    }

    private static TextureMapping bannerTexture(Block block, String suffix) {
        Identifier texture = TextureMapping.getBlockTexture(block, suffix);
        return new TextureMapping()
                .put(TextureSlot.TEXTURE, texture)
                .put(TextureSlot.PARTICLE, texture);
    }

    /**
     * Acromantula silk: the vanilla cobweb cross, cut out so the gaps between strands stay open.
     *
     * <p>It was first shipped as hand-written JSON in {@code src/main/resources}, which the game
     * loads happily but {@code ModelProvider} cannot see — so {@code runData} refused to run with
     * "Missing blockstate definitions for: [wizards_and_beasts:acromantula_web]". Generated here, it
     * emits the same model it replaced ({@code block/cross}, cobweb sprite, {@code cutout}).
     *
     * <p>No item model: the silk has no {@code BlockItem} (spiders place it, players never carry it),
     * the same case as {@link #createFlooFlames}.
     */
    private void createAcromantulaWeb(BlockModelGenerators blockModels, Block block) {
        Identifier cobweb = Identifier.withDefaultNamespace("block/cobweb");
        Identifier model = ExtendedModelTemplateBuilder.builder()
                .parent(Identifier.withDefaultNamespace("block/cross"))
                .requiredTextureSlot(TextureSlot.CROSS)
                .requiredTextureSlot(TextureSlot.PARTICLE)
                .renderType("minecraft:cutout")
                .build()
                .create(block, new TextureMapping()
                        .put(TextureSlot.CROSS, cobweb)
                        .put(TextureSlot.PARTICLE, cobweb), blockModels.modelOutput);
        blockModels.blockStateOutput.accept(
                MultiVariantGenerator.dispatch(block, BlockModelGenerators.plainVariant(model)));
    }

    /** side/front/top mapping off {@code <block>}, {@code <block>_front} and {@code <block>_top}. */
    private static TextureMapping sideFrontTop(Block block) {
        return new TextureMapping()
                .put(TextureSlot.PARTICLE, TextureMapping.getBlockTexture(block))
                .put(TextureSlot.SIDE, TextureMapping.getBlockTexture(block))
                .put(TextureSlot.FRONT, TextureMapping.getBlockTexture(block, "_front"))
                .put(TextureSlot.TOP, TextureMapping.getBlockTexture(block, "_top"));
    }

    /**
     * side/top mapping off {@code <block><sideSuffix>} and {@code <block>_top}. The suffix is
     * a parameter because the cauldrons already ship their flank as {@code _side}, while the
     * desk and lectern keep theirs under the bare block name.
     */
    private static TextureMapping sideTop(Block block, String sideSuffix) {
        Identifier side = sideSuffix.isEmpty()
                ? TextureMapping.getBlockTexture(block)
                : TextureMapping.getBlockTexture(block, sideSuffix);
        return new TextureMapping()
                .put(TextureSlot.PARTICLE, side)
                .put(TextureSlot.SIDE, side)
                .put(TextureSlot.TOP, TextureMapping.getBlockTexture(block, "_top"));
    }

    /**
     * {@code BlockModelGenerators.createLantern} minus its flat-item-model step.
     *
     * <p>The unlit lanterns are placed by the Deluminator and never held, so they are registered as
     * blocks with no {@code BlockItem}. Vanilla's helper calls {@code registerSimpleFlatItemModel} on
     * {@code block.asItem()}, which for an item-less block resolves to {@code minecraft:air} — the
     * first lantern silently emits a model for {@code item/air} and the second one dies with
     * "Duplicate model definition". Everything else it does is reproduced here verbatim.
     */
    private static void createLanternWithoutItem(BlockModelGenerators blockModels, Block lantern) {
        var standing = BlockModelGenerators.plainVariant(
                TexturedModel.LANTERN.create(lantern, blockModels.modelOutput));
        var hanging = BlockModelGenerators.plainVariant(
                TexturedModel.HANGING_LANTERN.create(lantern, blockModels.modelOutput));
        blockModels.blockStateOutput.accept(
                net.minecraft.client.data.models.blockstates.MultiVariantGenerator.dispatch(lantern)
                        .with(BlockModelGenerators.createBooleanModelDispatch(
                                BlockStateProperties.HANGING, hanging, standing)));
    }
}
