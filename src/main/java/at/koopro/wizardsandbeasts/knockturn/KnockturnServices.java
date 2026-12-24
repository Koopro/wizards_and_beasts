package at.koopro.wizardsandbeasts.knockturn;

import at.koopro.wizardsandbeasts.creature.wildlife.WildlifeWorld;
import at.koopro.wizardsandbeasts.currency.billing.MoneyFlow;
import at.koopro.wizardsandbeasts.currency.vault.CurrencyHelper;
import at.koopro.wizardsandbeasts.feedback.NoticeKind;
import at.koopro.wizardsandbeasts.feedback.PlayerFeedback;
import at.koopro.wizardsandbeasts.heritage.centaur.StarReading;
import at.koopro.wizardsandbeasts.location.LocationPresence;
import at.koopro.wizardsandbeasts.location.LocationService;
import at.koopro.wizardsandbeasts.location.LocationServices;
import at.koopro.wizardsandbeasts.location.ollivanders.WandCommission;
import at.koopro.wizardsandbeasts.market.DealClass;
import at.koopro.wizardsandbeasts.market.IllicitDealing;
import at.koopro.wizardsandbeasts.market.MarketGoods;
import at.koopro.wizardsandbeasts.ministry.MinistryRecords;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import at.koopro.wizardsandbeasts.settlement.street.ShiftSales;
import at.koopro.wizardsandbeasts.treasure.SiteSearch;
import at.koopro.wizardsandbeasts.util.InventoryHandover;
import at.koopro.wizardsandbeasts.util.WandHelper;
import at.koopro.wizardsandbeasts.wand.WandComponents;
import at.koopro.wizardsandbeasts.wand.registry.WandDatapackRegistries;
import at.koopro.wizardsandbeasts.wand.registry.WandWoodDefinition;
import at.koopro.wizardsandbeasts.item.wand.WandItem;
import at.koopro.wizardsandbeasts.wand.stat.WandCore;
import at.koopro.wizardsandbeasts.wand.stat.WandFlexibility;
import at.koopro.wizardsandbeasts.wand.stat.WandLength;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;

/**
 * What Knockturn Alley's people do for money besides selling goods. Each belongs to one of them ({@code desks} in
 * {@code locations/knockturn_alley.json}); prices are the file's.
 *
 * <ul>
 *   <li><b>camp_chart</b> (the fence): where the Snatchers camp ({@link CampCharts});</li>
 *   <li><b>fortune</b> (the seer): one true thing a day, and now and then a little luck with it;</li>
 *   <li><b>ink_ward</b> (the tattooist): a rune against hostile spells ({@link InkWard});</li>
 *   <li><b>wager_duel</b> (the warlock): a duel for a Galleon ({@link WagerDuels});</li>
 *   <li><b>second_hand_wand</b> (the wand dealer): one wand a shift that chose somebody else.</li>
 * </ul>
 */
@NullMarked
public final class KnockturnServices {

    private static final String KEY = "knockturn.wizards_and_beasts.";
    private static final int LUCK_TICKS = 5 * 60 * 20;

    private KnockturnServices() {}

    public static void register(LocationServices.Sink sink) {
        sink.register("camp_chart", new CampChart());
        sink.register("fortune", new Fortune());
        sink.register("ink_ward", new InkTattoo());
        sink.register("wager_duel", new WagerDuel());
        sink.register("second_hand_wand", new SecondHandWand());
    }

    private static Component price(LocationService.Use use) {
        return Component.literal(CurrencyHelper.formatFromKnuts(LocationService.Use.billed() ? use.fee() : 0L));
    }

    private static KnockturnRecord record(ServerPlayer player) {
        return player.getData(ModAttachments.KNOCKTURN.get());
    }

    static final class CampChart implements LocationService {

        @Override
        public Quote quote(ServerPlayer player, Use use) {
            return CampCharts.searching(player) ? Quote.no(Component.translatable(KEY + "chart.searching"))
                    : Quote.yes(Component.translatable(KEY + "chart.quote", price(use)));
        }

        @Override
        public boolean perform(ServerPlayer player, Use use) {
            if (CampCharts.searching(player)) {
                return false;
            }
            SiteSearch.Walk walk = CampCharts.walkFor(player);
            if (walk == null) {
                PlayerFeedback.actionBar(player, Component.translatable(KEY + "chart.none"));
                return false;
            }
            if (!use.charge(player, use.fee())) {
                return false;
            }
            CampCharts.begin(player, walk, Use.billed() ? use.fee() : 0L);
            player.sendSystemMessage(Component.translatable(KEY + "chart.searching"));
            IllicitDealing.roll(player, use.def(), DealClass.SERVICE, 1);
            return true;
        }
    }

