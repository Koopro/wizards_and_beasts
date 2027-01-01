package at.koopro.wizardsandbeasts.datagen;

import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.TagsProvider;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.BlockTagCopyingItemTagProvider;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.apparition.splinch.SplinchTags;
import at.koopro.wizardsandbeasts.block.location.LocationBlockHelper;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleTags;
import at.koopro.wizardsandbeasts.registry.BroomItemRegistry;
import at.koopro.wizardsandbeasts.registry.ConsumableItemRegistry;
import at.koopro.wizardsandbeasts.registry.CurrencyItemRegistry;
import at.koopro.wizardsandbeasts.registry.DarkArtefactItemRegistry;
import at.koopro.wizardsandbeasts.registry.LoreItemRegistry;
import at.koopro.wizardsandbeasts.registry.MiscItemRegistry;
import at.koopro.wizardsandbeasts.registry.ModBlocks;
import at.koopro.wizardsandbeasts.registry.ModCreatures;
import at.koopro.wizardsandbeasts.registry.TrinketItemRegistry;
import at.koopro.wizardsandbeasts.registry.WandItemRegistry;
import at.koopro.wizardsandbeasts.registry.WoodSet;

import java.util.Arrays;
import java.util.concurrent.CompletableFuture;

/**
 * The generated half of this mod's tags.
 *
 * <p><b>Not all of this mod's tags live here.</b> {@code src/main/resources/data/wizards_and_beasts/tags}
 * holds the hand-authored ones — {@code brooms}, {@code wands}, {@code coins}, {@code niffler_shiny},
 * {@code cannot_conjure/*}, the biome and structure tags. That split is by kind, not by accident:
 * membership a human decides ("is this shiny enough for a Niffler") is written down, membership code
 * derives (every item belonging to a module, every block a location helper registered) is generated, so
 * that adding an item cannot silently drop it out of its module tag.
 *
 * <p>If you came here looking for a tag and did not find it, look in the other tree before adding it to
 * one of them twice.
 */
public class ModItemTagsProvider extends BlockTagCopyingItemTagProvider {

    public ModItemTagsProvider(PackOutput output,
                               CompletableFuture<HolderLookup.Provider> lookupProvider,
                               CompletableFuture<TagsProvider.TagLookup<Block>> blockTags) {
        super(output, lookupProvider, blockTags, WizardsAndBeastsMod.MODID);
    }

    @Override
    protected void addTags(HolderLookup.Provider lookupProvider) {
        copy(BlockTags.LOGS, ItemTags.LOGS);
        copy(BlockTags.LOGS_THAT_BURN, ItemTags.LOGS_THAT_BURN);
        copy(BlockTags.PLANKS, ItemTags.PLANKS);
        copy(BlockTags.WOODEN_SLABS, ItemTags.WOODEN_SLABS);
        copy(BlockTags.WOODEN_STAIRS, ItemTags.WOODEN_STAIRS);
        copy(BlockTags.SLABS, ItemTags.SLABS);
        copy(BlockTags.STAIRS, ItemTags.STAIRS);
        copy(BlockTags.LEAVES, ItemTags.LEAVES);
        copy(BlockTags.SAPLINGS, ItemTags.SAPLINGS);
        copy(BlockTags.WOODEN_DOORS, ItemTags.WOODEN_DOORS);
        copy(BlockTags.WOODEN_TRAPDOORS, ItemTags.WOODEN_TRAPDOORS);
        copy(BlockTags.WOODEN_FENCES, ItemTags.WOODEN_FENCES);
        copy(BlockTags.FENCE_GATES, ItemTags.FENCE_GATES);
        copy(BlockTags.WOODEN_BUTTONS, ItemTags.WOODEN_BUTTONS);
        copy(BlockTags.WOODEN_PRESSURE_PLATES, ItemTags.WOODEN_PRESSURE_PLATES);
        copy(BlockTags.STANDING_SIGNS, ItemTags.SIGNS);
        copy(BlockTags.CEILING_HANGING_SIGNS, ItemTags.HANGING_SIGNS);
        copy(BlockTags.WOODEN_SHELVES, ItemTags.WOODEN_SHELVES);
        copy(Tags.Blocks.OVERWORLD_NATURAL_LOGS, Tags.Items.OVERWORLD_NATURAL_LOGS);
        copy(Tags.Blocks.NATURAL_WOODS, Tags.Items.NATURAL_WOODS);
        copy(Tags.Blocks.STRIPPED_LOGS, Tags.Items.STRIPPED_LOGS);
        copy(Tags.Blocks.STRIPPED_WOODS, Tags.Items.STRIPPED_WOODS);
        copy(Tags.Blocks.FENCES_WOODEN, Tags.Items.FENCES_WOODEN);
        copy(Tags.Blocks.FENCE_GATES_WOODEN, Tags.Items.FENCE_GATES_WOODEN);
        for (var boats : at.koopro.wizardsandbeasts.registry.WoodBoats.ALL) {
            tag(ItemTags.BOATS).add(boats.boatItem().get());
            tag(ItemTags.CHEST_BOATS).add(boats.chestBoatItem().get());
        }

        addSharedTags();
        addModuleTags();
    }

