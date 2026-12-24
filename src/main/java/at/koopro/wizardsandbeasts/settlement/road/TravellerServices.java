package at.koopro.wizardsandbeasts.settlement.road;

import at.koopro.wizardsandbeasts.Config;
import at.koopro.wizardsandbeasts.bestiary.BestiaryDataHelper;
import at.koopro.wizardsandbeasts.bestiary.BestiaryEntry;
import at.koopro.wizardsandbeasts.bestiary.BestiaryEntryRegistry;
import at.koopro.wizardsandbeasts.bestiary.DiscoveryTier;
import at.koopro.wizardsandbeasts.bestiary.ExplorationFees;
import at.koopro.wizardsandbeasts.career.track.CareerProgression;
import at.koopro.wizardsandbeasts.currency.billing.GringottsBilling;
import at.koopro.wizardsandbeasts.currency.billing.MoneyFlow;
import at.koopro.wizardsandbeasts.currency.vault.CurrencyHelper;
import at.koopro.wizardsandbeasts.effect.ModEffects;
import at.koopro.wizardsandbeasts.feedback.PlayerFeedback;
import at.koopro.wizardsandbeasts.heritage.obscurial.ObscurialRules;
import at.koopro.wizardsandbeasts.location.LocationPresence;
import at.koopro.wizardsandbeasts.location.LocationService;
import at.koopro.wizardsandbeasts.location.LocationServices;
import at.koopro.wizardsandbeasts.ministry.trace.LegalClass;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.registry.ArmorItemRegistry;
import at.koopro.wizardsandbeasts.registry.MiscItemRegistry;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import at.koopro.wizardsandbeasts.settlement.road.Road.Cell;
import at.koopro.wizardsandbeasts.settlement.street.Shifts;
import at.koopro.wizardsandbeasts.spell.core.Spell;
import at.koopro.wizardsandbeasts.spell.core.Spells;
import at.koopro.wizardsandbeasts.spell.learning.DarkStudy;
import at.koopro.wizardsandbeasts.spell.learning.SpellLearningService;
import at.koopro.wizardsandbeasts.spell.learning.SpellSource;
import at.koopro.wizardsandbeasts.spell.learning.book.SpellBooks;
import at.koopro.wizardsandbeasts.treasure.TreasureCharts;
import at.koopro.wizardsandbeasts.treasure.TreasureSite;
import at.koopro.wizardsandbeasts.treasure.TreasureSites;
import at.koopro.wizardsandbeasts.util.InventoryHandover;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;

/**
 * What the people met on the way do for a wizard ({@code locations/travellers.json}); treating creatures and breaking
 * curses are the apothecary's and the bank's own services.
 *
 * <ul>
 *   <li><b>field_healing</b>: wounds, poisons and splinching, for nothing when it is bad;</li>
 *   <li><b>field_notes</b>: the Magizoologist pays for a copy of a page that goes deeper than a sighting, once each;</li>
 *   <li><b>site_chart</b>: the curse-breaker's one chart a shift, to a site nobody has emptied;</li>
 *   <li><b>hermit_notes</b>: a spell hardly anybody teaches, for bread or candles, once in seven days;</li>
 *   <li><b>escapee_cloak</b>, <b>escapee_coins</b>: food, and something to wear or five Sickles, for what a man out of
 *       Azkaban has hidden ({@link Escapee}).</li>
 * </ul>
 */
@NullMarked
public final class TravellerServices {

    private static final String KEY = "traveller.wizards_and_beasts.";

    private TravellerServices() {}

    public static void register(LocationServices.Sink sink) {
        sink.register("field_healing", new FieldHealing());
        sink.register("field_notes", new FieldNotes());
        sink.register("site_chart", new SiteChart());
        sink.register("hermit_notes", new HermitNotes());
        sink.register("escapee_cloak", new HelpEscapee(true));
        sink.register("escapee_coins", new HelpEscapee(false));
    }

    private static TravellerRecord record(ServerPlayer player) {
        return player.getData(ModAttachments.TRAVELLER.get());
    }

    private static Component money(long knuts) {
        return Component.literal(CurrencyHelper.formatFromKnuts(LocationService.Use.billed() ? knuts : 0L));
    }

    private static long shift(ServerPlayer player) {
        return Shifts.now(player.level().getServer());
    }

    /** The square of whoever {@code player} is dealing with: theirs alone are the ware and the wish. */
    private static Cell cell(ServerPlayer player, LocationService.Use use) {
        var host = LocationPresence.host(player, use.def());
        return Cell.of(host == null ? player.blockPosition() : host.blockPosition());
    }

