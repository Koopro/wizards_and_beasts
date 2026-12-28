package at.koopro.wizardsandbeasts;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    private static final ModConfigSpec.BooleanValue ENFORCE_SPELL_REQUIREMENTS = BUILDER
            .comment(
                    "If true, the server rejects spell casts whose SpellRequirement (prerequisite spell + minimum",
                    "proficiency) is not met by the caster. Sandbox-friendly default is false; enable for a",
                    "school-sim style progression where prerequisites are mandatory.")
            .define("enforceSpellRequirements", false);
    private static final ModConfigSpec.BooleanValue DEBUG_LOG_SPELL_GATE_REASONS = BUILDER
            .comment("If true, logs server-side reasons when spell casts are rejected.")
            .define("debugLogSpellGateReasons", false);
    private static final ModConfigSpec.BooleanValue ENABLE_DEBUG_TOOLS = BUILDER
            .comment("If true, enables client debug overlays and debug keybindings.")
            .define("enableDebugTools", false);

    // Groups share the builder so existing TOML keys stay flat and in their original order.
    private static final EconomyConfig ECONOMY = new EconomyConfig(BUILDER);
    private static final MinistryConfig MINISTRY = new MinistryConfig(BUILDER);
    private static final ModConfigSpec.BooleanValue DEBUG_LOG_CLOAK_VISIBILITY = BUILDER
            .comment("If true, logs cloak visibility/equipment masking behavior on the server.")
            .define("debugLogCloakVisibility", false);
    private static final ModConfigSpec.BooleanValue ENABLE_CLOAK_SELF_VIEW_RESTRICTIONS = BUILDER
            .comment("If true, cloak wearer is forced to first-person and container screens are closed.")
            .define("enableCloakSelfViewRestrictions", false);
    private static final ModConfigSpec.BooleanValue CLOAK_SELF_VIEW_RESTRICTIONS_DEATHLY_ONLY = BUILDER
            .comment("If true, self-view restrictions apply only to Deathly Hallow cloak.")
            .define("cloakSelfViewRestrictionsDeathlyOnly", true);
    private static final ModConfigSpec.EnumValue<PerfProfile> PERF_PROFILE = BUILDER
            .comment("Server safety preset for high-frequency systems: beam scans/effects and sync cadence.")
            .defineEnum("perfProfile", PerfProfile.MEDIUM);
    private static final ModConfigSpec.IntValue BEAM_TARGET_SCAN_INTERVAL_TICKS = BUILDER
            .comment("Ticks between held-beam target scans. Higher = less CPU, slower retargeting.")
            .defineInRange("beamTargetScanIntervalTicks", 2, 1, 20);
    private static final ModConfigSpec.IntValue BEAM_CHANNEL_EFFECT_INTERVAL_TICKS = BUILDER
            .comment("Ticks between held-beam effect applications. Higher = less CPU, lower DPS cadence.")
            .defineInRange("beamChannelEffectIntervalTicks", 5, 1, 20);
    private static final ModConfigSpec.DoubleValue DRAGOT_GALLEON_RATE = BUILDER
            .comment("Galleons a single Dragot is worth at Gringotts, before the 5% fee and the +/-3%",
                    "spread. The rate a teller actually quotes moves within that spread and is pinned",
                    "per player for 20 seconds; see DragotRates. Server-side: the rate belongs to the",
                    "world's economy, not to any one coin.")
            .defineInRange("dragotGalleonRate", 0.8, 0.01, 100.0);
    private static final ModConfigSpec.BooleanValue BUTTERBEER_GULP_NAUSEA = BUILDER
            .comment("If true, downing a second Butterbeer within 30 seconds gives brief Nausea.",
                    "Off by default: Butterbeer barely affects humans in the books, and a drink that",
                    "debuffs a child's character is not something a family server should get by",
                    "accident. The anti-spam rule works without this either way.")
            .define("butterbeerGulpNausea", false);
    private static final WandConfig WANDS = new WandConfig(BUILDER);
    private static final ModConfigSpec.BooleanValue SHOW_SPELL_HUD_OVERLAY = BUILDER
            .comment("If true, the spell diamond HUD overlay is drawn.")
            .define("showSpellHudOverlay", true);
    private static final ModConfigSpec.BooleanValue REDUCE_SCREEN_EFFECTS = BUILDER
            .comment("If true, fullscreen effect overlays (mob-effect vignettes, Crucio, form transition,",
                    "Floo transit spin) are suppressed. Accessibility option; gameplay is unaffected.")
            .define("reduceScreenEffects", false);
    private static final SpellConfig SPELLS = new SpellConfig(BUILDER);
    // ── Brewing: server-wide rules the cauldron already has a single decision point for ──
    private static final ModConfigSpec.BooleanValue BREWING_ENABLED = BUILDER
            .comment("If false, no cauldron starts a new brew. Brews already on the heat finish, and bottles",
                    "already made can still be drunk.")
            .define("brewingEnabled", true);
    private static final ModConfigSpec.DoubleValue BREW_SPEED_MULTIPLIER = BUILDER
            .comment("Divides every simmer and maturing step of every recipe: 2.0 brews twice as fast.")
            .defineInRange("brewSpeedMultiplier", 1.0, 0.1, 10.0);
    private static final ModConfigSpec.DoubleValue BREW_FAILURE_MULTIPLIER = BUILDER
            .comment("Scales what a slip at the pot costs a bottle's quality: 0 forgives every slip that did not",
                    "ruin the brew, 2 doubles the cost. Ruinous mistakes still ruin.")
            .defineInRange("brewFailureMultiplier", 1.0, 0.0, 3.0);
    private static final ModConfigSpec.BooleanValue BREW_REQUIRE_HEAT_SOURCE = BUILDER
            .comment("If true (as shipped), a cauldron needs a heat source under it to start and keep brewing,",
                    "and spoils when left cold. False lets any cauldron brew without one.")
            .define("brewRequireHeatSource", true);
    private static final ModConfigSpec.BooleanValue SHOW_SPELL_POWER_IN_TOOLTIP = BUILDER
            .comment("If true, spell tooltips show the caster's effective damage multiplier and where it",
                    "comes from. The number is computed by the same class the server casts with, so it",
                    "cannot drift from what a cast actually does.")
            .define("showSpellPowerInTooltip", true);
    private static final ModConfigSpec.EnumValue<at.koopro.wizardsandbeasts.creature.companion.CompanionRules.Protection> COMPANION_PROTECTION = BUILDER
            .comment("Who may hurt another player's bonded companion.",
                    "  OWNER_ONLY - only its owner, and players the owner has marked hostile (default).",
                    "  PVP_FLAG   - strangers too, whenever the server allows PvP. Trusted friends never.")
            .defineEnum("companionProtection", at.koopro.wizardsandbeasts.creature.companion.CompanionRules.Protection.OWNER_ONLY);
    private static final ModConfigSpec.EnumValue<CreatureSpawns> CREATURE_NATURAL_SPAWNS = BUILDER
            .comment("Which wizarding creatures may spawn naturally.",
                    "  ALPHA_ONLY - only the creatures on the finished alpha roster, plus the ones the mod's",
                    "               own progression needs (the Unicorn, sole wild source of unicorn hair).",
                    "               This is the default: the rest of the roster still wears placeholder rigs.",
                    "  ALL        - every creature with a spawn placement, placeholder rigs included.",
                    "  NONE       - no wizarding creature spawns; summon them with a spawn egg or",
                    "               /wandb beast creature summon.",
                    "Registration and the Bestiary are unaffected either way.")
            .defineEnum("creatureNaturalSpawns", CreatureSpawns.ALPHA_ONLY);
    // ── Broom flight ────────────────────────────────────────────────────────────────────────
    // Speed is the one broom value a server may genuinely want to retune without editing eight
    // datapack files, so it gets a multiplier rather than an override: it scales whatever each
    // definition authored, and the relative ranking of the eight brooms survives the change.
    private static final ModConfigSpec.DoubleValue BROOM_SPEED_MULTIPLIER = BUILDER
            .comment("Scales every broom's authored maxSpeed. 1.0 flies them exactly as their",
                    "definition specifies. Applied on top of the datapack value, so the ranking",
                    "between brooms is preserved at any setting.")
            .defineInRange("broomSpeedMultiplier", 1.0D, 0.25D, 2.0D);
    private static final ModConfigSpec.DoubleValue BROOM_SERVER_SPEED_SCALE = BUILDER
            .comment("Server rule: scales every broom's top speed for everyone, in the definitions the server",
                    "sends. Unlike broomSpeedMultiplier (each player's own game), this one a client cannot change.")
            .defineInRange("broomServerSpeedScale", 1.0D, 0.25D, 2.0D);
    private static final ModConfigSpec.BooleanValue BROOM_SPEED_GUARD = BUILDER
            .comment("Server rule: set down a rider whose broom keeps travelling faster than the server's",
                    "definition allows (flight is simulated on the rider's client; this is the server's check).")
            .define("broomSpeedGuard", true);
    private static final ModConfigSpec.BooleanValue BROOM_GENTLE_LANDING = BUILDER
            .comment("If true, setting a broom down at a controlled descent costs no durability and",
                    "deals no damage. Turn off for the older behaviour, where every touchdown was",
                    "scored as an impact.")
            .define("broomGentleLanding", true);
    private static final ModConfigSpec.DoubleValue BROOM_WIND_VOLUME = BUILDER
            .comment("Volume of the speed-scaled flight wind, 0.0 to silence it. Client-side.")
            .defineInRange("broomWindVolume", 0.6D, 0.0D, 1.0D);
    private static final ModConfigSpec.DoubleValue AMBIENT_MAGIC_DENSITY = BUILDER
            .comment("How much quiet magic the world shows around you: fireflies over grass and flowers on clear",
                    "nights. 1.0 is the designed amount, 0.0 turns it off. Client-side and purely cosmetic.")
            .defineInRange("ambientMagicDensity", 1.0D, 0.0D, 2.0D);
    private static final ModConfigSpec.EnumValue<Atmosphere> ATMOSPHERE = BUILDER
            .comment("How much a place shows its own air: dust in a library's light, mist and magic dust in an old",
                    "forest at night, and so on. OFF, SUBTLE (about half) or FULL (the designed amount). The vanilla",
                    "Particles option still applies on top. Client-side and purely cosmetic.")
            .defineEnum("atmosphere", Atmosphere.FULL);
    private static final ModConfigSpec.BooleanValue ATMOSPHERE_FOG = BUILDER
            .comment("If true, a place may tint and draw in the fog a little (an old forest at night, a dark place).",
                    "Client-side and purely cosmetic.")
            .define("atmosphereFog", true);
    private static final ModConfigSpec.DoubleValue AMBIENT_SOUND_VOLUME = BUILDER
            .comment("Volume of the quiet sounds a place makes (pages turning, a forest's whisper, a room's hum),",
                    "on top of the vanilla Ambient/Environment slider. 0.0 silences them. Client-side.")
            .defineInRange("ambientSoundVolume", 1.0D, 0.0D, 1.0D);
    private static final ModConfigSpec.EnumValue<WandEffects> WAND_EFFECTS = BUILDER
            .comment("How much a wand at rest shows its core: OFF, SUBTLE (a mote of the core's light now and then,",
                    "a glint on gilt fittings) or FULL (about three times as often). Client-side and purely cosmetic;",
                    "the light drawn on the wand itself and the spell's own gathering while casting are unaffected.")
            .defineEnum("wandEffects", WandEffects.SUBTLE);
    private static final ModConfigSpec.EnumValue<VfxQuality> VFX_QUALITY = BUILDER
            .comment("How much spell effects draw on this client: LOW (fewer motes, one glow shell on beams, no",
                    "sparks), MEDIUM (the designed look) or HIGH (denser motes and bursts). Effects further than",
                    "16 blocks thin out on every setting, and the vanilla Particles option still applies on top.",
                    "Client-side and purely cosmetic: what a spell does never changes.")
            .defineEnum("vfxQuality", VfxQuality.MEDIUM);
    private static final ModConfigSpec.BooleanValue LEGENDARY_GROUND_SHIMMER = BUILDER
            .comment("If true, a legendary item lying on the ground (a Hallow, a founder's relic, a gilt wand) catches",
                    "the light now and then, so it is not lost in the grass. Client-side and purely cosmetic.")
            .define("legendaryGroundShimmer", true);
    private static final ModConfigSpec.DoubleValue BROOM_FOV_EFFECT = BUILDER
            .comment("How much the field of view widens at full broom speed, as a fraction.",
                    "0.0 disables it entirely — motion-sickness sufferers should set this to 0.",
                    "Client-side and purely cosmetic; it changes nothing the server sees.")
            .defineInRange("broomFovEffect", 0.12D, 0.0D, 0.5D);
    private static final ModConfigSpec.BooleanValue BROOM_SPEED_PARTICLES = BUILDER
            .comment("If true, faint slipstream particles trail a broom at speed. Client-side.")
            .define("broomSpeedParticles", true);

    private static final FlooConfig FLOO = new FlooConfig(BUILDER);

    private static final ModConfigSpec.BooleanValue SHOW_PLACEHOLDER_SPAWN_EGGS = BUILDER
            .comment("If true, the creative tab lists spawn eggs for creatures still on a placeholder rig.",
                    "Off by default so the tab shows the alpha roster; /wandb beast creature summon reaches",
                    "every creature regardless of this setting.")
            .define("showPlaceholderSpawnEggs", false);

    private static final DummyConfig DUMMY = new DummyConfig(BUILDER);

    /**
     * Accounts permitted to use the mod's administrative commands and the module admin surface.
     *
     * <p>Ships with the authors' personal and dev accounts. Because a populated list is a closed
     * allow-list, on any other server these are the only accounts that may administer the mod until an
     * operator edits this from the console. Replace them with your own, or clear the list to fall back to
     * ordinary operator permission.
     *
     * <p>The third entry is the offline-mode UUID of the {@code Dev} player the Gradle {@code runClient}
     * task logs in as, so the mod's own admin commands work in the development workspace without editing
     * config after every wipe of {@code run/}. It is derived, not secret — {@code UUID.nameUUIDFromBytes(
     * "OfflinePlayer:Dev")} — and can never match an authenticated account, since Mojang only issues
     * version-4 UUIDs and this is version 3.
     */
    private static final List<String> DEFAULT_ADMIN_UUIDS = List.of(
            "d3c9ca09-8f15-4e59-96dd-1c0fab339fcd",
            "c9e6dcee-95f6-4d14-a980-5008ff72676e",
            "380df991-f603-344c-a090-369bad2a924a");

    private static final ModConfigSpec.ConfigValue<List<? extends String>> ADMIN_UUIDS = BUILDER
            .comment("Player UUIDs permitted to use this mod's admin commands and change module state.",
                    "Ships with the mod authors' UUIDs plus the offline 'Dev' account used by the",
                    "development workspace. Replace them with your own, or clear the list to",
                    "fall back to ordinary operator permission.",
                    "When ANY valid UUID is listed this is a closed allow-list: operators not on it are",
                    "refused. The server console and command blocks always qualify, so a bad entry here",
                    "can always be corrected from the console.")
            // defineListAllowEmpty because the comment above tells the operator to clear this list, and
            // plain defineList pins the spec to ListValueSpec.NON_EMPTY — an operator who followed that
            // instruction would have hit a config that rewrote itself once a second forever rather than
            // one that fell back to operator permission. Same defect as werewolfEquipmentWhitelist.
            .defineListAllowEmpty("adminUuids", DEFAULT_ADMIN_UUIDS, () -> "",
                    entry -> entry instanceof String);

    /** Configured admin UUIDs; empty before the config has loaded, which reads as "unconfigured". */
    public static List<? extends String> adminUuids() {
        try {
            return ADMIN_UUIDS.get();
        } catch (IllegalStateException ex) {
            return List.of();
        }
    }

    static {
        // Forced lycanthropy: the moon, the loss of control, Wolfsbane and the wolf's body.
        // Declared flat rather than in a section so the keys reach the in-game config screen; see
        // WerewolfConfig's class javadoc.
        at.koopro.wizardsandbeasts.heritage.werewolf.WerewolfConfig.define(BUILDER);
        // The blood economy: the pool, the drain, the thirst bands and what a bite is worth. Flat for
        // the same reason as the werewolf block above.
        at.koopro.wizardsandbeasts.heritage.vampire.VampireBloodConfig.define(BUILDER);
        // Seed state per module, consulted only when a world is first created.
        at.koopro.wizardsandbeasts.module.ModuleConfig.define(BUILDER);
    }

    public static final ModConfigSpec SPEC = BUILDER.build();

    public static boolean enforceSpellRequirements;
    public static boolean debugLogSpellGateReasons;
    public static boolean enableDebugTools;
    public static int skillRespecCostKnuts = 493;
    public static int skillUnlearnCostKnutsPerPoint = 29;
    public static int ollivanderWandPriceKnuts = 3451;
    public static int wandCarePriceKnuts = 986;
    public static int licenceEndorsementFeeKnuts = 986;
    /**
     * Seeded with the shipped default rather than left at 0: an uninitialised scale reads as "fines are
     * switched off", so a fine assessed before the config load event would silently cost nothing.
     */
    public static int ministryFineScalePercent = 100;
    /** Seeded with the shipped defaults: a 0 before the config loads would make every trade free or refused. */
    public static int marketPriceScalePercent = 100;
    public static int marketRecoveryScalePercent = 100;
    public static int illicitDetectionScalePercent = 100;
    public static int explorationFeeScalePercent = 100;
    public static int ministryDaysPerYear = 8;
    public static int ministryNewCharacterAge = 0;
    public static double ministryNotorietyDecayPerSecond = 0.05;
    public static int ministryAppealWindowDays = 3;
    public static int ministryAppealFeeKnuts = 2465;
    public static int ministryLicenceFeeKnuts = 986;
    public static int ministryLicenceTermDays = 0;
    public static boolean ministryPlayerAurors = true;
    public static boolean ministryNpcCases = true;
    public static int azkabanSentenceMinutes = 20;
    public static boolean ministryBribery = true;
    /**
     * Seeded with the shipped defaults for the same reason the fine scale is: standing is read from the
     * character sheet and from the skill-gate path, and a bound of 0 before the config load event would
     * band every wizard as neutral and silently open every gate keyed to a strong band.
     */
    public static int standingAxisBound = 100;
    public static int standingLeanThresholdPercent = 25;
    public static int standingStrongThresholdPercent = 60;
    public static int standingMinistryRankCredit = 20;
    public static boolean debugLogCloakVisibility;
    public static boolean enableCloakSelfViewRestrictions;
    public static boolean cloakSelfViewRestrictionsDeathlyOnly;
    public static PerfProfile perfProfile;
    public static int beamTargetScanIntervalTicks;
    public static int beamChannelEffectIntervalTicks;
    public static boolean enableWandAllegiance;
    public static float wandAffinityStrength = 1.0f;
    public static float wandBondGrowthMultiplier = 1.0f;
    public static int wandDefeatsToWin = 1;
    public static float wandNeglectLossMultiplier = 1.0f;
    public static boolean wandForeignBackfire = true;
    public static double dragotGalleonRate = 0.8;
    public static boolean butterbeerGulpNausea = false;
    public static boolean showSpellHudOverlay;
    public static boolean reduceScreenEffects;
    /** Seeded with the shipped default so a spawn check before config load still answers sanely. */
    public static CreatureSpawns creatureNaturalSpawns = CreatureSpawns.ALPHA_ONLY;
    public static at.koopro.wizardsandbeasts.creature.companion.CompanionRules.Protection companionProtection =
            at.koopro.wizardsandbeasts.creature.companion.CompanionRules.Protection.OWNER_ONLY;
    public static boolean showPlaceholderSpawnEggs;
    public static DummyNumberMode dummyDamageNumbers = DummyNumberMode.SELF;
    public static boolean dummyShowHearts = false;
    public static DummyDpsMode dummyDpsMode = DummyDpsMode.DYNAMIC;
    public static int dummyBoutTimeoutTicks = 60;
    public static int dummyHealth = 200;
    public static int dummyBossHealth = 1000;
    public static int dummyArmor = 0;
    public static boolean dummyProtectEquipment = true;
    public static double dummyXpPerDamage = 0.0;
    public static boolean dummyScarecrow = true;
    public static int dummyScareRadius = 12;
    public static boolean dummyDecoy = false;
    public static float broomSpeedMultiplier = 1.0f;
    public static float broomServerSpeedScale = 1.0f;
    public static boolean broomSpeedGuard = true;
    public static boolean broomGentleLanding = true;
    public static float broomWindVolume = 0.6f;
    public static float broomFovEffect = 0.12f;
    public static float ambientMagicDensity = 1.0f;
    public static WandEffects wandEffects = WandEffects.SUBTLE;
    public static Atmosphere atmosphere = Atmosphere.FULL;
    public static boolean atmosphereFog = true;
    public static float ambientSoundVolume = 1.0f;
    public static boolean legendaryGroundShimmer = true;
    public static VfxQuality vfxQuality = VfxQuality.MEDIUM;
    public static boolean broomSpeedParticles = true;
    public static float spellPowerSoftCapKnee = 1.5f;
    public static float spellPowerMaxMultiplier = 3.0f;
    public static float spellPowerMinMultiplier = 0.25f;
    public static float spellCooldownMinMultiplier = 0.25f;
    public static float spellCooldownMaxMultiplier = 2.0f;
    public static boolean showSpellPowerInTooltip = true;
    public static float spellDamageMultiplier = 1.0f;
    public static float spellCooldownMultiplier = 1.0f;
    public static float spellRangeMultiplier = 1.0f;
    public static boolean allowUnforgivableCurses = true;
    public static boolean spellBlockDamage = true;
    public static boolean brewingEnabled = true;
    public static float brewSpeedMultiplier = 1.0f;
    public static float brewFailureMultiplier = 1.0f;
    public static boolean brewRequireHeatSource = true;
    /**
     * Floo timings and risk, all seeded with their shipped defaults.
     *
     * <p>Seeded rather than left at zero for the reason the fine scale and the standing bounds are: a
     * hearth can be lit, and a hop can be asked for, before {@link #onLoad} has ever run on a client
     * joining a world. A zero timeout would put every hearth out on the tick it was lit, and a zero
     * charge count would make a pinch of powder buy nothing.
     */
    public static int flooLitTimeoutTicks = 1800;
    public static int flooDepartureWindupTicks = 40;
    public static int flooMisfireChancePercent = 10;
    public static int flooSpeakTypoTolerance = 2;
    public static int flooTicksPerCharge = 1200;
    public static int flooTravelCooldownTicks = 60;
    public static boolean flooFuzzyMatch = true;
    public static int flooRegistrationFeeKnuts = 493;

    /** Who a dummy's floating damage numbers are drawn for. */
    public enum DummyNumberMode {
        NONE,
        SELF,
        ALL
    }

    /** How a dummy reports damage per second. */
    public enum DummyDpsMode {
        DYNAMIC,
        ON_RESET,
        OFF
    }

    /** How much a wand at rest shows its core ({@code WandIdleEffects}). */
    /** How much of a place's atmosphere ({@code client/atmosphere}) is drawn: a multiplier on every emitter. */
    public enum Atmosphere {
        OFF(0f), SUBTLE(0.5f), FULL(1f);

        public final float scale;

        Atmosphere(float scale) {
            this.scale = scale;
        }
    }

    public enum WandEffects {
        OFF,
        SUBTLE,
        FULL
    }

    /** How much spell VFX this client draws ({@code client.vfx.VfxBudget}). */
    public enum VfxQuality {
        LOW,
        MEDIUM,
        HIGH
    }

    public enum PerfProfile {
        LOW,
        MEDIUM,
        HIGH
    }

    /** How much of the creature roster is allowed to spawn on its own. See the config comment. */
    public enum CreatureSpawns {
        NONE,
        ALPHA_ONLY,
        ALL
    }

    @SubscribeEvent
    static void onLoad(final ModConfigEvent event) {
        enforceSpellRequirements = ENFORCE_SPELL_REQUIREMENTS.get();
        debugLogSpellGateReasons = DEBUG_LOG_SPELL_GATE_REASONS.get();
        enableDebugTools = ENABLE_DEBUG_TOOLS.get();
        ECONOMY.refresh();
        MINISTRY.refresh();
        debugLogCloakVisibility = DEBUG_LOG_CLOAK_VISIBILITY.get();
        enableCloakSelfViewRestrictions = ENABLE_CLOAK_SELF_VIEW_RESTRICTIONS.get();
        cloakSelfViewRestrictionsDeathlyOnly = CLOAK_SELF_VIEW_RESTRICTIONS_DEATHLY_ONLY.get();
        perfProfile = PERF_PROFILE.get();
        beamTargetScanIntervalTicks = BEAM_TARGET_SCAN_INTERVAL_TICKS.get();
        beamChannelEffectIntervalTicks = BEAM_CHANNEL_EFFECT_INTERVAL_TICKS.get();
        WANDS.refresh();
        // The stat resolver and allegiance rules read WandGlobals, never Config: that is also where a remote
        // server's values arrive, so tooltips on a client show the server's numbers.
        at.koopro.wizardsandbeasts.wand.rules.WandRulesService.onGlobalsChanged(
                new at.koopro.wizardsandbeasts.wand.rules.WandGlobals.Values(wandAffinityStrength,
                        wandBondGrowthMultiplier, wandDefeatsToWin, wandNeglectLossMultiplier, wandForeignBackfire));
        dragotGalleonRate = DRAGOT_GALLEON_RATE.get();
        butterbeerGulpNausea = BUTTERBEER_GULP_NAUSEA.get();
        showSpellHudOverlay = SHOW_SPELL_HUD_OVERLAY.get();
        reduceScreenEffects = REDUCE_SCREEN_EFFECTS.get();
        creatureNaturalSpawns = CREATURE_NATURAL_SPAWNS.get();
        companionProtection = COMPANION_PROTECTION.get();
        showPlaceholderSpawnEggs = SHOW_PLACEHOLDER_SPAWN_EGGS.get();
        DUMMY.refresh();
        broomSpeedMultiplier = BROOM_SPEED_MULTIPLIER.get().floatValue();
        float previousScale = broomServerSpeedScale;
        broomServerSpeedScale = BROOM_SERVER_SPEED_SCALE.get().floatValue();
        broomSpeedGuard = BROOM_SPEED_GUARD.get();
        if (previousScale != broomServerSpeedScale) {
            at.koopro.wizardsandbeasts.broom.rules.BroomRulesService.onSpeedScaleChanged();
        }
        broomGentleLanding = BROOM_GENTLE_LANDING.get();
        broomWindVolume = BROOM_WIND_VOLUME.get().floatValue();
        broomFovEffect = BROOM_FOV_EFFECT.get().floatValue();
        ambientMagicDensity = AMBIENT_MAGIC_DENSITY.get().floatValue();
        wandEffects = WAND_EFFECTS.get();
        atmosphere = ATMOSPHERE.get();
        atmosphereFog = ATMOSPHERE_FOG.get();
        ambientSoundVolume = AMBIENT_SOUND_VOLUME.get().floatValue();
        legendaryGroundShimmer = LEGENDARY_GROUND_SHIMMER.get();
        vfxQuality = VFX_QUALITY.get();
        broomSpeedParticles = BROOM_SPEED_PARTICLES.get();
        SPELLS.refreshBounds();
        showSpellPowerInTooltip = SHOW_SPELL_POWER_IN_TOOLTIP.get();
        FLOO.refresh();
        at.koopro.wizardsandbeasts.heritage.werewolf.WerewolfConfig.refresh();
        at.koopro.wizardsandbeasts.heritage.vampire.VampireBloodConfig.refresh();
        // Pushed rather than pulled: SpellPower must not depend on this class, so that the cast
        // formula stays unit-testable without a mod environment.
        at.koopro.wizardsandbeasts.spell.cast.SpellPower.applyBounds(
                spellPowerSoftCapKnee, spellPowerMaxMultiplier, spellPowerMinMultiplier,
                spellCooldownMinMultiplier, spellCooldownMaxMultiplier);
        SPELLS.refreshRules();
        brewingEnabled = BREWING_ENABLED.get();
        brewSpeedMultiplier = BREW_SPEED_MULTIPLIER.get().floatValue();
        brewFailureMultiplier = BREW_FAILURE_MULTIPLIER.get().floatValue();
        brewRequireHeatSource = BREW_REQUIRE_HEAT_SOURCE.get();
        // Pushed for the same reason: Spell reads SpellTuning, never Config, and SpellTuning is also what a
        // remote server's values arrive in. This publishes the local layer and tells connected clients.
        at.koopro.wizardsandbeasts.spell.tuning.SpellTuningService.onGlobalsChanged(
                new at.koopro.wizardsandbeasts.spell.tuning.SpellTuningSnapshot.Globals(
                        spellDamageMultiplier, spellCooldownMultiplier, spellRangeMultiplier,
                        allowUnforgivableCurses, spellBlockDamage));
    }
}
