package at.koopro.wizardsandbeasts.admin.player;

import at.koopro.wizardsandbeasts.admin.access.AdminCapability;
import at.koopro.wizardsandbeasts.admin.access.AdminContext;
import at.koopro.wizardsandbeasts.admin.heritage.HeritageAdminService;
import at.koopro.wizardsandbeasts.admin.player.PlayerAdminService.Facet;
import at.koopro.wizardsandbeasts.admin.player.PlayerAdminService.FacetView;
import at.koopro.wizardsandbeasts.admin.player.PlayerAdminService.Item;
import at.koopro.wizardsandbeasts.admin.player.PlayerAdminService.Option;
import at.koopro.wizardsandbeasts.career.track.CareerProgression;
import at.koopro.wizardsandbeasts.career.track.CareerView;
import at.koopro.wizardsandbeasts.command.debug.DebugModeService;
import at.koopro.wizardsandbeasts.creature.companion.CompanionRoster;
import at.koopro.wizardsandbeasts.currency.billing.MoneyFlow;
import at.koopro.wizardsandbeasts.currency.vault.PlayerVaultData;
import at.koopro.wizardsandbeasts.education.EducationService;
import at.koopro.wizardsandbeasts.education.exam.OWLGrade;
import at.koopro.wizardsandbeasts.education.exam.OWLSubject;
import at.koopro.wizardsandbeasts.education.exam.data.PlayerOWLData;
import at.koopro.wizardsandbeasts.heritage.ConditionOrigin;
import at.koopro.wizardsandbeasts.heritage.Heritage;
import at.koopro.wizardsandbeasts.heritage.HeritageAPI;
import at.koopro.wizardsandbeasts.heritage.HeritageVariant;
import at.koopro.wizardsandbeasts.heritage.data.PlayerHeritageData;
import at.koopro.wizardsandbeasts.heritage.data.PlayerProfessionData;
import at.koopro.wizardsandbeasts.heritage.obscurial.ObscurialResourceManager;
import at.koopro.wizardsandbeasts.heritage.obscurial.ObscurialRules;
import at.koopro.wizardsandbeasts.heritage.werewolf.WerewolfRules;
import at.koopro.wizardsandbeasts.heritage.werewolf.WerewolfState;
import at.koopro.wizardsandbeasts.item.wand.WandItem;
import at.koopro.wizardsandbeasts.ministry.MinistryRecords;
import at.koopro.wizardsandbeasts.ministry.data.PlayerMinistryRecord;
import at.koopro.wizardsandbeasts.ministry.law.MagicalOffence;
import at.koopro.wizardsandbeasts.ministry.law.MinistryFines;
import at.koopro.wizardsandbeasts.ministry.law.TraceService;
import at.koopro.wizardsandbeasts.ministry.trace.MinistryCaseData;
import at.koopro.wizardsandbeasts.ministry.trace.MinistryTrace;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.network.admin.AdminSpellFact;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.skill.Skill;
import at.koopro.wizardsandbeasts.skill.SkillSystemAPI;
import at.koopro.wizardsandbeasts.skill.SkillTreeId;
import at.koopro.wizardsandbeasts.skill.SkillTrees;
import at.koopro.wizardsandbeasts.skill.build.BuildProfile;
import at.koopro.wizardsandbeasts.skill.build.BuildTier;
import at.koopro.wizardsandbeasts.skill.build.Builds;
import at.koopro.wizardsandbeasts.skill.data.PlayerSkillData;
import at.koopro.wizardsandbeasts.skill.vocation.VocationHelper;
import at.koopro.wizardsandbeasts.spell.core.Spell;
import at.koopro.wizardsandbeasts.spell.core.Spells;
import at.koopro.wizardsandbeasts.spell.data.PlayerSpellData;
import at.koopro.wizardsandbeasts.stats.PlayerStat;
import at.koopro.wizardsandbeasts.stats.PlayerStatsAPI;
import at.koopro.wizardsandbeasts.stats.PlayerStatsData;
import at.koopro.wizardsandbeasts.wand.WandComponents;
import at.koopro.wizardsandbeasts.wand.allegiance.WandAllegianceService;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static at.koopro.wizardsandbeasts.admin.player.PlayerAdminService.money;

/** Reads the online player's current state after {@link PlayerAdminService} checks the viewer's access. */
@NullMarked
final class PlayerFacets {

    private static final String FACT = "admin.wizards_and_beasts.player_fact.";

