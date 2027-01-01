package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestInstance;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The one place this mod's game tests are registered.
 *
 * <p>Wired from the mod constructor. NeoForge fires {@link RegisterGameTestsEvent} only when
 * {@code GameTestHooks.isGametestEnabled()} — a dev launch, or {@code runGameTestServer} — so none of this
 * costs a shipped game anything.
 *
 * <p>Each test class contributes its scenarios through a {@link WizardTestSupport.Registrar} rather than
 * touching the event, so adding a class here is one line and adding a scenario is one line inside it.
 */
public final class WizardsAndBeastsGameTests {

    /**
     * Generous enough for the longest scenario — a 160-tick Pepperup brew — with room to spare, and short
     * enough that a hang is still reported as a failure rather than stalling the run.
     */
    private static final int MAX_TICKS = 400;

    private WizardsAndBeastsGameTests() {}

    /**
     * The {@code test_instance_type} this mod's scenarios are named by.
     *
     * <p>Not optional decoration: {@code Registries.TEST_INSTANCE} is a synchronized registry, so every
     * joining client is sent every registered test and each one is encoded through its type. Without a
     * registered type the encode throws and the client never finishes configuration. See
     * {@link ScenarioTest} for the failure this fixes.
     */
    private static final DeferredRegister<MapCodec<? extends GameTestInstance>> TEST_INSTANCE_TYPES =
            DeferredRegister.create(Registries.TEST_INSTANCE_TYPE, WizardsAndBeastsMod.MODID);

    @SuppressWarnings("unused") // Registered for its side effect; nothing reads the holder.
    private static final DeferredHolder<MapCodec<? extends GameTestInstance>, MapCodec<ScenarioTest>> SCENARIO =
            TEST_INSTANCE_TYPES.register("scenario", () -> ScenarioTest.CODEC);

    /** Wired from the mod constructor, before any world loads. */
    public static void registerTypes(net.neoforged.bus.api.IEventBus modEventBus) {
        TEST_INSTANCE_TYPES.register(modEventBus);
    }

    public static void register(RegisterGameTestsEvent event) {
        // One environment for every scenario, with no definitions in it: no game-rule changes, no weather,
        // no time of day. Anything set here would be a variable a result could quietly depend on.
        Holder<TestEnvironmentDefinition> environment = event.registerEnvironment(
                Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "wizarding"),
                new TestEnvironmentDefinition.AllOf());

        // Performance measurement (documentation/audits/2026-09_PERFORMANCE_AUDIT.md) runs alone, so nothing else loads the server.
        if (PerfScenario.enabled()) {
            PerfScenario.contribute(new WizardTestSupport.Registrar(event, environment,
                    PerfScenario.WARMUP_TICKS + PerfScenario.MEASURE_TICKS + 200));
            return;
        }

        WizardTestSupport.Registrar registrar =
                new WizardTestSupport.Registrar(event, environment, MAX_TICKS);