    /**
     * What other mods ask by the common {@code c:} names. Ingredients that carry magic (a phoenix's feather, a unicorn's
     * hair) are left out on purpose: as a plain {@code c:feathers} they would end up in an arrow.
     */
    private void addSharedTags() {
        tag(Tags.Items.DRINKS).add(ConsumableItemRegistry.BUTTERBEER.get(), ConsumableItemRegistry.FIREWHISKY.get());
        tag(Tags.Items.DRINKS_JUICE).add(ConsumableItemRegistry.PUMPKIN_JUICE.get());
        tag(Tags.Items.FOODS).add(ConsumableItemRegistry.CHOCOLATE_RASPBERRY_ICE_CREAM.get(),
                ConsumableItemRegistry.STRAWBERRY_PEANUT_BUTTER_ICE_CREAM.get(),
                ConsumableItemRegistry.ICE_CREAM_SUNDAE.get());
        tag(Tags.Items.FOODS_CANDY).add(ConsumableItemRegistry.CHOCOLATE_FROG.get(),
                ConsumableItemRegistry.BERTIE_BOTTS_EVERY_FLAVOUR_BEANS.get(),
                ConsumableItemRegistry.DROOBLES_BEST_BLOWING_GUM.get(), ConsumableItemRegistry.FIZZING_WHIZZBEE.get(),
                ConsumableItemRegistry.PEPPERMINT_TOAD.get(), ConsumableItemRegistry.BLOOD_LOLLIPOP.get());
        tag(Tags.Items.FOODS_PIE).add(ConsumableItemRegistry.PUMPKIN_PASTY.get(), ConsumableItemRegistry.TREACLE_TART.get());
        tag(Tags.Items.FOODS_FRUIT).add(ConsumableItemRegistry.DIRIGIBLE_PLUM.get());
        tag(Tags.Items.SEEDS).add(ModBlocks.MANDRAKE_SEEDS.get());
        tag(Tags.Items.HIDDEN_FROM_RECIPE_VIEWERS).add(WandItemRegistry.DEBUG_WAND.get());
    }