    private static void say(ServerPlayer player, LocationService.Use use, Component line) {
        if (LocationPresence.host(player, use.def()) instanceof SettlementNpcEntity npc) {
            npc.say(player, line);
        } else {
            player.sendSystemMessage(line);
        }
    }

    static final class FieldHealing implements LocationService {

        /** Three hearts: whoever is as badly off as that pays nothing. */
        static final float DIRE = 6.0f;

        /** What a Healer sets right on the road. A werewolf's bite is not among it: there is no cure for that. */
        static final List<Holder<MobEffect>> CURES = List.of(MobEffects.POISON, MobEffects.WITHER, MobEffects.WEAKNESS,
                MobEffects.SLOWNESS, MobEffects.MINING_FATIGUE, MobEffects.NAUSEA, MobEffects.BLINDNESS, MobEffects.HUNGER,
                ModEffects.SPLINCHED);

        private static boolean ails(ServerPlayer player) {
            return player.getHealth() < player.getMaxHealth() || CURES.stream().anyMatch(player::hasEffect);
        }

        private static long fee(ServerPlayer player, Use use) {
            return player.getHealth() <= DIRE ? 0L : use.fee();
        }

        @Override
        public Quote quote(ServerPlayer player, Use use) {
            if (!ails(player)) {
                return Quote.no(Component.translatable(KEY + "healing.well"));
            }
            long fee = fee(player, use);
            return Quote.yes(fee == 0L ? Component.translatable(KEY + "healing.free")
                    : Component.translatable(KEY + "healing.quote", money(fee)));
        }

        @Override
        public boolean perform(ServerPlayer player, Use use) {
            if (!ails(player) || !use.charge(player, fee(player, use))) {
                return false;
            }
            CURES.forEach(player::removeEffect);
            player.setHealth(player.getMaxHealth());
            say(player, use, Component.translatable(KEY + "healing.done"));
            return true;
        }
    }

    static final class FieldNotes implements LocationService {

        /** Half of what the Ministry pays for the sighting itself. */
        static long feeFor(int rating) {
            return Math.max(1L, ExplorationFees.baseFee(rating) / 2);
        }

        /** The species whose pages go deeper than the Ministry pays for and which nobody has copied yet. */
        static List<Identifier> pages(ServerPlayer player) {
            Set<Identifier> copied = record(player).copied();
            return BestiaryEntryRegistry.getAll().stream().map(BestiaryEntry::id).filter(id -> !copied.contains(id)
                    && BestiaryDataHelper.getTier(player, id).atLeast(DiscoveryTier.STUDIED)).toList();
        }

        private static long worth(List<Identifier> pages) {
            long total = pages.stream().mapToLong(id -> feeFor(CareerProgression.ratingOf(id))).sum();
            return Math.round(total * (Config.explorationFeeScalePercent / 100.0));
        }

        @Override
        public Quote quote(ServerPlayer player, Use use) {
            if (!Use.billed() || !ModuleManager.isEnabled(Module.BESTIARY)) {
                return Quote.no(Component.translatable(KEY + "notes.closed"));
            }
            List<Identifier> pages = pages(player);
            return pages.isEmpty() ? Quote.no(Component.translatable(KEY + "notes.none"))
                    : Quote.yes(Component.translatable(KEY + "notes.quote", pages.size(), money(worth(pages))));
        }

        @Override
        public boolean perform(ServerPlayer player, Use use) {
            List<Identifier> pages = pages(player);
            if (!Use.billed() || !ModuleManager.isEnabled(Module.BESTIARY) || pages.isEmpty()
                    || !GringottsBilling.credit(player, MoneyFlow.EXPLORATION_FEE, worth(pages))) {
                return false;
            }
            player.setData(ModAttachments.TRAVELLER.get(), record(player).sold(pages));
            say(player, use, Component.translatable(KEY + "notes.done"));
            return true;
        }
    }

    static final class SiteChart implements LocationService {

        private static final String WARE = "chart";
        /** Places with a door and a dead owner. The great ruins are for the bank's own expeditions. */
        static final List<String> SITES = List.of("desert_tomb", "jungle_temple", "sunken_ruins");

        private static boolean sold(ServerPlayer player, Use use) {
            return TravellerData.get(player.level().getServer()).sold(cell(player, use), WARE, shift(player)) > 0;
        }

        /** A chart to one of {@link #SITES}, the same one all shift for {@code cell}; null when there is none left to rob. */
        static @Nullable ItemStack draw(ServerPlayer player, Cell cell) {
            List<String> sites = new ArrayList<>(SITES);
            Collections.shuffle(sites, Road.random(player.level().getServer().overworld().getSeed(), cell, shift(player), 43));
            for (String name : sites) {
                Identifier id = Identifier.fromNamespaceAndPath("wizards_and_beasts", name);
                TreasureSite site = TreasureSites.get(id);
                ItemStack chart = site == null ? null : TreasureCharts.chart(player, id, site);
                if (chart != null) {
                    return chart;
                }
            }
            return null;
        }

