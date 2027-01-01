package at.koopro.wizardsandbeasts.journey;

import at.koopro.wizardsandbeasts.education.exam.OWLExaminationHandler;
import at.koopro.wizardsandbeasts.feedback.NoticeKind;
import at.koopro.wizardsandbeasts.feedback.PlayerFeedback;
import at.koopro.wizardsandbeasts.heritage.data.PlayerHeritageData;
import at.koopro.wizardsandbeasts.heritage.data.PlayerProfessionData;
import at.koopro.wizardsandbeasts.heritage.obscurial.ObscurialRules;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.network.journey.ApprenticePathS2CPayload;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.settlement.SettlementNames;
import at.koopro.wizardsandbeasts.settlement.VillageCharts;
import at.koopro.wizardsandbeasts.spell.core.Spell;
import at.koopro.wizardsandbeasts.spell.core.SpellCategory;
import at.koopro.wizardsandbeasts.spell.core.Spells;
import at.koopro.wizardsandbeasts.spell.learning.SpellLearningEligibility;
import at.koopro.wizardsandbeasts.spell.learning.SpellSource;
import at.koopro.wizardsandbeasts.spell.learning.book.SpellBookStacks;
import at.koopro.wizardsandbeasts.spell.learning.book.SpellBooks;
import at.koopro.wizardsandbeasts.util.PlayerScopedState;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Hands out {@link Lead}s: a keeper asked for advice names one, and the Homework Planner keeps it until it is of no more
 * use. Nothing is told unasked. An innkeeper knows something of everything; a bookseller knows the next spell.
 */
@NullMarked
public final class Leads {

    /** The topic an innkeeper answers with whichever lead comes next. */
    public static final String ADVICE = "advice";
    /** The topic a bookseller answers with the next spell and its book. */
    public static final String NEXT_SPELL = "next_spell";

    private static final String KEY = "journey.wizards_and_beasts.lead.";

    /** What each player was told last, so the answer stays on the board while the board is redrawn. */
    private static final PlayerScopedState<Lead> TOLD = PlayerScopedState.create("lead_told");

    private Leads() {}

    private static boolean isLeadTopic(String topic) {
        return topic.equals(ADVICE) || topic.equals(NEXT_SPELL);
    }

    private static List<Lead> tellable(ServerPlayer player, String topic) {
        List<Lead> open = Lead.open(facts(player));
        return topic.equals(NEXT_SPELL) ? open.stream().filter(lead -> lead == Lead.SPELL).toList() : open;
    }

    /** False only for a topic that asks for a lead when there is none to give. */
    public static boolean worthAsking(ServerPlayer player, String topic) {
        return !isLeadTopic(topic) || !tellable(player, topic).isEmpty();
    }

    /** {@code player} asked about {@code topic}: if that is advice, one lead is chosen, noted and sent to the planner. */
    public static void asked(ServerPlayer player, String topic) {
        if (!isLeadTopic(topic)) {
            return;
        }
        PathRecord record = ApprenticePathService.record(player);
        Lead lead = Lead.tell(tellable(player, topic), record.heard(), TOLD.get(player.getUUID()));
        if (lead == null) {
            return;
        }
        TOLD.put(player.getUUID(), lead);
        if (!record.heard(lead)) {
            player.setData(ModAttachments.APPRENTICE_PATH.get(), record.hearing(lead));
            PlayerFeedback.toast(player, NoticeKind.DISCOVERY, Component.translatable(KEY + "noted"),
                    Component.translatable(KEY + lead.id()));
        }
        if (lead == Lead.VILLAGE) {
            VillageCharts.offer(player);
        }
        ApprenticePathService.sync(player);
    }

    /** The keeper's answer to a lead topic, or null for any other topic and once the lead is of no more use. */
    public static @Nullable Component answer(ServerPlayer player, String topic) {
        Lead lead = isLeadTopic(topic) ? TOLD.get(player.getUUID()) : null;
        return lead == null || !tellable(player, topic).contains(lead) ? null : text(player, lead, "said");
    }