    private PlayerFacets() {}

    static FacetView read(AdminContext actor, MinecraftServer server, ServerPlayer target, Facet facet) {
        List<AdminSpellFact> facts = new ArrayList<>();
        List<Item> items = new ArrayList<>();
        List<Option> options = new ArrayList<>();
        switch (facet) {
            case OVERVIEW -> overview(actor, target, facts, items);
            case HERITAGE -> heritage(target, facts, options);
            case CONDITIONS -> conditions(target, facts);
            case WAND -> wand(target, facts, items);
            case PROFESSION -> profession(target, facts, items);
            case CREATURES -> creatures(actor, target, facts, items);
            case SKILLS -> skills(target, facts, items);
            case SPELLS -> spells(target, facts, items, options);
            case EFFECTS -> effects(target, facts, items, options);
            case MINISTRY -> ministry(server, target, facts, items);
            case ECONOMY -> economy(actor, target, facts, items);
            case DEBUG -> debug(target, facts, items);
        }
        return new FacetView(facet, target.getUUID(), target.getName().getString(), List.copyOf(facts),
                List.copyOf(items), List.copyOf(options));
    }

    private static void overview(AdminContext actor, ServerPlayer target, List<AdminSpellFact> facts, List<Item> items) {
        PlayerHeritageData heritage = HeritageAPI.getData(target);
        facts.add(text("uuid", target.getUUID().toString()));
        facts.add(heritage.getSelectedHeritage() == null ? keyed("heritage", FACT + "none")
                : text("heritage", heritage.getSelectedHeritage().getDisplayName()));
        facts.add(heritage.getSelectedHeritageVariant() == null ? keyed("lineage", FACT + "none")
                : text("lineage", heritage.getSelectedHeritageVariant().getDisplayName()));
        facts.add(keyed("onboarding", FACT + (heritage.isLocked() ? "onboarding_done" : "onboarding_pending")));
        facts.add(text("power", Integer.toString(PlayerStatsAPI.getStat(target, PlayerStat.POWER))));
        PlayerSkillData skills = SkillSystemAPI.getSkillData(target);
        facts.add(text("progression", skills.getUnlockedSkills().size() + " nodes · " + skills.getSkillPoints()
                + " SP free · " + skills.getTotalPointsEarned() + " SP earned"));
        facts.add(text("spells_known", Integer.toString(PlayerAdminService.spellData(target).getKnownSpells().size())));
        facts.add(text("health", String.format(Locale.ROOT, "%.1f / %.1f", target.getHealth(), target.getMaxHealth())));
        facts.add(text("food", Integer.toString(target.getFoodData().getFoodLevel())));
        facts.add(text("xp_level", Integer.toString(target.experienceLevel)));
        facts.add(text("game_mode", target.gameMode().getName()));
        facts.add(PlayerAdminService.maySeeLocation(actor) ? text("location", PlayerAdminService.where(target))
                : keyed("location", FACT + "location_hidden"));
        facts.add(keyed("wanted", wantedKey(MinistryRecords.get(target))));
        facts.add(text("balance", money(PlayerAdminService.vault(target).getTotalInKnuts())));
        facts.add(text("effects", Integer.toString(target.getActiveEffects().size())));
        facts.add(keyed("debug_mode", FACT + (DebugModeService.isEnabled(target) ? "on" : "off")));
        for (int slot = 0; slot < target.getInventory().getContainerSize(); slot++) {
            ItemStack stack = target.getInventory().getItem(slot);
            if (stack.getItem() instanceof WandItem) {
                items.add(new Item("slot_" + slot, stack.getHoverName().getString(), false,
                        WandAllegianceService.stateFor(target.getUUID(), stack).name().toLowerCase(Locale.ROOT), false));
            }
        }
    }

    private static void heritage(ServerPlayer target, List<AdminSpellFact> facts, List<Option> options) {
        HeritageAdminService.Inspection inspection = HeritageAdminService.inspectUnchecked(target);
        facts.addAll(inspection.identity());
        facts.addAll(inspection.stats());
        facts.addAll(inspection.derived());
        for (Heritage heritage : Heritage.values()) {
            for (HeritageVariant variant : heritage.getSubtypes()) {
                options.add(new Option(heritage.getId() + "/" + variant.getId(),
                        heritage.getDisplayName() + " · " + variant.getDisplayName(), false));
            }
        }
    }