    static final class Fortune implements LocationService {

        @Override
        public Quote quote(ServerPlayer player, Use use) {
            return record(player).fortuneDay() == InkWard.day(player) ? Quote.no(Component.translatable(KEY + "fortune.today"))
                    : Quote.yes(Component.translatable(KEY + "fortune.quote", price(use)));
        }

        @Override
        public boolean perform(ServerPlayer player, Use use) {
            long day = InkWard.day(player);
            if (record(player).fortuneDay() == day || !use.charge(player, use.fee())) {
                return false;
            }
            player.setData(ModAttachments.KNOCKTURN.get(), record(player).toldOn(day));
            Random random = KnockturnShifts.random(player.getUUID().getLeastSignificantBits(), day, 1);
            List<Component> truths = truths(player);
            Component told = truths.get(random.nextInt(truths.size()));
            if (LocationPresence.host(player, use.def()) instanceof SettlementNpcEntity seer) {
                seer.say(player, told);
            } else {
                player.sendSystemMessage(told);
            }
            if (random.nextInt(3) == 0) {
                player.addEffect(new MobEffectInstance(MobEffects.LUCK, LUCK_TICKS, 0, false, false, true));
                player.sendSystemMessage(Component.translatable(KEY + "fortune.luck"));
            }
            return true;
        }

        /** Everything the seer could tell this customer now. All of it is so. */
        static List<Component> truths(ServerPlayer player) {
            MinecraftServer server = player.level().getServer();
            ServerLevel overworld = server.overworld();
            List<Component> truths = new ArrayList<>();
            truths.add(Component.translatable(KEY + "fortune." + (overworld.isRaining() ? "raining"
                    : WildlifeWorld.rainComing(overworld) ? "rain" : "dry")));
            int nights = StarReading.nightsUntilFull(overworld.getDayTime());
            truths.add(nights == 0 ? Component.translatable(KEY + "fortune.moon_tonight")
                    : Component.translatable(KEY + "fortune.moon", nights));
            KnockturnShifts.Shift now = KnockturnAlley.shift(server);
            KnockturnShifts.Shift next = KnockturnShifts.draw(overworld.getSeed(), now.index() + 1);
            next.traders().stream().filter(role -> role != null && !now.has(role)).findFirst().ifPresent(role ->
                    truths.add(Component.translatable(KEY + (next.night() ? "fortune.dusk" : "fortune.dawn"),
                            Component.translatable("npc.wizards_and_beasts." + role + ".name.0"))));
            truths.add(Component.translatable(KEY + (MinistryRecords.get(player).notoriety() > 0.0f
                    ? "fortune.sought" : "fortune.unsought")));
            return truths;
        }
    }

    static final class InkTattoo implements LocationService {

        @Override
        public Quote quote(ServerPlayer player, Use use) {
            return InkWard.inked(player) ? Quote.no(Component.translatable(KEY + "ink.has"))
                    : Quote.yes(Component.translatable(KEY + "ink.quote", price(use)));
        }

        @Override
        public boolean perform(ServerPlayer player, Use use) {
            if (InkWard.inked(player) || !use.charge(player, use.fee())) {
                return false;
            }
            player.setData(ModAttachments.KNOCKTURN.get(), record(player).inked(player.level().getGameTime() + InkWard.TICKS));
            PlayerFeedback.toast(player, NoticeKind.SUCCESS, Component.translatable(KEY + "ink.done"),
                    Component.translatable(KEY + "ink.done.body"));
            IllicitDealing.roll(player, use.def(), DealClass.SERVICE, 1);
            return true;
        }
    }

    static final class WagerDuel implements LocationService {

        private static @Nullable Component refusal(ServerPlayer player) {
            if (!ModuleManager.isEnabled(Module.WANDS_AND_SPELLS)) {
                return Component.translatable(KEY + "duel.off");
            }
            if (record(player).duelDay() == InkWard.day(player)) {
                return Component.translatable(KEY + "duel.today");
            }
            if (!WandHelper.isWand(player.getMainHandItem()) && !WandHelper.isWand(player.getOffhandItem())) {
                return Component.translatable(KEY + "duel.no_wand");
            }
            if (!player.canBeSeenAsEnemy() || player.level().getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL) {
                return Component.translatable(KEY + "duel.peaceful"); // he could not lift his wand against them
            }
            return player.getHealth() <= 2 * WagerDuels.BEATEN ? Component.translatable(KEY + "duel.hurt") : null;
        }

