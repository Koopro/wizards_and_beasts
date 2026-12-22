package at.koopro.wizardsandbeasts.travel.profile;

import at.koopro.wizardsandbeasts.ability.PlayerAbilityHelper;
import at.koopro.wizardsandbeasts.apparition.ApparitionAnchors;
import at.koopro.wizardsandbeasts.apparition.ApparitionPoint;
import at.koopro.wizardsandbeasts.apparition.ApparitionServerLogic;
import at.koopro.wizardsandbeasts.apparition.PlayerApparitionPoints;
import at.koopro.wizardsandbeasts.apparition.licence.ApparitionLicence;
import at.koopro.wizardsandbeasts.broom.BroomDefinition;
import at.koopro.wizardsandbeasts.broom.fitting.BroomFitting;
import at.koopro.wizardsandbeasts.broom.fitting.BroomFittings;
import at.koopro.wizardsandbeasts.broom.fitting.BroomTune;
import at.koopro.wizardsandbeasts.broom.fitting.BroomWear;
import at.koopro.wizardsandbeasts.broom.fitting.BroomWorkshop;
import at.koopro.wizardsandbeasts.currency.vault.CurrencyHelper;
import at.koopro.wizardsandbeasts.floo.FlooAccess;
import at.koopro.wizardsandbeasts.floo.FlooNetworkManager;
import at.koopro.wizardsandbeasts.floo.FlooRegistryEntry;
import at.koopro.wizardsandbeasts.item.broom.BroomItem;
import at.koopro.wizardsandbeasts.location.LocationText;
import at.koopro.wizardsandbeasts.ministry.law.TraceService;
import at.koopro.wizardsandbeasts.ministry.licence.LicenseType;
import at.koopro.wizardsandbeasts.ministry.licence.MinistryLicences;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.travel.TravelRecord;
import at.koopro.wizardsandbeasts.travel.courier.CourierParcel;
import at.koopro.wizardsandbeasts.travel.courier.CourierService;
import at.koopro.wizardsandbeasts.travel.profile.TravelProfile.Action;
import at.koopro.wizardsandbeasts.travel.profile.TravelProfile.ActionKind;
import at.koopro.wizardsandbeasts.travel.profile.TravelProfile.Line;
import at.koopro.wizardsandbeasts.travel.profile.TravelProfile.Section;
import at.koopro.wizardsandbeasts.travel.profile.TravelProfile.Tone;
import at.koopro.wizardsandbeasts.travel.trial.TimeTrialService;
import at.koopro.wizardsandbeasts.travel.trial.TimeTrialSession;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.NullMarked;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Builds a player's {@link TravelProfile} from the systems that own each answer. Reads only; every line names a rule
 * the game enforces, and nothing here is anyone else's — the profile goes to its owner alone.
 */
@NullMarked
public final class TravelProfiles {

    private static final String KEY = "gui.wizards_and_beasts.travel_tab.";
    /** Brooms listed from the pack, at most. */
    private static final int MAX_BROOMS = 6;
    /** Floo addresses listed, at most. */
    private static final int MAX_ADDRESSES = 16;

    /** A Firebolt, the fastest broom there is: the full length of a broom's speed bar. */
    private static final float FASTEST = 1.35f;

    private TravelProfiles() {}

    public static TravelProfile build(ServerPlayer player) {
        TravelProfile.Builder b = new TravelProfile.Builder();
        brooms(player, b);
        apparition(player, b);
        floo(player, b);
        activities(player, b);
        return b.build();
    }

    // -- brooms ---------------------------------------------------------------------------------------------

