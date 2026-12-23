package at.koopro.wizardsandbeasts.client.gui.config;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.jspecify.annotations.NullMarked;

/**
 * The chapters of the settings screen, and what the number behind each setting counts.
 *
 * <p>The config spec is one flat list of keys, so the order a reader meets them in is written down here.
 * {@code SettingsChapterTest} holds the two together: a key that is in the spec and in no chapter fails there, as does
 * one without a name and a line of its own in the lang file.
 */
@NullMarked
enum SettingsChapter {
    SPELLS(new Entry("spellDamageMultiplier", Unit.TIMES),
            new Entry("spellCooldownMultiplier", Unit.TIMES),
            new Entry("spellRangeMultiplier", Unit.TIMES),
            new Entry("allowUnforgivableCurses", Unit.NONE),
            new Entry("spellBlockDamage", Unit.NONE),
            new Entry("enforceSpellRequirements", Unit.NONE),
            new Entry("spellPowerSoftCapKnee", Unit.TIMES),
            new Entry("spellPowerMaxMultiplier", Unit.TIMES),
            new Entry("spellPowerMinMultiplier", Unit.TIMES),
            new Entry("spellCooldownMinMultiplier", Unit.TIMES),
            new Entry("spellCooldownMaxMultiplier", Unit.TIMES),
            new Entry("skillRespecCostKnuts", Unit.COINS),
            new Entry("skillUnlearnCostKnutsPerPoint", Unit.COINS)),
    WANDS(new Entry("enableWandAllegiance", Unit.NONE),
            new Entry("wandAffinityStrength", Unit.TIMES),
            new Entry("wandBondGrowthMultiplier", Unit.TIMES),
            new Entry("wandNeglectLossMultiplier", Unit.TIMES),
            new Entry("wandDefeatsToWin", Unit.NONE),
            new Entry("wandForeignBackfire", Unit.NONE),
            new Entry("ollivanderWandPriceKnuts", Unit.COINS),
            new Entry("wandCarePriceKnuts", Unit.COINS)),
    POTIONS(new Entry("brewingEnabled", Unit.NONE),
            new Entry("brewSpeedMultiplier", Unit.TIMES),
            new Entry("brewFailureMultiplier", Unit.TIMES),
            new Entry("brewRequireHeatSource", Unit.NONE),
            new Entry("butterbeerGulpNausea", Unit.NONE)),
    CREATURES(new Entry("creatureNaturalSpawns", Unit.NONE),
            new Entry("companionProtection", Unit.NONE),
            new Entry("explorationFeeScalePercent", Unit.PERCENT),
            new Entry("showPlaceholderSpawnEggs", Unit.NONE)),
    BROOMS(new Entry("broomSpeedMultiplier", Unit.TIMES),
            new Entry("broomServerSpeedScale", Unit.TIMES),
            new Entry("broomSpeedGuard", Unit.NONE),
            new Entry("broomGentleLanding", Unit.NONE),
            new Entry("broomFovEffect", Unit.SHARE),
            new Entry("broomSpeedParticles", Unit.NONE),
            new Entry("broomWindVolume", Unit.SHARE)),
    FLOO(new Entry("flooMisfireChancePercent", Unit.PERCENT),
            new Entry("flooFuzzyMatch", Unit.NONE),
            new Entry("flooSpeakTypoTolerance", Unit.NONE),
            new Entry("flooDepartureWindupTicks", Unit.TICKS),
            new Entry("flooTravelCooldownTicks", Unit.TICKS),
            new Entry("flooLitTimeoutTicks", Unit.TICKS),
            new Entry("flooTicksPerCharge", Unit.TICKS),
            new Entry("flooRegistrationFeeKnuts", Unit.COINS)),
    MONEY(new Entry("marketPriceScalePercent", Unit.PERCENT),
            new Entry("marketRecoveryScalePercent", Unit.PERCENT),
            new Entry("dragotGalleonRate", Unit.GALLEONS),
            new Entry("ministryUnlicensedSalesKnutsPerWeek", Unit.COINS),
            new Entry("illicitDetectionScalePercent", Unit.PERCENT)),
    MINISTRY(new Entry("ministryFineScalePercent", Unit.PERCENT),
            new Entry("ministryNotorietyDecayPerSecond", Unit.NONE),
            new Entry("ministryAppealWindowDays", Unit.DAYS),
            new Entry("ministryAppealFeeKnuts", Unit.COINS),
            new Entry("ministryLicenceFeeKnuts", Unit.COINS),
            new Entry("licenceEndorsementFeeKnuts", Unit.COINS),
            new Entry("ministryLicenceTermDays", Unit.DAYS),
            new Entry("ministryPlayerAurors", Unit.NONE),
            new Entry("ministryNpcCases", Unit.NONE),
            new Entry("azkabanSentenceMinutes", Unit.NONE),
            new Entry("ministryBribery", Unit.NONE),
            new Entry("ministryDaysPerYear", Unit.DAYS),
            new Entry("ministryNewCharacterAge", Unit.NONE),
            new Entry("standingAxisBound", Unit.NONE),
            new Entry("standingLeanThresholdPercent", Unit.PERCENT),
            new Entry("standingStrongThresholdPercent", Unit.PERCENT),
            new Entry("standingMinistryRankCredit", Unit.NONE)),
    HERITAGE(new Entry("werewolfEnableForcedTransform", Unit.NONE),
            new Entry("werewolfBiteInfects", Unit.NONE),
            new Entry("werewolfLossOfControl", Unit.NONE),
            new Entry("werewolfPackBetrayal", Unit.NONE),
            new Entry("werewolfDropUnsafeEquipment", Unit.NONE),
            new Entry("werewolfEquipmentWhitelist", Unit.NONE),
            new Entry("werewolfExposureThreshold", Unit.NONE),
            new Entry("werewolfExposureGain", Unit.NONE),
            new Entry("werewolfExposureDecay", Unit.NONE),
            new Entry("werewolfWolfsbaneDurationTicks", Unit.TICKS),
            new Entry("werewolfWolfsbaneAmplifierExtendsDuration", Unit.NONE),
            new Entry("werewolfWolfsbaneCourseDays", Unit.DAYS),
            new Entry("werewolfPostTransformDebuffTicks", Unit.TICKS),
            new Entry("werewolfAggroRadius", Unit.BLOCKS),
            new Entry("werewolfChargeSpeed", Unit.NONE),
            new Entry("werewolfBiteCooldownTicks", Unit.TICKS),
            new Entry("werewolfDriftCorrectionBlocks", Unit.BLOCKS),
            new Entry("werewolfHealthBonus", Unit.HEARTS),
            new Entry("werewolfSpeedBonus", Unit.NONE),
            new Entry("werewolfArmorBonus", Unit.NONE),
            new Entry("werewolfAttackDamageBonus", Unit.HEARTS),
            new Entry("werewolfKnockbackResistanceBonus", Unit.SHARE),
            new Entry("vampireBloodAllowFeedingOnPlayers", Unit.NONE),
            new Entry("vampireBloodMaxBlood", Unit.NONE),
            new Entry("vampireBloodDrainPerSecond", Unit.NONE),
            new Entry("vampireBloodRespawnPercent", Unit.PERCENT),
            new Entry("vampireBloodSatedFloorPercent", Unit.PERCENT),
            new Entry("vampireBloodThirstyFloorPercent", Unit.PERCENT),
            new Entry("vampireBloodParchedFloorPercent", Unit.PERCENT),
            new Entry("vampireBloodStarvationDamageFloor", Unit.NONE),
            new Entry("vampireBloodStarvationDamage", Unit.HEARTS),
            new Entry("vampireBloodFeedPerMaxHealth", Unit.NONE),
            new Entry("vampireBloodFeedMin", Unit.NONE),
            new Entry("vampireBloodFeedMax", Unit.NONE),
            new Entry("vampireBloodHostileFeedMultiplier", Unit.TIMES),
            new Entry("vampireBloodFeedDamage", Unit.HEARTS),
            new Entry("vampireBloodFeedCooldownTicks", Unit.TICKS),
            new Entry("vampireBloodDrainedImmunityTicks", Unit.TICKS),
            new Entry("vampireBloodRushTicks", Unit.TICKS)),
    LOOKS(new Entry("showSpellHudOverlay", Unit.NONE),
            new Entry("showSpellPowerInTooltip", Unit.NONE),
            new Entry("reduceScreenEffects", Unit.NONE),
            new Entry("vfxQuality", Unit.NONE),
            new Entry("wandEffects", Unit.NONE),
            new Entry("legendaryGroundShimmer", Unit.NONE),
            new Entry("atmosphere", Unit.NONE),
            new Entry("atmosphereFog", Unit.NONE),
            new Entry("ambientMagicDensity", Unit.TIMES),
            new Entry("ambientSoundVolume", Unit.SHARE),
            new Entry("enableCloakSelfViewRestrictions", Unit.NONE),
            new Entry("cloakSelfViewRestrictionsDeathlyOnly", Unit.NONE)),
    DUMMY(new Entry("dummyDamageNumbers", Unit.NONE),
            new Entry("dummyShowHearts", Unit.NONE),
            new Entry("dummyDpsMode", Unit.NONE),
            new Entry("dummyBoutTimeoutTicks", Unit.TICKS),
            new Entry("dummyHealth", Unit.HEARTS),
            new Entry("dummyBossHealth", Unit.HEARTS),
            new Entry("dummyArmor", Unit.NONE),
            new Entry("dummyProtectEquipment", Unit.NONE),
            new Entry("dummyXpPerDamage", Unit.NONE),
            new Entry("dummyScarecrow", Unit.NONE),
            new Entry("dummyScareRadius", Unit.BLOCKS),
            new Entry("dummyDecoy", Unit.NONE)),
    SPEED(new Entry("perfProfile", Unit.NONE),
            new Entry("beamTargetScanIntervalTicks", Unit.TICKS),
            new Entry("beamChannelEffectIntervalTicks", Unit.TICKS)),
    TESTING(new Entry("enableDebugTools", Unit.NONE),
            new Entry("debugLogSpellGateReasons", Unit.NONE),
            new Entry("debugLogCloakVisibility", Unit.NONE));

    /** What a number counts, which decides how it is written beside its control. */
    enum Unit { NONE, TIMES, PERCENT, SHARE, TICKS, DAYS, BLOCKS, HEARTS, COINS, GALLEONS }

    record Entry(String key, Unit unit) {}

    /**
     * Keys this screen never shows. Who is an administrator is a security list, and the {@code moduleDefaults} keys only
     * seed a new world: a dial here would do nothing in any world that exists. Both belong to {@code /wandb admin}.
     */
    private static final Set<String> KEPT_OUT = Set.of("adminUuids");
    private static final String KEPT_OUT_PREFIX = "moduleDefaults";

    private final List<Entry> entries;

    SettingsChapter(Entry... entries) {
        this.entries = List.of(entries);
    }

    List<Entry> entries() {
        return entries;
    }

    /** Lang key of the chapter's name. */
    String nameKey() {
        return "gui.wizards_and_beasts.config.chapter." + name().toLowerCase(Locale.ROOT);
    }

    /** These are read by the player's own game and count on any server. */
    boolean ownGame() {
        return this == LOOKS;
    }

    static boolean keptOut(String key) {
        return KEPT_OUT.contains(key) || key.startsWith(KEPT_OUT_PREFIX);
    }
}
