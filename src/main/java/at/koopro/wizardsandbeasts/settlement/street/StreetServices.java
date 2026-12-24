package at.koopro.wizardsandbeasts.settlement.street;

import at.koopro.wizardsandbeasts.career.track.CareerProgression;
import at.koopro.wizardsandbeasts.currency.billing.GringottsBilling;
import at.koopro.wizardsandbeasts.currency.billing.MoneyFlow;
import at.koopro.wizardsandbeasts.currency.vault.CurrencyHelper;
import at.koopro.wizardsandbeasts.feedback.NoticeKind;
import at.koopro.wizardsandbeasts.feedback.PlayerFeedback;
import at.koopro.wizardsandbeasts.location.LocationPresence;
import at.koopro.wizardsandbeasts.location.LocationService;
import at.koopro.wizardsandbeasts.location.LocationServices;
import at.koopro.wizardsandbeasts.ministry.MinistryRecords;
import at.koopro.wizardsandbeasts.registry.CanonItemRegistry;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import org.jspecify.annotations.NullMarked;

import java.util.List;
import java.util.Random;

/**
 * What the people in the street want of a passer-by, and do for one ({@code locations/street.json}).
 *
 * <ul>
 *   <li><b>first_year_errand</b>: one cheap thing off a school list, for less than it costs and a little good will;</li>
 *   <li><b>interview_modest</b>, <b>interview_boast</b>: two answers to the reporter's question ({@link Interviews});</li>
 *   <li><b>busker_tune</b>: a coin for a tune ({@link BuskerTunes});</li>
 *   <li><b>counterfeit_amulet</b>, at the Ministry's trading standards desk: what the amulet seller sold them.</li>
 * </ul>
 */
@NullMarked
public final class StreetServices {

    private static final String KEY = "street.wizards_and_beasts.";

    private StreetServices() {}

    public static void register(LocationServices.Sink sink) {
        sink.register("first_year_errand", new Errand());
        sink.register("interview_modest", new Interview(false));
        sink.register("interview_boast", new Interview(true));
        sink.register("busker_tune", new Coin());
        sink.register("counterfeit_amulet", new Counterfeit());
    }

    private static StreetRecord record(ServerPlayer player) {
        return player.getData(ModAttachments.STREET.get());
    }

    private static Component money(long knuts) {
        return Component.literal(CurrencyHelper.formatFromKnuts(LocationService.Use.billed() ? knuts : 0L));
    }

    private static void say(ServerPlayer player, LocationService.Use use, Component line) {
        if (LocationPresence.host(player, use.def()) instanceof SettlementNpcEntity npc) {
            npc.say(player, line);
        } else {
            player.sendSystemMessage(line);
        }
    }

    static final class Errand implements LocationService {

        /**
         * Something off the list the Prophet's office across the street sells.
         *
         * @param knuts what the child gives for it: about half of what it costs there
         */
        record Wish(String item, long knuts) {
            Item asItem() {
                return BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("wizards_and_beasts", item));
            }
        }

        static final List<Wish> WISHES = List.of(new Wish("parchment", 5), new Wish("ink_bottle", 10), new Wish("quill", 10));
        private static final float THANKS = 1.0f;

        /** What the first-year is missing this shift. */
        static Wish wish(ServerPlayer player) {
            var server = player.level().getServer();
            return WISHES.get(Shifts.random(server.overworld().getSeed(), Shifts.now(server), 30).nextInt(WISHES.size()));
        }

        @Override
        public Quote quote(ServerPlayer player, Use use) {
            if (record(player).errandShift() == Shifts.now(player.level().getServer())) {
                return Quote.no(Component.translatable(KEY + "errand.done"));
            }
            Wish wish = wish(player);
            Component name = wish.asItem().getDefaultInstance().getHoverName();
            return CareerProgression.carried(player, wish.asItem()) == 0
                    ? Quote.no(Component.translatable(KEY + "errand.wants", name))
                    : Quote.yes(Component.translatable(KEY + "errand.quote", name, money(wish.knuts())));
        }