    /**
     * Declares which module owns each item.
     *
     * <p>Membership is what {@code ModuleContentIndex} reads to decide whether an item may be reached, so
     * an item left out of every tag stays reachable in all configurations — see that class on failing open.
     * Vanilla-facing items and anything a disabled module would strand are deliberately untagged.
     */
    private void addModuleTags() {
        // Decorative build sets. Taken from the registration helper rather than a hand-written list so a
        // new marble variant joins the tag by existing, not by someone remembering to come back here.
        module(Module.STRUCTURES).add(LocationBlockHelper.allItems().stream()
                .map(item -> (Item) item.get())
                .toArray(Item[]::new));
        // Diagon's street stone items used to be named here; withSlabAndStonePlate tracks them, so
        // allItems() above already covers them.

        for (WoodSet woodSet : ModBlocks.ALL_WOOD_SETS) {
            add(Module.WANDWOOD,
                    woodSet.logItem().get(), woodSet.strippedLogItem().get(),
                    woodSet.woodItem().get(), woodSet.strippedWoodItem().get(),
                    woodSet.planksItem().get(), woodSet.slabItem().get(), woodSet.stairsItem().get(),
                    woodSet.leavesItem().get(), woodSet.saplingItem().get());
        }
        for (var f : at.koopro.wizardsandbeasts.registry.WoodFittings.WOODS) {
            add(Module.WANDWOOD, f.door().get().asItem(), f.trapdoor().get().asItem(), f.fence().get().asItem(),
                    f.gate().get().asItem(), f.button().get().asItem(), f.plate().get().asItem(),
                    f.signItem().get(), f.hangingSignItem().get(), f.shelf().get().asItem());
        }
        for (var d : at.koopro.wizardsandbeasts.registry.WoodFittings.DOORS) {
            add(Module.STRUCTURES, d.door().get().asItem(), d.trapdoor().get().asItem());
        }

        // Every generic-roster spawn egg, plus the nine bespoke beasts and the Goblin teller.
        module(Module.CREATURES).add(ModCreatures.SPAWN_EGGS.values().stream()
                .map(egg -> (Item) egg.get())
                .toArray(Item[]::new));
        add(Module.CREATURES,
                MiscItemRegistry.GOBLIN_TELLER_SPAWN_EGG.get(), MiscItemRegistry.NIFFLER_SPAWN_EGG.get(),
                MiscItemRegistry.BOWTRUCKLE_SPAWN_EGG.get(), MiscItemRegistry.CORNISH_PIXIE_SPAWN_EGG.get(),
                MiscItemRegistry.THESTRAL_SPAWN_EGG.get(), MiscItemRegistry.PHOENIX_SPAWN_EGG.get(),
                MiscItemRegistry.AUGUREY_SPAWN_EGG.get(), MiscItemRegistry.MOONCALF_SPAWN_EGG.get(),
                MiscItemRegistry.STREELER_SPAWN_EGG.get(), MiscItemRegistry.RUNESPOOR_SPAWN_EGG.get(),
                MiscItemRegistry.HIDEBEHIND_SPAWN_EGG.get(), MiscItemRegistry.INFERIUS_SPAWN_EGG.get(),
                MiscItemRegistry.AUROR_SPAWN_EGG.get(), MiscItemRegistry.DARK_WIZARD_SPAWN_EGG.get(),
                MiscItemRegistry.SNATCHER_SPAWN_EGG.get(), MiscItemRegistry.POACHER_SPAWN_EGG.get());

        // Wand cores sit with WANDS, not MAGIZOOLOGY: a core is only ever an input to wandmaking, and the
        // creative menu already files them under "Wand Cores".
        add(Module.WANDS,
                WandItemRegistry.WAND.get(), WandItemRegistry.WAND_BLANK.get(),
                WandItemRegistry.DEBUG_WAND.get(),
                ModBlocks.WANDMAKERS_BENCH_ITEM.get(),
                WandItemRegistry.PHOENIX_FEATHER.get(), WandItemRegistry.DRAGON_HEARTSTRING.get(),
                WandItemRegistry.UNICORN_HAIR.get(), WandItemRegistry.THUNDERBIRD_TAIL_FEATHER.get(),
                WandItemRegistry.TROLL_WHISKER.get(), WandItemRegistry.VEELA_HAIR.get(),
                WandItemRegistry.WAMPUS_CAT_HAIR.get(), WandItemRegistry.THESTRAL_TAIL_HAIR.get(),
                WandItemRegistry.ROUGAROU_HAIR.get(),
                WandItemRegistry.WHITE_RIVER_MONSTER_SPINE.get());

        add(Module.BROOM_FLIGHT,
                BroomItemRegistry.BROOM_ITEM.get(), BroomItemRegistry.CLEANSWEEP_SEVEN.get(),
                BroomItemRegistry.COMET_260.get(), BroomItemRegistry.NIMBUS_2000.get(),
                BroomItemRegistry.NIMBUS_2001.get(), BroomItemRegistry.FIREBOLT.get(),
                BroomItemRegistry.FIREBOLT_SUPREME.get(), BroomItemRegistry.OAKSHAFT_79.get(),
                BroomItemRegistry.BROOM_POLISH.get(), BroomItemRegistry.ENCHANTED_TWIG_BUNDLE.get(),
                at.koopro.wizardsandbeasts.registry.CanonItemRegistry.BROOMSTICK_SERVICING_KIT.get());
        // Fittings only mean something on a broom: switched off with broom flight.
        for (var fitting : BroomItemRegistry.FITTINGS.values()) {
            add(Module.BROOM_FLIGHT, fitting.get());
        }

        add(Module.GRINGOTTS,
                CurrencyItemRegistry.GALLEON.get(), CurrencyItemRegistry.SICKLE.get(),
                CurrencyItemRegistry.KNUT.get(), CurrencyItemRegistry.DRAGOT.get(),
                CurrencyItemRegistry.LEPRECHAUN_GOLD.get(), CurrencyItemRegistry.COUNTERFEIT_GALLEON.get(),
                CurrencyItemRegistry.ANCIENT_GOBLET.get(), CurrencyItemRegistry.WARDED_AMULET.get(),
                CurrencyItemRegistry.SEALED_CASKET.get(), CurrencyItemRegistry.TOMB_MEDALLION.get());

        add(Module.DARK_ARTS,
                DarkArtefactItemRegistry.RIDDLES_DIARY.get(), DarkArtefactItemRegistry.MARVOLO_GAUNTS_RING.get(),
                DarkArtefactItemRegistry.SLYTHERINS_LOCKET.get(), DarkArtefactItemRegistry.HUFFLEPUFFS_CUP.get(),
                DarkArtefactItemRegistry.RAVENCLAWS_DIADEM.get(), DarkArtefactItemRegistry.RESURRECTION_STONE.get(),
                DarkArtefactItemRegistry.PHILOSOPHERS_STONE.get(),
                TrinketItemRegistry.HAND_OF_GLORY.get(), TrinketItemRegistry.DARK_MARK_BRAND.get(),
                TrinketItemRegistry.BLOOD_PACT_VIAL.get());

        add(Module.POCKET_DIMENSIONS,
                ModBlocks.ENCHANTED_TRUNK_ITEM.get(), ModBlocks.EXPANDED_TRUNK_ITEM.get(),
                ModBlocks.MASTERS_TRUNK_ITEM.get(), ModBlocks.MOODYS_TRUNK_ITEM.get(),
                ModBlocks.NEWTS_CASE_ITEM.get(), ModBlocks.TENT_CANVAS_ITEM.get(), ModBlocks.POCKET_CONFIGURATOR_ITEM.get());

        add(Module.FLOO_NETWORK,
                MiscItemRegistry.FLOO_POWDER.get(), ModBlocks.FLOO_GRATE_ITEM.get(),
                ModBlocks.FLOO_POWDER_POT_ITEM.get());

        add(Module.HANDBOOK, MiscItemRegistry.MINISTRY_HANDBOOK.get());
        add(Module.BESTIARY, MiscItemRegistry.BESTIARY.get());
        add(Module.OWLS, ModBlocks.EXAMINATION_DESK_ITEM.get());
        add(Module.BROOM_FLIGHT, ModBlocks.BROOM_RACK_ITEM.get());
        add(Module.MINISTRY, TrinketItemRegistry.MINISTRY_LICENSE_SCROLL.get());

        add(Module.ARTEFACTS,
                TrinketItemRegistry.REMEMBRALL.get(), TrinketItemRegistry.OMNI_OCULARS.get(),
                TrinketItemRegistry.TIME_TURNER.get(), TrinketItemRegistry.SNEAKOSCOPE.get(),
                TrinketItemRegistry.PORTKEY.get(), TrinketItemRegistry.DECOY_DETONATOR.get(),
                TrinketItemRegistry.EXTENDABLE_EARS.get(), TrinketItemRegistry.PERUVIAN_DARKNESS_POWDER.get(),
                MiscItemRegistry.MARAUDERS_MAP.get(), MiscItemRegistry.DELUMINATOR.get(),
                MiscItemRegistry.BLINDFOLD.get(), MiscItemRegistry.EARMUFFS.get(),
                DarkArtefactItemRegistry.INVISIBILITY_CLOAK.get(),
                DarkArtefactItemRegistry.DEATHLY_HALLOW_CLOAK.get(),
                // Not Dark artefacts. They were filed under DARK_ARTS, so switching the Dark Arts off took away a
                // memory basin, a mirror to talk through, a handbag and an Auror's Dark Detector (2026-09-29).
                TrinketItemRegistry.PENSIEVE.get(), TrinketItemRegistry.TWO_WAY_MIRROR.get(),
                TrinketItemRegistry.HERMIONES_BEADED_BAG.get(), TrinketItemRegistry.FOE_GLASS.get());

        add(Module.SCHOLARSHIP,
                MiscItemRegistry.PARCHMENT.get(), MiscItemRegistry.INK_BOTTLE.get(),
                LoreItemRegistry.A_HISTORY_OF_MAGIC.get(), LoreItemRegistry.HOGWARTS_A_HISTORY.get(),
                LoreItemRegistry.RISE_AND_FALL_OF_THE_DARK_ARTS.get());

        add(Module.WIZARDING_FOOD,
                ConsumableItemRegistry.BUTTERBEER.get(),
                ConsumableItemRegistry.EMPTY_BUTTERBEER_MUG.get(),
                ConsumableItemRegistry.PUMPKIN_JUICE.get(),
                ConsumableItemRegistry.CHOCOLATE_FROG.get(), ConsumableItemRegistry.FAMOUS_WIZARD_CARD.get(),
                ConsumableItemRegistry.BERTIE_BOTTS_EVERY_FLAVOUR_BEANS.get(),
                ConsumableItemRegistry.DROOBLES_BEST_BLOWING_GUM.get(), ConsumableItemRegistry.FIREWHISKY.get(),
                ConsumableItemRegistry.TREACLE_TART.get(), ConsumableItemRegistry.PUMPKIN_PASTY.get(),
                ConsumableItemRegistry.FIZZING_WHIZZBEE.get(), ConsumableItemRegistry.PEPPERMINT_TOAD.get(),
                ConsumableItemRegistry.BLOOD_LOLLIPOP.get(),
                ConsumableItemRegistry.DIRIGIBLE_PLUM.get(),
                ConsumableItemRegistry.CHOCOLATE_RASPBERRY_ICE_CREAM.get(),
                ConsumableItemRegistry.STRAWBERRY_PEANUT_BUTTER_ICE_CREAM.get(),
                ConsumableItemRegistry.ICE_CREAM_SUNDAE.get());

        add(Module.CREATURES, ConsumableItemRegistry.PET_CAGE.get(), ConsumableItemRegistry.PET_BASKET.get());

        add(Module.MAGIZOOLOGY,
                ConsumableItemRegistry.OCCAMY_EGGSHELL.get(), ConsumableItemRegistry.HIDEBEHIND_SHADOW_ESSENCE.get(),
                ConsumableItemRegistry.HIDEBEHIND_CLAW.get(), ConsumableItemRegistry.GHOUL_SLIME.get(),
                ConsumableItemRegistry.GOLDEN_SNIDGET_FEATHER.get(), ConsumableItemRegistry.GRANIAN_HAIR.get(),
                ConsumableItemRegistry.HORNED_SERPENT_GEM.get(), ConsumableItemRegistry.PUKWUDGIE_VENOM_SAC.get(),
                ConsumableItemRegistry.YETI_FUR.get(), ConsumableItemRegistry.MATAGOT_ESSENCE.get(),
                ConsumableItemRegistry.BEZOAR.get(), ConsumableItemRegistry.DEMIGUISE_HAIR.get(),
                ConsumableItemRegistry.MOONCALF_DUNG.get(), ConsumableItemRegistry.ERUMPENT_HORN.get(),
                ConsumableItemRegistry.MANDRAKE.get(), ConsumableItemRegistry.BABY_MANDRAKE.get(),
                ConsumableItemRegistry.GILLYWEED.get(),
                ConsumableItemRegistry.DITTANY.get(), ConsumableItemRegistry.BREW.get(),
                ModBlocks.MANDRAKE_SEEDS.get());

        add(Module.FURNISHINGS,
                ModBlocks.WARDING_STONE_ITEM.get(), ModBlocks.DEVILS_SNARE_ITEM.get(),
                ModBlocks.MALLOWSWEET_ITEM.get(), ModBlocks.GRYFFINDOR_BANNER_ITEM.get(),
                ModBlocks.SLYTHERIN_BANNER_ITEM.get(), ModBlocks.RAVENCLAW_BANNER_ITEM.get(),
                ModBlocks.HUFFLEPUFF_BANNER_ITEM.get(), ModBlocks.FLOATING_CANDLE_ITEM.get(),
                ModBlocks.BRASS_CAULDRON_ITEM.get(), ModBlocks.WIZARDING_COPPER_CAULDRON_ITEM.get(),
                ModBlocks.PEWTER_CAULDRON_ITEM.get(), ModBlocks.SILVER_CAULDRON_ITEM.get(),
                ModBlocks.GOLD_CAULDRON_ITEM.get(), ModBlocks.IMPORTED_CAULDRON_ITEM.get(),
                ModBlocks.SELF_STIRRING_CAULDRON_ITEM.get(), ModBlocks.COLLAPSIBLE_CAULDRON_ITEM.get(),
                ModBlocks.POTION_BURNER_ITEM.get(), ModBlocks.SPELL_TEACHER_ITEM.get(),
                ModBlocks.STAIRCASE_PIVOT_ITEM.get());

        // Generated rather than hand-authored: membership here is "does eating this mend a splinch", which
        // is a property of the item's own behaviour, not a judgement call a human makes per entry.
        tag(SplinchTags.CURES_SPLINCH).add(ConsumableItemRegistry.DITTANY.get(),
                at.koopro.wizardsandbeasts.registry.CanonItemRegistry.ESSENCE_OF_DITTANY.get());
    }

    private void add(Module module, ItemLike... contents) {
        module(module).add(Arrays.stream(contents).map(ItemLike::asItem).toArray(Item[]::new));
    }

    private net.minecraft.data.tags.TagAppender<Item, Item> module(Module module) {
        return tag(ModuleTags.items(module));
    }
}