        @Override
        public Quote quote(ServerPlayer player, Use use) {
            return sold(player, use) ? Quote.no(Component.translatable(KEY + "chart.sold"))
                    : Quote.yes(Component.translatable(KEY + "chart.quote", money(use.fee())));
        }

        @Override
        public boolean perform(ServerPlayer player, Use use) {
            if (sold(player, use) || player.level().dimension() != Level.OVERWORLD || !use.charge(player, use.fee())) {
                return false;
            }
            ItemStack chart = draw(player, cell(player, use));
            if (chart == null) {
                if (Use.billed()) {
                    GringottsBilling.refund(player, MoneyFlow.LOCATION_SERVICE, use.fee());
                }
                PlayerFeedback.actionBar(player, Component.translatable(KEY + "chart.none"));
                return false;
            }
            TravellerData.get(player.level().getServer()).sell(cell(player, use), WARE, 1, shift(player));
            InventoryHandover.giveOrDrop(player, chart);
            say(player, use, Component.translatable(KEY + "chart.done"));
            return true;
        }
    }

    /**
     * Food, and either a cloak or a few coins. He pays with what he hid before they came for him.
     *
     * @param dressed whether it is a cloak that is given; the fee is asked otherwise
     */
    record HelpEscapee(boolean dressed) implements LocationService {

        /** What he gives out of his own pocket when no hiding place is left: fifteen Sickles. */
        static final long OWN_COINS = 15 * CurrencyHelper.KNUTS_PER_SICKLE;

        private static boolean cloak(ItemStack stack) {
            return !stack.isEnchanted() && (stack.is(ArmorItemRegistry.SCHOOL_CAPE.get()) || stack.is(ArmorItemRegistry.TRAVEL_CLOAK.get())
                    || stack.is(ArmorItemRegistry.TRAVEL_COAT_CHEST.get()) || stack.is(ArmorItemRegistry.FIELD_COAT_CHEST.get())
                    || stack.is(ArmorItemRegistry.POTIONEER_COAT_CHEST.get()) || stack.is(ArmorItemRegistry.HEALER_COAT_CHEST.get()));
        }

        /** What of {@code player}'s he would take, what they hold out to him first; empty for nothing. Never what they wear. */
        private static ItemStack find(ServerPlayer player, Predicate<ItemStack> wanted) {
            if (wanted.test(player.getMainHandItem())) {
                return player.getMainHandItem();
            }
            if (wanted.test(player.getOffhandItem())) {
                return player.getOffhandItem();
            }
            return player.getInventory().getNonEquipmentItems().stream().filter(wanted).findFirst().orElse(ItemStack.EMPTY);
        }

        private @Nullable Component refusal(ServerPlayer player, Use use) {
            if (!(LocationPresence.host(player, use.def()) instanceof SettlementNpcEntity npc) || !Escapee.is(npc)
                    || Escapee.held(npc) || !Escapee.about()) {
                return Component.translatable(Escapee.KEY + "gone");
            }
            if (Escapee.wait(player) > 0) {
                return Component.translatable(Escapee.KEY + "wait");
            }
            if (find(player, Escapee::food).isEmpty()) {
                return Component.translatable(Escapee.KEY + "wants.food");
            }
            return dressed && find(player, HelpEscapee::cloak).isEmpty()
                    ? Component.translatable(Escapee.KEY + "wants.cloak") : null;
        }

        @Override
        public Quote quote(ServerPlayer player, Use use) {
            Component refusal = refusal(player, use);
            return refusal != null ? Quote.no(refusal) : Quote.yes(Component.translatable(Escapee.KEY + "quote",
                    find(player, Escapee::food).getHoverName(),
                    dressed ? find(player, HelpEscapee::cloak).getHoverName() : money(use.fee())));
        }

        @Override
        public boolean perform(ServerPlayer player, Use use) {
            if (refusal(player, use) != null || !dressed && !use.charge(player, use.fee())
                    || !(LocationPresence.host(player, use.def()) instanceof SettlementNpcEntity npc)) {
                return false;
            }
            find(player, Escapee::food).shrink(1);
            if (dressed) {
                find(player, HelpEscapee::cloak).shrink(1);
            }
            ItemStack chart = player.level().dimension() == Level.OVERWORLD ? SiteChart.draw(player, Cell.of(npc.blockPosition())) : null;
            if (chart != null) {
                InventoryHandover.giveOrDrop(player, chart);
            } else if (Use.billed()) {
                GringottsBilling.credit(player, MoneyFlow.TREASURE_FINDERS_FEE, OWN_COINS);
            }
            npc.say(player, Component.translatable(Escapee.KEY + (chart != null ? "helped.chart" : "helped.coins")));
            Escapee.helped(npc, player);
            return true;
        }
    }

