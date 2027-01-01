package at.koopro.wizardsandbeasts;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;

import at.koopro.wizardsandbeasts.world.landscape.ModLandscapes;
import at.koopro.wizardsandbeasts.azkaban.structure.AzkabanStructures;
import at.koopro.wizardsandbeasts.chamber.structure.ChamberOfSecretsStructures;
import at.koopro.wizardsandbeasts.settlement.structure.SettlementStructures;
import at.koopro.wizardsandbeasts.brew.def.BrewReloadListener;
import at.koopro.wizardsandbeasts.broom.BroomDefinitionLoader;
import at.koopro.wizardsandbeasts.wand.customization.WandModuleLoader;
import at.koopro.wizardsandbeasts.wand.customization.WandModuleRegistry;
import at.koopro.wizardsandbeasts.event.brew.RegisterBrewsEvent;
import at.koopro.wizardsandbeasts.event.spell.RegisterSpellsEvent;
import at.koopro.wizardsandbeasts.bestiary.BestiaryEntryLoader;
import at.koopro.wizardsandbeasts.handbook.HandbookBook;
import at.koopro.wizardsandbeasts.creature.CreatureDefinitionLoader;
import at.koopro.wizardsandbeasts.creature.bond.BondProfileLoader;
import at.koopro.wizardsandbeasts.registry.ModCreatures;
import at.koopro.wizardsandbeasts.effect.ModEffects;
import at.koopro.wizardsandbeasts.network.ModNetwork;
import at.koopro.wizardsandbeasts.module.condition.ModConditions;
import at.koopro.wizardsandbeasts.registry.EntityAttributeBindings;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.registry.ModAttributes;
import at.koopro.wizardsandbeasts.spell.core.Spells;
import at.koopro.wizardsandbeasts.spell.def.SpellReloadListener;
import at.koopro.wizardsandbeasts.registry.ModBlocks;
import at.koopro.wizardsandbeasts.registry.ModCreativeTabs;
import at.koopro.wizardsandbeasts.registry.ModDataComponents;
import at.koopro.wizardsandbeasts.registry.ModEntities;
import at.koopro.wizardsandbeasts.registry.ModFeatures;
import at.koopro.wizardsandbeasts.registry.ModTreeParts;
import at.koopro.wizardsandbeasts.registry.ModBlockEntities;
import at.koopro.wizardsandbeasts.registry.ModMenuTypes;
import at.koopro.wizardsandbeasts.registry.ArmorItemRegistry;
import at.koopro.wizardsandbeasts.registry.CanonItemRegistry;
import at.koopro.wizardsandbeasts.registry.BroomItemRegistry;
import at.koopro.wizardsandbeasts.registry.ConsumableItemRegistry;
import at.koopro.wizardsandbeasts.registry.CurrencyItemRegistry;
import at.koopro.wizardsandbeasts.registry.DarkArtefactItemRegistry;
import at.koopro.wizardsandbeasts.registry.LoreItemRegistry;
import at.koopro.wizardsandbeasts.registry.MiscItemRegistry;
import at.koopro.wizardsandbeasts.registry.ModItems;
import at.koopro.wizardsandbeasts.registry.TrinketItemRegistry;
import at.koopro.wizardsandbeasts.registry.WandItemRegistry;
import at.koopro.wizardsandbeasts.registry.ModParticles;
import at.koopro.wizardsandbeasts.registry.ModVillager;
import at.koopro.wizardsandbeasts.registry.ModSounds;
import at.koopro.wizardsandbeasts.wand.WandAttachments;
import at.koopro.wizardsandbeasts.wand.WandComponents;
import at.koopro.wizardsandbeasts.wand.registry.WandDatapackRegistries;

// The value here should match the entry in META-INF/neoforge.mods.toml
@Mod(WizardsAndBeastsMod.MODID)
public class WizardsAndBeastsMod {
    public static final String MODID = "wizards_and_beasts";

    /** Debug flag: force beam rendering without holding right-click. */
    public static volatile boolean debugForceBeam = false;

    private static final Logger LOGGER = LogUtils.getLogger();