        @Override
        public boolean perform(ServerPlayer player, Use use) {
            long shift = Shifts.now(player.level().getServer());
            Wish wish = wish(player);
            if (record(player).errandShift() == shift || CareerProgression.carried(player, wish.asItem()) == 0) {
                return false;
            }
            CareerProgression.take(player, wish.asItem(), 1);
            player.setData(ModAttachments.STREET.get(), record(player).ranErrand(shift));
            if (Use.billed()) {
                GringottsBilling.credit(player, MoneyFlow.LOCATION_CONTRACT, wish.knuts());
            }
            Interviews.fame(player, THANKS);
            say(player, use, Component.translatable(KEY + "errand.thanks"));
            return true;
        }
    }

    record Interview(boolean boast) implements LocationService {

        @Override
        public Quote quote(ServerPlayer player, Use use) {
            long day = Interviews.day(player);
            if (record(player).interviewDay() == day) {
                return Quote.no(Component.translatable(KEY + "interview.today"));
            }
            int question = Interviews.question(player, day);
            // The question stands on the first answer's line; the second one follows it on the board.
            return Quote.yes(boast ? Interviews.answer(question, true) : Component.translatable(KEY + "interview.quote",
                    Interviews.asked(question), Interviews.answer(question, false)));
        }

        @Override
        public boolean perform(ServerPlayer player, Use use) {
            long day = Interviews.day(player);
            if (record(player).interviewDay() == day) {
                return false;
            }
            player.setData(ModAttachments.STREET.get(), record(player).interviewed(day, new StreetRecord.Article(
                    Interviews.question(player, day), boast, Shifts.now(player.level().getServer()),
                    StreetRecord.Outcome.UNPRINTED)));
            say(player, use, Component.translatable(KEY + (boast ? "interview.boasted" : "interview.modest")));
            return true;
        }
    }

    static final class Coin implements LocationService {

        @Override
        public Quote quote(ServerPlayer player, Use use) {
            return LocationPresence.host(player, use.def()) instanceof SettlementNpcEntity busker && BuskerTunes.playing(busker)
                    ? Quote.no(Component.translatable(KEY + "busker.playing"))
                    : Quote.yes(Component.translatable(KEY + "busker.quote", money(use.fee())));
        }

        @Override
        public boolean perform(ServerPlayer player, Use use) {
            if (!(LocationPresence.host(player, use.def()) instanceof SettlementNpcEntity busker)
                    || !(busker.level() instanceof ServerLevel level) || BuskerTunes.playing(busker)
                    || !use.charge(player, use.fee())) {
                return false;
            }
            return BuskerTunes.play(level, busker, new Random(level.getGameTime()));
        }
    }

    static final class Counterfeit implements LocationService {

        /** Less than the amulet seller takes for one. */
        static final long REWARD = 58;

        private static Item amulet() {
            return CanonItemRegistry.STREET_AMULET.get();
        }

        @Override
        public Quote quote(ServerPlayer player, Use use) {
            if (record(player).amuletDay() == Interviews.day(player)) {
                return Quote.no(Component.translatable(KEY + "counterfeit.today"));
            }
            return CareerProgression.carried(player, amulet()) == 0 ? Quote.no(Component.translatable(KEY + "counterfeit.none"))
                    : Quote.yes(Component.translatable(KEY + "counterfeit.quote", money(REWARD)));
        }

        @Override
        public boolean perform(ServerPlayer player, Use use) {
            long day = Interviews.day(player);
            if (record(player).amuletDay() == day || CareerProgression.carried(player, amulet()) == 0) {
                return false;
            }
            CareerProgression.take(player, amulet(), 1);
            player.setData(ModAttachments.STREET.get(), record(player).handedIn(day));
            if (Use.billed()) {
                GringottsBilling.credit(player, MoneyFlow.MINISTRY_BOUNTY, REWARD);
            }
            MinistryRecords.mutate(player, file -> file.withConductAdjusted(1));
            PlayerFeedback.toast(player, NoticeKind.SUCCESS, Component.translatable(KEY + "counterfeit.done"),
                    Component.translatable(KEY + "counterfeit.done.body"));
            return true;
        }
    }
}