    static final class HermitNotes implements LocationService {

        /** Something a man in the woods runs out of. */
        record Wish(String id, Predicate<ItemStack> is, int count) {}

        static final List<Wish> WISHES = List.of(new Wish("bread", stack -> stack.is(Items.BREAD), 6),
                new Wish("candles", stack -> stack.is(ItemTags.CANDLES), 4),
                new Wish("wool", stack -> stack.is(ItemTags.WOOL), 4),
                new Wish("firewood", stack -> stack.is(ItemTags.LOGS), 16));

        static Wish wish(ServerPlayer player, Use use) {
            return WISHES.get(Road.random(player.level().getServer().overworld().getSeed(), cell(player, use), shift(player), 44)
                    .nextInt(WISHES.size()));
        }

        /** Spells that work, are not dark, stand on no school year's book list, and which {@code player} may learn and does not know. */
        static List<Spell> spells(ServerPlayer player) {
            Set<String> taught = new HashSet<>();
            SpellBooks.all().values().stream().filter(book -> book.grade() > 0).forEach(book -> book.chapters().forEach(id -> {
                Spell spell = Spells.byId(id);
                taught.add(spell == null ? id : spell.getId());
            }));
            return Spells.all().stream().filter(spell -> spell.isImplemented() && !taught.contains(spell.getId())
                            && !ObscurialRules.isObscurialAbility(spell) && !dark(spell)
                            && SpellLearningService.validateLearnAttempt(player, spell, SpellLearningService.Route.BOOK).success())
                    .sorted(Comparator.comparing(Spell::getId)).toList();
        }

        private static boolean dark(Spell spell) {
            LegalClass law = DarkStudy.lawFor(spell).legalClass();
            return law == LegalClass.DARK || law == LegalClass.UNFORGIVABLE;
        }

        private static long day(ServerPlayer player) {
            return player.level().getServer().overworld().getGameTime() / 24000L;
        }

        private static int carried(ServerPlayer player, Wish wish) {
            int count = 0;
            for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                ItemStack stack = player.getInventory().getItem(slot);
                count += wish.is().test(stack) ? stack.getCount() : 0;
            }
            return count;
        }

        private static void take(ServerPlayer player, Wish wish) {
            int left = wish.count();
            for (int slot = 0; slot < player.getInventory().getContainerSize() && left > 0; slot++) {
                ItemStack stack = player.getInventory().getItem(slot);
                if (wish.is().test(stack)) {
                    int part = Math.min(left, stack.getCount());
                    stack.shrink(part);
                    left -= part;
                }
            }
        }

        private static @Nullable Component refusal(ServerPlayer player, Use use) {
            if (!ModuleManager.isEnabled(Module.WANDS_AND_SPELLS)) {
                return Component.translatable(KEY + "hermit.none");
            }
            int wait = record(player).hermitWait(day(player));
            if (wait > 0) {
                return Component.translatable(KEY + "hermit.wait", wait);
            }
            if (spells(player).isEmpty()) {
                return Component.translatable(KEY + "hermit.none");
            }
            Wish wish = wish(player, use);
            return carried(player, wish) < wish.count()
                    ? Component.translatable(KEY + "hermit.wants." + wish.id(), wish.count()) : null;
        }

        @Override
        public Quote quote(ServerPlayer player, Use use) {
            Component refusal = refusal(player, use);
            Wish wish = wish(player, use);
            return refusal != null ? Quote.no(refusal)
                    : Quote.yes(Component.translatable(KEY + "hermit.quote." + wish.id(), wish.count()));
        }

        @Override
        public boolean perform(ServerPlayer player, Use use) {
            if (refusal(player, use) != null) {
                return false;
            }
            List<Spell> spells = spells(player);
            Random random = Road.random(player.getUUID().getLeastSignificantBits(), cell(player, use), shift(player), 45);
            ItemStack page = new ItemStack(MiscItemRegistry.TORN_SPELL_PAGE.get());
            SpellSource.write(page, spells.get(random.nextInt(spells.size())));
            take(player, wish(player, use));
            player.setData(ModAttachments.TRAVELLER.get(), record(player).taught(day(player)));
            InventoryHandover.giveOrDrop(player, page);
            say(player, use, Component.translatable(KEY + "hermit.done"));
            return true;
        }
    }
}