    /** The leads told to this player that are still open, for the planner. */
    public static List<ApprenticePathS2CPayload.LeadLine> kept(ServerPlayer player) {
        PathRecord record = ApprenticePathService.record(player);
        if (record.heard().isEmpty()) {
            return List.of();
        }
        List<ApprenticePathS2CPayload.LeadLine> out = new ArrayList<>();
        for (Lead lead : Lead.open(facts(player))) {
            if (record.heard(lead)) {
                out.add(new ApprenticePathS2CPayload.LeadLine(lead.id(), text(player, lead, "body")));
            }
        }
        return out;
    }

    private static Component text(ServerPlayer player, Lead lead, String voice) {
        NextSpell next = lead == Lead.SPELL ? nextSpell(player) : null;
        if (next == null) {
            return Component.translatable(KEY + lead.id() + "." + voice);
        }
        Spell spell = Spells.byId(next.spell());
        Component name = Component.translatable(spell.getDisplayName());
        Component book = SpellBookStacks.of(next.book()).getHoverName();
        if (next.ready() && carries(player, spell)) {
            return Component.translatable(KEY + "spell.owned." + voice, name, book);
        }
        return next.ready() ? Component.translatable(KEY + "spell." + voice, name, book)
                : Component.translatable(KEY + "spell.later." + voice, name, book,
                        SpellLearningEligibility.evaluate(player, spell).why());
    }

    /** Whether a book that teaches {@code spell} is in the pack already: then nobody sends them to buy one. */
    private static boolean carries(ServerPlayer player, Spell spell) {
        return player.getInventory().contains(stack -> SpellSource.teaches(stack, spell.getId()));
    }

    static Lead.Facts facts(ServerPlayer player) {
        if (!ApprenticePathService.begun(player)) {
            return new Lead.Facts(false, false, false, false, false, false, false);
        }
        var exams = player.getData(ModAttachments.OWL_DATA.get());
        PlayerProfessionData career = player.getData(ModAttachments.PROFESSION_DATA.get());
        return new Lead.Facts(true, ModuleManager.isEnabled(Module.OWLS), exams.examTaken(),
                OWLExaminationHandler.careerOpen(exams, career), nextSpell(player) != null,
                ModuleManager.isEnabled(Module.SETTLEMENTS) && VillageCharts.exists(player.level().getServer()),
                player.getData(ModAttachments.KNOWN_PLACES.get()).has(SettlementNames.HOGSMEADE));
    }

    /** The next spell a book on the open shelf could teach this player; the restricted ones nobody recommends. */
    static @Nullable NextSpell nextSpell(ServerPlayer player) {
        List<NextSpell.Shelved> shelf = new ArrayList<>();
        for (String id : SpellBooks.SHIPPED) {
            SpellBooks.Book book = SpellBooks.get(id);
            if (book != null && !book.restricted()) {
                shelf.add(new NextSpell.Shelved(id, book.chapters()));
            }
        }
        return NextSpell.pick(shelf, id -> standing(player, Spells.byId(id)));
    }

    private static NextSpell.Standing standing(ServerPlayer player, @Nullable Spell spell) {
        PlayerHeritageData heritage = player.getData(ModAttachments.HERITAGE_DATA.get());
        if (spell == null || !spell.isImplemented() || !heritage.canUseWand() || !heritage.canCast()
                || ObscurialRules.isObscurialAbility(spell) || !ObscurialRules.canHeritageUseSpell(heritage, spell)
                || spell.getCategory() == SpellCategory.DARK_ARTS && !ModuleManager.isEnabled(Module.DARK_ARTS)
                || spell.getRequiredProfessionId() != null && !spell.getRequiredProfessionId().isBlank()) {
            return NextSpell.Standing.NEVER;
        }
        if (player.getData(ModAttachments.SPELL_DATA.get()).knowsSpell(spell.getId())) {
            return NextSpell.Standing.KNOWN;
        }
        return SpellLearningEligibility.evaluate(player, spell).learnable()
                ? NextSpell.Standing.READY : NextSpell.Standing.LOCKED;
    }
}
