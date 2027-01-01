package at.koopro.wizardsandbeasts.registry;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import at.koopro.wizardsandbeasts.Config;
import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.block.location.DiagonAlleyBlocks;
import at.koopro.wizardsandbeasts.block.location.GringottsBlocks;
import at.koopro.wizardsandbeasts.block.location.HogwartsBlocks;
import at.koopro.wizardsandbeasts.block.location.HogsmeadeBlocks;
import at.koopro.wizardsandbeasts.block.location.MinistryBlocks;
import at.koopro.wizardsandbeasts.creature.AlphaRoster;
import at.koopro.wizardsandbeasts.module.ModuleContentIndex;

public class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, WizardsAndBeastsMod.MODID);

    // --- Tab branding ---------------------------------------------------------------
    //
    // Both panels are vanilla's creative background recoloured into the mod's own palette
    // by tools/gui_chrome.py, plus a filigree rule top and bottom. The spellcasting tab
    // wears the wand HUD's leather and brass; the building-block tab reads as the masonry
    // it dispenses, so the two are told apart by more than their icon.
    //
    // Both are derived from vanilla's *search* layout because both tabs call withSearchBar()
    // and the search field is baked into this texture rather than being a separate widget.
    //
    // Not themable: the little tab buttons in the strip are sprite-atlas entries in the
    // minecraft namespace (container/creative_inventory/tab_top_selected_N), so they cannot
    // be restyled per tab from here. CreativeModeTab.Builder#withTabsImage looks like it
    // would do it, but getTabsImage() has no reader anywhere in 1.21.11 — it is a dead
    // accessor, and setting it does nothing.

    private static Identifier background(String name) {
        return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID,
                "textures/gui/container/creative_inventory/tab_" + name + ".png");
    }

    /** Parchment cream. Vanilla's default label is near-black, invisible on dark leather. */
    private static final int LABEL_LEATHER = 0xFFF5E4B0;
    /** Cool white, matching the stone panel's own highlight. */
    private static final int LABEL_STONE = 0xFFE8E2EC;
    /** Warm slot tint in place of vanilla's flat white, so hovers sit in the same family. */
    private static final int SLOT_LEATHER = 0x80DBA86D;
    private static final int SLOT_STONE = 0x80C0B9C4;

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN =
            TABS.register("main", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + WizardsAndBeastsMod.MODID + ".main"))
                    .withTabsBefore(CreativeModeTabs.SPAWN_EGGS)
                    .icon(() -> new ItemStack(WandItemRegistry.WAND.get()))
                    .backgroundTexture(background("main"))
                    .withLabelColor(LABEL_LEATHER)
                    .withSlotColor(SLOT_LEATHER)
                    .displayItems((parameters, rawOutput) -> {
                        CreativeModeTab.Output output = gated(rawOutput);
                        // Debug tools
                        output.accept(WandItemRegistry.DEBUG_WAND.get());

                        // Magical Tools
                        output.accept(WandItemRegistry.WAND.get());
                        // One blank per wood: a blank without a wood is of no use to anyone.
                        parameters.holders().lookup(at.koopro.wizardsandbeasts.wand.registry.WandDatapackRegistries.WAND_WOOD_REGISTRY)
                                .ifPresent(woods -> woods.listElementIds().map(net.minecraft.resources.ResourceKey::identifier).sorted()
                                        .forEach(wood -> output.accept(at.koopro.wizardsandbeasts.item.wand.WandBlankItem.of(wood))));
                        output.accept(WandItemRegistry.CARVING_KNIFE.get());
                        output.accept(WandItemRegistry.LATHE_CHISEL.get());
                        output.accept(WandItemRegistry.BORING_BRACE.get());
                        output.accept(WandItemRegistry.CORE_TONGS.get());
                        output.accept(WandItemRegistry.VARNISH_POT.get());
                        // Wandmaker's bench: the Wandmaker villager's workstation and the wandmaking station.
                        output.accept(ModBlocks.WANDMAKERS_BENCH_ITEM.get());
                        output.accept(BroomItemRegistry.BROOM_ITEM.get());
                        output.accept(BroomItemRegistry.CLEANSWEEP_SEVEN.get());
                        output.accept(BroomItemRegistry.COMET_260.get());
                        output.accept(BroomItemRegistry.NIMBUS_2000.get());
                        output.accept(BroomItemRegistry.NIMBUS_2001.get());
                        output.accept(BroomItemRegistry.FIREBOLT.get());
                        output.accept(BroomItemRegistry.FIREBOLT_SUPREME.get());
                        output.accept(BroomItemRegistry.OAKSHAFT_79.get());
                        output.accept(BroomItemRegistry.BROOM_POLISH.get());
                        output.accept(BroomItemRegistry.ENCHANTED_TWIG_BUNDLE.get());
                        for (var fitting : BroomItemRegistry.FITTINGS.values()) {
                            output.accept(fitting.get());
                        }
                        output.accept(CanonItemRegistry.BROOMSTICK_SERVICING_KIT.get());
                        output.accept(MiscItemRegistry.MARAUDERS_MAP.get());
                        output.accept(MiscItemRegistry.BESTIARY.get());
                        output.accept(MiscItemRegistry.MINISTRY_HANDBOOK.get());

                        // Wand Cores
                        output.accept(WandItemRegistry.PHOENIX_FEATHER.get());
                        output.accept(WandItemRegistry.DRAGON_HEARTSTRING.get());
                        output.accept(WandItemRegistry.UNICORN_HAIR.get());
                        // Rarer cores — registered but previously unreachable from any tab.
                        output.accept(WandItemRegistry.THUNDERBIRD_TAIL_FEATHER.get());
                        output.accept(WandItemRegistry.TROLL_WHISKER.get());
                        output.accept(WandItemRegistry.VEELA_HAIR.get());
                        output.accept(WandItemRegistry.WAMPUS_CAT_HAIR.get());
                        output.accept(WandItemRegistry.ROUGAROU_HAIR.get());
                        output.accept(WandItemRegistry.WHITE_RIVER_MONSTER_SPINE.get());
                        output.accept(WandItemRegistry.THESTRAL_TAIL_HAIR.get());

                        // Crafting Materials
                        output.accept(MiscItemRegistry.PARCHMENT.get());
                        output.accept(MiscItemRegistry.INK_BOTTLE.get());
                        output.accept(MiscItemRegistry.TORN_SPELL_PAGE.get());
                        // Spell textbooks (spell_books/): one stack per shipped book.
                        for (String book : at.koopro.wizardsandbeasts.spell.learning.book.SpellBooks.SHIPPED) {
                            output.accept(at.koopro.wizardsandbeasts.spell.learning.book.SpellBookStacks.of(book));
                        }
                        output.accept(MiscItemRegistry.POTION_RECIPE_PAGE.get());

                        // Lore tomes — studyable for KNOWLEDGE / History of Magic OWL credit
                        output.accept(LoreItemRegistry.A_HISTORY_OF_MAGIC.get());
                        output.accept(LoreItemRegistry.HOGWARTS_A_HISTORY.get());
                        output.accept(LoreItemRegistry.RISE_AND_FALL_OF_THE_DARK_ARTS.get());

                        // Currency
                        output.accept(CurrencyItemRegistry.GALLEON.get());
                        output.accept(CurrencyItemRegistry.SICKLE.get());
                        output.accept(CurrencyItemRegistry.KNUT.get());
                        output.accept(CurrencyItemRegistry.DRAGOT.get());
                        output.accept(CurrencyItemRegistry.LEPRECHAUN_GOLD.get());
                        output.accept(CurrencyItemRegistry.COUNTERFEIT_GALLEON.get());
                        // Recovered treasure, one per curse, as a tomb would give it: cursed and unread.
                        for (var entry : java.util.Map.of(
                                CurrencyItemRegistry.ANCIENT_GOBLET, at.koopro.wizardsandbeasts.treasure.CurseKind.JINX,
                                CurrencyItemRegistry.WARDED_AMULET, at.koopro.wizardsandbeasts.treasure.CurseKind.WITHERING,
                                CurrencyItemRegistry.SEALED_CASKET, at.koopro.wizardsandbeasts.treasure.CurseKind.SEALING,
                                CurrencyItemRegistry.TOMB_MEDALLION, at.koopro.wizardsandbeasts.treasure.CurseKind.FLAGRANTE)
                                .entrySet().stream().sorted(java.util.Comparator.comparing(e -> e.getValue())).toList()) {
                            net.minecraft.world.item.ItemStack artefact = new net.minecraft.world.item.ItemStack(entry.getKey().get());
                            at.koopro.wizardsandbeasts.treasure.TreasureArtefacts.set(artefact,
                                    new at.koopro.wizardsandbeasts.treasure.TreasureArtefact(
                                            net.minecraft.resources.Identifier.fromNamespaceAndPath(
                                                    WizardsAndBeastsMod.MODID, "desert_tomb"),
                                            java.util.Optional.of(entry.getValue()), 2, false, 580));
                            output.accept(artefact);
                        }

                        // Spawn Eggs
                        output.accept(MiscItemRegistry.GOBLIN_TELLER_SPAWN_EGG.get());
                        output.accept(MiscItemRegistry.NIFFLER_SPAWN_EGG.get());
                        output.accept(MiscItemRegistry.BOWTRUCKLE_SPAWN_EGG.get());
                        output.accept(MiscItemRegistry.CORNISH_PIXIE_SPAWN_EGG.get());
                        output.accept(MiscItemRegistry.THESTRAL_SPAWN_EGG.get());
                        output.accept(MiscItemRegistry.PHOENIX_SPAWN_EGG.get());
                        output.accept(MiscItemRegistry.AUGUREY_SPAWN_EGG.get());
                        output.accept(MiscItemRegistry.MOONCALF_SPAWN_EGG.get());
                        output.accept(MiscItemRegistry.STREELER_SPAWN_EGG.get());
                        output.accept(MiscItemRegistry.RUNESPOOR_SPAWN_EGG.get());
                        output.accept(MiscItemRegistry.HIDEBEHIND_SPAWN_EGG.get());
                        output.accept(MiscItemRegistry.INFERIUS_SPAWN_EGG.get());
                        output.accept(MiscItemRegistry.AUROR_SPAWN_EGG.get());
                        output.accept(MiscItemRegistry.DARK_WIZARD_SPAWN_EGG.get());
                        output.accept(MiscItemRegistry.SNATCHER_SPAWN_EGG.get());
                        output.accept(MiscItemRegistry.POACHER_SPAWN_EGG.get());

                        // Wizarding World — food & drink
                        output.accept(ConsumableItemRegistry.BUTTERBEER.get());
                        output.accept(ConsumableItemRegistry.EMPTY_BUTTERBEER_MUG.get());
                        output.accept(ConsumableItemRegistry.PUMPKIN_JUICE.get());
                        output.accept(ConsumableItemRegistry.CHOCOLATE_FROG.get());
                        output.accept(ConsumableItemRegistry.FAMOUS_WIZARD_CARD.get());
                        output.accept(ConsumableItemRegistry.BERTIE_BOTTS_EVERY_FLAVOUR_BEANS.get());
                        output.accept(ConsumableItemRegistry.DROOBLES_BEST_BLOWING_GUM.get());
                        output.accept(ConsumableItemRegistry.FIREWHISKY.get());
                        output.accept(ConsumableItemRegistry.GILLYWEED.get());
                        output.accept(ConsumableItemRegistry.DIRIGIBLE_PLUM.get());
                        output.accept(ConsumableItemRegistry.TREACLE_TART.get());
                        output.accept(ConsumableItemRegistry.PUMPKIN_PASTY.get());
                        output.accept(ConsumableItemRegistry.CHOCOLATE_RASPBERRY_ICE_CREAM.get());
                        output.accept(ConsumableItemRegistry.STRAWBERRY_PEANUT_BUTTER_ICE_CREAM.get());
                        output.accept(ConsumableItemRegistry.ICE_CREAM_SUNDAE.get());
                        output.accept(ConsumableItemRegistry.FIZZING_WHIZZBEE.get());
                        output.accept(ConsumableItemRegistry.PEPPERMINT_TOAD.get());
                        output.accept(ConsumableItemRegistry.BLOOD_LOLLIPOP.get());
                        output.accept(ConsumableItemRegistry.DITTANY.get());
                        // Magizoology & materials
                        output.accept(ConsumableItemRegistry.OCCAMY_EGGSHELL.get());
                        output.accept(ConsumableItemRegistry.HIDEBEHIND_SHADOW_ESSENCE.get());
                        output.accept(ConsumableItemRegistry.HIDEBEHIND_CLAW.get());
                        output.accept(ConsumableItemRegistry.GHOUL_SLIME.get());
                        output.accept(ConsumableItemRegistry.GOLDEN_SNIDGET_FEATHER.get());
                        output.accept(ConsumableItemRegistry.GRANIAN_HAIR.get());
                        output.accept(ConsumableItemRegistry.HORNED_SERPENT_GEM.get());
                        output.accept(ConsumableItemRegistry.PUKWUDGIE_VENOM_SAC.get());
                        output.accept(ConsumableItemRegistry.YETI_FUR.get());
                        output.accept(ConsumableItemRegistry.MATAGOT_ESSENCE.get());
                        output.accept(ConsumableItemRegistry.BEZOAR.get());
                        output.accept(ConsumableItemRegistry.DEMIGUISE_HAIR.get());
                        output.accept(ConsumableItemRegistry.MOONCALF_DUNG.get());
                        output.accept(ConsumableItemRegistry.ERUMPENT_HORN.get());
                        output.accept(ConsumableItemRegistry.MANDRAKE.get());
                        output.accept(ConsumableItemRegistry.BABY_MANDRAKE.get());
                        output.accept(ModBlocks.MANDRAKE_SEEDS.get());
                        // Potion ingredients and the tools that prepare them (brewing remake)
                        for (var tool : BrewIngredientRegistry.tools()) output.accept(tool.get());
                        for (var ingredient : BrewIngredientRegistry.ingredients().values()) output.accept(ingredient.get());
                        // The Animagus ritual (heritage remake P5)
                        for (var item : at.koopro.wizardsandbeasts.animagus.ritual.RitualItems.items()) output.accept(item.get());
                        // Gear & misc
                        output.accept(TrinketItemRegistry.REMEMBRALL.get());
                        output.accept(TrinketItemRegistry.OMNI_OCULARS.get());
                        output.accept(MiscItemRegistry.DELUMINATOR.get());
                        output.accept(MiscItemRegistry.DUELLING_DUMMY.get());
                        output.accept(TrinketItemRegistry.TIME_TURNER.get());
                        output.accept(DarkArtefactItemRegistry.INVISIBILITY_CLOAK.get());
                        output.accept(DarkArtefactItemRegistry.DEATHLY_HALLOW_CLOAK.get());
                        output.accept(TrinketItemRegistry.SNEAKOSCOPE.get());
                        output.accept(TrinketItemRegistry.PORTKEY.get());
                        output.accept(ModBlocks.ENCHANTED_TRUNK_ITEM.get());
                        output.accept(ModBlocks.EXPANDED_TRUNK_ITEM.get());
                        output.accept(ModBlocks.MASTERS_TRUNK_ITEM.get());
                        output.accept(TrinketItemRegistry.MINISTRY_LICENSE_SCROLL.get());
                        output.accept(MiscItemRegistry.BLINDFOLD.get());
                        output.accept(MiscItemRegistry.EARMUFFS.get());
                        output.accept(TrinketItemRegistry.PERUVIAN_DARKNESS_POWDER.get());
                        output.accept(TrinketItemRegistry.DECOY_DETONATOR.get());
                        output.accept(TrinketItemRegistry.EXTENDABLE_EARS.get());
                        output.accept(MiscItemRegistry.FLOO_POWDER.get());
                        output.accept(ConsumableItemRegistry.BREW.get());

                        // ── Horcrux Vessels ──────────────────────────────────────────
                        output.accept(DarkArtefactItemRegistry.RIDDLES_DIARY.get());
                        output.accept(DarkArtefactItemRegistry.MARVOLO_GAUNTS_RING.get());
                        output.accept(DarkArtefactItemRegistry.SLYTHERINS_LOCKET.get());
                        output.accept(DarkArtefactItemRegistry.HUFFLEPUFFS_CUP.get());
                        output.accept(DarkArtefactItemRegistry.RAVENCLAWS_DIADEM.get());

                        // ── Dark artefacts ───────────────────────────────────────────
                        output.accept(DarkArtefactItemRegistry.RESURRECTION_STONE.get());
                        output.accept(DarkArtefactItemRegistry.PHILOSOPHERS_STONE.get());
                        output.accept(TrinketItemRegistry.PENSIEVE.get());
                        output.accept(TrinketItemRegistry.TWO_WAY_MIRROR.get());
                        output.accept(TrinketItemRegistry.HERMIONES_BEADED_BAG.get());
                        output.accept(TrinketItemRegistry.FOE_GLASS.get());
                        output.accept(TrinketItemRegistry.HAND_OF_GLORY.get());
                        output.accept(TrinketItemRegistry.DARK_MARK_BRAND.get());
                        output.accept(TrinketItemRegistry.BLOOD_PACT_VIAL.get());
                        output.accept(ModBlocks.MOODYS_TRUNK_ITEM.get());
                        output.accept(ModBlocks.NEWTS_CASE_ITEM.get());
                        output.accept(ModBlocks.TENT_CANVAS_ITEM.get());

                        // Wizarding blocks
                        output.accept(ModBlocks.WARDING_STONE_ITEM.get());
                        output.accept(ModBlocks.STAIRCASE_PIVOT_ITEM.get());
                        output.accept(ModBlocks.EXAMINATION_DESK_ITEM.get());
                        output.accept(ModBlocks.BROOM_RACK_ITEM.get());
                        output.accept(ModBlocks.POCKET_CONFIGURATOR_ITEM.get());
                        output.accept(ModBlocks.DEVILS_SNARE.get());
                        output.accept(ModBlocks.MALLOWSWEET.get());
                        output.accept(ModBlocks.GRYFFINDOR_BANNER.get());
                        output.accept(ModBlocks.SLYTHERIN_BANNER.get());
                        output.accept(ModBlocks.RAVENCLAW_BANNER.get());
                        output.accept(ModBlocks.HUFFLEPUFF_BANNER.get());
                        output.accept(ModBlocks.FLOATING_CANDLE.get());
                        output.accept(ModBlocks.BRASS_CAULDRON.get());
                        output.accept(ModBlocks.WIZARDING_COPPER_CAULDRON.get());
                        output.accept(ModBlocks.PEWTER_CAULDRON.get());
                        output.accept(ModBlocks.SILVER_CAULDRON.get());
                        output.accept(ModBlocks.GOLD_CAULDRON.get());
                        output.accept(ModBlocks.IMPORTED_CAULDRON.get());
                        output.accept(ModBlocks.SELF_STIRRING_CAULDRON.get());
                        output.accept(ModBlocks.COLLAPSIBLE_CAULDRON.get());
                        output.accept(ModBlocks.POTION_BURNER.get());
                        output.accept(ModBlocks.FLOO_GRATE.get());
                        output.accept(ModBlocks.FLOO_POWDER_POT.get());
                        output.accept(ModBlocks.SPELL_TEACHER.get());

                        // Wood Sets
                        for (WoodSet ws : ModBlocks.ALL_WOOD_SETS) {
                            output.accept(ws.logItem().get());
                            output.accept(ws.strippedLogItem().get());
                            output.accept(ws.woodItem().get());
                            output.accept(ws.strippedWoodItem().get());
                            output.accept(ws.planksItem().get());
                            output.accept(ws.slabItem().get());
                            output.accept(ws.stairsItem().get());
                            output.accept(ws.leavesItem().get());
                            output.accept(ws.saplingItem().get());
                        }
                    })
                    .build());

    /**
     * Worn wizarding armour — robes, hats and masks.
     *
     * <p>Its own tab rather than a shelf in {@link #MAIN}: the sets come in three or four pieces
     * each and the masks in six castings, so folding twenty items into a tab that already runs to
     * the bottom of the scroll would bury them.
     *
     * <p>Wears the leather panel because there is no dedicated {@code tab_apparel.png} yet — a
     * background name with no texture behind it renders as the missing-texture checkerboard, so it
     * borrows {@link #MAIN}'s until one is drawn.
     */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> APPAREL =
            TABS.register("apparel", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + WizardsAndBeastsMod.MODID + ".apparel"))
                    .withTabsBefore(CreativeModeTabs.SPAWN_EGGS)
                    .icon(() -> new ItemStack(ArmorItemRegistry.WIZARD_HAT.get()))
                    .backgroundTexture(background("main"))
                    .withLabelColor(LABEL_LEATHER)
                    .withSlotColor(SLOT_LEATHER)
                    .displayItems((parameters, rawOutput) -> {
                        CreativeModeTab.Output output = gated(rawOutput);

                        // Student set — free for everyone, no house lock
                        output.accept(ArmorItemRegistry.WIZARD_HAT.get());
                        for (String hat : new String[]{"hat_forest", "hat_midnight", "hat_burgundy"}) {
                            output.accept(outfit(ArmorItemRegistry.WIZARD_HAT.get(), hat, 0));
                        }
                        output.accept(ArmorItemRegistry.STUDENT_ROBE_CHEST.get());
                        output.accept(ArmorItemRegistry.STUDENT_ROBE_LEGS.get());
                        output.accept(ArmorItemRegistry.STUDENT_ROBE_BOOTS.get());

                        // Auror set
                        output.accept(ArmorItemRegistry.AUROR_ROBE_CHEST.get());
                        output.accept(ArmorItemRegistry.AUROR_ROBE_LEGS.get());
                        output.accept(ArmorItemRegistry.AUROR_ROBE_BOOTS.get());

                        // Death Eater set
                        output.accept(ArmorItemRegistry.DEATH_EATER_ROBE_CHEST.get());
                        output.accept(ArmorItemRegistry.DEATH_EATER_ROBE_LEGS.get());
                        output.accept(ArmorItemRegistry.DEATH_EATER_ROBE_BOOTS.get());
                        for (var mask : ArmorItemRegistry.ALL_MASKS) {
                            output.accept(mask.get());
                        }

                        // Wardrobe: the new cuts, then each shipped livery and rank as a ready stack,
                        // so builders can pick a stitched robe without the admin command.
                        output.accept(ArmorItemRegistry.WIZARD_ROBE_CHEST.get());
                        output.accept(ArmorItemRegistry.SCHOLAR_GOWN_CHEST.get());
                        for (String house : new String[]{"house_lion", "house_serpent", "house_eagle", "house_badger"}) {
                            output.accept(outfit(ArmorItemRegistry.STUDENT_ROBE_CHEST.get(), house, 0));
                        }
                        output.accept(ArmorItemRegistry.WINTER_UNIFORM_CHEST.get());
                        for (String house : new String[]{"house_lion", "house_serpent", "house_eagle", "house_badger"}) {
                            output.accept(outfit(ArmorItemRegistry.WINTER_UNIFORM_CHEST.get(), house, 0));
                        }
                        output.accept(ArmorItemRegistry.SUMMER_UNIFORM_CHEST.get());
                        for (String house : new String[]{"house_lion", "house_serpent", "house_eagle", "house_badger"}) {
                            output.accept(outfit(ArmorItemRegistry.SUMMER_UNIFORM_CHEST.get(), house, 0));
                            output.accept(outfit(CanonItemRegistry.QUIDDITCH_ROBES.get(), house, 0));
                        }
                        output.accept(ArmorItemRegistry.SHOPKEEPER_CHEST.get());
                        for (String apron : new String[]{"apron_leather", "apron_green", "apron_parlour"}) {
                            output.accept(outfit(ArmorItemRegistry.SHOPKEEPER_CHEST.get(), apron, 0));
                        }
                        output.accept(ArmorItemRegistry.FIELD_COAT_CHEST.get());
                        output.accept(outfit(ArmorItemRegistry.FIELD_COAT_CHEST.get(), "field_olive", 0));
                        output.accept(outfit(ArmorItemRegistry.FIELD_COAT_CHEST.get(), "field_umber", 0));
                        output.accept(ArmorItemRegistry.POTIONEER_COAT_CHEST.get());
                        output.accept(outfit(ArmorItemRegistry.POTIONEER_COAT_CHEST.get(), "potioneer_bottle", 0));
                        output.accept(outfit(ArmorItemRegistry.HEALER_COAT_CHEST.get(), "mungo_lime", 1));
                        output.accept(ArmorItemRegistry.RITUAL_ROBE_CHEST.get());
                        for (String rite : new String[]{"ritual_crimson", "ritual_ash", "blighted"}) {
                            output.accept(outfit(ArmorItemRegistry.RITUAL_ROBE_CHEST.get(), rite, 0));
                        }
                        output.accept(outfit(ArmorItemRegistry.DEATH_EATER_ROBE_CHEST.get(), "blighted", 0));
                        output.accept(outfit(ArmorItemRegistry.WIZARD_ROBE_CHEST.get(), "blighted", 0));
                        output.accept(ArmorItemRegistry.WAISTCOAT_SUIT_CHEST.get());
                        output.accept(ArmorItemRegistry.KNIT_JUMPER_CHEST.get());
                        output.accept(ArmorItemRegistry.WIZENGAMOT_ROBE_CHEST.get());
                        output.accept(ArmorItemRegistry.FOUNDER_ROBE_CHEST.get());
                        output.accept(ArmorItemRegistry.WIZARD_RING.get());
                        output.accept(ArmorItemRegistry.SPECTACLES.get());
                        output.accept(ArmorItemRegistry.FUR_MANTLE.get());
                        output.accept(ArmorItemRegistry.HOOD.get());
                        output.accept(ArmorItemRegistry.BOBBLE_HAT.get());
                        output.accept(ArmorItemRegistry.PREFECT_BADGE.get());
                        output.accept(ArmorItemRegistry.HEAD_BADGE.get());
                        output.accept(ArmorItemRegistry.CAPTAIN_BADGE.get());
                        output.accept(ArmorItemRegistry.SPEW_BADGE.get());
                        output.accept(outfit(ArmorItemRegistry.WAISTCOAT_SUIT_CHEST.get(), "suit_charcoal", 0));
                        output.accept(outfit(ArmorItemRegistry.WAISTCOAT_SUIT_CHEST.get(), "suit_plum", 0));
                        output.accept(outfit(ArmorItemRegistry.WAISTCOAT_SUIT_CHEST.get(), "suit_conductor", 0));
                        output.accept(outfit(ArmorItemRegistry.KNIT_JUMPER_CHEST.get(), "knit_forest", 0));
                        output.accept(outfit(ArmorItemRegistry.KNIT_JUMPER_CHEST.get(), "knit_navy", 0));
                        output.accept(outfit(ArmorItemRegistry.KNIT_JUMPER_CHEST.get(), "knit_mustard", 0));
                        output.accept(outfit(ArmorItemRegistry.KNIT_JUMPER_CHEST.get(), "knit_festive", 0));
                        output.accept(outfit(ArmorItemRegistry.KNIT_JUMPER_CHEST.get(), "knit_umber", 0));
                        output.accept(outfit(ArmorItemRegistry.FOUNDER_ROBE_CHEST.get(), "house_serpent", 0));
                        output.accept(outfit(ArmorItemRegistry.FOUNDER_ROBE_CHEST.get(), "house_eagle", 0));
                        output.accept(outfit(ArmorItemRegistry.FOUNDER_ROBE_CHEST.get(), "house_badger", 0));
                        output.accept(outfit(ArmorItemRegistry.WIZARD_RING.get(), "ring_silver_sapphire", 0));
                        output.accept(outfit(ArmorItemRegistry.WIZARD_RING.get(), "ring_gold_signet", 0));
                        output.accept(outfit(ArmorItemRegistry.SPECTACLES.get(), "spectacles_gold", 0));
                        output.accept(outfit(ArmorItemRegistry.SPECTACLES.get(), "spectacles_horn", 0));
                        output.accept(outfit(ArmorItemRegistry.FUR_MANTLE.get(), "fur_sable", 0));
                        output.accept(outfit(ArmorItemRegistry.HOOD.get(), "hood_brown", 0));
                        output.accept(outfit(ArmorItemRegistry.HOOD.get(), "hood_black", 0));
                        output.accept(outfit(ArmorItemRegistry.HOOD.get(), "hood_green", 0));
                        output.accept(outfit(ArmorItemRegistry.BOBBLE_HAT.get(), "house_serpent", 0));
                        output.accept(outfit(ArmorItemRegistry.BOBBLE_HAT.get(), "house_eagle", 0));
                        output.accept(outfit(ArmorItemRegistry.BOBBLE_HAT.get(), "house_badger", 0));
                        output.accept(outfit(ArmorItemRegistry.BOBBLE_HAT.get(), "knit_moss", 0));
                        output.accept(outfit(ArmorItemRegistry.BOBBLE_HAT.get(), "knit_festive", 0));
                        output.accept(outfit(ArmorItemRegistry.TRAVEL_CLOAK.get(), "umber", 0));
                        output.accept(outfit(ArmorItemRegistry.TRAVEL_CLOAK.get(), "cloak_forest", 0));
                        output.accept(outfit(ArmorItemRegistry.TRAVEL_CLOAK.get(), "cloak_burgundy", 0));
                        output.accept(outfit(ArmorItemRegistry.TRAVEL_CLOAK.get(), "cloak_midnight", 0));
                        output.accept(outfit(ArmorItemRegistry.TRAVEL_COAT_CHEST.get(), "coat_charcoal", 0));
                        output.accept(outfit(ArmorItemRegistry.WIZARD_ROBE_CHEST.get(), "robe_plum", 0));
                        output.accept(outfit(ArmorItemRegistry.WIZARD_ROBE_CHEST.get(), "robe_midnight", 0));
                        output.accept(ArmorItemRegistry.DRESS_ROBES_CHEST.get());
                        for (String dress : new String[]{"dress_midnight", "dress_burgundy", "dress_black", "dress_periwinkle", "dress_rose",
                                "dress_acid"}) {
                            output.accept(outfit(ArmorItemRegistry.DRESS_ROBES_CHEST.get(), dress, 0));
                        }
                        for (int rank = 1; rank <= 3; rank++) {
                            output.accept(outfit(ArmorItemRegistry.STUDENT_ROBE_CHEST.get(), "house_lion", rank));
                            output.accept(outfit(ArmorItemRegistry.AUROR_ROBE_CHEST.get(), "auror_office", rank));
                        }
                        output.accept(outfit(ArmorItemRegistry.DEATH_EATER_ROBE_CHEST.get(), "dark_order", 1));
                        output.accept(outfit(ArmorItemRegistry.WIZARD_ROBE_CHEST.get(), "moss", 0));
                        output.accept(outfit(ArmorItemRegistry.SCHOLAR_GOWN_CHEST.get(), "faculty", 1));
                        output.accept(outfit(ArmorItemRegistry.SCHOLAR_GOWN_CHEST.get(), "faculty_potions", 1));
                        output.accept(outfit(ArmorItemRegistry.SCHOLAR_GOWN_CHEST.get(), "gown_plum", 0));
                        output.accept(ArmorItemRegistry.TRAVEL_COAT_CHEST.get());
                        output.accept(outfit(ArmorItemRegistry.TRAVEL_COAT_CHEST.get(), "field_olive", 0));
                        output.accept(ArmorItemRegistry.HEALER_COAT_CHEST.get());
                        output.accept(outfit(ArmorItemRegistry.HEALER_COAT_CHEST.get(), "ward_green", 2));
                        output.accept(outfit(ArmorItemRegistry.HEALER_COAT_CHEST.get(), "ward_crimson", 1));
                        output.accept(ArmorItemRegistry.MINISTRY_ROBE_CHEST.get());
                        output.accept(outfit(ArmorItemRegistry.MINISTRY_ROBE_CHEST.get(), "ministry_plum", 3));
                        output.accept(outfit(ArmorItemRegistry.MINISTRY_ROBE_CHEST.get(), "ministry_charcoal", 1));
                        for (String office : new String[]{"ministry_teal", "ministry_moss", "ministry_maroon"}) {
                            output.accept(outfit(ArmorItemRegistry.MINISTRY_ROBE_CHEST.get(), office, 1));
                        }
                        output.accept(outfit(ArmorItemRegistry.AUROR_ROBE_CHEST.get(), "auror_field", 1));
                        output.accept(outfit(ArmorItemRegistry.AUROR_ROBE_CHEST.get(), "auror_hit", 1));
                        output.accept(outfit(ArmorItemRegistry.WIZARD_ROBE_CHEST.get(), "robe_peacock", 0));
                        output.accept(outfit(ArmorItemRegistry.WAISTCOAT_SUIT_CHEST.get(), "suit_pinstripe", 1));
                        output.accept(outfit(ArmorItemRegistry.FUR_MANTLE.get(), "fur_rose", 0));
                        output.accept(ArmorItemRegistry.MASTER_MANTLE_CHEST.get());
                        output.accept(outfit(ArmorItemRegistry.MASTER_MANTLE_CHEST.get(), "master_midnight", 0));
                        output.accept(outfit(ArmorItemRegistry.MASTER_MANTLE_CHEST.get(), "master_umber", 0));
                        output.accept(ArmorItemRegistry.SCHOOL_CAPE.get());
                        for (String house : new String[]{"house_lion", "house_serpent", "house_eagle", "house_badger"}) {
                            output.accept(outfit(ArmorItemRegistry.SCHOOL_CAPE.get(), house, 0));
                        }
                        output.accept(ArmorItemRegistry.TRAVEL_CLOAK.get());
                        output.accept(outfit(ArmorItemRegistry.TRAVEL_CLOAK.get(), "slate", 0));
                        output.accept(ArmorItemRegistry.LEATHER_BELT.get());
                        output.accept(outfit(ArmorItemRegistry.LEATHER_BELT.get(), "leather_black", 0));
                        output.accept(ArmorItemRegistry.DUTY_BELT.get());
                        output.accept(ArmorItemRegistry.SNATCHER_ARMBAND.get());
                        output.accept(ArmorItemRegistry.POACHER_PACK.get());
                        output.accept(ArmorItemRegistry.WAYFARER_PACK.get());
                        output.accept(ArmorItemRegistry.PEDLAR_TRAY.get());
                        output.accept(outfit(ArmorItemRegistry.PEDLAR_TRAY.get(), "tray_heads", 0));
                        output.accept(outfit(ArmorItemRegistry.PEDLAR_TRAY.get(), "tray_amulets", 0));
                        output.accept(ArmorItemRegistry.SCARF.get());
                        for (String house : new String[]{"house_lion", "house_serpent", "house_eagle", "house_badger"}) {
                            output.accept(outfit(ArmorItemRegistry.SCARF.get(), house, 0));
                        }
                        output.accept(ArmorItemRegistry.GLOVES.get());
                        output.accept(outfit(ArmorItemRegistry.GLOVES.get(), "leather_black", 0));
                        output.accept(ArmorItemRegistry.PROFESSOR_HAT.get());
                        output.accept(outfit(ArmorItemRegistry.PROFESSOR_HAT.get(), "faculty_potions", 0));
                        output.accept(ArmorItemRegistry.TRAVEL_HAT.get());
                        output.accept(outfit(ArmorItemRegistry.TRAVEL_HAT.get(), "slate", 0));
                        output.accept(ArmorItemRegistry.CONDUCTOR_CAP.get());
                    })
                    .build());

    /**
     * Catalogued canon objects that are registered but do nothing yet.
     *
     * <p>Its own tab, and named for what it is. These items have sprites and names and no
     * behaviour whatsoever; dropping them into the main tab would leave a player holding a
     * Sorting Hat that does nothing and no way to tell that from a bug.
     *
     * <p>Ordered by {@code CanonItemRegistry.ALL} rather than by a hand-copied list, so an item
     * added there appears here, and one promoted out of there — given real behaviour and moved to
     * its proper registry — leaves here on its own.
     */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> CANON_BACKLOG =
            TABS.register("canon_backlog", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + WizardsAndBeastsMod.MODID + ".canon_backlog"))
                    .withTabsBefore(CreativeModeTabs.SPAWN_EGGS)
                    .icon(() -> new ItemStack(CanonItemRegistry.GOLDEN_SNITCH.get()))
                    .backgroundTexture(background("main"))
                    .withLabelColor(LABEL_LEATHER)
                    .withSlotColor(SLOT_LEATHER)
                    .displayItems((parameters, rawOutput) -> {
                        CreativeModeTab.Output output = gated(rawOutput);
                        for (var stub : CanonItemRegistry.ALL) {
                            output.accept(stub.get());
                        }
                    })
                    .build());

    /** Location/build-set decorative blocks (Diagon, Gringotts, Hogwarts, Hogsmeade, Ministry). */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> DECORATIVE_BLOCKS =
            TABS.register("decorative_blocks", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + WizardsAndBeastsMod.MODID + ".decorative_blocks"))
                    .withTabsBefore(CreativeModeTabs.SPAWN_EGGS)
                    .icon(() -> new ItemStack(HogwartsBlocks.HOGWARTS_STONE_BRICKS.baseItem().get()))
                    .backgroundTexture(background("decorative"))
                    .withLabelColor(LABEL_STONE)
                    .withSlotColor(SLOT_STONE)
                    .displayItems((parameters, rawOutput) -> {
                        CreativeModeTab.Output output = gated(rawOutput);
                        // Set dressing: coins, bottles, books, cages, scales, quills
                        DecoBlocks.items().forEach(item -> output.accept(item.get()));
                        // Architecture, furniture and magical decoration, by collection
                        at.koopro.wizardsandbeasts.registry.FurnitureBlocks.ITEMS.forEach(item -> output.accept(item.get()));
                        // Showing a wand: the Ollivanders box and the stand
                        at.koopro.wizardsandbeasts.registry.WandDisplayBlocks.items().forEach(item -> output.accept(item.get()));
                        // The portraits: vanilla paintings of our variants, one stack each
                        parameters.holders().lookup(net.minecraft.core.registries.Registries.PAINTING_VARIANT).ifPresent(
                                variants -> variants.listElements()
                                        .filter(h -> h.key().identifier().getNamespace().equals(WizardsAndBeastsMod.MODID))
                                        .forEach(h -> {
                                            net.minecraft.world.item.ItemStack painting =
                                                    new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.PAINTING);
                                            painting.set(net.minecraft.core.component.DataComponents.PAINTING_VARIANT, h);
                                            output.accept(painting);
                                        }));
                        at.koopro.wizardsandbeasts.registry.ArchitectureBlocks.TAB.forEach(block -> output.accept(block.get()));
                        at.koopro.wizardsandbeasts.registry.WoodFittings.TAB.forEach(item -> output.accept(item.get()));
                        at.koopro.wizardsandbeasts.registry.WoodBoats.ALL.forEach(boats -> {
                            output.accept(boats.boatItem().get());
                            output.accept(boats.chestBoatItem().get());
                        });
                        // Ministry of Magic
                        output.accept(MinistryBlocks.MINISTRY_BLACK_MARBLE.baseItem().get());
                        output.accept(MinistryBlocks.MINISTRY_BLACK_MARBLE.slabItem().get());
                        output.accept(MinistryBlocks.MINISTRY_BLACK_MARBLE.stairsItem().get());
                        output.accept(MinistryBlocks.MINISTRY_BLACK_MARBLE.wallItem().get());
                        output.accept(MinistryBlocks.MINISTRY_BLACK_MARBLE_PILLAR.item().get());
                        output.accept(MinistryBlocks.MINISTRY_BLACK_MARBLE_TILES.baseItem().get());
                        output.accept(MinistryBlocks.MINISTRY_BLACK_MARBLE_TILES.slabItem().get());
                        output.accept(MinistryBlocks.MINISTRY_BLACK_MARBLE_TILES.stairsItem().get());
                        output.accept(MinistryBlocks.MINISTRY_GILDED_BLACK_MARBLE.baseItem().get());
                        output.accept(MinistryBlocks.MINISTRY_GILDED_BLACK_MARBLE.slabItem().get());
                        output.accept(MinistryBlocks.MINISTRY_GILDED_BLACK_MARBLE.stairsItem().get());
                        output.accept(MinistryBlocks.MINISTRY_GILDED_BLACK_MARBLE.wallItem().get());
                        output.accept(MinistryBlocks.MINISTRY_GILDED_TRIM.item().get());
                        output.accept(MinistryBlocks.MINISTRY_DARK_TILE.baseItem().get());
                        output.accept(MinistryBlocks.MINISTRY_DARK_TILE.slabItem().get());
                        output.accept(MinistryBlocks.MINISTRY_DARK_TILE.stairsItem().get());
                        output.accept(MinistryBlocks.MINISTRY_FLOOR_TILE.baseItem().get());
                        output.accept(MinistryBlocks.MINISTRY_FLOOR_TILE.slabItem().get());
                        output.accept(MinistryBlocks.MINISTRY_WALL_PANEL.item().get());
                        // Hogwarts Castle
                        output.accept(HogwartsBlocks.HOGWARTS_STONE.baseItem().get());
                        output.accept(HogwartsBlocks.HOGWARTS_STONE.slabItem().get());
                        output.accept(HogwartsBlocks.HOGWARTS_STONE.stairsItem().get());
                        output.accept(HogwartsBlocks.HOGWARTS_STONE.wallItem().get());
                        output.accept(HogwartsBlocks.HOGWARTS_STONE_BRICKS.baseItem().get());
                        output.accept(HogwartsBlocks.HOGWARTS_STONE_BRICKS.slabItem().get());
                        output.accept(HogwartsBlocks.HOGWARTS_STONE_BRICKS.stairsItem().get());
                        output.accept(HogwartsBlocks.HOGWARTS_STONE_BRICKS.wallItem().get());
                        output.accept(HogwartsBlocks.HOGWARTS_CRACKED_STONE_BRICKS.item().get());
                        output.accept(HogwartsBlocks.HOGWARTS_MOSSY_STONE_BRICKS.baseItem().get());
                        output.accept(HogwartsBlocks.HOGWARTS_MOSSY_STONE_BRICKS.slabItem().get());
                        output.accept(HogwartsBlocks.HOGWARTS_MOSSY_STONE_BRICKS.stairsItem().get());
                        output.accept(HogwartsBlocks.HOGWARTS_MOSSY_STONE_BRICKS.wallItem().get());
                        output.accept(HogwartsBlocks.HOGWARTS_STONE_PILLAR.item().get());
                        output.accept(HogwartsBlocks.HOGWARTS_DARK_STONE.baseItem().get());
                        output.accept(HogwartsBlocks.HOGWARTS_DARK_STONE.slabItem().get());
                        output.accept(HogwartsBlocks.HOGWARTS_DARK_STONE.stairsItem().get());
                        output.accept(HogwartsBlocks.HOGWARTS_DARK_STONE.wallItem().get());
                        output.accept(HogwartsBlocks.HOGWARTS_FLAGSTONE.baseItem().get());
                        output.accept(HogwartsBlocks.HOGWARTS_FLAGSTONE.slabItem().get());
                        output.accept(HogwartsBlocks.HOGWARTS_FLOOR_TILE.baseItem().get());
                        output.accept(HogwartsBlocks.HOGWARTS_FLOOR_TILE.slabItem().get());
                        output.accept(HogwartsBlocks.ENCHANTED_CEILING_TILE.item().get());
                        // Diagon Alley
                        output.accept(DiagonAlleyBlocks.DIAGON_BRICK.baseItem().get());
                        output.accept(DiagonAlleyBlocks.DIAGON_BRICK.slabItem().get());
                        output.accept(DiagonAlleyBlocks.DIAGON_BRICK.stairsItem().get());
                        output.accept(DiagonAlleyBlocks.DIAGON_BRICK.wallItem().get());
                        output.accept(DiagonAlleyBlocks.DIAGON_BRICK_TILES.baseItem().get());
                        output.accept(DiagonAlleyBlocks.DIAGON_BRICK_TILES.slabItem().get());
                        output.accept(DiagonAlleyBlocks.DIAGON_BRICK_TILES.stairsItem().get());
                        output.accept(DiagonAlleyBlocks.DIAGON_WORN_BRICK.baseItem().get());
                        output.accept(DiagonAlleyBlocks.DIAGON_WORN_BRICK.slabItem().get());
                        output.accept(DiagonAlleyBlocks.DIAGON_WORN_BRICK.stairsItem().get());
                        output.accept(DiagonAlleyBlocks.DIAGON_WORN_BRICK.wallItem().get());
                        output.accept(DiagonAlleyBlocks.DIAGON_COBBLESTONE.baseItem().get());
                        output.accept(DiagonAlleyBlocks.DIAGON_COBBLESTONE.slabItem().get());
                        output.accept(DiagonAlleyBlocks.DIAGON_COBBLESTONE.stairsItem().get());
                        output.accept(DiagonAlleyBlocks.DIAGON_COBBLESTONE.wallItem().get());
                        output.accept(DiagonAlleyBlocks.DIAGON_SHOPFRONT_WOOD.baseItem().get());
                        output.accept(DiagonAlleyBlocks.DIAGON_SHOPFRONT_WOOD.slabItem().get());
                        output.accept(DiagonAlleyBlocks.DIAGON_SHOPFRONT_WOOD.stairsItem().get());
                        output.accept(DiagonAlleyBlocks.DIAGON_SHOPFRONT_PLANKS.baseItem().get());
                        output.accept(DiagonAlleyBlocks.DIAGON_SHOPFRONT_PLANKS.slabItem().get());
                        output.accept(DiagonAlleyBlocks.DIAGON_SHOPFRONT_PLANKS.stairsItem().get());
                        output.accept(DiagonAlleyBlocks.DIAGON_PAINTED_WOOD_GREEN.baseItem().get());
                        output.accept(DiagonAlleyBlocks.DIAGON_PAINTED_WOOD_GREEN.slabItem().get());
                        output.accept(DiagonAlleyBlocks.DIAGON_PAINTED_WOOD_GREEN.stairsItem().get());
                        output.accept(DiagonAlleyBlocks.DIAGON_PAINTED_WOOD_PURPLE.baseItem().get());
                        output.accept(DiagonAlleyBlocks.DIAGON_PAINTED_WOOD_PURPLE.slabItem().get());
                        output.accept(DiagonAlleyBlocks.DIAGON_PAINTED_WOOD_PURPLE.stairsItem().get());
                        output.accept(DiagonAlleyBlocks.DIAGON_STREET_STONE_ITEM.get());
                        output.accept(DiagonAlleyBlocks.DIAGON_STREET_STONE_SLAB_ITEM.get());
                        output.accept(DiagonAlleyBlocks.DIAGON_STREET_STONE_PRESSURE_PLATE_ITEM.get());
                        // Hogsmeade
                        output.accept(HogsmeadeBlocks.HOGSMEADE_STONE.baseItem().get());
                        output.accept(HogsmeadeBlocks.HOGSMEADE_STONE.slabItem().get());
                        output.accept(HogsmeadeBlocks.HOGSMEADE_STONE.stairsItem().get());
                        output.accept(HogsmeadeBlocks.HOGSMEADE_STONE.wallItem().get());
                        output.accept(HogsmeadeBlocks.HOGSMEADE_STONE_BRICKS.baseItem().get());
                        output.accept(HogsmeadeBlocks.HOGSMEADE_STONE_BRICKS.slabItem().get());
                        output.accept(HogsmeadeBlocks.HOGSMEADE_STONE_BRICKS.stairsItem().get());
                        output.accept(HogsmeadeBlocks.HOGSMEADE_STONE_BRICKS.wallItem().get());
                        output.accept(HogsmeadeBlocks.HOGSMEADE_WORN_STONE.baseItem().get());
                        output.accept(HogsmeadeBlocks.HOGSMEADE_WORN_STONE.slabItem().get());
                        output.accept(HogsmeadeBlocks.HOGSMEADE_WORN_STONE.stairsItem().get());
                        output.accept(HogsmeadeBlocks.HOGSMEADE_WORN_STONE.wallItem().get());
                        output.accept(HogsmeadeBlocks.THREE_BROOMSTICKS_TIMBER.baseItem().get());
                        output.accept(HogsmeadeBlocks.THREE_BROOMSTICKS_TIMBER.slabItem().get());
                        output.accept(HogsmeadeBlocks.THREE_BROOMSTICKS_TIMBER.stairsItem().get());
                        output.accept(HogsmeadeBlocks.THREE_BROOMSTICKS_PLANKS.baseItem().get());
                        output.accept(HogsmeadeBlocks.THREE_BROOMSTICKS_PLANKS.slabItem().get());
                        output.accept(HogsmeadeBlocks.THREE_BROOMSTICKS_PLANKS.stairsItem().get());
                        output.accept(HogsmeadeBlocks.HONEYDUKES_PASTEL_PINK.baseItem().get());
                        output.accept(HogsmeadeBlocks.HONEYDUKES_PASTEL_PINK.slabItem().get());
                        output.accept(HogsmeadeBlocks.HONEYDUKES_PASTEL_PINK.stairsItem().get());
                        output.accept(HogsmeadeBlocks.HONEYDUKES_PASTEL_YELLOW.baseItem().get());
                        output.accept(HogsmeadeBlocks.HONEYDUKES_PASTEL_YELLOW.slabItem().get());
                        output.accept(HogsmeadeBlocks.HONEYDUKES_PASTEL_YELLOW.stairsItem().get());
                        output.accept(HogsmeadeBlocks.HOGSMEADE_ROOF_TILE.baseItem().get());
                        output.accept(HogsmeadeBlocks.HOGSMEADE_ROOF_TILE.slabItem().get());
                        output.accept(HogsmeadeBlocks.HOGSMEADE_ROOF_TILE.stairsItem().get());
                        output.accept(HogsmeadeBlocks.HOGSMEADE_CHIMNEY_BRICK.baseItem().get());
                        output.accept(HogsmeadeBlocks.HOGSMEADE_CHIMNEY_BRICK.slabItem().get());
                        output.accept(HogsmeadeBlocks.HOGSMEADE_CHIMNEY_BRICK.stairsItem().get());
                        output.accept(HogsmeadeBlocks.HOGSMEADE_CHIMNEY_BRICK.wallItem().get());
                        // Gringotts Bank
                        output.accept(GringottsBlocks.GRINGOTTS_WHITE_MARBLE.baseItem().get());
                        output.accept(GringottsBlocks.GRINGOTTS_WHITE_MARBLE.slabItem().get());
                        output.accept(GringottsBlocks.GRINGOTTS_WHITE_MARBLE.stairsItem().get());
                        output.accept(GringottsBlocks.GRINGOTTS_WHITE_MARBLE.wallItem().get());
                        output.accept(GringottsBlocks.GRINGOTTS_WHITE_MARBLE_PILLAR.item().get());
                        output.accept(GringottsBlocks.GRINGOTTS_WHITE_MARBLE_TILES.baseItem().get());
                        output.accept(GringottsBlocks.GRINGOTTS_WHITE_MARBLE_TILES.slabItem().get());
                        output.accept(GringottsBlocks.GRINGOTTS_WHITE_MARBLE_TILES.stairsItem().get());
                        output.accept(GringottsBlocks.GRINGOTTS_PALE_MARBLE.baseItem().get());
                        output.accept(GringottsBlocks.GRINGOTTS_PALE_MARBLE.slabItem().get());
                        output.accept(GringottsBlocks.GRINGOTTS_PALE_MARBLE.stairsItem().get());
                        output.accept(GringottsBlocks.GRINGOTTS_PALE_MARBLE.wallItem().get());
                        output.accept(GringottsBlocks.GRINGOTTS_GOLD_TRIM.item().get());
                        output.accept(GringottsBlocks.GRINGOTTS_IRON_VAULT_STONE.baseItem().get());
                        output.accept(GringottsBlocks.GRINGOTTS_IRON_VAULT_STONE.slabItem().get());
                        output.accept(GringottsBlocks.GRINGOTTS_IRON_VAULT_STONE.stairsItem().get());
                        output.accept(GringottsBlocks.GRINGOTTS_IRON_VAULT_STONE.wallItem().get());
                        output.accept(GringottsBlocks.GRINGOTTS_VAULT_BRICKS.baseItem().get());
                        output.accept(GringottsBlocks.GRINGOTTS_VAULT_BRICKS.slabItem().get());
                        output.accept(GringottsBlocks.GRINGOTTS_VAULT_BRICKS.stairsItem().get());
                        output.accept(GringottsBlocks.GRINGOTTS_VAULT_BRICKS.wallItem().get());
                        output.accept(GringottsBlocks.GRINGOTTS_GOBLIN_STONEWORK.baseItem().get());
                        output.accept(GringottsBlocks.GRINGOTTS_GOBLIN_STONEWORK.slabItem().get());
                        output.accept(GringottsBlocks.GRINGOTTS_GOBLIN_STONEWORK.stairsItem().get());
                        output.accept(GringottsBlocks.GRINGOTTS_GOBLIN_STONEWORK.wallItem().get());
                        output.accept(GringottsBlocks.GRINGOTTS_COUNTING_FLOOR.baseItem().get());
                        output.accept(GringottsBlocks.GRINGOTTS_COUNTING_FLOOR.slabItem().get());
                    })
                    .build());

    /**
     * Wraps a tab's output so entries whose module is switched off are dropped on the way in.
     *
     * <p>Both tabs run their whole listing through this instead of guarding entries by hand. The hand
     * guards this replaced covered five modules out of nineteen and had to be remembered on every new
     * line; ownership now comes from the {@code module/*} tags, so an item is filtered because of what it
     * <em>is</em>, not because someone wrapped its line in an {@code if}.
     *
     * <p>Untagged content passes through — see {@link ModuleContentIndex} on failing open.
     */
    private static CreativeModeTab.Output gated(CreativeModeTab.Output output) {
        return (stack, visibility) -> {
            if (ModuleContentIndex.isAccessible(stack.getItem()) && !hiddenPlaceholderEgg(stack.getItem())) {
                output.accept(stack, visibility);
            }
        };
    }

    /**
     * Whether this is a spawn egg for a creature that is still on a placeholder rig, with the config
     * saying not to list those.
     *
     * <p>Derived from the item id rather than a hand-kept list, because the eggs come from two
     * registries ({@code ModCreatures} for the generic roster, {@code MiscItemRegistry} for the bespoke
     * classes) and a list that only knew about one of them would quietly go stale. Only ids on
     * {@code ModCreatures.ROSTER} are considered at all, so the Gringotts goblin's egg — an NPC that
     * lives under the same module — is never caught by this.
     *
     * <p>This hides eggs from the creative tab only. {@code /wandb beast creature summon} reaches every
     * creature regardless, so nothing becomes unreachable.
     */
    private static boolean hiddenPlaceholderEgg(Item item) {
        if (Config.showPlaceholderSpawnEggs || !(item instanceof SpawnEggItem)) {
            return false;
        }
        Identifier id = BuiltInRegistries.ITEM.getKey(item);
        if (!WizardsAndBeastsMod.MODID.equals(id.getNamespace()) || !id.getPath().endsWith(SPAWN_EGG_SUFFIX)) {
            return false;
        }
        String creatureId = id.getPath().substring(0, id.getPath().length() - SPAWN_EGG_SUFFIX.length());
        return ModCreatures.ROSTER.contains(creatureId) && !AlphaRoster.isAlpha(creatureId);
    }

    private static final String SPAWN_EGG_SUFFIX = "_spawn_egg";

    private ModCreativeTabs() {
    }

    /** A wardrobe cut already stitched in one of the mod's own liveries (creative tab only). */
    private static net.minecraft.world.item.ItemStack outfit(net.minecraft.world.item.Item cut, String livery, int rank) {
        net.minecraft.world.item.ItemStack stack = new net.minecraft.world.item.ItemStack(cut);
        stack.set(ModDataComponents.OUTFIT.get(), new at.koopro.wizardsandbeasts.equipment.wardrobe.Outfit(
                java.util.Optional.of(net.minecraft.resources.Identifier.fromNamespaceAndPath(
                        at.koopro.wizardsandbeasts.WizardsAndBeastsMod.MODID, livery)), rank));
        return stack;
    }
}