        @Override
        public Quote quote(ServerPlayer player, Use use) {
            Component refusal = refusal(player);
            return refusal != null ? Quote.no(refusal) : Quote.yes(Component.translatable(KEY + "duel.quote", price(use),
                    CurrencyHelper.formatFromKnuts(Use.billed() ? 2 * use.fee() : 0L)));
        }

        @Override
        public boolean perform(ServerPlayer player, Use use) {
            Component refusal = refusal(player);
            if (refusal != null) {
                PlayerFeedback.actionBar(player, refusal);
                return false;
            }
            long stake = Use.billed() ? use.fee() : 0L;
            if (!(LocationPresence.host(player, use.def()) instanceof SettlementNpcEntity warlock) || WagerDuels.duelling(player)
                    || !use.charge(player, MoneyFlow.WAGER_STAKE, stake)) {
                return false;
            }
            if (!WagerDuels.begin(player, warlock, stake)) {
                at.koopro.wizardsandbeasts.currency.billing.GringottsBilling.refund(player, MoneyFlow.WAGER_STAKE, stake);
                return false;
            }
            player.closeContainer();
            return true;
        }
    }

    static final class SecondHandWand implements LocationService {

        /** This shift's wand, the same for every customer, and what its wood makes of the price. */
        record Ware(ItemStack wand, long price, Component name) {}

        static @Nullable Ware ware(ServerPlayer player, Use use) {
            MinecraftServer server = player.level().getServer();
            Random random = KnockturnShifts.random(server.overworld().getSeed(), KnockturnAlley.shift(server).index(), 4);
            RegistryAccess registries = player.registryAccess();
            var registry = registries.lookupOrThrow(WandDatapackRegistries.WAND_WOOD_REGISTRY);
            // An Elder wand is won, never sold: such a wood is worth nothing to a dealer and is left out here too.
            List<Map.Entry<Identifier, WandWoodDefinition>> woods = registry.entrySet().stream()
                    .map(entry -> Map.entry(entry.getKey().identifier(), entry.getValue()))
                    .filter(entry -> MarketGoods.rarityMultiplier(entry.getValue().rarity()) > 0.0)
                    .sorted(Comparator.comparing(entry -> entry.getKey().toString())).toList();
            if (woods.isEmpty()) {
                return null;
            }
            Map.Entry<Identifier, WandWoodDefinition> wood = woods.get(random.nextInt(woods.size()));
            List<WandCore> cores = List.of(WandCore.PHOENIX_FEATHER, WandCore.DRAGON_HEARTSTRING, WandCore.UNICORN_HAIR);
            WandCore core = cores.get(random.nextInt(cores.size()));
            WandLength length = WandLength.values()[random.nextInt(WandLength.values().length)];
            WandFlexibility flexibility = WandFlexibility.values()[random.nextInt(WandFlexibility.values().length)];
            ItemStack wand = WandItem.createWand(null, core, length, flexibility);
            wand.set(WandComponents.WAND_WOOD.get(), wood.getKey());
            // It chose somebody once, whoever that was; it serves another hand, but never as well.
            wand.set(WandComponents.WAND_MASTER.get(), Optional.of(new UUID(random.nextLong(), random.nextLong())));
            return new Ware(wand, WandCommission.priceOf(use.fee(), wood.getValue().rarity()),
                    Component.translatable(KEY + "wand.name", wood.getValue().displayName(),
                            Component.translatable("wand_core.wizards_and_beasts." + core.getDefinitionPath())));
        }

        private static boolean sold(ServerPlayer player) {
            MinecraftServer server = player.level().getServer();
            return ShiftSales.get(server).sold(KnockturnShifts.WAND_FENCE, KnockturnAlley.shift(server).index());
        }

        @Override
        public Quote quote(ServerPlayer player, Use use) {
            Ware ware = sold(player) ? null : ware(player, use);
            return ware == null ? Quote.no(Component.translatable(KEY + "wand.sold"))
                    : Quote.yes(Component.translatable(KEY + "wand.quote", ware.name(),
                            CurrencyHelper.formatFromKnuts(Use.billed() ? ware.price() : 0L)));
        }

        @Override
        public boolean perform(ServerPlayer player, Use use) {
            Ware ware = sold(player) ? null : ware(player, use);
            if (ware == null || !use.charge(player, ware.price())) {
                return false;
            }
            MinecraftServer server = player.level().getServer();
            ShiftSales.get(server).sell(KnockturnShifts.WAND_FENCE, KnockturnAlley.shift(server).index());
            InventoryHandover.giveOrDrop(player, ware.wand());
            PlayerFeedback.toast(player, NoticeKind.SUCCESS, Component.translatable(KEY + "wand.done"), ware.name());
            IllicitDealing.roll(player, use.def(), DealClass.STOLEN, 1);
            return true;
        }
    }
}
