package at.koopro.wizardsandbeasts.client.journey.gui;

import at.koopro.wizardsandbeasts.career.track.CareerView;
import at.koopro.wizardsandbeasts.chamber.ChamberStage;
import at.koopro.wizardsandbeasts.client.career.ClientCareerState;
import at.koopro.wizardsandbeasts.client.education.ClientEducationState;
import at.koopro.wizardsandbeasts.client.gui.character.SheetCaches;
import at.koopro.wizardsandbeasts.client.journey.ClientApprenticePathState;
import at.koopro.wizardsandbeasts.client.spell.state.ClientSpellDataState;
import at.koopro.wizardsandbeasts.currency.vault.CurrencyHelper;
import at.koopro.wizardsandbeasts.education.EducationView;
import at.koopro.wizardsandbeasts.journey.Lead;
import at.koopro.wizardsandbeasts.journey.PathReward;
import at.koopro.wizardsandbeasts.journey.PathStep;
import at.koopro.wizardsandbeasts.journey.PathText;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.network.journey.ApprenticePathS2CPayload;
import at.koopro.wizardsandbeasts.spell.core.Proficiency;
import at.koopro.wizardsandbeasts.spell.proficiency.SpellPractice;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * What the Homework Planner lists, built from state the server already syncs: the next step of the Apprentice's Path
 * (and the Chamber of Secrets after it), the next exam week, the contracts in hand and on offer, and what the next
 * rank asks. One list in the order things are due ({@link PlannerOrder}), and one of what is done. Read-only.
 */
@NullMarked
public final class QuestJournal {

    private static final String KEY = "gui.wizards_and_beasts.journal.";
    private static final long DAY = 24000L;
    /** An exam week further off than this is not homework yet. */
    private static final int EXAM_HORIZON_DAYS = 7;

    /** How a line's status reads: plain, good news, coming up, or due today. */
    public enum Tone { PLAIN, GOOD, SOON, URGENT }

    /** One measure of a task: "Expelliarmus, 44 of 50". */
    public record Bar(Component label, int progress, int target) {
        public float fraction() {
            return target <= 0 ? 0f : Math.clamp(progress / (float) target, 0f, 1f);
        }

        public Component value() {
            return Component.translatable(KEY + "of", Math.min(progress, target), target);
        }
    }

    /**
     * One line of the planner.
     *
     * @param id     what a pin remembers; stable while the task lasts
     * @param icon   an item's id
     * @param status the line under the title
     * @param days   days until it is due, 0 today, or {@link PlannerOrder#NO_DATE}
     */
    public record Entry(String id, String icon, Component title, Component status, Tone tone, Component body,
                        List<Bar> bars, @Nullable Component reward, int days, long key) {
    }

    private QuestJournal() {}

