package at.koopro.wizardsandbeasts.client.gui.character.tab;

import at.koopro.wizardsandbeasts.bestiary.DiscoveryTier;
import at.koopro.wizardsandbeasts.client.bestiary.ClientBestiaryCache;
import at.koopro.wizardsandbeasts.client.career.ClientCareerState;
import at.koopro.wizardsandbeasts.client.companion.ClientCompanionState;
import at.koopro.wizardsandbeasts.client.currency.state.ClientVaultDataState;
import at.koopro.wizardsandbeasts.client.education.ClientEducationState;
import at.koopro.wizardsandbeasts.client.gui.WizardsMetrics;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.chamber.ChamberStage;
import at.koopro.wizardsandbeasts.client.journey.ClientApprenticePathState;
import at.koopro.wizardsandbeasts.client.gui.character.SheetCaches;
import at.koopro.wizardsandbeasts.client.gui.character.SheetTab;
import at.koopro.wizardsandbeasts.client.gui.character.SheetWand;
import at.koopro.wizardsandbeasts.client.gui.character.widget.ActiveEffectsWidget;
import at.koopro.wizardsandbeasts.client.gui.character.widget.HeritageBlockWidget;
import at.koopro.wizardsandbeasts.client.gui.character.widget.ProgressCard;
import at.koopro.wizardsandbeasts.client.gui.character.widget.SheetDraw;
import at.koopro.wizardsandbeasts.client.gui.ui.Ui;
import at.koopro.wizardsandbeasts.client.gui.ui.UiSurface;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.client.gui.ui.UiTooltips;
import at.koopro.wizardsandbeasts.client.location.ClientPlaceStandingState;
import at.koopro.wizardsandbeasts.client.ministry.state.ClientMinistryRecordState;
import at.koopro.wizardsandbeasts.client.skill.state.ClientSkillDataState;
import at.koopro.wizardsandbeasts.client.standing.state.ClientStandingState;
import at.koopro.wizardsandbeasts.creature.companion.CompanionRoster;
import at.koopro.wizardsandbeasts.creature.companion.CompanionCommand;
import at.koopro.wizardsandbeasts.currency.vault.CurrencyHelper;
import at.koopro.wizardsandbeasts.education.EducationView;
import at.koopro.wizardsandbeasts.broom.fitting.BroomWear;
import at.koopro.wizardsandbeasts.item.broom.BroomItem;
import at.koopro.wizardsandbeasts.journey.PathStep;
import at.koopro.wizardsandbeasts.journey.PathText;
import at.koopro.wizardsandbeasts.location.PlaceStanding;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.network.career.CareerActionC2SPayload;
import at.koopro.wizardsandbeasts.network.companion.CompanionActionC2SPayload;
import at.koopro.wizardsandbeasts.network.education.EducationActionC2SPayload;
import at.koopro.wizardsandbeasts.network.location.PlaceStandingsC2SPayload;
import at.koopro.wizardsandbeasts.career.track.CareerView;
import at.koopro.wizardsandbeasts.skill.build.BuildProfile;
import at.koopro.wizardsandbeasts.skill.build.BuildTier;
import at.koopro.wizardsandbeasts.spell.core.Proficiency;
import at.koopro.wizardsandbeasts.standing.StandingAxis;
import at.koopro.wizardsandbeasts.wand.WandComponents;
import at.koopro.wizardsandbeasts.wand.WandLoreNames;
import at.koopro.wizardsandbeasts.wand.allegiance.WandAllegianceService;
import at.koopro.wizardsandbeasts.wand.allegiance.WandBondState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The sheet's first page: what to do next, and what this wizard is becoming.
 *
 * <p>Top to bottom: the step to take now (the Apprentice's Path, then the Chamber), one card per road they are
 * walking — magic, wand, skills, education, profession, creatures, reputation, travel — and under them the smaller
 * facts: conditions and traits, the vault, the effects on them now and what their heritage means in play. The house
 * and the Patronus hang on the wall beside the page. Each card is a summary and a link: it opens the page that holds
 * the detail. This is the only page that says what comes next, so there is one place to look for it.
 *
 * <p>Every number comes from state the server synced or a view it built; the cards only choose which numbers to put
 * side by side. They are rebuilt a few times a second, not every frame, and the expensive derivations underneath
 * them ({@link SheetCaches}) only when a sync lands. A card whose system is switched off, or has nothing yet, says so
 * and says how that changes — it never fills itself with a placeholder number.
 */
@NullMarked
public final class IdentityTab extends ScrollingTab {

    private static final UiSurface S = UiSurface.BOARD;
    private static final String KEY = "gui.wizards_and_beasts.character_sheet.identity.";
    private static final String CARD = KEY + "card.";
    /** Frames between card rebuilds: about six a second, which is faster than any of their sources changes. */
    private static final int REBUILD_FRAMES = 10;
    private static final int CARD_GAP = 4;

    private final Consumer<SheetTab> navigator;
    private final HeritageProfileSection heritage = new HeritageProfileSection();
    private List<ProgressCard.Content> cards = List.of();
    private int framesSinceBuild = REBUILD_FRAMES;

    /** @param navigator opens another page of the sheet, for the cards */
    public IdentityTab(Consumer<SheetTab> navigator) {
        this.navigator = navigator;
    }

    @Override
    public String translationKey() {
        return "gui.wizards_and_beasts.character_sheet.tab.identity";
    }

    /**
     * Asks for every server-built view the cards summarise. The pages that own them ask again when they are opened;
     * each request is throttled on the server, so opening the sheet costs a handful of small packets, once.
     */
    @Override
    public void onShown() {
        resetScroll();
        framesSinceBuild = REBUILD_FRAMES;
        send(new CareerActionC2SPayload(CareerActionC2SPayload.Action.VIEW, ""));
        send(EducationActionC2SPayload.of(EducationActionC2SPayload.Action.VIEW));
        send(new CompanionActionC2SPayload(new UUID(0, 0), CompanionActionC2SPayload.Action.REFRESH, CompanionCommand.FOLLOW));
        send(new PlaceStandingsC2SPayload());
        heritage.request();
    }

    @Override
    protected int drawContent(GuiGraphics g, Font font, int x, int y, int w, int mouseX, int mouseY) {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.player instanceof LocalPlayer player)) {
            return y;
        }
        if (++framesSinceBuild >= REBUILD_FRAMES) {
            framesSinceBuild = 0;
            cards = buildCards(player);
        }

        // ── the first days: first, because while it is open it is the one thing to do next ──
        y = pathSection(g, font, x, y, w, mouseX, mouseY);

        // ── what they are becoming, all of it at once ──
        int cardW = (w - CARD_GAP) / 2;
        for (int i = 0; i < cards.size(); i++) {
            ProgressCard.Content card = cards.get(i);
            int cardX = x + (i % 2) * (cardW + CARD_GAP);
            int cardY = y + (i / 2) * (ProgressCard.HEIGHT + CARD_GAP);
            boolean hover = hovered(cardX, cardY, cardW, ProgressCard.HEIGHT, mouseX, mouseY);
            ProgressCard.draw(g, font, cardX, cardY, cardW, card, hover);
            if (hover) {
                tooltip(card.tooltip());
            }
            SheetTab target = card.target();
            clickable(cardX, cardY, cardW, ProgressCard.HEIGHT, () -> navigator.accept(target));
        }
        y += (cards.size() + 1) / 2 * (ProgressCard.HEIGHT + CARD_GAP) + WizardsMetrics.SPACE_S;

        // ── the smaller facts ──
        y = SheetDraw.head(g, font, x, y, w, Component.translatable(KEY + "section.who"));
        y = HeritageBlockWidget.draw(g, x, y, w);
        y = vaultRow(g, font, x, y, w);
        y += WizardsMetrics.SPACE_M;

        // ── right now ──
        y = SheetDraw.head(g, font, x, y, w, Component.translatable("gui.wizards_and_beasts.character_sheet.effects"));
        y = ActiveEffectsWidget.draw(g, x, y, w);
        y += WizardsMetrics.SPACE_M;

        // ── what their people mean in play ──
        if (ModuleManager.isEnabled(Module.HERITAGE)) {
            y = SheetDraw.head(g, font, x, y, w, Component.translatable(KEY + "section.heritage"));
            y = heritage.draw(g, font, x, y, w);
        }
        return y;
    }

    /**
     * The Apprentice's Path while it is being walked, at the top of the page: how far along, then the step to take now
     * and how. The whole list of steps is a hover away, so the page leads with the one action rather than a checklist.
     * Gone once every step is done, or when the player has switched the path off (the server then sends no steps).
     */
    private int pathSection(GuiGraphics g, Font font, int x, int y, int w, int mouseX, int mouseY) {
        List<ClientApprenticePathState.Line> lines = ClientApprenticePathState.lines();
        PathStep current = ClientApprenticePathState.current();
        if (current == null) {
            return adventureSection(g, font, x, y, w);
        }
        int done = 0;
        List<Component> steps = new ArrayList<>(lines.size() + 1);
        steps.add(Component.translatable(KEY + "section.path"));
        for (ClientApprenticePathState.Line line : lines) {
            boolean now = line.step() == current;
            if (line.done()) {
                done++;
            }
            steps.add(Component.literal(line.done() ? "✔ " : now ? "▶ " : "• ").append(PathText.title(line.step()))
                    .append(" — ").append(Component.translatable(
                            KEY + "path." + (line.done() ? "done" : now ? "now" : "later"))));
        }
        int h = stepSlip(g, font, x, y, w, Component.translatable(KEY + "path.next", PathText.title(current)),
                Component.translatable(KEY + "path.step", Math.min(done + 1, lines.size()), lines.size()),
                PathText.hint(current));
        if (hovered(x, y, w, h, mouseX, mouseY)) {
            tooltip(steps);
        }
        return y + h + WizardsMetrics.SPACE_M - 1;
    }

    /** A slip with a gilt edge: what to do now, how far along that is, and how to do it. Returns its height. */
    private static int stepSlip(GuiGraphics g, Font font, int x, int y, int w, Component title, Component note,
                                Component how) {
        int textW = w - 12;
        List<FormattedCharSequence> rows = font.split(how, textW);
        int h = 15 + rows.size() * WizardsMetrics.LINE_TIGHT + 3;
        g.fill(x, y, x + w, y + h, WizardsPalette.BOARD_LIGHT);
        g.fill(x, y, x + 2, y + h, WizardsPalette.BOARD_BRASS);
        int noteW = font.width(note);
        UiText.drawFit(g, font, S, title, x + 7, y + 4, textW - noteW - 6, S.heading());
        UiText.drawRight(g, font, S, note, x + w - 5, y + 4, S.ink2());
        for (int i = 0; i < rows.size(); i++) {
            g.drawString(font, rows.get(i), x + 7, y + 15 + i * WizardsMetrics.LINE_TIGHT, S.ink(), false);
        }
        return h;
    }

    /**
     * Once the path is walked and a Chamber has been charted: the adventure's next stage, in the same place the path's
     * next step stood. Gone when the quest has not begun (no chart yet) or the basilisk is slain.
     */
    private static int adventureSection(GuiGraphics g, Font font, int x, int y, int w) {
        ChamberStage next = ClientApprenticePathState.walked() ? ClientApprenticePathState.chamberNext() : null;
        if (next == null) {
            return y;
        }
        return y + stepSlip(g, font, x, y, w, Component.translatable("chamber.wizards_and_beasts.title"),
                Component.translatable(KEY + "section.adventure"), Component.translatable(next.hintKey()))
                + WizardsMetrics.SPACE_M - 1;
    }

    /** What is in the vault. The Ministry's view of the wizard is the Reputation card's. */
    private static int vaultRow(GuiGraphics g, Font font, int x, int y, int w) {
        if (!ModuleManager.isEnabled(Module.GRINGOTTS)) {
            return y;
        }
        var vault = ClientVaultDataState.get();
        long knuts = CurrencyHelper.toKnuts(vault.getGalleons(), vault.getSickles(), vault.getKnuts());
        return Ui.statRow(g, font, S, x, y, w, Component.translatable(KEY + "vault"),
                Component.literal(CurrencyHelper.formatFromKnuts(knuts)));
    }

    // ── cards ─────────────────────────────────────────────────────────────

    private List<ProgressCard.Content> buildCards(LocalPlayer player) {
        return List.of(magicCard(), wandCard(player), buildCard(), educationCard(), professionCard(), creaturesCard(),
                reputationCard(), travelCard(player));
    }

    private static ProgressCard.Content buildCard() {
        SheetTab tab = SheetTab.SKILLS;
        Component title = tab.label();
        if (!ModuleManager.isEnabled(Module.SKILL_TREES)) {
            return off(tab, title);
        }
        BuildProfile profile = SheetCaches.build();
        int points = ClientSkillDataState.get().getSkillPoints();
        // Points waiting to be spent are the one thing here to act on, so they come before the build's name.
        Component value = points > 0 ? Component.translatable(CARD + "build.free", points)
                : profile.current() == null
                ? Component.translatable("gui.wizards_and_beasts.character_sheet.build.status.undecided")
                : shortName(profile.current().nameKey());
        int colour = points > 0 ? S.good() : profile.current() == null ? S.ink2() : S.ink();
        List<Component> tip = new ArrayList<>();
        tip.add(title);
        if (profile.pathways().isEmpty()) {
            tip.add(Component.translatable("gui.wizards_and_beasts.character_sheet.build.empty"));
            tip.add(points(points));
            tip.add(open(tab));
            return new ProgressCard.Content(tab, title, value, colour, Component.translatable(CARD + "build.none"),
                    -1.0f, tip);
        }
        BuildProfile.PathwayProgress top = profile.pathways().getFirst();
        int held = 0;
        int size = 0;
        for (BuildTier tier : BuildTier.values()) {
            held += top.count(tier);
            size += top.size(tier);
        }
        Component road = Component.translatable(top.archetype().nameKey());
        Component detail = top.capstoneHeld()
                ? Component.translatable(CARD + "build.mastered", held, size)
                : Component.translatable(CARD + "build.road", road, held, size);
        for (int i = 0; i < Math.min(3, profile.pathways().size()); i++) {
            BuildProfile.PathwayProgress p = profile.pathways().get(i);
            tip.add(Component.translatable(p.archetype().nameKey()).append(": ").append(Component.translatable(
                    "gui.wizards_and_beasts.character_sheet.build.tiers",
                    p.count(BuildTier.EARLY), p.size(BuildTier.EARLY), p.count(BuildTier.MID), p.size(BuildTier.MID),
                    p.count(BuildTier.ADVANCED), p.size(BuildTier.ADVANCED))));
        }
        tip.add(points(points));
        tip.add(open(tab));
        tip.add(1, detail);
        return new ProgressCard.Content(tab, title, value, colour, detail, size == 0 ? -1.0f : held / (float) size, tip);
    }

    /** A vocation's name as a card has room for it: its short form where it has one. */
    private static Component shortName(String nameKey) {
        String shortKey = nameKey + ".short";
        return Component.translatable(I18n.exists(shortKey) ? shortKey : nameKey);
    }

    private static Component points(int points) {
        return Component.translatable(CARD + "build.points", points);
    }

    private static ProgressCard.Content magicCard() {
        SheetTab tab = SheetTab.MAGIC;
        Component title = tab.label();
        SheetCaches.Spellbook book = SheetCaches.spellbook();
        List<Component> tip = new ArrayList<>();
        tip.add(title);
        if (book.all().isEmpty()) {
            tip.add(Component.translatable(CARD + "magic.none"));
            tip.add(open(tab));
            return new ProgressCard.Content(tab, title, Component.translatable(CARD + "magic.known", 0), S.ink3(),
                    Component.translatable(CARD + "magic.none.short"), -1.0f, tip);
        }
        Component detail = Component.translatable(CARD + "magic.tiers", book.count(Proficiency.MASTERED),
                book.count(Proficiency.PROFICIENT), book.count(Proficiency.NOVICE));
        tip.add(detail);
        tip.add(Component.translatable(CARD + "magic.mastery", Math.round(book.mastery() * 100)));
        SheetCaches.KnownSpell closest = book.closestToNextTier();
        if (closest != null) {
            tip.add(Component.translatable(CARD + "magic.closest", closest.name(), closest.left(),
                    SpellsTab.tierName(closest.nextTier())));
        }
        tip.add(open(tab));
        return new ProgressCard.Content(tab, title, Component.translatable(CARD + "magic.known", book.all().size()),
                S.ink(), detail, book.mastery(), tip);
    }

    private static ProgressCard.Content wandCard(LocalPlayer player) {
        SheetTab tab = SheetTab.WAND;
        Component title = tab.label();
        SheetWand.Found found = SheetWand.find(player);
        List<Component> tip = new ArrayList<>();
        tip.add(title);
        if (!found.present()) {
            tip.add(Component.translatable(CARD + "wand.none"));
            tip.add(open(tab));
            return new ProgressCard.Content(tab, title, Component.translatable(CARD + "none"), S.ink2(),
                    Component.translatable(CARD + "wand.none.short"), -1.0f, tip);
        }
        var stack = found.stack();
        var registries = player.level().registryAccess();
        Component wood = WandLoreNames.wood(registries, WandComponents.getWood(stack));
        Component detail = Component.empty().append(WandLoreNames.wood(registries, WandComponents.getWood(stack)))
                .append(" · ").append(WandLoreNames.core(registries, WandComponents.getCore(stack)));
        tip.add(stack.getHoverName());
        tip.add(detail);
        if (!WandAllegianceService.answersToSomeone(stack)) {
            tip.add(Component.translatable("wandcraft.eligibility.reason.not_attuned"));
            tip.add(open(tab));
            return new ProgressCard.Content(tab, title, wood, S.ink(), Component.translatable(WandTab.STATE + "unchosen"),
                    -1.0f, tip);
        }
        WandBondState state = WandAllegianceService.stateFor(player.getUUID(), stack);
        float bond = state.isMaster() ? WandComponents.getAllegianceScore(stack) : 0.0f;
        tip.add(WandTab.bondSentence(state));
        tip.add(open(tab));
        return new ProgressCard.Content(tab, title,
                Component.empty().append(wood).append(" · ").append(WandTab.stateName(state)), S.ink(), detail, bond, tip);
    }

    private static ProgressCard.Content professionCard() {
        SheetTab tab = SheetTab.PROFESSION;
        Component title = tab.label();
        if (!ModuleManager.isEnabled(Module.OWLS)) {
            return off(tab, title);
        }
        List<Component> tip = new ArrayList<>();
        if (ClientCareerState.version() == 0) {
            return asking(tab, title);
        }
        CareerView view = ClientCareerState.get();
        if (view.state() == CareerView.NO_CAREER) {
            tip.add(title);
            tip.add(Component.translatable("gui.wizards_and_beasts.character_sheet.career.none_hint"));
            tip.add(open(tab));
            return new ProgressCard.Content(tab, title, Component.translatable(CARD + "none"), S.ink2(),
                    Component.translatable(CARD + "profession.none.short"), -1.0f, tip);
        }
        tip.add(view.profession());
        Component wage = Component.translatable(CARD + "profession.wage", CurrencyHelper.formatFromKnuts(view.wageKnuts()));
        if (view.state() == CareerView.FLAT_CAREER) {
            tip.add(wage);
            tip.add(Component.translatable("gui.wizards_and_beasts.character_sheet.career.flat"));
            tip.add(open(tab));
            return new ProgressCard.Content(tab, title, view.profession(), S.ink(), wage, -1.0f, tip);
        }
        boolean top = view.nextXp() < 0;
        Component detail = top ? view.rank().copy()
                : Component.translatable(CARD + "profession.next", view.rank(), view.nextRank());
        tip.add(detail);
        tip.add(wage);
        for (CareerView.GoalLine goal : view.goals()) {
            tip.add(Component.literal(goal.met() ? "✔ " : "• ").append(goal.text())
                    .append(goal.counted() ? " " + Math.min(goal.progress(), goal.target()) + "/" + goal.target() : ""));
        }
        tip.add(open(tab));
        float fraction = top ? 1.0f : view.xp() / (float) Math.max(1, view.nextXp());
        tip.add(1, Component.translatable(CARD + "profession.rank", view.rankIndex() + 1, view.rankCount()));
        return new ProgressCard.Content(tab, title, view.profession(), top ? S.good() : S.ink(), detail, fraction, tip);
    }

    private static ProgressCard.Content educationCard() {
        SheetTab tab = SheetTab.EDUCATION;
        Component title = tab.label();
        if (!ModuleManager.isEnabled(Module.OWLS)) {
            return off(tab, title);
        }
        if (ClientEducationState.version() == 0) {
            return asking(tab, title);
        }
        EducationView view = ClientEducationState.get();
        if (!view.enabled()) {
            return off(tab, title);
        }
        int owls = 0;
        int newts = 0;
        float coursework = 0.0f;
        for (EducationView.SubjectLine line : view.subjects()) {
            if (line.owlRecord() != null && line.owlRecord().passing) {
                owls++;
            }
            if (line.newtRecord() != null && line.newtRecord().passing) {
                newts++;
            }
            int outstanding = line.owl()[2];
            coursework += outstanding <= 0 ? 1.0f : Math.min(1.0f, line.score() / (float) outstanding);
        }
        float fraction = view.subjects().isEmpty() ? -1.0f : coursework / view.subjects().size();
        boolean sitting = view.sitting() != null;
        Component value = sitting ? Component.translatable(CARD + "education.sitting")
                : Component.translatable(CARD + "education.owls", owls);
        List<Component> tip = new ArrayList<>();
        tip.add(title);
        tip.add(Component.translatable(CARD + "education.owls", owls));
        tip.add(Component.translatable(CARD + "education.newts", newts));
        if (fraction >= 0.0f) {
            tip.add(Component.translatable(CARD + "education.coursework", Math.round(fraction * 100)));
        }
        for (Component next : view.next()) {
            tip.add(Component.literal("• ").append(next));
        }
        tip.add(open(tab));
        return new ProgressCard.Content(tab, title, value, sitting ? S.warn() : S.ink(), Component.empty(), fraction, tip);
    }

    private static ProgressCard.Content reputationCard() {
        SheetTab tab = SheetTab.REPUTATION;
        Component title = tab.label();
        List<Component> tip = new ArrayList<>();
        tip.add(title);
        Component ministry = null;
        if (ClientMinistryRecordState.traceActive()) {
            Component band = ClientMinistryRecordState.get().wantedLevel().displayName();
            ministry = Component.translatable(KEY + "ministry").append(": ").append(band);
            tip.add(ministry);
        }
        Component detail = null;
        if (ClientStandingState.hasData()) {
            StandingAxis strongest = null;
            float best = -1.0f;
            for (StandingAxis axis : StandingAxis.values()) {
                float f = Math.abs(ClientStandingState.fractionOf(axis));
                tip.add(axis.displayName().copy().append(": ").append(axis.bandName(ClientStandingState.bandOf(axis))));
                if (f > best) {
                    best = f;
                    strongest = axis;
                }
            }
            if (strongest != null && best > 0.0f) {
                detail = strongest.bandName(ClientStandingState.bandOf(strongest)); // its axis is in the hover card
            }
        }
        int known = 0;
        for (PlaceStanding place : ClientPlaceStandingState.get()) {
            if (place.dealtWith()) {
                known++;
                tip.add(place.name().copy().append(": ").append(place.tier()));
            }
        }
        tip.add(open(tab));
        Component value = known > 0 ? Component.translatable(CARD + "reputation.places", known)
                : Component.translatable(CARD + "reputation.none");
        Component hint = detail != null ? detail : ministry != null ? ministry
                : Component.translatable(CARD + "reputation.none.short");
        return new ProgressCard.Content(tab, title, value, known > 0 ? S.ink() : S.ink2(), hint, -1.0f, tip);
    }

    private static ProgressCard.Content travelCard(LocalPlayer player) {
        SheetTab tab = SheetTab.TRAVEL;
        Component title = tab.label();
        List<Component> tip = new ArrayList<>();
        tip.add(title);
        ItemStack broom = broom(player);
        if (broom.isEmpty()) {
            tip.add(Component.translatable("gui.wizards_and_beasts.travel_tab.no_broom"));
            tip.add(open(tab));
            return new ProgressCard.Content(tab, title, Component.translatable(CARD + "travel.none"), S.ink2(),
                    Component.translatable(CARD + "travel.none.short"), -1.0f, tip);
        }
        BroomWear wear = BroomItem.wearOf(broom);
        tip.add(broom.getHoverName().copy().append(" · ").append(Component.translatable(wear.translationKey())));
        tip.add(open(tab));
        int max = Math.max(1, broom.getMaxDamage());
        return new ProgressCard.Content(tab, title, broom.getHoverName(), S.ink(),
                Component.translatable(wear.translationKey()),
                broom.isDamageableItem() ? 1.0f - broom.getDamageValue() / (float) max : -1.0f, tip);
    }

    /** The first broom in the pack, hands and hotbar first. */
    private static ItemStack broom(LocalPlayer player) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.getItem() instanceof BroomItem) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    private static ProgressCard.Content creaturesCard() {
        SheetTab tab = SheetTab.CREATURES;
        Component title = tab.label();
        if (!ModuleManager.isEnabled(Module.CREATURES)) {
            return off(tab, title);
        }
        CompanionRoster roster = ClientCompanionState.get();
        CompanionRoster.Entry best = null;
        int living = 0;
        for (CompanionRoster.Entry entry : roster.entries().values()) {
            if (!entry.alive()) {
                continue;
            }
            living++;
            if (best == null || entry.bond() / (float) Math.max(1, entry.maxBond())
                    > best.bond() / (float) Math.max(1, best.maxBond())) {
                best = entry;
            }
        }
        List<Component> tip = new ArrayList<>();
        tip.add(title);
        Map<DiscoveryTier, Integer> journal = new EnumMap<>(DiscoveryTier.class);
        for (DiscoveryTier tier : ClientBestiaryCache.get().tiers().values()) {
            journal.merge(tier, 1, Integer::sum);
        }
        tip.add(Component.translatable(CARD + "creatures.journal", journal.getOrDefault(DiscoveryTier.KNOWN, 0),
                journal.values().stream().mapToInt(Integer::intValue).sum()));
        if (best == null) {
            tip.add(Component.translatable("gui.wizards_and_beasts.character_sheet.beasts.none_hint"));
            tip.add(open(tab));
            return new ProgressCard.Content(tab, title, Component.translatable(CARD + "none"), S.ink2(),
                    Component.translatable(CARD + "creatures.none.short"), -1.0f, tip);
        }
        Component bestName = best.name().isEmpty()
                ? Component.translatable(BuiltInRegistries.ENTITY_TYPE.getValue(best.species()).getDescriptionId())
                : Component.literal(best.name());
        MutableComponent detail = bestName.copy().append(" · ").append(Component.translatable(best.stage().key()));
        tip.add(detail);
        tip.add(open(tab));
        tip.add(1, Component.translatable(CARD + "creatures.count", living));
        return new ProgressCard.Content(tab, title, detail, S.ink(), Component.empty(),
                best.bond() / (float) Math.max(1, best.maxBond()), tip);
    }

    // ── helpers ───────────────────────────────────────────────────────────

    /** A card for a system the server has switched off: named, dimmed, and saying so. */
    private static ProgressCard.Content off(SheetTab tab, Component title) {
        Component why = Component.translatable(CARD + "off");
        return new ProgressCard.Content(tab, title, Component.literal("—"), S.ink3(), why, -1.0f,
                List.of(title, UiTooltips.disabledReason(why)));
    }

    /** A card whose view the server has not answered with yet. */
    private static ProgressCard.Content asking(SheetTab tab, Component title) {
        Component why = Component.translatable(CARD + "asking");
        return new ProgressCard.Content(tab, title, Component.empty(), S.ink3(), why, -1.0f, List.of(title, why));
    }

    private static Component open(SheetTab tab) {
        return Component.translatable(CARD + "open", tab.label());
    }

    private static void send(CustomPacketPayload payload) {
        if (Minecraft.getInstance().getConnection() != null) {
            ClientPacketDistributor.sendToServer(payload);
        }
    }
}