    private static void skills(ServerPlayer target, List<AdminSpellFact> facts, List<Item> items) {
        PlayerSkillData data = SkillSystemAPI.getSkillData(target);
        int cap = SkillSystemAPI.pointCapFor(SkillTreeId.audienceForHeritage(
                HeritageAPI.getPlayerHeritage(target), HeritageAPI.getPlayerHeritageVariant(target)));
        facts.add(text("skill_points", Integer.toString(data.getSkillPoints())));
        facts.add(text("skill_points_earned", data.getTotalPointsEarned() + " / " + cap));
        facts.add(text("skill_nodes", Integer.toString(data.getUnlockedSkills().size())));
        PlayerStatsData stats = PlayerStatsAPI.getData(target);
        facts.add(text("power_growth", stats.powerGrowthAccumulated() + " (" + PlayerStatsAPI.getRemainingPowerGrowth(target)
                + " left)"));
        for (PlayerStat stat : PlayerStat.values()) {
            Float progress = stats.trainingProgress().get(stat);
            if (progress != null) {
                facts.add(new AdminSpellFact(FACT + "training", "stat.wizards_and_beasts." + stat.getId(), true));
                facts.add(new AdminSpellFact("stat.wizards_and_beasts." + stat.getId(),
                        String.format(Locale.ROOT, "%d  (training %.2f)", PlayerStatsAPI.getStat(target, stat), progress), false));
            }
        }
        data.getUnlockedSkills().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
            Skill skill = SkillTrees.byId(entry.getKey());
            String name = skill == null ? entry.getKey() : skill.getDisplayName();
            String max = skill == null ? "?" : Integer.toString(skill.getMaxLevel());
            items.add(new Item(entry.getKey(), name, false, "level " + entry.getValue() + " / " + max, false));
        });
    }

    private static void spells(ServerPlayer target, List<AdminSpellFact> facts, List<Item> items, List<Option> options) {
        PlayerSpellData data = PlayerAdminService.spellData(target);
        facts.add(text("spells_known", Integer.toString(data.getKnownSpells().size())));
        facts.add(text("loadout", String.join(", ", java.util.Arrays.stream(data.getLoadout())
                .map(id -> id == null ? "—" : id.substring(id.indexOf(':') + 1)).toList())));
        data.getKnownSpells().stream().sorted().forEach(id -> {
            Spell spell = Spells.byId(id);
            String value = String.format(Locale.ROOT, "%.0f%% · %s · %d casts", data.getSpellProficiency(id) * 100f,
                    data.getMasteryTier(id).name().toLowerCase(Locale.ROOT), data.getCastCount(id));
            items.add(spell == null ? new Item(id, id, false, value, true)
                    : new Item(id, spell.getDisplayName(), true, value, true));
        });
        Spells.all().stream().filter(spell -> !data.knowsSpell(spell.getId()))
                .sorted(Comparator.comparing(Spell::getId))
                .forEach(spell -> options.add(new Option(spell.getId(), spell.getDisplayName(), true)));
    }

    private static void effects(ServerPlayer target, List<AdminSpellFact> facts, List<Item> items, List<Option> options) {
        facts.add(text("effects", Integer.toString(target.getActiveEffects().size())));
        for (MobEffectInstance instance : target.getActiveEffects()) {
            Identifier id = BuiltInRegistries.MOB_EFFECT.getKey(instance.getEffect().value());
            String duration = instance.isInfiniteDuration() ? "∞" : (instance.getDuration() / 20) + "s";
            items.add(new Item(id == null ? "" : id.toString(), instance.getEffect().value().getDescriptionId(), true,
                    "level " + (instance.getAmplifier() + 1) + " · " + duration + (instance.isAmbient() ? " · ambient" : ""),
                    id != null));
        }
        for (MobEffect effect : BuiltInRegistries.MOB_EFFECT) {
            Identifier id = BuiltInRegistries.MOB_EFFECT.getKey(effect);
            if (id != null && !effect.isInstantenous()) {
                options.add(new Option(id.toString(), effect.getDescriptionId(), true));
            }
        }
        options.sort(Comparator.comparing(Option::id));
    }

    private static void ministry(MinecraftServer server, ServerPlayer target, List<AdminSpellFact> facts, List<Item> items) {
        PlayerMinistryRecord record = MinistryRecords.get(target);
        facts.add(keyed("ministry_module", FACT + (ModuleManager.isEnabled(Module.MINISTRY) ? "on" : "off")));
        facts.add(keyed("trace_active", FACT + (TraceService.isActive() ? "on" : "off")));
        facts.add(keyed("wanted", wantedKey(record)));
        facts.add(text("notoriety", String.format(Locale.ROOT, "%.1f / %.0f", record.notoriety(),
                PlayerMinistryRecord.MAX_NOTORIETY)));
        facts.add(keyed("rank", keyOf(record.rank().displayName())));
        facts.add(keyed("fugitive", FACT + (record.fugitive() ? "yes" : "no")));
        facts.add(text("sentence", record.isServingSentence() ? (record.sentenceTicks() / 20) + "s" : "—"));
        facts.add(text("fine", money(MinistryFines.owed(target))));
        facts.add(keyed("underage", FACT + (MinistryTrace.isUnderage(target) ? "yes" : "no")));
        facts.add(keyed("wand_confiscated", FACT + (MinistryTrace.wandConfiscated(target) ? "yes" : "no")));
        at.koopro.wizardsandbeasts.ministry.trace.Dossier dossier = MinistryCaseData.get(server).dossier(target.getUUID());
        facts.add(keyed("open_case", FACT + (dossier.openCase().isPresent() ? "yes" : "no")));
        facts.add(text("conduct", Integer.toString(record.conduct())));
        long now = MinistryTrace.now(server);
        StringBuilder suspended = new StringBuilder();
        record.suspensions().forEach((type, until) -> {
            if (now < until) {
                suspended.append(suspended.isEmpty() ? "" : ", ").append(type.getSerializedName());
            }
        });
        facts.add(text("suspensions", suspended.isEmpty() ? "—" : suspended.toString()));
        dossier.openCase().ifPresent(open -> {
            facts.add(text("case", "#" + open.caseId() + " · " + open.stage().getSerializedName()
                    + (open.cold() ? " · cold" : "") + (open.failedToAppear() ? " · failed to appear" : "")
                    + " · searches " + open.searches()));
            facts.add(text("case_auror", open.aurorAt(now).map(id -> {
                ServerPlayer holder = server.getPlayerList().getPlayer(id);
                return holder == null ? id.toString() : holder.getGameProfile().name();
            }).orElse("—")));
            MinistryCaseData data = MinistryCaseData.get(server);
            for (long id : open.incidents()) {
                at.koopro.wizardsandbeasts.ministry.trace.Incident incident = data.incident(id);
                if (incident == null) {
                    continue;
                }
                StringBuilder provenance = new StringBuilder();
                for (at.koopro.wizardsandbeasts.ministry.trace.Evidence item : data.evidence(id)) {
                    provenance.append(provenance.isEmpty() ? "" : ", ").append(item.kind().getSerializedName())
                            .append(item.sourceLabel().isEmpty() ? "" : "(" + item.sourceLabel() + ")");
                }
                items.add(new Item("incident_" + id, incident.spellId() + " #" + id, false,
                        incident.legalClass().getSerializedName() + "/" + incident.exposure().getSerializedName()
                                + " · evidence " + data.strength(id) + "/"
                                + at.koopro.wizardsandbeasts.ministry.trace.EvidenceRules.standardFor(incident.legalClass())
                                + (provenance.isEmpty() ? "" : " · " + provenance), false));
            }
        });
        dossier.lastCase().ifPresent(closed -> facts.add(text("last_ruling", closed.ruling().verdict()
                .getSerializedName() + (closed.appeal() == at.koopro.wizardsandbeasts.ministry.trace.ClosedCase.Appeal.NONE
                ? "" : " · appeal " + closed.appeal().getSerializedName()))));
        for (Map.Entry<MagicalOffence, Integer> offence : record.offencesByWeight().entrySet()) {
            items.add(new Item(offence.getKey().name().toLowerCase(Locale.ROOT), keyOf(offence.getKey().displayName()), true,
                    "×" + offence.getValue(), false));
        }
    }

    private static void economy(AdminContext actor, ServerPlayer target, List<AdminSpellFact> facts, List<Item> items) {
        PlayerVaultData vault = PlayerAdminService.vault(target);
        facts.add(keyed("gringotts_module", FACT + (ModuleManager.isEnabled(Module.GRINGOTTS) ? "on" : "off")));
        facts.add(text("galleons", Long.toString(vault.getGalleons())));
        facts.add(text("sickles", Long.toString(vault.getSickles())));
        facts.add(text("knuts", Long.toString(vault.getKnuts())));
        facts.add(text("balance", money(vault.getTotalInKnuts())));
        facts.add(text("fine", money(MinistryFines.owed(target))));
        facts.add(keyed("money_authority", FACT + (actor.canModify(AdminCapability.MONEY) ? "yes" : "no")));
        // The player's last money movements, newest first: where a balance came from (currency.billing.MoneyJournal).
        var journal = target.getData(ModAttachments.MONEY_JOURNAL.get()).entries();
        for (int i = journal.size() - 1; i >= 0; i--) {
            var entry = journal.get(i);
            MoneyFlow flow = MoneyFlow.byId(entry.flow());
            boolean in = flow != null && flow.credits() == entry.knuts() >= 0;
            items.add(new Item("journal_" + i, flow == null ? entry.flow() : flow.translationKey(), flow != null,
                    (in ? "+" : "−") + money(Math.abs(entry.knuts())), false));
        }
    }

    private static void debug(ServerPlayer target, List<AdminSpellFact> facts, List<Item> items) {
        PlayerSpellData spells = PlayerAdminService.spellData(target);
        PlayerHeritageData heritage = HeritageAPI.getData(target);
        facts.add(text("uuid", target.getUUID().toString()));
        facts.add(keyed("debug_mode", FACT + (DebugModeService.isEnabled(target) ? "on" : "off")));
        facts.add(text("active_form", heritage.getActiveFormId() == null ? "—" : heritage.getActiveFormId()));
        facts.add(keyed("consistency", FACT + (HeritageAPI.hasHeritageSelected(target) == heritage.hasHeritageSelected()
                ? "consistent" : "mismatch")));
        facts.add(text("sync_corrections", Integer.toString(spells.getSyncCorrections())));
        facts.add(text("cooldowns", Integer.toString(spells.getCooldowns().size())));
        facts.add(text("web_taught", Integer.toString(SkillSystemAPI.getSkillData(target).getWebTaughtSpells().size())));
        spells.getRejectCounts().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry ->
                items.add(new Item(entry.getKey(), entry.getKey(), false, "×" + entry.getValue(), false)));
    }

    /** Lycanthropy / Obscurus: which one (a player carries one at most) and its live state. */
    private static void conditions(ServerPlayer target, List<AdminSpellFact> facts) {
        PlayerHeritageData data = HeritageAPI.getData(target);
        ConditionOrigin origin = data.getCondition();
        if (origin == null) {
            facts.add(keyed("condition", FACT + "none"));
            return;
        }
        facts.add(keyed("condition", origin.condition().getTranslationKey()));
        facts.add(keyed("condition_origin", origin.getTranslationKey()));
        facts.add(text("form_state", data.getTransformationState().name().toLowerCase(Locale.ROOT)));
        facts.add(text("active_form", data.getActiveFormId() == null || data.getActiveFormId().isEmpty()
                ? "—" : data.getActiveFormId()));
        if (!origin.traits().isEmpty()) {
            facts.add(text("condition_traits", String.join(", ", origin.traits())));
        }
        long dayTime = target.level().getDayTime();
        if (WerewolfRules.isWerewolf(data)) {
            facts.add(text("moon_phase", WerewolfRules.moonPhase(dayTime) + (WerewolfRules.moonPhase(dayTime)
                    == WerewolfRules.FULL_MOON ? " (full)" : "")));
            facts.add(keyed("transformed", FACT + (WerewolfRules.isTransformed(data) ? "yes" : "no")));
            facts.add(keyed("loss_of_control", FACT + (WerewolfState.isLossOfControl(data) ? "yes" : "no")));
            facts.add(keyed("feral", FACT + (WerewolfRules.isFeral(target) ? "yes" : "no")));
            facts.add(keyed("wolfsbane", FACT + (WerewolfRules.hasWolfsbane(target) ? "yes" : "no")));
            facts.add(text("moon_exposure", Integer.toString(WerewolfState.getExposure(data))));
            var form = at.koopro.wizardsandbeasts.form.control.FormController.state(target);
            long left = form.phase().shifting()
                    ? form.phaseStart() + form.phaseTicks() - target.level().getGameTime() : -1;
            facts.add(text("next_transform", left >= 0 ? Math.max(0, left / 20) + "s" : "—"));
        }
        if (ObscurialRules.isObscurial(data)) {
            facts.add(keyed("dark_form", FACT + (ObscurialRules.isDarkForm(data) ? "yes" : "no")));
            facts.add(text("obscurial_drain", String.format(Locale.ROOT, "%.1f", ObscurialResourceManager.getDrain(target))));
            facts.add(text("obscurial_charge", String.format(Locale.ROOT, "%.1f", ObscurialResourceManager.getCharge(target))));
            facts.add(text("obscurial_stress", String.format(Locale.ROOT, "%.1f", ObscurialResourceManager.getStress(target))));
            long lockout = ObscurialResourceManager.getLockoutUntilTick(target) - target.level().getGameTime();
            facts.add(text("obscurial_lockout", lockout > 0 ? (lockout / 20) + "s" : "—"));
        }
    }

    /** Every wand the player carries, and the one that answers to them first. */
    private static void wand(ServerPlayer target, List<AdminSpellFact> facts, List<Item> items) {
        UUID self = target.getUUID();
        ItemStack own = ItemStack.EMPTY;
        int carried = 0;
        for (int slot = 0; slot < target.getInventory().getContainerSize(); slot++) {
            ItemStack stack = target.getInventory().getItem(slot);
            if (!(stack.getItem() instanceof WandItem)) {
                continue;
            }
            carried++;
            Optional<UUID> master = WandComponents.getMaster(stack);
            boolean mine = master.isPresent() && master.get().equals(self);
            if (mine && own.isEmpty()) {
                own = stack;
            }
            items.add(new Item("slot_" + slot, stack.getHoverName().getString(), false,
                    describe(stack) + " · " + WandAllegianceService.stateFor(self, stack).name().toLowerCase(Locale.ROOT)
                            + (mine ? " · master" : master.isPresent() ? " · answers to another" : ""), false));
        }
        facts.add(text("wands_carried", Integer.toString(carried)));
        if (own.isEmpty()) {
            facts.add(keyed("own_wand", FACT + "none"));
            return;
        }
        facts.add(text("own_wand", own.getHoverName().getString()));
        facts.add(text("wand_wood", path(WandComponents.getWood(own))));
        facts.add(text("wand_core", path(WandComponents.getCore(own))));
        Float length = WandComponents.getLength(own);
        facts.add(text("wand_length", length == null ? "—" : String.format(Locale.ROOT, "%.1f\"", length)));
        facts.add(text("wand_flexibility", WandComponents.getFlexibility(own) == null ? "—"
                : WandComponents.getFlexibility(own).getSerializedName()));
        facts.add(text("wand_bond", WandAllegianceService.stateFor(self, own).name().toLowerCase(Locale.ROOT)));
        facts.add(text("wand_allegiance", String.format(Locale.ROOT, "%.2f", WandComponents.getAllegianceScore(own))));
        facts.add(text("wand_integrity", String.format(Locale.ROOT, "%.0f%%", WandComponents.getIntegrity(own) * 100f)));
        facts.add(text("wand_corruption", String.format(Locale.ROOT, "%.0f%%", WandComponents.getCorruption(own) * 100f)));
        facts.add(text("wand_casts", Integer.toString(WandComponents.getCastCount(own))));
        facts.add(keyed("elder_wand", FACT + (WandAllegianceService.isElderWand(own) ? "yes" : "no")));
    }

    private static String describe(ItemStack wand) {
        Float length = WandComponents.getLength(wand);
        return path(WandComponents.getWood(wand)) + " / " + path(WandComponents.getCore(wand))
                + (length == null ? "" : String.format(Locale.ROOT, " / %.1f\"", length));
    }

    private static String path(@Nullable Identifier id) {
        return id == null ? "—" : id.getPath();
    }

    /** Career, rank and pay; vocation; build; exam results. */
    private static void profession(ServerPlayer target, List<AdminSpellFact> facts, List<Item> items) {
        PlayerProfessionData profession = target.getData(ModAttachments.PROFESSION_DATA.get());
        facts.add(profession.profession() == null ? keyed("profession", FACT + "none")
                : keyed("profession", profession.profession().translationKey()));
        CareerView career = CareerProgression.view(target);
        if (career.state() != CareerView.NO_CAREER) {
            facts.add(keyed("career_rank", keyOf(career.rank())));
            if (career.state() == CareerView.TRACK) {
                facts.add(text("career_xp", career.xp() + " / " + career.nextXp() + " (rank " + (career.rankIndex() + 1)
                        + " of " + career.rankCount() + ")"));
            }
            facts.add(text("career_wage", money(career.wageKnuts())));
            facts.add(text("career_contracts", career.active().size() + " active · " + career.offers().size() + " offered"));
            for (CareerView.GoalLine goal : career.goals()) {
                items.add(new Item("goal", keyOf(goal.text()), true, goal.progress() + " / " + goal.target()
                        + (goal.met() ? " ✓" : ""), false));
            }
        }
        Optional<Identifier> vocation = VocationHelper.getPrimary(target);
        facts.add(text("vocation", vocation.map(Identifier::getPath).orElse("—")));
        BuildProfile build = Builds.profileOf(target);
        facts.add(build.current() == null ? keyed("build", FACT + "none")
                : keyed("build", build.current().nameKey()));
        facts.add(text("build_status", build.status().name().toLowerCase(Locale.ROOT)));
        for (BuildProfile.PathwayProgress pathway : build.pathways()) {
            StringBuilder tiers = new StringBuilder();
            for (BuildTier tier : BuildTier.values()) {
                tiers.append(tiers.isEmpty() ? "" : " · ").append(tier.name().toLowerCase(Locale.ROOT)).append(' ')
                        .append(pathway.count(tier)).append('/').append(pathway.size(tier));
            }
            items.add(new Item(pathway.archetype().id().toString(), pathway.archetype().nameKey(), true,
                    "score " + pathway.score() + " · " + tiers + (pathway.capstoneHeld() ? " · capstone" : ""), false));
        }
        PlayerOWLData owl = target.getData(ModAttachments.OWL_DATA.get());
        facts.add(text("owl_sittings", owl.sittings() + " O.W.L. · " + owl.newtSittings() + " N.E.W.T."));
        grades(items, "O.W.L.", owl.grades());
        grades(items, "N.E.W.T.", owl.newtGrades());
        var education = EducationService.view(target);
        facts.add(keyed("exam_sitting", FACT + (education.sitting() == null ? "no" : "yes")));
        facts.add(keyed("may_sit", FACT + (education.maySitOwl() || education.maySitNewt() ? "yes" : "no")));
    }

    private static void grades(List<Item> items, String level, Map<OWLSubject, OWLGrade> grades) {
        grades.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry ->
                items.add(new Item(level + "_" + entry.getKey().name().toLowerCase(Locale.ROOT),
                        entry.getKey().translationKey(), true, level + " · " + entry.getValue().name(), false)));
    }

    /** The player's companions, alive or remembered, from their roster (works for creatures in unloaded chunks too). */
    private static void creatures(AdminContext actor, ServerPlayer target, List<AdminSpellFact> facts, List<Item> items) {
        CompanionRoster roster = target.getData(ModAttachments.COMPANION_ROSTER.get());
        long alive = roster.entries().values().stream().filter(CompanionRoster.Entry::alive).count();
        facts.add(text("companions", alive + " alive · " + (roster.entries().size() - alive) + " remembered"));
        facts.add(text("trusted_hostile", roster.trusted().size() + " trusted · " + roster.hostile().size() + " hostile"));
        boolean positions = PlayerAdminService.maySeeLocation(actor);
        roster.entries().forEach((id, entry) -> items.add(new Item(id.toString(),
                (entry.name().isEmpty() ? entry.species().getPath() : entry.name() + " (" + entry.species().getPath() + ")"),
                false, entry.stage().name().toLowerCase(Locale.ROOT) + " · bond " + entry.bond() + "/" + entry.maxBond()
                        + String.format(Locale.ROOT, " · ♥ %.0f/%.0f", entry.health(), entry.maxHealth())
                        + " · " + entry.mode().name().toLowerCase(Locale.ROOT)
                        + (entry.alive() ? "" : " · gone")
                        + (positions ? " · " + entry.dimension() + " " + entry.x() + " " + entry.y() + " " + entry.z() : ""),
                false)));
    }

    private static String wantedKey(PlayerMinistryRecord record) {
        return keyOf(record.wantedLevel().displayName());
    }

    private static String keyOf(Component component) {
        return component.getContents() instanceof TranslatableContents translatable ? translatable.getKey()
                : component.getString();
    }

    private static AdminSpellFact keyed(String label, String valueKey) {
        return new AdminSpellFact(FACT + label, valueKey, true);
    }

    private static AdminSpellFact text(String label, String value) {
        return new AdminSpellFact(FACT + label, value, false);
    }
}