        WandCastLifecycleTests.contribute(registrar);
        WandCastRaceTests.contribute(registrar);
        AfterDeathInputTests.contribute(registrar);
        WandAllegianceTests.contribute(registrar);
        MinistryTraceTests.contribute(registrar);
        MinistryCaseworkTests.contribute(registrar);
        MinistryBuildingTests.contribute(registrar);
        AzkabanSentenceTests.contribute(registrar);
        OnePerWorldLocateTests.contribute(registrar);
        SnatcherCampTests.contribute(registrar);
        KnockturnTests.contribute(registrar);
        TravellerTests.contribute(registrar);
        InmateTests.contribute(registrar);
        KnightBusTests.contribute(registrar);
        StreetTests.contribute(registrar);
        ShopHoursTests.contribute(registrar);
        CreatureWildlifeTests.contribute(registrar);
        CreatureIdentityTests.contribute(registrar);
        ProgressionTests.contribute(registrar);
        LifecycleDefectTests.contribute(registrar);
        AuditRegressionTests.contribute(registrar);
        EcologyTests.contribute(registrar);
        CreatureLifeTests.contribute(registrar);
        CreatureLoreTests.contribute(registrar);
        JournalTests.contribute(registrar);
        SystemInteractionTests.contribute(registrar);
        ArtefactTests.contribute(registrar);
        CabinetTests.contribute(registrar);
        TentTests.contribute(registrar);
        StoryPlaceTests.contribute(registrar);
        TrunkRoomTests.contribute(registrar);
        ErisedTests.contribute(registrar);
        GryffindorTests.contribute(registrar);
        WandmakingTests.contribute(registrar);
        WandTooltipParityTests.contribute(registrar);
        WandRefineTests.contribute(registrar);
        WandRestyleTests.contribute(registrar);
        BrewingFixTests.contribute(registrar);
        RecipeKnowledgeTests.contribute(registrar);
        BrewQualityTests.contribute(registrar);
        BrewSourceTests.contribute(registrar);
        HarvestRouteTests.contribute(registrar);
        CanonDepthTests.contribute(registrar);
        PoachingTests.contribute(registrar);
        UnlicensedApparitionTests.contribute(registrar);
        AuthorityTests.contribute(registrar);
        CanonRulingTests.contribute(registrar);
        AnimagusRitualTests.contribute(registrar);
        AvadaRulingTests.contribute(registrar);
        HouseCupTests.contribute(registrar);
        MagicalHouseTests.contribute(registrar);
        FiendfyreTests.contribute(registrar);
        ObliviatorTests.contribute(registrar);
        WizardDuelTests.contribute(registrar);
        DuelTacticsTests.contribute(registrar);
        OutlawTests.contribute(registrar);
        AmortentiaTests.contribute(registrar);
        HealersWardTests.contribute(registrar);
        FormalDuelTests.contribute(registrar);
        ChestWardTests.contribute(registrar);
        PotTests.contribute(registrar);
        RegistrySyncTests.contribute(registrar);
        HeritageCommitTests.contribute(registrar);
        HeritageConditionDoorTests.contribute(registrar);
        DiagonWallTests.contribute(registrar);
        VampireSiringTests.contribute(registrar);
        ObscurialMasteryTests.contribute(registrar);
        HeritageIdentityTests.contribute(registrar);
        FormControllerTests.contribute(registrar);
        MetamorphmagusTests.contribute(registrar);
        HouseElfTests.contribute(registrar);
        MerpeopleBreathTests.contribute(registrar);
        CorruptionTollTests.contribute(registrar);
        SpellLawLearningTests.contribute(registrar);
        CorruptionLifecycleTests.contribute(registrar);
        EducationWebTests.contribute(registrar);
        VampireBloodTests.contribute(registrar);
        ChoranaptyxisTests.contribute(registrar);
        PlacementFacingTests.contribute(registrar);
        FurnitureTests.contribute(registrar);
        SpellLearningTests.contribute(registrar);
        SpellTraceTests.contribute(registrar);
        SpellAcquisitionTests.contribute(registrar);
        HandbookTests.contribute(registrar);
        ApprenticePathTests.contribute(registrar);
        ChamberTests.contribute(registrar);
        LandscapeTests.contribute(registrar);
        ModCompatTests.contribute(registrar);
        SettlementTests.contribute(registrar);
        BenchPersistenceTests.contribute(registrar);
        BenchTwoWideTests.contribute(registrar);
        BenchToolTests.contribute(registrar);
        WandwoodWorkTests.contribute(registrar);
        BenchMakingTests.contribute(registrar);
        BenchTemplateTests.contribute(registrar);
        CuratedSpellTests.contribute(registrar);
        DisguiseTests.contribute(registrar);
        LeviosaThrowTests.contribute(registrar);
        BroomRideTests.contribute(registrar);
        TravelTests.contribute(registrar);
        FlooHearthTests.contribute(registrar);
        AguamentiTests.contribute(registrar);
        PrepToolTests.contribute(registrar);
        SpellClashTests.contribute(registrar);
        ProtegoShieldTests.contribute(registrar);
        TimedOutlineTests.contribute(registrar);
        RevelioTests.contribute(registrar);
        ProtegoWardBeamTests.contribute(registrar);
        AdminFrameworkTests.contribute(registrar);
        AdminMagicTests.contribute(registrar);
        AdminHeritageTests.contribute(registrar);
        AdminCreatureTests.contribute(registrar);
        AdminBrewTests.contribute(registrar);
        AdminWandBroomTests.contribute(registrar);
        AdminVisualTests.contribute(registrar);
        AdminWorldTests.contribute(registrar);
        AdminModuleTests.contribute(registrar);
        AdminProfileTests.contribute(registrar);
        AdminPlayerTests.contribute(registrar);
        AdminControlTests.contribute(registrar);
        AdminReportTests.contribute(registrar);
        EconomyTests.contribute(registrar);
        EconomyLoopTests.contribute(registrar);
        CreatureAiScheduleTests.contribute(registrar);
        AdminOpsTests.contribute(registrar);
        EquipmentTests.contribute(registrar);
        WardrobeTests.contribute(registrar);
        CareerTests.contribute(registrar);
        EducationTests.contribute(registrar);
        LocationTests.contribute(registrar);
        MapSurveyTests.contribute(registrar);
        CompanionTests.contribute(registrar);
        BuildTests.contribute(registrar);
        BeastRenaissanceTests.contribute(registrar);
        InferiusTests.contribute(registrar);
        HogwartsCreatureTests.contribute(registrar);
        WildSpawnTests.contribute(registrar);
        FlightFrameworkTests.contribute(registrar);
        CombatIdentityTests.contribute(registrar);
        HarnessTimingTests.contribute(registrar);
        HarnessIsolationTests.contribute(registrar);
    }
}