    public WizardsAndBeastsMod(IEventBus modEventBus, ModContainer modContainer) {
        // Game tests are registry entries in 1.21.11, and this event is the one hook fired late
        // enough for a mod to add them. GameTestHooks.isGametestEnabled() gates the event itself,
        // so nothing here runs outside a dev/gametest launch.
        modEventBus.addListener(at.koopro.wizardsandbeasts.gametest.WizardsAndBeastsGameTests::register);
        at.koopro.wizardsandbeasts.gametest.WizardsAndBeastsGameTests.registerTypes(modEventBus);
        ModBlocks.BLOCKS.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        at.koopro.wizardsandbeasts.registry.DecoBlocks.init();
        at.koopro.wizardsandbeasts.registry.FurnitureBlocks.init();
        at.koopro.wizardsandbeasts.registry.WandDisplayBlocks.init();
        at.koopro.wizardsandbeasts.registry.ArchitectureBlocks.init();
        at.koopro.wizardsandbeasts.registry.WoodFittings.init();
        at.koopro.wizardsandbeasts.registry.WoodBoats.init();
        modEventBus.addListener(at.koopro.wizardsandbeasts.registry.WoodFittings::addToBlockEntityTypes);
        WandItemRegistry.init();
        BroomItemRegistry.init();
        at.koopro.wizardsandbeasts.travel.TravelItems.init();
        ConsumableItemRegistry.init();
        CurrencyItemRegistry.init();
        DarkArtefactItemRegistry.init();
        MiscItemRegistry.init();
        LoreItemRegistry.init();
        TrinketItemRegistry.init();
        ArmorItemRegistry.init();
        CanonItemRegistry.init();
        at.koopro.wizardsandbeasts.registry.BrewIngredientRegistry.init();
        at.koopro.wizardsandbeasts.animagus.ritual.RitualItems.init();
        ModCreatures.register();
        ModCreatures.registerSpawnEggs();
        ModEntities.ENTITY_TYPES.register(modEventBus);
        ModCreativeTabs.TABS.register(modEventBus);
        ModFeatures.FEATURES.register(modEventBus);
        ModLandscapes.register(modEventBus);
        ModTreeParts.TRUNK_PLACERS.register(modEventBus);
        ModTreeParts.TREE_DECORATORS.register(modEventBus);
        ModSounds.SOUND_EVENTS.register(modEventBus);
        ModAttachments.ATTACHMENTS.register(modEventBus);
        ModAttributes.ATTRIBUTES.register(modEventBus);
        ModConditions.CONDITION_CODECS.register(modEventBus);
        WandAttachments.ATTACHMENTS.register(modEventBus);
        ModDataComponents.DATA_COMPONENTS.register(modEventBus);
        WandComponents.DATA_COMPONENTS.register(modEventBus);
        ModBlockEntities.BLOCK_ENTITY_TYPES.register(modEventBus);
        ModMenuTypes.MENUS.register(modEventBus);
        ModVillager.POI_TYPES.register(modEventBus);
        ModVillager.PROFESSIONS.register(modEventBus);
        ModParticles.PARTICLE_TYPES.register(modEventBus);
        ModEffects.MOB_EFFECTS.register(modEventBus);
        AzkabanStructures.STRUCTURE_TYPES.register(modEventBus);
        AzkabanStructures.STRUCTURE_PIECE_TYPES.register(modEventBus);
        AzkabanStructures.STRUCTURE_PLACEMENT_TYPES.register(modEventBus);
        ChamberOfSecretsStructures.STRUCTURE_TYPES.register(modEventBus);
        at.koopro.wizardsandbeasts.snatcher.camp.SnatcherCamps.STRUCTURE_TYPES.register(modEventBus);
        at.koopro.wizardsandbeasts.snatcher.camp.SnatcherCamps.STRUCTURE_PIECE_TYPES.register(modEventBus);
        at.koopro.wizardsandbeasts.world.story.CellarPoolElement.TYPES.register(modEventBus);
        SettlementStructures.STRUCTURE_TYPES.register(modEventBus);
        at.koopro.wizardsandbeasts.loot.ModLootModifiers.GLOBAL_LOOT_MODIFIER_SERIALIZERS.register(modEventBus);
        at.koopro.wizardsandbeasts.world.kindred.KindredBiomes.SERIALIZERS.register(modEventBus);

        modEventBus.addListener(ModNetwork::register);
        modEventBus.addListener(EntityAttributeBindings::registerAll);
        modEventBus.addListener(ModAttributes::addPlayerAttributes);
        modEventBus.addListener(at.koopro.wizardsandbeasts.entity.beast.BeastSpawnHandler::registerSpawnPlacements);
        modEventBus.addListener(at.koopro.wizardsandbeasts.entity.goblin.GoblinTellerSpawnHandler::registerSpawnPlacements);
        modEventBus.addListener(WandDatapackRegistries::registerDatapackRegistries);
        // Wardrobe liveries: which cuts may be stitched in which colourway (WARDROBE_RENAISSANCE §B3).
        modEventBus.addListener(at.koopro.wizardsandbeasts.equipment.wardrobe.Wardrobe::registerDatapackRegistries);
        // Worn equipment: the wearables item data map, and the Curios slot validator that reads it.
        modEventBus.addListener(at.koopro.wizardsandbeasts.equipment.WearableDefinitions::register);
        modEventBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(
                at.koopro.wizardsandbeasts.equipment.curios.CuriosEquipment::registerValidator));
        modEventBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(
                at.koopro.wizardsandbeasts.registry.WoodFittings::makeFlammable));
        modEventBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(
                at.koopro.wizardsandbeasts.registry.WoodFittings::addToFlowerPot));

        // Defer Spells.init() until FMLCommonSetupEvent so addon mods get a
        // chance to register Java spells via RegisterSpellsEvent before the
        // two-phase init resolves cross-references. The brew registration
        // event is fired here too so addon brews are available before any
        // server starts a reload.
        modEventBus.addListener((FMLCommonSetupEvent event) -> {
            modEventBus.post(new RegisterSpellsEvent());
            Spells.init();
            modEventBus.post(new RegisterBrewsEvent());
            // Apparition mechanics broadcast through a no-op by default. Installing the real listener here
            // is what turns those calls into packets; nothing about the mechanics changes either way.
            at.koopro.wizardsandbeasts.apparition.ApparitionBroadcast.install(
                    at.koopro.wizardsandbeasts.apparition.ApparitionPresentationBroadcaster.INSTANCE);
            // The shared transformed-player layer: who is restricted, and what their body can sense.
            // Registered here rather than from a static block on each system because a static block only
            // runs when something touches the class, and the constraint wall has to be standing before
            // anything asks it a question.
            // The owners of each form FormController changes a player into (heritage remake P1.3).
            at.koopro.wizardsandbeasts.form.control.FormSources.register(
                    at.koopro.wizardsandbeasts.heritage.werewolf.WerewolfFormSource.INSTANCE);
            at.koopro.wizardsandbeasts.form.control.FormSources.register(
                    at.koopro.wizardsandbeasts.heritage.obscurial.ObscurusFormSource.INSTANCE);
            at.koopro.wizardsandbeasts.form.control.FormSources.register(
                    at.koopro.wizardsandbeasts.heritage.veela.VeelaFormSource.INSTANCE);
            at.koopro.wizardsandbeasts.form.control.FormSources.register(
                    at.koopro.wizardsandbeasts.animagus.AnimagusFormSource.INSTANCE);
            at.koopro.wizardsandbeasts.form.control.FormSources.register(
                    at.koopro.wizardsandbeasts.heritage.vampire.VampireBatSource.INSTANCE);
            at.koopro.wizardsandbeasts.form.constraint.FormConstraints.bootstrap();
            at.koopro.wizardsandbeasts.form.sense.FormSenses.bootstrap();
        });

        // Datapack-driven JSON content: spells, brews, and brewing recipes
        // all load on every server resource reload. Order doesn't matter
        // for correctness (cross-references are resolved by id at use time),
        // but recipe lookup needs the brew registry populated, so the
        // brew listener is added before the recipe listener.
        NeoForge.EVENT_BUS.addListener((AddServerReloadListenersEvent event) -> {
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "spell_reload_listener"),
                    new SpellReloadListener());
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "brew_reload_listener"),
                    new BrewReloadListener());
            // Brewing as steps (brewing remake): the procedures, with admin overrides on top (brew.tuning.BrewTuning).
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "brew_procedure_reload_listener"),
                    new at.koopro.wizardsandbeasts.brew.process.BrewProcedures.Loader());
            // What the potion knife, mortar and silver dagger make of each ingredient (brewing remake P2).
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "brew_prep_reload_listener"),
                    new at.koopro.wizardsandbeasts.brew.prep.PrepRules.Loader());
            // What qualifications open beyond careers: advanced brews and the web's capstones (education).
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "qualification_gate_reload_listener"),
                    new at.koopro.wizardsandbeasts.education.QualificationGates.Loader());
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "bestiary_entry_reload_listener"),
                    new BestiaryEntryLoader());
            // Companions: how each bondable species behaves as a companion, and the personality traits it rolls.
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "companion_profile_reload_listener"),
                    new at.koopro.wizardsandbeasts.creature.companion.CompanionData.ProfileLoader());
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "companion_trait_reload_listener"),
                    new at.koopro.wizardsandbeasts.creature.companion.CompanionData.TraitLoader());
            // Career tracks: ranks, contracts and career experience per profession (owl.career.track).
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "career_track_reload_listener"),
                    new at.koopro.wizardsandbeasts.career.track.CareerTracks.Loader());
            // Locations as hubs: presence, standing, board and services per place (location/).
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "location_reload_listener"),
                    new at.koopro.wizardsandbeasts.location.Locations.Loader());
            event.addListener(Identifier.fromNamespaceAndPath(MODID, "npc_roles"),
                    new at.koopro.wizardsandbeasts.settlement.npc.NpcRoles.Loader());
            // Aurors and Dark wizards: what each kind wears, casts and withstands (entity/wizard/).
            event.addListener(Identifier.fromNamespaceAndPath(MODID, "wizard_npcs"),
                    new at.koopro.wizardsandbeasts.entity.wizard.WizardNpcTypes.Loader());
            // Where brewing recipes are learned from: basics, textbooks, lessons, loose pages (brew/knowledge/).
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "brew_recipe_source_reload_listener"),
                    new at.koopro.wizardsandbeasts.brew.knowledge.RecipeSources.Loader());
            // What Appare Vestigium shows at places with a past (world/story/).
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "old_trace_reload_listener"),
                    new at.koopro.wizardsandbeasts.world.story.OldTraces.Loader());
            // The spell textbooks and the chapters each one teaches (spell/learning/book/).
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "spell_book_reload_listener"),
                    new at.koopro.wizardsandbeasts.spell.learning.book.SpellBooks.Loader());
            // House Cup cycle length (house/HouseCup).
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "house_cup_reload_listener"),
                    new at.koopro.wizardsandbeasts.house.HouseCup.Loader());
            // Exam week calendar (education/ExamWeek).
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "exam_week_reload_listener"),
                    new at.koopro.wizardsandbeasts.education.ExamWeek.Loader());
            // Mirror of Erised: what the Mirror can show, and to whom (artefact/erised/).
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "erised_vision_reload_listener"),
                    new at.koopro.wizardsandbeasts.artefact.erised.ErisedVisions.Loader());
            // Treasure sites: which tomb loot carries cursed artefacts, and what curses they bear (treasure/).
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "treasure_site_reload_listener"),
                    new at.koopro.wizardsandbeasts.treasure.TreasureSites.Loader());
            // Which rare materials a studied creature yields. A side table rather than a field on
            // BestiaryEntry: that record is already at RecordCodecBuilder's sixteen-field ceiling.
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "bestiary_harvest_reload_listener"),
                    new at.koopro.wizardsandbeasts.bestiary.harvest.HarvestRuleLoader());
            // The Ministry Handbook: its Parts and their entries, two folders read into one book.
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "handbook_category_reload_listener"),
                    new HandbookBook.CategoryLoader());
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "handbook_entry_reload_listener"),
                    new HandbookBook.EntryLoader());
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "floo_hearth_reload_listener"),
                    new at.koopro.wizardsandbeasts.floo.hearth.HearthPatterns());
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "form_definition_reload_listener"),
                    new at.koopro.wizardsandbeasts.form.def.FormDefinitionLoader());
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "animagus_form_reload_listener"),
                    new at.koopro.wizardsandbeasts.animagus.AnimagusFormLoader());
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "broom_definition_reload_listener"),
                    new BroomDefinitionLoader());
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "creature_definition_reload_listener"),
                    new CreatureDefinitionLoader());
            // How each species bonds to a player. A directory of its own rather than a field on
            // CreatureDefinition: the creatures worth bonding to are the bespoke entity classes,
            // and none of those ships a creatures/*.json for the field to live in.
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "creature_bond_reload_listener"),
                    new BondProfileLoader());
            // Each creature's ecology — predator, prey, herd, territory, night — for the same reason bonds have
            // their own directory: half the roster is bespoke Java with no creatures/*.json to carry it.
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "bestiary_journal_reload_listener"),
                    new at.koopro.wizardsandbeasts.bestiary.journal.JournalBook.LayoutLoader());
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "creature_ecology_reload_listener"),
                    new at.koopro.wizardsandbeasts.creature.ecology.EcologyProfileLoader());
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "wand_module_reload_listener"),
                    new WandModuleLoader());
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "vocation_reload_listener"),
                    new at.koopro.wizardsandbeasts.skill.vocation.VocationLoader());
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "pocket_template_reload_listener"),
                    new at.koopro.wizardsandbeasts.trunk.template.PocketTemplateLoader());
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "skill_node_reload_listener"),
                    new at.koopro.wizardsandbeasts.skill.SkillNodeLoader());
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "ability_definition_reload_listener"),
                    new at.koopro.wizardsandbeasts.ability.def.AbilityDefinitionLoader());
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "heritage_appearance_reload_listener"),
                    new at.koopro.wizardsandbeasts.heritage.appearance.HeritageAppearanceLoader());
            // How the Marauder's Map learns a place exists. Only the *rules* are datapack data --
            // what a discovered place looks like is a client resource, so a server never ships art.
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "map_discovery_reload_listener"),
                    new at.koopro.wizardsandbeasts.map.discovery.MapDiscoveryRuleLoader());
            // Magical standing: the deeds that move it, and the gates that read it. Both are pure
            // datapack policy -- the mod ships deeds and no gates, so a pack can retune what conduct
            // means and what it unlocks without touching code.
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "magical_deed_reload_listener"),
                    new at.koopro.wizardsandbeasts.standing.deed.DeedLoader());
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "standing_gate_reload_listener"),
                    new at.koopro.wizardsandbeasts.standing.gate.StandingGateLoader());
            // What the law thinks of each spell. Datapack policy: a server can make a spell legal or not.
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "spell_law_reload_listener"),
                    new at.koopro.wizardsandbeasts.ministry.trace.SpellLawRegistry.Loader());
            // The kinds of case the Auror Office posts against culprits who are not players.
            event.addListener(
                    Identifier.fromNamespaceAndPath(MODID, "ministry_case_reload_listener"),
                    new at.koopro.wizardsandbeasts.ministry.trace.NpcCaseTemplates.Loader());
        });

        // Ability framework: server-side sync/clone/cooldown lifecycle + debug behavior wiring.
        NeoForge.EVENT_BUS.register(at.koopro.wizardsandbeasts.ability.AbilityFrameworkEvents.class);
        at.koopro.wizardsandbeasts.ability.trigger.AbilityDebugBehaviors.bootstrap();
        at.koopro.wizardsandbeasts.ability.trigger.behavior.MigratedAbilityBehaviors.bootstrap();

        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);

        WandModuleRegistry.bootstrap();
        // After the modules: every preset is a combination of them and is validated
        // against the registry as it is built.
        at.koopro.wizardsandbeasts.wand.customization.WandPresetRegistry.bootstrap();

        LOGGER.info("Initializing Wizards & Beasts mod.");
    }

}

