package at.koopro.wizardsandbeasts.registry;

import at.koopro.wizardsandbeasts.brew.felix.FelixState;
import at.koopro.wizardsandbeasts.brew.veritaserum.VeritaserumState;
import at.koopro.wizardsandbeasts.disguise.DisguiseState;
import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.azkaban.attachment.AzkabanTrespasserData;
import at.koopro.wizardsandbeasts.azkaban.prison.PrisonerState;
import at.koopro.wizardsandbeasts.stats.PlayerStatsData;
import at.koopro.wizardsandbeasts.bloodpact.BloodPactRecord;
import at.koopro.wizardsandbeasts.entity.niffler.CarriedNifflerAttachment;
import at.koopro.wizardsandbeasts.event.wand.DisarmLogState;
import at.koopro.wizardsandbeasts.entity.niffler.HappinessAttachment;
import at.koopro.wizardsandbeasts.spell.imperio.ImperioControlState;
import at.koopro.wizardsandbeasts.ability.data.PlayerAbilityData;
import at.koopro.wizardsandbeasts.ability.data.PlayerAbilityProficiency;
import at.koopro.wizardsandbeasts.ability.select.AbilitySelectionState;
import at.koopro.wizardsandbeasts.apparition.PlayerApparitionPoints;
import at.koopro.wizardsandbeasts.ministry.data.PlayerMinistryRecord;
import at.koopro.wizardsandbeasts.bestiary.data.PlayerBestiaryData;
import at.koopro.wizardsandbeasts.education.exam.data.PlayerOWLData;
import at.koopro.wizardsandbeasts.heritage.data.PlayerProfessionData;
import at.koopro.wizardsandbeasts.memory.PlayerMemoryData;
import at.koopro.wizardsandbeasts.standing.MagicalStanding;
import at.koopro.wizardsandbeasts.skill.data.PlayerSkillData;
import at.koopro.wizardsandbeasts.skill.vocation.PlayerVocationData;
import at.koopro.wizardsandbeasts.spell.data.PlayerSpellData;
import at.koopro.wizardsandbeasts.heritage.data.PlayerHeritageData;
import at.koopro.wizardsandbeasts.heritage.vampire.VampireBloodData;
import at.koopro.wizardsandbeasts.currency.vault.PlayerVaultData;
import at.koopro.wizardsandbeasts.pose.PoseOverride;
import at.koopro.wizardsandbeasts.skill.PlayerSkillBonusData;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import com.mojang.serialization.Codec;