    private static void brooms(ServerPlayer player, TravelProfile.Builder b) {
        if (TraceService.isActive()) {
            boolean licensed = MinistryLicences.verdict(player, LicenseType.BROOM).allowed();
            b.add(Section.BROOMS, Line.head(Component.translatable(KEY + (licensed ? "broom_licence.held" : "broom_licence.none")),
                    licensed ? Tone.GOOD : Tone.MIXED));
        }
        int listed = 0;
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE && listed < MAX_BROOMS; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.getItem() instanceof BroomItem) {
                b.add(Section.BROOMS, broomLine(stack));
                listed++;
            }
        }
        if (listed == 0) {
            b.add(Section.BROOMS, Line.of(Component.translatable(KEY + "no_broom"), Component.empty(), Tone.NEUTRAL)
                    .under(Component.translatable(KEY + "no_broom.detail")));
        }
    }

    private static Line broomLine(ItemStack stack) {
        BroomDefinition base = BroomItem.resolveDefinition(stack);
        BroomFittings fittings = BroomWorkshop.fittingsOf(stack);
        BroomWear wear = BroomItem.wearOf(stack);
        BroomDefinition flown = BroomTune.apply(base, fittings, wear);
        MutableComponent fitted = Component.empty();
        for (BroomFitting fitting : fittings.all()) {
            if (!fitted.getSiblings().isEmpty()) {
                fitted.append(Component.literal(", "));
            }
            fitted.append(Component.translatable(fitting.translationKey()));
        }
        return Line.of(stack.getHoverName(), Component.translatable(wear.translationKey()),
                        wear == BroomWear.SOUND ? Tone.GOOD : Tone.BAD)
                .under(fitted)
                .gauge(Mth.clamp(flown.maxSpeed() / FASTEST, 0.0f, 1.0f), fittings.count(), BroomFitting.capacity(base.tier()));
    }

    // -- apparition -----------------------------------------------------------------------------------------

    private static void apparition(ServerPlayer player, TravelProfile.Builder b) {
        if (!ApparitionServerLogic.hasTraining(player) && !ApparitionServerLogic.isElfMagic(player)) {
            b.add(Section.APPARITION, Line.of(Component.translatable(KEY + "apparition.untrained"), Component.empty(), Tone.NEUTRAL)
                    .under(Component.translatable(KEY + "apparition.untrained.detail")));
            return;
        }
        if (PlayerAbilityHelper.isApparitionLicensed(player)) {
            b.add(Section.APPARITION, Line.head(Component.translatable(KEY + "apparition.licensed"), Tone.GOOD));
        } else if (!ApparitionServerLogic.isElfMagic(player)) {
            b.add(Section.APPARITION, Line.head(Component.translatable(KEY + "apparition.unlicensed"), Tone.MIXED));
            ApparitionLicence.Eligibility verdict = ApparitionLicence.evaluate(player);
            float practice = Mth.clamp(ApparitionLicence.progress(player), 0.0f, 1.0f);
            Component title = Component.translatable(KEY + "apparition.practice");
            Component percent = Component.literal(Math.round(practice * 100.0f) + "%");
            Line line;
            if (!verdict.eligible()) {
                line = Line.of(title, percent, Tone.NEUTRAL).under(verdict.reason());
            } else if (ApparitionLicence.examinedAtMinistry()) {
                line = Line.of(title, percent, Tone.GOOD).under(Component.translatable(KEY + "apparition.test_at_ministry",
                        CurrencyHelper.formatFromKnuts(ApparitionLicence.TEST_FEE_KNUTS)));
            } else {
                line = Line.of(title, percent, Tone.GOOD,
                                new Action(ActionKind.SIT_TEST, "", Component.translatable(KEY + "action.sit_test")))
                        .under(Component.translatable(KEY + "apparition.test_ready"));
            }
            b.add(Section.APPARITION, line.gauge(practice, 0, 0));
        }
        PlayerApparitionPoints points = player.getData(ModAttachments.APPARITION_POINTS.get());
        int room = Math.min(ApparitionAnchors.capacity(player), ApparitionAnchors.ceiling(player));
        for (ApparitionPoint point : points.points()) {
            boolean sameWorld = player.level().dimension().equals(point.dimension());
            Component where = sameWorld
                    ? Component.translatable(KEY + "apparition.distance",
                            String.format(Locale.ROOT, "%,d", Mth.floor(player.position().distanceTo(point.position()))))
                    : Component.translatable(KEY + "apparition.other_world");
            b.add(Section.APPARITION, Line.of(Component.literal(point.name()), where, sameWorld ? Tone.NEUTRAL : Tone.MIXED,
                    new Action(ActionKind.RENAME_POINT, point.name(), Component.translatable(KEY + "action.name")),
                    new Action(ActionKind.FORGET_POINT, point.name(), Component.translatable(KEY + "action.forget"))));
        }
        Line places = Line.of(Component.translatable(KEY + "apparition.points", points.points().size(), room), Component.empty(),
                Tone.NEUTRAL, points.points().size() >= room ? new Action[0] : new Action[] {
                        new Action(ActionKind.MARK_HERE, "", Component.translatable(KEY + "action.mark_here"))});
        b.add(Section.APPARITION, points.points().isEmpty()
                ? places.under(Component.translatable(KEY + "apparition.points.detail")) : places);
    }

    /** What a spot is called when nobody names it: its coordinates. */
    public static String markName(ServerPlayer player) {
        return player.blockPosition().getX() + " " + player.blockPosition().getZ();
    }

    // -- floo -----------------------------------------------------------------------------------------------

    private static void floo(ServerPlayer player, TravelProfile.Builder b) {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        FlooNetworkManager manager = FlooNetworkManager.get(level);
        List<FlooRegistryEntry> known = FlooAccess.visibleTo(player, manager);
        b.add(Section.FLOO, Line.head(Component.translatable(KEY + (known.size() == 1 ? "floo.book.one" : "floo.book"),
                known.size()), Tone.NEUTRAL));
        if (known.isEmpty()) {
            b.add(Section.FLOO, Line.of(Component.translatable(KEY + "floo.none"), Component.empty(), Tone.NEUTRAL)
                    .under(Component.translatable(KEY + "floo.book.detail")));
        }
        int shown = 0;
        for (FlooRegistryEntry entry : known) {
            if (shown++ >= MAX_ADDRESSES) {
                b.add(Section.FLOO, Line.of(Component.translatable(KEY + "floo.more", known.size() - MAX_ADDRESSES),
                        Component.empty(), Tone.NEUTRAL));
                break;
            }
            boolean mine = entry.isOwnedBy(player.getUUID());
            Component toll = entry.tollKnuts() > 0
                    ? Component.translatable(KEY + "floo.toll", CurrencyHelper.formatFromKnuts(entry.tollKnuts()))
                    : Component.translatable(entry.isLandmark() ? KEY + "floo.landmark" : KEY + "floo.free");
            Component note = !entry.isEnabled() ? Component.translatable(KEY + "floo.shut")
                    : mine ? Component.translatable(KEY + "floo.yours", toll) : toll;
            Action[] actions = mine && entry.isPublic() ? new Action[] {
                    new Action(ActionKind.CYCLE_TOLL, entry.networkAddress(), Component.translatable(KEY + "action.toll"))}
                    : new Action[0];
            b.add(Section.FLOO, Line.of(Component.literal(entry.networkAddress()), note,
                    entry.isEnabled() ? Tone.NEUTRAL : Tone.BAD, actions));
        }
    }

    // -- activities -----------------------------------------------------------------------------------------

    private static void activities(ServerPlayer player, TravelProfile.Builder b) {
        long now = player.level().getGameTime();
        TravelRecord record = player.getData(ModAttachments.TRAVEL_RECORD.get());
        CourierParcel parcel = CourierService.carried(player);
        if (parcel != null) {
            b.add(Section.ACTIVITIES, Line.of(Component.translatable(KEY + "courier.carrying", LocationText.name(parcel.destination())),
                    Component.translatable(parcel.express(now) ? KEY + "courier.express" : KEY + "courier.deadline",
                            minutes(parcel.express(now) ? parcel.expressBy() - now : parcel.deadline() - now)),
                    parcel.express(now) ? Tone.GOOD : Tone.MIXED));
        } else {
            b.add(Section.ACTIVITIES, Line.of(Component.translatable(KEY + "courier.none"), Component.empty(), Tone.NEUTRAL)
                    .under(Component.translatable(KEY + "courier.none.detail")));
        }
        TimeTrialSession session = TimeTrialService.session(player);
        if (session != null) {
            b.add(Section.ACTIVITIES, Line.of(Component.translatable(session.running() ? KEY + "trial.running" : KEY + "trial.armed",
                            session.passes(), session.course().passesToFinish()),
                    Component.translatable(KEY + "trial.par", TimeTrialService.clock(session.course().parTicks())), Tone.GOOD));
        }
        for (Map.Entry<String, Integer> best : record.bestTrialTicks().entrySet()) {
            Identifier course = Identifier.tryParse(best.getKey());
            b.add(Section.ACTIVITIES, Line.of(Component.translatable(KEY + "trial.best",
                    course == null ? Component.literal(best.getKey()) : LocationText.name(course)),
                    Component.literal(TimeTrialService.clock(best.getValue())), Tone.NEUTRAL));
        }
        tally(b, "tally.parcels", record.parcelsDelivered());
        tally(b, "tally.trials", record.trialsFinished());
        tally(b, "tally.surveyed", record.surveyedCells().size());
        tally(b, "tally.ruins", record.sightedSites().size());
    }

    /** One thing done in the air, once it has been done at all. */
    private static void tally(TravelProfile.Builder b, String key, int count) {
        if (count > 0) {
            b.add(Section.ACTIVITIES, Line.of(Component.translatable(KEY + key), Component.literal(Integer.toString(count)),
                    Tone.NEUTRAL));
        }
    }

    private static String minutes(long ticks) {
        long seconds = Math.max(0L, ticks / 20L);
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60L, seconds % 60L);
    }
}
