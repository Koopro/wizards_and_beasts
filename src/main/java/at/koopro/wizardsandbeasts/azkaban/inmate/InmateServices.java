package at.koopro.wizardsandbeasts.azkaban.inmate;

import at.koopro.wizardsandbeasts.azkaban.data.AzkabanWorldData;
import at.koopro.wizardsandbeasts.azkaban.prison.AzkabanSite;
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
import at.koopro.wizardsandbeasts.registry.ConsumableItemRegistry;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import at.koopro.wizardsandbeasts.settlement.street.Shifts;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * What passes through Azkaban's bars ({@code locations/azkaban_inmates.json}).
 *
 * <ul>
 *   <li><b>petition</b>: a new prisoner's, to be carried to the Ministry, once a week;</li>
 *   <li><b>prison_petition</b>, at the desk of the Head of Magical Law Enforcement: what became of it;</li>
 *   <li><b>old_truth</b>: chocolate for something an old prisoner knows, once a day.</li>
 * </ul>
 */
@NullMarked
public final class InmateServices {

    private static final String KEY = InmateTalk.KEY;
    /** For a petition that was true, and for the errand when it was not. */
    static final long JUST = 493;
    static final long ERRAND = 87;

    private InmateServices() {}

    public static void register(LocationServices.Sink sink) {
        sink.register("petition", new Take());
        sink.register("prison_petition", new HandIn());
        sink.register("old_truth", new OldTruth());
    }

    private static InmateRecord record(ServerPlayer player) {
        return player.getData(ModAttachments.INMATES.get());
    }

    private static void set(ServerPlayer player, InmateRecord record) {
        player.setData(ModAttachments.INMATES.get(), record);
    }

    private static @Nullable SettlementNpcEntity host(ServerPlayer player, LocationService.Use use) {
        return LocationPresence.host(player, use.def()) instanceof SettlementNpcEntity npc ? npc : null;
    }

    static final class Take implements LocationService {

        private static long week(ServerPlayer player) {
            return Inmates.week(Shifts.now(player.level().getServer()));
        }

        @Override
        public Quote quote(ServerPlayer player, Use use) {
            return record(player).petitionWeek() == week(player) ? Quote.no(Component.translatable(KEY + "petition.week"))
                    : Quote.yes(Component.translatable(KEY + "petition.quote"));
        }

        @Override
        public boolean perform(ServerPlayer player, Use use) {
            SettlementNpcEntity npc = host(player, use);
            int cell = npc == null ? -1 : InmatePeople.cellOf(npc);
            if (npc == null || cell < 0 || record(player).petitionWeek() == week(player)) {
                return false;
            }
            set(player, record(player).carrying(new InmateRecord.Petition(cell, week(player))));
            npc.say(player, Component.translatable(KEY + "petition.given"));
            PlayerFeedback.toast(player, NoticeKind.DISCOVERY, Component.translatable(KEY + "petition.title"),
                    Component.translatable(KEY + "petition.body"));
            return true;
        }
    }

    static final class HandIn implements LocationService {

        @Override
        public Quote quote(ServerPlayer player, Use use) {
            return record(player).petition().isEmpty() ? Quote.no(Component.translatable(KEY + "handed.none"))
                    : Quote.yes(Component.translatable(KEY + "handed.quote"));
        }

        @Override
        public boolean perform(ServerPlayer player, Use use) {
            InmateRecord.Petition petition = record(player).petition().orElse(null);
            MinecraftServer server = player.level().getServer();
            AzkabanSite site = petition == null ? null : AzkabanSite.of(server);
            if (petition == null || site == null) {
                return false;
            }
            boolean innocent = Inmates.innocent(InmatePeople.seed(server, site), petition.cell(), petition.week());
            set(player, record(player).handedIn());
            long pay = innocent ? JUST : ERRAND;
            if (Use.billed()) {
                GringottsBilling.credit(player, MoneyFlow.MINISTRY_BOUNTY, pay);
            }
            if (innocent) {
                MinistryRecords.mutate(player, file -> file.withConductAdjusted(1));
                AzkabanWorldData.get(server.overworld()).pardon(petition.cell(), petition.week(), Shifts.now(server) + 1);
            }
            Component money = Component.literal(CurrencyHelper.formatFromKnuts(Use.billed() ? pay : 0L));
            Component said = Component.translatable(KEY + (innocent ? "handed.true" : "handed.lie"), money);
            SettlementNpcEntity npc = host(player, use);
            if (npc != null) {
                npc.say(player, said);
            } else {
                player.sendSystemMessage(said);
            }
            return true;
        }
    }

    static final class OldTruth implements LocationService {

        /** What helps against Dementors on one side of the bars helps on the other. */
        private static List<Item> chocolate() {
            return List.of(CanonItemRegistry.CHOCOLATE_BAR.get(), ConsumableItemRegistry.CHOCOLATE_FROG.get());
        }

        private static @Nullable Component refusal(ServerPlayer player) {
            if (record(player).truthDay() == InmateTalk.day(player.level().getServer())) {
                return Component.translatable(KEY + "truth.today");
            }
            return chocolate().stream().allMatch(item -> CareerProgression.carried(player, item) == 0)
                    ? Component.translatable(KEY + "truth.none") : null;
        }

        @Override
        public Quote quote(ServerPlayer player, Use use) {
            Component refusal = refusal(player);
            return refusal != null ? Quote.no(refusal) : Quote.yes(Component.translatable(KEY + "truth.quote"));
        }

        @Override
        public boolean perform(ServerPlayer player, Use use) {
            MinecraftServer server = player.level().getServer();
            SettlementNpcEntity npc = host(player, use);
            int cell = npc == null ? -1 : InmatePeople.cellOf(npc);
            AzkabanSite site = cell < 0 || refusal(player) != null ? null : AzkabanSite.built(server);
            if (site == null || npc == null) {
                return false;
            }
            CareerProgression.take(player, chocolate().stream().filter(item -> CareerProgression.carried(player, item) > 0)
                    .findFirst().orElseThrow(), 1);
            set(player, record(player).told(InmateTalk.day(server)));
            npc.say(player, InmateTalk.truth(server, site, cell));
            return true;
        }
    }
}