public class ModAttachments {

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, WizardsAndBeastsMod.MODID);

    /** Short-lived server-side water trace. Never saved, synced or copied on respawn. */
    public static final Supplier<AttachmentType<Long>> SOAKED_UNTIL =
            ATTACHMENTS.register("soaked_until", () -> AttachmentType.builder(() -> 0L).build());

    public static final Supplier<AttachmentType<PlayerSpellData>> SPELL_DATA =
            registerData("spell_data", PlayerSpellData::new);

    public static final Supplier<AttachmentType<PlayerVaultData>> VAULT_DATA =
            registerData("vault_data", PlayerVaultData::new);

    /** Registry id {@code type_data} is legacy; kept for world save compatibility — use {@code HERITAGE_DATA} in Java. */
    public static final Supplier<AttachmentType<PlayerHeritageData>> HERITAGE_DATA =
            registerData("type_data", PlayerHeritageData::new);

    /**
     * The body a player is in and whether they are changing ({@code form.state.FormState}), save v3.
     *
     * <p>Not {@code copyOnDeath}: a player respawns in the human body, and the source that owns a form puts them
     * back at its next trigger. A non-death clone (leaving the End) keeps it, as every serialised attachment does.
     */
    public static final Supplier<AttachmentType<at.koopro.wizardsandbeasts.form.state.FormState>> FORM_STATE =
            ATTACHMENTS.register("form_state", () -> AttachmentType
                    .builder(() -> at.koopro.wizardsandbeasts.form.state.FormState.HUMAN)
                    .serialize(at.koopro.wizardsandbeasts.form.state.FormState.CODEC.fieldOf("state"))
                    .build());

    public static final Supplier<AttachmentType<PlayerSkillData>> SKILL_DATA =
            registerData("skill_data", PlayerSkillData::new);

    /**
     * A blood-drinker's pool — see {@code heritage.vampire}. {@code copyOnDeath} through
     * {@link #registerData}: being killed does not make a vampire less thirsty, and a respawn that handed
     * back a full pool would make dying the cheapest way to feed. {@code VampireBloodEvents.onRespawn}
     * settles it to a fixed fraction instead.
     *
     * <p>Present on every player, not only on vampires. An attachment cannot be conditional, and a pool
     * nobody drains or draws costs three fields in a save file.
     */
    public static final Supplier<AttachmentType<VampireBloodData>> VAMPIRE_BLOOD =
            registerData("vampire_blood", VampireBloodData::new);

    /**
     * Game time until which a creature is empty of blood, keyed on the creature rather than the vampire.
     *
     * <p>On the target because that is what the rule is about: one cow cannot feed two vampires in a row
     * either. A map on the feeding player would have had to be keyed by target UUID, grown without bound,
     * and been wrong the moment a second player bit the same animal.
     *
     * <p>Not {@code copyOnDeath} — mobs do not respawn, and a drained window that survived a player's
     * death would be a window on a body that no longer exists.
     */
    public static final Supplier<AttachmentType<Long>> BLOOD_DRAINED_UNTIL =
            ATTACHMENTS.register("blood_drained_until", () -> AttachmentType.builder(() -> 0L)
                    .serialize(Codec.LONG.fieldOf("until"))
                    .build());

    /**
     * Spells landed on a magic-resistant hide in the current few seconds — see {@code MagicResistance}.
     *
     * <p>On the target because the rule is about the target: several wizards stunning one troll share one count.
     * Not serialized: a window five seconds long has nothing worth saving, and a creature reloaded mid-fight
     * simply starts a fresh one.
     */
    public static final Supplier<AttachmentType<at.koopro.wizardsandbeasts.spell.resistance.MagicResistanceRules.Strain>>
            MAGIC_STRAIN = ATTACHMENTS.register("magic_strain", () -> AttachmentType
                    .builder(() -> at.koopro.wizardsandbeasts.spell.resistance.MagicResistanceRules.Strain.NONE)
                    .build());

    /** Stuns and hexes that held a wizard lately, see {@code ControlFatigue}. Neither saved nor kept on death. */
    public static final Supplier<AttachmentType<at.koopro.wizardsandbeasts.spell.control.ControlFatigueRules.Fatigue>>
            CONTROL_FATIGUE = ATTACHMENTS.register("control_fatigue", () -> AttachmentType
                    .builder(() -> at.koopro.wizardsandbeasts.spell.control.ControlFatigueRules.Fatigue.NONE)
                    .build());

    /**
     * Where a Time-Turner remembers its wearer standing — see {@code TimeTurnerRules}. Not serialized and not
     * {@code copyOnDeath}: it may only reach back through hours it has actually spent with this wearer.
     */
    public static final Supplier<AttachmentType<at.koopro.wizardsandbeasts.artefact.timeturner.TimeTurnerTrail>>
            TIME_TURNER_TRAIL = ATTACHMENTS.register("time_turner_trail", () -> AttachmentType
                    .builder(at.koopro.wizardsandbeasts.artefact.timeturner.TimeTurnerTrail::new)
                    .build());

    /**
     * Game time until which the shades called by the Resurrection Stone walk with this player; 0 when none do.
     * Saved, so a relog does not dismiss them early; not {@code copyOnDeath}.
     */
    public static final Supplier<AttachmentType<Long>> SHADES_UNTIL =
            ATTACHMENTS.register("shades_until", () -> AttachmentType.builder(() -> 0L)
                    .serialize(Codec.LONG.fieldOf("until"))
                    .build());

    /**
     * Game time at which each magical deed may next move a player's standing — see {@code DeedService}. Saved and
     * {@code copyOnDeath}: held in memory only, a relog or a death reset every cooldown and let a player farm
     * standing by casting, logging out and casting again.
     */
    public static final Supplier<AttachmentType<java.util.Map<net.minecraft.resources.Identifier, Long>>> DEED_COOLDOWNS =
            ATTACHMENTS.register("deed_cooldowns", () -> AttachmentType
                    .<java.util.Map<net.minecraft.resources.Identifier, Long>>builder(() -> java.util.Map.of())
                    .serialize(Codec.unboundedMap(net.minecraft.resources.Identifier.CODEC, Codec.LONG).fieldOf("ready_at"))
                    .copyOnDeath()
                    .build());

    /**
     * Game time until which the Elixir of Life holds death off this player; 0 when it does not (never drunk, lapsed,
     * or already spent saving them). See {@code item.consumable.ElixirOfLife}.
     */
    public static final Supplier<AttachmentType<Long>> ELIXIR_UNTIL =
            ATTACHMENTS.register("elixir_until", () -> AttachmentType.builder(() -> 0L)
                    .serialize(Codec.LONG.fieldOf("until"))
                    .build());

    /** Game time at which this player may next drink from the Philosopher's Stone. Survives death. */
    public static final Supplier<AttachmentType<Long>> ELIXIR_NEXT_DRAUGHT =
            ATTACHMENTS.register("elixir_next_draught", () -> AttachmentType.builder(() -> 0L)
                    .serialize(Codec.LONG.fieldOf("at"))
                    .copyOnDeath()
                    .build());

    /**
     * The player's Hogwarts house id ({@code house.House}), empty until the Sorting Hat has sorted them. Survives
     * death, and is sent to every client that sees the player (NeoForge's default sync predicate): their own, for
     * the sheet and the Hat, and everyone else's, for the house colours a plain scarf takes on them.
     */
    public static final Supplier<AttachmentType<String>> HOUSE =
            ATTACHMENTS.register("house", () -> AttachmentType.builder(() -> "")
                    .serialize(Codec.STRING.fieldOf("house"))
                    .sync(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8)
                    .copyOnDeath()
                    .build());

    /** Committed Vocation slots — separate from SKILL_DATA; absent on existing players → both empty. */
    public static final Supplier<AttachmentType<PlayerVocationData>> VOCATION_DATA =
            ATTACHMENTS.register("vocation_data", () -> AttachmentType.builder(() -> PlayerVocationData.EMPTY)
                    .serialize(PlayerVocationData.CODEC.fieldOf("data"))
                    .copyOnDeath()
                    .build());

    /**
     * The player's active pose override — see {@code PoseOverride}.
     *
     * <p>Deliberately NOT copyOnDeath: a forced flight pose is a debugging state, and having it
     * survive a death into a respawn where the player is not flying would leave an override
     * stored that renders nothing and that nobody remembers setting.
     */
    public static final Supplier<AttachmentType<PoseOverride>> POSE_OVERRIDE =
            ATTACHMENTS.register("pose_override", () -> AttachmentType.builder(() -> PoseOverride.NONE)
                    .serialize(PoseOverride.CODEC.fieldOf("data"))
                    .build());

    public static final Supplier<AttachmentType<PlayerSkillBonusData>> SKILL_BONUS_DATA =
            ATTACHMENTS.register("skill_bonus_data", () -> AttachmentType.builder(() -> PlayerSkillBonusData.DEFAULT)
                    .serialize(PlayerSkillBonusData.CODEC.fieldOf("bonus"))
                    .copyOnDeath()
                    .build());

    public static final Supplier<AttachmentType<PlayerBestiaryData>> BESTIARY_DATA =
            ATTACHMENTS.register("bestiary_data", () -> AttachmentType.builder(() -> new PlayerBestiaryData(new HashMap<>()))
                    .serialize(PlayerBestiaryData.CODEC.fieldOf("bestiary"))
                    .copyOnDeath()
                    .build());

    /** The reader's own copy of the Ministry Handbook: earned entries, entries read, ribbons. Kept through death. */
    public static final Supplier<AttachmentType<at.koopro.wizardsandbeasts.handbook.PlayerHandbookData>> HANDBOOK_DATA =
            ATTACHMENTS.register("handbook_data", () -> AttachmentType.builder(
                            () -> at.koopro.wizardsandbeasts.handbook.PlayerHandbookData.EMPTY)
                    .serialize(at.koopro.wizardsandbeasts.handbook.PlayerHandbookData.CODEC.fieldOf("handbook"))
                    .copyOnDeath()
                    .build());

    public static final Supplier<AttachmentType<PlayerAbilityData>> PLAYER_ABILITY_DATA =
            ATTACHMENTS.register("player_ability_data", () -> AttachmentType.builder(() -> PlayerAbilityData.DEFAULT)
                    .serialize(PlayerAbilityData.CODEC.fieldOf("data"))
                    .copyOnDeath()
                    .build());

    /**
     * Generic ability-wheel/selection state (selected/pinned/toggles/cooldowns). Deliberately NOT
     * {@code copyOnDeath}: {@code AbilityFrameworkEvents.onPlayerClone} copies selection/pin/toggles and
     * drops cooldowns on death (§2.2). Disk persistence is via the serialize codec, independent of clone.
     */
    public static final Supplier<AttachmentType<AbilitySelectionState>> ABILITY_SELECTION =
            ATTACHMENTS.register("ability_selection", () -> AttachmentType.builder(() -> AbilitySelectionState.EMPTY)
                    .serialize(AbilitySelectionState.CODEC.fieldOf("data"))
                    .build());

    /**
     * Per-ability practice, keyed by ability {@link net.minecraft.resources.Identifier}. {@code copyOnDeath}:
     * dying costs you your gear, not your training. Separate from the per-spell proficiency on
     * {@code SPELL_DATA}, which only spell hits can write and {@code Module.PROFICIENCY} can switch off.
     */
    public static final Supplier<AttachmentType<PlayerAbilityProficiency>> ABILITY_PROFICIENCY =
            ATTACHMENTS.register("ability_proficiency", () -> AttachmentType.builder(() -> PlayerAbilityProficiency.EMPTY)
                    .serialize(PlayerAbilityProficiency.CODEC.fieldOf("data"))
                    .copyOnDeath()
                    .build());

    /**
     * The player's Ministry record: notoriety, criminal file, sentence, rank. {@code copyOnDeath} — the
     * Ministry does not lose your file because you died.
     */
    public static final Supplier<AttachmentType<PlayerMinistryRecord>> MINISTRY_RECORD =
            ATTACHMENTS.register("ministry_record", () -> AttachmentType.builder(() -> PlayerMinistryRecord.DEFAULT)
                    .serialize(PlayerMinistryRecord.CODEC.fieldOf("data"))
                    .copyOnDeath()
                    .build());

    /**
     * Destinations the player has memorised for Apparition. {@code copyOnDeath}: dying does not make a
     * wizard forget where places are.
     */
    public static final Supplier<AttachmentType<PlayerApparitionPoints>> APPARITION_POINTS =
            ATTACHMENTS.register("apparition_points", () -> AttachmentType.builder(() -> PlayerApparitionPoints.EMPTY)
                    .serialize(PlayerApparitionPoints.CODEC.fieldOf("data"))
                    .copyOnDeath()
                    .build());

    public static final Supplier<AttachmentType<PlayerOWLData>> OWL_DATA =
            ATTACHMENTS.register("owl_data", () -> AttachmentType.builder(() -> PlayerOWLData.DEFAULT)
                    .serialize(PlayerOWLData.CODEC.fieldOf("data"))
                    .copyOnDeath()
                    .build());

    /** Telescope charts, keeper lessons, the sitting in progress and its last marks (education). */
    public static final Supplier<AttachmentType<at.koopro.wizardsandbeasts.education.data.PlayerEducationData>> EDUCATION_DATA =
            ATTACHMENTS.register("education_data", () -> AttachmentType.builder(
                            () -> at.koopro.wizardsandbeasts.education.data.PlayerEducationData.EMPTY)
                    .serialize(at.koopro.wizardsandbeasts.education.data.PlayerEducationData.CODEC.fieldOf("data"))
                    .copyOnDeath()
                    .build());

    public static final Supplier<AttachmentType<PlayerProfessionData>> PROFESSION_DATA =
            ATTACHMENTS.register("profession_data", () -> AttachmentType.builder(() -> PlayerProfessionData.DEFAULT)
                    .serialize(PlayerProfessionData.CODEC.fieldOf("data"))
                    .copyOnDeath()
                    .build());

    /** The owner's companions as last seen, and whom they trust or fight (creature.companion). */
    public static final Supplier<AttachmentType<at.koopro.wizardsandbeasts.creature.companion.CompanionRoster>> COMPANION_ROSTER =
            ATTACHMENTS.register("companion_roster", () -> AttachmentType.builder(
                            () -> at.koopro.wizardsandbeasts.creature.companion.CompanionRoster.EMPTY)
                    .serialize(at.koopro.wizardsandbeasts.creature.companion.CompanionRoster.CODEC.fieldOf("data"))
                    .copyOnDeath()
                    .build());

    /** The outfits put by on the wardrobe's rail (equipment.wardrobe). A note of the pieces, not the pieces. */
    public static final Supplier<AttachmentType<at.koopro.wizardsandbeasts.equipment.wardrobe.SavedOutfits>> SAVED_OUTFITS =
            ATTACHMENTS.register("saved_outfits", () -> AttachmentType.builder(
                            () -> at.koopro.wizardsandbeasts.equipment.wardrobe.SavedOutfits.EMPTY)
                    .serialize(at.koopro.wizardsandbeasts.equipment.wardrobe.SavedOutfits.CODEC.fieldOf("data"))
                    .copyOnDeath()
                    .build());

    /** Ranks, career experience and contracts in every career track worked (owl.career.track). */
    public static final Supplier<AttachmentType<at.koopro.wizardsandbeasts.career.track.PlayerCareerProgress>> CAREER_PROGRESS =
            ATTACHMENTS.register("career_progress", () -> AttachmentType.builder(
                            () -> at.koopro.wizardsandbeasts.career.track.PlayerCareerProgress.EMPTY)
                    .serialize(at.koopro.wizardsandbeasts.career.track.PlayerCareerProgress.CODEC.fieldOf("data"))
                    .copyOnDeath()
                    .build());

    /** Standing at every location dealt with: reputation, tier and board (location.LocationProgression). */
    public static final Supplier<AttachmentType<at.koopro.wizardsandbeasts.location.PlayerLocationStanding>> LOCATION_STANDING =
            ATTACHMENTS.register("location_standing", () -> AttachmentType.builder(
                            () -> at.koopro.wizardsandbeasts.location.PlayerLocationStanding.EMPTY)
                    .serialize(at.koopro.wizardsandbeasts.location.PlayerLocationStanding.CODEC.fieldOf("data"))
                    .copyOnDeath()
                    .build());

    /** A rented Gringotts high-security vault: stored items and rent (location.gringotts.HighSecurityVault). */
    public static final Supplier<AttachmentType<at.koopro.wizardsandbeasts.location.gringotts.HighSecurityVault>> HIGH_SECURITY_VAULT =
            ATTACHMENTS.register("high_security_vault", () -> AttachmentType.builder(
                            () -> at.koopro.wizardsandbeasts.location.gringotts.HighSecurityVault.EMPTY)
                    .serialize(at.koopro.wizardsandbeasts.location.gringotts.HighSecurityVault.CODEC.fieldOf("data"))
                    .copyOnDeath()
                    .build());

    /** The player's last money movements, for administrators (currency.billing.MoneyJournal). */
    public static final Supplier<AttachmentType<at.koopro.wizardsandbeasts.currency.billing.MoneyJournal>> MONEY_JOURNAL =
            ATTACHMENTS.register("money_journal", () -> AttachmentType.builder(
                            () -> at.koopro.wizardsandbeasts.currency.billing.MoneyJournal.EMPTY)
                    .serialize(at.koopro.wizardsandbeasts.currency.billing.MoneyJournal.CODEC.fieldOf("data"))
                    .copyOnDeath()
                    .build());

    /** Weekly purchase counts and lifetime trade at every market (market.PlayerMarketRecord). */
    public static final Supplier<AttachmentType<at.koopro.wizardsandbeasts.market.PlayerMarketRecord>> MARKET_RECORD =
            ATTACHMENTS.register("market_record", () -> AttachmentType.builder(
                            () -> at.koopro.wizardsandbeasts.market.PlayerMarketRecord.EMPTY)
                    .serialize(at.koopro.wizardsandbeasts.market.PlayerMarketRecord.CODEC.fieldOf("data"))
                    .copyOnDeath()
                    .build());

    /** Whom a house-elf serves (heritage.elf.HouseElfBond). Held on the elf; survives death and relog. */
    public static final Supplier<AttachmentType<at.koopro.wizardsandbeasts.heritage.elf.ElfBondData>> ELF_BOND =
            ATTACHMENTS.register("elf_bond", () -> AttachmentType.builder(
                            () -> at.koopro.wizardsandbeasts.heritage.elf.ElfBondData.NONE)
                    .serialize(at.koopro.wizardsandbeasts.heritage.elf.ElfBondData.CODEC.fieldOf("data"))
                    .copyOnDeath()
                    .build());

    /** A people's own arts practised, towards profession points (heritage.identity.HeritagePractice). */
    public static final Supplier<AttachmentType<at.koopro.wizardsandbeasts.heritage.identity.HeritagePracticeData>>
            HERITAGE_PRACTICE = ATTACHMENTS.register("heritage_practice", () -> AttachmentType.builder(
                            () -> at.koopro.wizardsandbeasts.heritage.identity.HeritagePracticeData.EMPTY)
                    .serialize(at.koopro.wizardsandbeasts.heritage.identity.HeritagePracticeData.CODEC.fieldOf("data"))
                    .copyOnDeath()
                    .build());

    /** The wand Ollivanders is making to order for this player, if any (location.ollivanders.WandCommission). */
    public static final Supplier<AttachmentType<at.koopro.wizardsandbeasts.location.ollivanders.WandCommissionOrder>>
            WAND_COMMISSION = ATTACHMENTS.register("wand_commission", () -> AttachmentType.builder(
                            () -> at.koopro.wizardsandbeasts.location.ollivanders.WandCommissionOrder.NONE)
                    .serialize(at.koopro.wizardsandbeasts.location.ollivanders.WandCommissionOrder.CODEC.fieldOf("data"))
                    .copyOnDeath()
                    .build());

    /** What a wizarding portrait does for all to see (artefact.portrait.Portraits). Held on the painting. */
    public static final Supplier<AttachmentType<at.koopro.wizardsandbeasts.artefact.portrait.PortraitLife>> PORTRAIT_LIFE =
            ATTACHMENTS.register("portrait_life", () -> AttachmentType.builder(
                            () -> at.koopro.wizardsandbeasts.artefact.portrait.PortraitLife.STILL)
                    .serialize(at.koopro.wizardsandbeasts.artefact.portrait.PortraitLife.CODEC.fieldOf("data"))
                    .sync(at.koopro.wizardsandbeasts.artefact.portrait.PortraitLife.STREAM_CODEC)
                    .build());

    /** What a wizarding portrait knows: who went by, and its password. Never synced. */
    public static final Supplier<AttachmentType<at.koopro.wizardsandbeasts.artefact.portrait.PortraitMind>> PORTRAIT_MIND =
            ATTACHMENTS.register("portrait_mind", () -> AttachmentType.builder(
                            () -> at.koopro.wizardsandbeasts.artefact.portrait.PortraitMind.EMPTY)
                    .serialize(at.koopro.wizardsandbeasts.artefact.portrait.PortraitMind.CODEC.fieldOf("data"))
                    .build());

    public static final Supplier<AttachmentType<Float>> HAPPINESS =
            ATTACHMENTS.register("happiness", () -> AttachmentType.builder(() -> HappinessAttachment.DEFAULT)
                    .serialize(Codec.floatRange(0f, 100f).fieldOf("happiness"))
                    .copyOnDeath()
                    .build());

    /** Cumulative Dark Arts use; never resets passively. */
    public static final Supplier<AttachmentType<Float>> DARK_CORRUPTION =
            ATTACHMENTS.register("dark_corruption", () -> AttachmentType.builder(() -> 0.0f)
                    .serialize(Codec.floatRange(0f, 100f).fieldOf("value"))
                    .copyOnDeath()
                    .build());

    /** True once a wizard bears the Dark Mark — a branded Death Eater, callable through the Mark. */
    public static final Supplier<AttachmentType<Boolean>> DARK_MARK =
            ATTACHMENTS.register("dark_mark", () -> AttachmentType.builder(() -> false)
                    .serialize(Codec.BOOL.fieldOf("marked"))
                    .copyOnDeath()
                    .build());

    /** Cognitive integrity; regenerates when not under harmful mental effects. */
    public static final Supplier<AttachmentType<Float>> MENTAL_STABILITY =
            ATTACHMENTS.register("mental_stability", () -> AttachmentType.builder(() -> 100.0f)
                    .serialize(Codec.floatRange(0f, 100f).fieldOf("value"))
                    .copyOnDeath()
                    .build());

    /**
     * A creature's ecological working memory (creature/ecology). Home, needs and fed-until are saved, and only once it
     * has looked around; everything else is rebuilt within a second of loading. Never synced.
     */
    public static final Supplier<AttachmentType<at.koopro.wizardsandbeasts.creature.ecology.EcologyState>> ECOLOGY_STATE =
            ATTACHMENTS.register("ecology_state", () -> AttachmentType
                    .builder(at.koopro.wizardsandbeasts.creature.ecology.EcologyState::new)
                    .serialize(at.koopro.wizardsandbeasts.creature.ecology.EcologyState.CODEC,
                            at.koopro.wizardsandbeasts.creature.ecology.EcologyState::worthSaving)
                    .build());

    public static final Supplier<AttachmentType<ImperioControlState>> IMPERIO_CONTROL_STATE =
            ATTACHMENTS.register("imperio_control_state", () -> AttachmentType.builder(() -> ImperioControlState.DEFAULT)
                    .serialize(ImperioControlState.CODEC.fieldOf("state"))
                    .copyOnDeath()
                    .build());

    /** Basilisk-gaze petrification. Not copied on death — dying naturally breaks the curse. */
    public static final Supplier<AttachmentType<at.koopro.wizardsandbeasts.spell.petrify.PetrifiedState>> PETRIFIED_STATE =
            ATTACHMENTS.register("petrified_state", () -> AttachmentType.builder(() -> at.koopro.wizardsandbeasts.spell.petrify.PetrifiedState.DEFAULT)
                    .serialize(at.koopro.wizardsandbeasts.spell.petrify.PetrifiedState.CODEC.fieldOf("state"))
                    .build());

    /**
     * The player's <em>current</em> Resolve: a depleting pool that mind magic drains and that
     * regenerates out of combat. Distinct from {@link at.koopro.wizardsandbeasts.stats.PlayerStat#WILLPOWER},
     * which is the permanent trait — the trait sets this pool's ceiling and regen rate via
     * {@link at.koopro.wizardsandbeasts.stats.StatEffects}. Trait is capacity, this is charge.
     *
     * <p>The registered id stays {@code "willpower"} even though the constant was renamed: it is the
     * NBT key every existing save already wrote, and changing it would silently reset the pool for
     * every player on update.
     */
    public static final Supplier<AttachmentType<Float>> RESOLVE =
            ATTACHMENTS.register("willpower", () -> AttachmentType.builder(() -> 50.0f)
                    .serialize(Codec.floatRange(0f, 100f).fieldOf("value"))
                    .copyOnDeath()
                    .build());

    /** Future sacrifice mechanic; when true, blocks AK for a timed window. */
    public static final Supplier<AttachmentType<Boolean>> LOVE_PROTECTION =
            ATTACHMENTS.register("love_protection", () -> AttachmentType.builder(() -> Boolean.FALSE)
                    .serialize(Codec.BOOL.fieldOf("value"))
                    .copyOnDeath()
                    .build());

    /**
     * The Animagus ritual in progress (heritage remake P5). Kept on death: the phial on its shelf does not care;
     * a leaf in the mouth does, and the ritual events spend it on death.
     */
    public static final Supplier<AttachmentType<at.koopro.wizardsandbeasts.animagus.ritual.AnimagusRitual>> ANIMAGUS_RITUAL =
            ATTACHMENTS.register("animagus_ritual", () -> AttachmentType.builder(
                            () -> at.koopro.wizardsandbeasts.animagus.ritual.AnimagusRitual.NONE)
                    .serialize(at.koopro.wizardsandbeasts.animagus.ritual.AnimagusRitual.CODEC.fieldOf("ritual"))
                    .copyOnDeath()
                    .build());

    /** How practised an Animagus is, and whether they can will themselves back yet (heritage remake P5b). */
    public static final Supplier<AttachmentType<at.koopro.wizardsandbeasts.animagus.ritual.AnimagusMastery>> ANIMAGUS_MASTERY =
            ATTACHMENTS.register("animagus_mastery", () -> AttachmentType.builder(
                            () -> at.koopro.wizardsandbeasts.animagus.ritual.AnimagusMastery.NONE)
                    .serialize(at.koopro.wizardsandbeasts.animagus.ritual.AnimagusMastery.CODEC.fieldOf("mastery"))
                    .copyOnDeath()
                    .build());

    /** Registry key string for Patronus form (e.g. minecraft:wolf). */
    public static final Supplier<AttachmentType<String>> PATRONUS_FORM =
            ATTACHMENTS.register("patronus_form", () -> AttachmentType.builder(() -> "")
                    .serialize(Codec.STRING.fieldOf("form"))
                    .copyOnDeath()
                    .build());

    /** Per-player disarm log for wand allegiance transfer. */
    public static final Supplier<AttachmentType<DisarmLogState>> DISARM_LOG =
            ATTACHMENTS.register("disarm_log", () -> AttachmentType.builder(() -> new DisarmLogState(new HashMap<>()))
                    .serialize(DisarmLogState.CODEC.fieldOf("log"))
                    .copyOnDeath()
                    .build());

    /** Cumulative ticks under Cruciatus sanity drain (Longbottom threshold). */
    public static final Supplier<AttachmentType<Integer>> CRUCIO_EXPOSURE_TICKS =
            ATTACHMENTS.register("crucio_exposure_ticks", () -> AttachmentType.builder(() -> 0)
                    .serialize(Codec.INT.xmap(v -> Math.max(0, v), v -> v).fieldOf("ticks"))
                    .copyOnDeath()
                    .build());

    /** Tracks the UUID of a Niffler currently carried in the player's pocket. Not persisted on death. */
    public static final Supplier<AttachmentType<CarriedNifflerAttachment>> CARRIED_NIFFLER =
            ATTACHMENTS.register("carried_niffler", () -> AttachmentType.builder(() -> CarriedNifflerAttachment.EMPTY)
                    .serialize(CarriedNifflerAttachment.CODEC.fieldOf("data"))
                    .build());

    public static final Supplier<AttachmentType<List<BloodPactRecord>>> ACTIVE_BLOOD_PACTS =
            ATTACHMENTS.register("active_blood_pacts", () ->
                    AttachmentType.<List<BloodPactRecord>>builder((Supplier<List<BloodPactRecord>>) ArrayList::new)
                            .serialize(BloodPactRecord.CODEC.listOf().fieldOf("pacts"))
                            .copyOnDeath()
                            .build());

    public static final Supplier<AttachmentType<AzkabanTrespasserData>> AZKABAN_TRESPASSER_TAG =
            ATTACHMENTS.register("azkaban_trespasser_tag", () ->
                    AttachmentType.builder(() -> AzkabanTrespasserData.DEFAULT)
                            .serialize(AzkabanTrespasserData.CODEC.fieldOf("data"))
                            .copyOnDeath()
                            .build());

    /** Where a prisoner of Azkaban stands. Kept through death: a grave is not a way out. */
    public static final Supplier<AttachmentType<PrisonerState>> PRISONER_STATE =
            ATTACHMENTS.register("azkaban_prisoner", () ->
                    AttachmentType.builder(() -> PrisonerState.NONE)
                            .serialize(PrisonerState.CODEC.fieldOf("data"))
                            .copyOnDeath()
                            .build());

    public static final Supplier<AttachmentType<PlayerStatsData>> PLAYER_STATS =
            ATTACHMENTS.register("player_stats", () -> AttachmentType.builder(() -> PlayerStatsData.EMPTY)
                    .serialize(PlayerStatsData.CODEC.fieldOf("data"))
                    .copyOnDeath()
                    .build());

    /**
     * Liquid luck, and the memory of having drunk it.
     *
     * <p>Not {@code copyOnDeath}. Dying is the loudest possible evidence that your luck ran out, and
     * carrying Felix through a respawn would also carry the near-death save that failed to stop it.
     * The cooldown dying with the player is deliberate too: death is punishment enough.
     */
    /**
     * Whose face a wizard is wearing.
     *
     * <p>Not {@code copyOnDeath}: dying drops the disguise, which is both the fictional answer and the
     * one that cannot be exploited — a player who could die to keep a face would have a free revert.
     */
    public static final Supplier<AttachmentType<DisguiseState>> DISGUISE_STATE =
            ATTACHMENTS.register("disguise_state", () ->
                    AttachmentType.builder(() -> DisguiseState.NONE)
                            .serialize(DisguiseState.CODEC.fieldOf("disguise"))
                            .build());

    public static final Supplier<AttachmentType<FelixState>> FELIX_STATE =
            ATTACHMENTS.register("felix_state", () ->
                    AttachmentType.builder(() -> FelixState.NONE)
                            .serialize(FelixState.CODEC.fieldOf("felix"))
                            .build());

    /**
     * How long somebody is still unable to hide who they are.
     *
     * <p>Serialized like the two above, so a dose survives a relog: a compulsion a player could shed
     * by reconnecting would be worth nothing, and logging out is the first thing anybody being
     * interrogated would try.
     */
    public static final Supplier<AttachmentType<VeritaserumState>> VERITASERUM_STATE =
            ATTACHMENTS.register("veritaserum_state", () ->
                    AttachmentType.builder(() -> VeritaserumState.NONE)
                            .serialize(VeritaserumState.CODEC.fieldOf("veritaserum"))
                            .build());

    /** The brewing recipes this player has learned (the basics everyone knows are not stored). */
    /** The Apprentice's Path: which steps are done and paid, and whether the player walks it. Kept across deaths. */
    public static final Supplier<AttachmentType<at.koopro.wizardsandbeasts.journey.PathRecord>> APPRENTICE_PATH =
            ATTACHMENTS.register("apprentice_path", () -> AttachmentType.builder(
                            () -> at.koopro.wizardsandbeasts.journey.PathRecord.EMPTY)
                    .serialize(at.koopro.wizardsandbeasts.journey.PathRecord.CODEC.fieldOf("data"))
                    .copyOnDeath()
                    .build());

    /** The Chamber of Secrets quest: the stages a player has reached. Kept across deaths. */
    public static final Supplier<AttachmentType<at.koopro.wizardsandbeasts.chamber.ChamberQuest>> CHAMBER_QUEST =
            ATTACHMENTS.register("chamber_quest", () -> AttachmentType.builder(
                            () -> at.koopro.wizardsandbeasts.chamber.ChamberQuest.EMPTY)
                    .serialize(at.koopro.wizardsandbeasts.chamber.ChamberQuest.CODEC.fieldOf("data"))
                    .copyOnDeath()
                    .build());

    /**
     * On a basilisk woken by a Chamber: the position of the Chamber's heart, which its death reports to. A basilisk
     * without it (bred by the ritual) is its own creature and clears no Chamber.
     */
    public static final Supplier<AttachmentType<Long>> CHAMBER_HEART =
            ATTACHMENTS.register("chamber_heart", () -> AttachmentType.builder(() -> 0L)
                    .serialize(Codec.LONG.fieldOf("pos"))
                    .build());

    /** On anyone keeping a settlement post: which post, so their death and their loading can report to it. */
    public static final Supplier<AttachmentType<at.koopro.wizardsandbeasts.settlement.PostRef>> SETTLEMENT_POST =
            ATTACHMENTS.register("settlement_post", () -> AttachmentType.builder(
                            () -> at.koopro.wizardsandbeasts.settlement.PostRef.NONE)
                    .serialize(at.koopro.wizardsandbeasts.settlement.PostRef.CODEC.fieldOf("data"))
                    .build());

    /** The settlements a player has reached. Theirs alone, kept across deaths. */
    public static final Supplier<AttachmentType<at.koopro.wizardsandbeasts.settlement.KnownPlaces>> KNOWN_PLACES =
            ATTACHMENTS.register("known_places", () -> AttachmentType.builder(
                            () -> at.koopro.wizardsandbeasts.settlement.KnownPlaces.EMPTY)
                    .serialize(at.koopro.wizardsandbeasts.settlement.KnownPlaces.CODEC.fieldOf("data"))
                    .copyOnDeath()
                    .build());

    /** What a player has had of Knockturn Alley: fortunes, wagers, the ink on their skin ({@code knockturn.KnockturnRecord}). */
    public static final Supplier<AttachmentType<at.koopro.wizardsandbeasts.knockturn.KnockturnRecord>> KNOCKTURN =
            ATTACHMENTS.register("knockturn", () -> AttachmentType.builder(
                            () -> at.koopro.wizardsandbeasts.knockturn.KnockturnRecord.EMPTY)
                    .serialize(at.koopro.wizardsandbeasts.knockturn.KnockturnRecord.CODEC.fieldOf("data"))
                    .copyOnDeath()
                    .build());

    /** What a player has done for and with the people in the street ({@code settlement.street.StreetRecord}). */
    public static final Supplier<AttachmentType<at.koopro.wizardsandbeasts.settlement.street.StreetRecord>> STREET =
            ATTACHMENTS.register("street", () -> AttachmentType.builder(
                            () -> at.koopro.wizardsandbeasts.settlement.street.StreetRecord.EMPTY)
                    .serialize(at.koopro.wizardsandbeasts.settlement.street.StreetRecord.CODEC.fieldOf("data"))
                    .copyOnDeath()
                    .build());

    /** What a player has done with the people met on the way ({@code settlement.road.TravellerRecord}). */
    public static final Supplier<AttachmentType<at.koopro.wizardsandbeasts.settlement.road.TravellerRecord>> TRAVELLER =
            ATTACHMENTS.register("traveller", () -> AttachmentType.builder(
                            () -> at.koopro.wizardsandbeasts.settlement.road.TravellerRecord.EMPTY)
                    .serialize(at.koopro.wizardsandbeasts.settlement.road.TravellerRecord.CODEC.fieldOf("data"))
                    .copyOnDeath()
                    .build());

    /** What a player has had to do with Azkaban's prisoners ({@code azkaban.inmate.InmateRecord}). */
    public static final Supplier<AttachmentType<at.koopro.wizardsandbeasts.azkaban.inmate.InmateRecord>> INMATES =
            ATTACHMENTS.register("inmates", () -> AttachmentType.builder(
                            () -> at.koopro.wizardsandbeasts.azkaban.inmate.InmateRecord.EMPTY)
                    .serialize(at.koopro.wizardsandbeasts.azkaban.inmate.InmateRecord.CODEC.fieldOf("data"))
                    .copyOnDeath()
                    .build());

    /** Where the Knight Bus takes a player, and when it last did ({@code travel.knightbus.BusPass}). */
    public static final Supplier<AttachmentType<at.koopro.wizardsandbeasts.travel.knightbus.BusPass>> BUS_PASS =
            ATTACHMENTS.register("bus_pass", () -> AttachmentType.builder(
                            () -> at.koopro.wizardsandbeasts.travel.knightbus.BusPass.EMPTY)
                    .serialize(at.koopro.wizardsandbeasts.travel.knightbus.BusPass.CODEC.fieldOf("data"))
                    .copyOnDeath()
                    .build());

    /** Spell-trace retry waits and the Steady hand setting, kept across logouts and deaths. */
    public static final Supplier<AttachmentType<at.koopro.wizardsandbeasts.spell.learning.tracing.TraceMemory>> TRACE_MEMORY =
            ATTACHMENTS.register("trace_memory", () -> AttachmentType.builder(
                            () -> at.koopro.wizardsandbeasts.spell.learning.tracing.TraceMemory.EMPTY)
                    .serialize(at.koopro.wizardsandbeasts.spell.learning.tracing.TraceMemory.CODEC.fieldOf("data"))
                    .copyOnDeath()
                    .build());

    /** The days a Wolfsbane dose was taken on (brewing remake P6: the course before the full moon, PA18). */
    public static final Supplier<AttachmentType<at.koopro.wizardsandbeasts.heritage.werewolf.WolfsbaneCourse>> WOLFSBANE_COURSE =
            ATTACHMENTS.register("wolfsbane_course", () -> AttachmentType.builder(
                            () -> at.koopro.wizardsandbeasts.heritage.werewolf.WolfsbaneCourse.EMPTY)
                    .serialize(at.koopro.wizardsandbeasts.heritage.werewolf.WolfsbaneCourse.CODEC.fieldOf("data"))
                    .copyOnDeath()
                    .build());

    public static final Supplier<AttachmentType<at.koopro.wizardsandbeasts.brew.knowledge.BrewRecipeBook>> BREW_RECIPE_BOOK =
            ATTACHMENTS.register("brew_recipe_book", () -> AttachmentType.builder(
                            () -> at.koopro.wizardsandbeasts.brew.knowledge.BrewRecipeBook.EMPTY)
                    .serialize(at.koopro.wizardsandbeasts.brew.knowledge.BrewRecipeBook.CODEC.fieldOf("data"))
                    .copyOnDeath()
                    .build());

    /** What the Mirror of Erised has shown this player: gazes today, recent visions, clues given. */
    public static final Supplier<AttachmentType<at.koopro.wizardsandbeasts.artefact.erised.ErisedHistory>> ERISED_HISTORY =
            ATTACHMENTS.register("erised_history", () -> AttachmentType.builder(
                            () -> at.koopro.wizardsandbeasts.artefact.erised.ErisedHistory.EMPTY)
                    .serialize(at.koopro.wizardsandbeasts.artefact.erised.ErisedHistory.CODEC.fieldOf("data"))
                    .copyOnDeath()
                    .build());

    /** Trials, parcels, survey and Floo seeding ({@code travel.TravelRecord}). */
    public static final Supplier<AttachmentType<at.koopro.wizardsandbeasts.travel.TravelRecord>> TRAVEL_RECORD =
            ATTACHMENTS.register("travel_record", () -> AttachmentType.builder(
                            () -> at.koopro.wizardsandbeasts.travel.TravelRecord.EMPTY)
                    .serialize(at.koopro.wizardsandbeasts.travel.TravelRecord.CODEC.fieldOf("data"))
                    .copyOnDeath()
                    .build());

    public static final Supplier<AttachmentType<Set<String>>> FLOO_VISITED_DESTINATIONS =
            ATTACHMENTS.register("floo_visited_destinations", () ->
                    AttachmentType.<Set<String>>builder(() -> new HashSet<>())
                            .serialize(Codec.list(Codec.STRING)
                                    .<Set<String>>xmap(list -> new HashSet<>(list), set -> List.copyOf(set))
                                    .fieldOf("visited"))
                            .copyOnDeath()
                            .build());

    /**
     * The two written-down halves of a player's standing in magical society — see
     * {@link at.koopro.wizardsandbeasts.standing.MagicalStanding}. {@code copyOnDeath}: dying does not
     * change who you were, and the two axes composed from this one
     * ({@code DARK_CORRUPTION}, the Ministry record) are both {@code copyOnDeath} already, so anything
     * else here would make alignment jump on respawn.
     */
    public static final Supplier<AttachmentType<MagicalStanding>> MAGICAL_STANDING =
            ATTACHMENTS.register("magical_standing", () -> AttachmentType.builder(() -> MagicalStanding.DEFAULT)
                    .serialize(MagicalStanding.CODEC.fieldOf("data"))
                    .copyOnDeath()
                    .build());

    public static final Supplier<AttachmentType<PlayerMemoryData>> MEMORIES =
            ATTACHMENTS.register("memories", () -> AttachmentType.builder(PlayerMemoryData::new)
                    .serialize(PlayerMemoryData.CODEC.fieldOf("data"))
                    .copyOnDeath()
                    .build());

    private ModAttachments() {
    }

    /**
     * Generic registration for any player data type that implements save()/load().
     */
    private static <T extends NbtSerializable> Supplier<AttachmentType<T>> registerData(
            String name, Supplier<T> factory) {
        return ATTACHMENTS.register(name, () ->
                AttachmentType.builder(factory)
                        .serialize(new IAttachmentSerializer<T>() {
                            @Override
                            public T read(IAttachmentHolder holder, ValueInput input) {
                                T data = factory.get();
                                CompoundTag tag = input.read("data", CompoundTag.CODEC)
                                        .orElse(new CompoundTag());
                                data.load(tag);
                                return data;
                            }

                            @Override
                            public boolean write(T data, ValueOutput output) {
                                output.store("data", CompoundTag.CODEC, data.save());
                                return true;
                            }
                        })
                        .copyOnDeath()
                        .build());
    }

    /**
     * Interface for player data types that can serialize to/from CompoundTag.
     */
    public interface NbtSerializable {
        CompoundTag save();
        void load(CompoundTag tag);
    }
}