    /** The day the sky shows, as the Daily Prophet dates it. */
    public static long day() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0L : Math.floorDiv(mc.level.getDayTime(), DAY);
    }

    /** What there is to do, the most pressing first. */
    public static List<Entry> todo() {
        List<Entry> out = new ArrayList<>();
        PathStep step = ClientApprenticePathState.current();
        if (step != null) {
            out.add(path(step));
        }
        ChamberStage stage = ClientApprenticePathState.walked() ? ClientApprenticePathState.chamberNext() : null;
        if (stage != null) {
            out.add(new Entry("chamber", "riddles_diary", Component.translatable("chamber.wizards_and_beasts.title"),
                    Component.translatable(KEY + "status.next"), Tone.PLAIN, Component.translatable(stage.hintKey()),
                    List.of(), null, PlannerOrder.NO_DATE,
                    PlannerOrder.key(PlannerOrder.Rank.PATH, false, PlannerOrder.NO_DATE)));
        }
        Entry exam = exam();
        if (exam != null) {
            out.add(exam);
        }
        CareerView career = ClientCareerState.get();
        career.active().forEach(line -> out.add(contract(line, false, career)));
        career.offers().forEach(line -> out.add(contract(line, true, career)));
        if (career.state() == CareerView.TRACK && (career.nextXp() > 0 || !career.goals().isEmpty())) {
            out.add(rank(career));
        }
        for (ApprenticePathS2CPayload.LeadLine line : ClientApprenticePathState.leads()) {
            Lead lead = Lead.byId(line.id());
            // The exam week's own line says more than the advice to sit it.
            if (lead != null && (lead != Lead.EXAMS || exam == null)) {
                out.add(lead(lead, line.body()));
            }
        }
        out.sort(Comparator.comparingLong(Entry::key));
        return List.copyOf(out);
    }

    /** The steps already behind this wizard. Contracts leave no trace once paid. */
    public static List<Entry> done() {
        List<Entry> out = new ArrayList<>();
        for (ClientApprenticePathState.Line line : ClientApprenticePathState.lines()) {
            if (line.done()) {
                out.add(new Entry("path:" + line.step().id(), icon(line.step()), PathText.title(line.step()),
                        Component.translatable(KEY + "status.done"), Tone.GOOD, PathText.hint(line.step()), List.of(),
                        null, PlannerOrder.NO_DATE, 0L));
            }
        }
        return List.copyOf(out);
    }

    /** The rhyme at the foot of the page. */
    public static Component rhyme(List<Entry> todo) {
        PlannerOrder.Mood mood = PlannerOrder.mood(todo.stream().map(Entry::days).toList());
        return Component.translatable(KEY + "rhyme." + mood.name().toLowerCase(Locale.ROOT) + "."
                + PlannerOrder.rhyme(mood, day()));
    }

    // -- the lines -------------------------------------------------------------------------------

    private static Entry path(PathStep step) {
        List<Bar> bars = new ArrayList<>();
        Component status = Component.translatable(KEY + "status.next");
        if (step == PathStep.PRACTICE) {
            SheetCaches.KnownSpell spell = SheetCaches.spellbook().closestToNextTier();
            if (spell != null) {
                int today = ClientSpellDataState.practiceToday(spell.spell().getId());
                bars.add(new Bar(Component.literal(spell.name()), spell.hits(), Proficiency.PROFICIENT.getCastsRequired()));
                bars.add(new Bar(Component.translatable(KEY + "today"), today, SpellPractice.DAILY_PRACTICE));
                status = Component.translatable(KEY + "status.today", today, SpellPractice.DAILY_PRACTICE);
            }
        }
        return new Entry("path:" + step.id(), icon(step), PathText.title(step), status, Tone.PLAIN, PathText.hint(step),
                List.copyOf(bars), pays(step), PlannerOrder.NO_DATE,
                PlannerOrder.key(PlannerOrder.Rank.PATH, false, PlannerOrder.NO_DATE));
    }

    private static Entry lead(Lead lead, Component body) {
        String icon = switch (lead) {
            case EXAMS -> "examination_desk";
            case CAREER -> "galleon";
            case SPELL -> "standard_book_of_spells";
            case VILLAGE -> "butterbeer";
        };
        return new Entry("lead:" + lead.id(), icon, Component.translatable("journey.wizards_and_beasts.lead." + lead.id()),
                Component.translatable(KEY + "status.heard"), Tone.PLAIN, body, List.of(), null, PlannerOrder.NO_DATE,
                PlannerOrder.key(PlannerOrder.Rank.LEAD, false, PlannerOrder.NO_DATE));
    }

    /** What the step pays with the systems this server has on, as the toast will name it. */
    private static @Nullable Component pays(PathStep step) {
        List<PathReward> parts = PathReward.of(step, new PathReward.Systems(ModuleManager.isEnabled(Module.HANDBOOK),
                ModuleManager.isEnabled(Module.SKILL_TREES), ModuleManager.isEnabled(Module.GRINGOTTS)));
        if (parts.isEmpty()) {
            return null;
        }
        MutableComponent out = Component.empty();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) {
                out.append(Component.translatable("journey.wizards_and_beasts.reward.separator"));
            }
            out.append(Component.translatable(parts.get(i).translationKey()));
        }
        return out;
    }

    private static String icon(PathStep step) {
        return switch (step) {
            case ARRIVE -> "sorting_hat";
            case WAND -> "wand";
            case FIRST_LIGHT, OWN_SPELL, PRACTICE -> "standard_book_of_spells";
            case FIRST_WAGE -> "galleon";
            case FIRST_BREW -> "pewter_cauldron";
            case FIRST_FLIGHT -> "cleansweep_seven";
            case FIELD_STUDY -> "monster_book_of_monsters";
        };
    }

    /** The next exam week, once it is near: the N.E.W.T.s for a wizard with a seat, the O.W.L.s until then. */
    private static @Nullable Entry exam() {
        EducationView view = ClientEducationState.get();
        if (!view.enabled() || view.sitting() != null) {
            return null; // the clock on the screen speaks for a sitting in progress
        }
        boolean newt = view.subjects().stream().anyMatch(EducationView.SubjectLine::newtSeat);
        boolean open = newt ? view.maySitNewt() : view.maySitOwl();
        long next = newt ? view.newtNext() : view.owlNext();
        int days = open ? 0 : (int) Math.max(1, next - day());
        if (days > EXAM_HORIZON_DAYS) {
            return null;
        }
        Component level = Component.translatable(newt ? "education.level.newt" : "education.level.owl");
        Component status = open ? Component.translatable(KEY + "status.desk_open")
                : days == 1 ? Component.translatable(KEY + "status.tomorrow")
                : Component.translatable(KEY + "status.in_days", days);
        return new Entry("exam", "enchanted_quill", Component.translatable(KEY + "exam", level), status, Tone.SOON,
                Component.translatable(KEY + "exam.body", level), List.of(), null, days,
                PlannerOrder.key(PlannerOrder.Rank.HELD, false, days));
    }

    private static Entry contract(CareerView.ContractLine line, boolean offer, CareerView career) {
        int days = offer || line.daysLeft() < 0 ? PlannerOrder.NO_DATE : Math.max(0, line.daysLeft() - 1);
        Component status;
        Tone tone = Tone.PLAIN;
        if (offer) {
            status = Component.translatable(KEY + "status.offered");
        } else if (line.ready()) {
            status = Component.translatable(KEY + "status.ready");
            tone = Tone.GOOD;
        } else if (days == 0) {
            status = Component.translatable(KEY + "status.due_today");
            tone = Tone.URGENT;
        } else if (days == PlannerOrder.NO_DATE) {
            status = Component.translatable(KEY + "of", line.progress(), line.target());
        } else {
            status = Component.translatable(KEY + "status.days_left", line.daysLeft());
        }
        Component body = Component.empty().append(line.brief()).append("\n").append(line.objective());
        // What is counted pays by itself; only taking work and handing goods in needs the walk.
        if (!career.atWork() && (offer || line.delivery())) {
            body = Component.empty().append(body).append("\n").append(Component.translatable(
                    KEY + (offer ? "contract.take_at" : "contract.hand_in_at"), career.workplace()))
                    .append("\n").append(career.way());
        }
        List<Bar> bars = offer || line.target() <= 0 ? List.of()
                : List.of(new Bar(Component.translatable(KEY + "progress"), line.progress(), line.target()));
        Component reward = Component.translatable(KEY + "reward",
                CurrencyHelper.formatFromKnuts(line.knuts()), line.xp());
        return new Entry("contract:" + line.id(), "parchment", line.title(), status, tone, body, bars, reward,
                line.ready() ? PlannerOrder.NO_DATE : days,
                PlannerOrder.key(offer ? PlannerOrder.Rank.OFFER : PlannerOrder.Rank.HELD, line.ready(), days));
    }

    /** What the next rank asks, one line with a bar for each demand. */
    private static Entry rank(CareerView view) {
        List<Bar> bars = new ArrayList<>();
        if (view.nextXp() > 0) {
            bars.add(new Bar(Component.translatable(KEY + "career_xp"), view.xp(), view.nextXp()));
        }
        view.goals().forEach(goal -> bars.add(new Bar(goal.text(), goal.progress(), goal.target())));
        long met = bars.stream().filter(b -> b.progress() >= b.target()).count();
        MutableComponent body = Component.translatable(KEY + "goal.body", view.nextRank(), view.profession());
        view.goals().stream().filter(goal -> !goal.met()).map(QuestJournal::where).flatMap(Optional::stream)
                .forEach(where -> body.append("\n").append(where));
        return new Entry("rank", "galleon", view.nextRank(), Component.translatable(KEY + "status.met", met, bars.size()),
                Tone.PLAIN, body,
                List.copyOf(bars), null, PlannerOrder.NO_DATE,
                PlannerOrder.key(PlannerOrder.Rank.HELD, false, PlannerOrder.NO_DATE));
    }

    /** Where a demand is met, for work whose name does not say: the words sit beside the name's own, as {@code .where}. */
    private static Optional<Component> where(CareerView.GoalLine goal) {
        return goal.text().getContents() instanceof TranslatableContents name && I18n.exists(name.getKey() + ".where")
                ? Optional.of(Component.translatable(name.getKey() + ".where")) : Optional.empty();
    }
}
