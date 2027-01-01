package at.koopro.wizardsandbeasts.career.track;

import at.koopro.wizardsandbeasts.location.LocationDefinition;
import at.koopro.wizardsandbeasts.location.LocationPresence;
import at.koopro.wizardsandbeasts.location.LocationText;
import at.koopro.wizardsandbeasts.location.Locations;
import at.koopro.wizardsandbeasts.ministry.trace.NpcCaseRules;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.settlement.hours.ShopHours;
import at.koopro.wizardsandbeasts.settlement.npc.NpcRole;
import at.koopro.wizardsandbeasts.settlement.npc.NpcRoles;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Work has a place. A career's contracts are taken and handed in at the shop or office it belongs to
 * ({@link CareerTrack#workplaces}), and its people serve their own at a colleague's price. What a contract counts by
 * itself (pages, brews, flights) still counts and pays wherever it happens.
 *
 * <p>A career none of whose workplaces is open (its module is off, or a datapack names none) is worked from the
 * planner, so a server that switches a module off strands nobody.
 */
@NullMarked
public final class Workplaces {

    /** What a colleague pays of the asking price. */
    public static final double COLLEAGUE_PRICE = 0.9;
    /** Nearer than this, the way there is not worth a line. */
    private static final int HERE = 12;
    private static final String KEY = "career.wizards_and_beasts.workplace.";
    private static final Identifier SETTLEMENT_NPC = Identifier.fromNamespaceAndPath(
            at.koopro.wizardsandbeasts.WizardsAndBeastsMod.MODID, "settlement_npc");

    private Workplaces() {}

    /** The workplaces of the player's career a player can go to, the chief one first; empty without a career track. */
    public static List<Workplace> open(ServerPlayer player) {
        CareerProgression.Holding holding = CareerProgression.holding(player);
        List<Workplace> out = new ArrayList<>();
        if (holding != null) {
            for (Workplace place : holding.track().workplaces()) {
                LocationDefinition def = Locations.open(place.location());
                if (def != null && staffed(def)) {
                    out.add(place);
                }
            }
        }
        return out;
    }

    /** Whether anyone can stand behind this counter: a place kept only by settlement people needs the settlements. */
    private static boolean staffed(LocationDefinition def) {
        LocationDefinition.Presence presence = def.presence();
        return ModuleManager.isEnabled(Module.SETTLEMENTS) || presence.landmark().isPresent()
                || presence.structure().isPresent()
                || presence.hosts().stream().anyMatch(host -> !host.equals(SETTLEMENT_NPC));
    }

    /** This player's workplace at {@code location}, or {@code null} when they do not work there. */
    public static @Nullable Workplace at(ServerPlayer player, Identifier location) {
        for (Workplace place : open(player)) {
            if (place.location().equals(location)) {
                return place;
            }
        }
        return null;
    }

    /** Whether the player stands at a desk that deals with their career. */
    public static boolean atDesk(ServerPlayer player, Workplace place) {
        LocationDefinition def = Locations.open(place.location());
        return def != null && LocationPresence.isAt(player, def) && LocationPresence.has(player, def, place.desks());
    }

    /** Whether contracts can be taken and handed in right here: at work, or anywhere for a career without a workplace. */
    public static boolean mayDeal(ServerPlayer player) {
        List<Workplace> places = open(player);
        return places.isEmpty() || places.stream().anyMatch(place -> atDesk(player, place));
    }

    /** The share of the asking price this customer pays at {@code location} for being one of its own. */
    public static double colleague(ServerPlayer player, Identifier location) {
        return at(player, location) != null ? COLLEAGUE_PRICE : 1.0;
    }

    // -- words -----------------------------------------------------------------------------------------

    /** "Ministry of Magic (Head of the Auror Office)"; empty for a career without a workplace. */
    public static Component name(ServerPlayer player) {
        List<Workplace> places = open(player);
        return places.isEmpty() ? Component.empty() : name(places.getFirst());
    }

    static Component name(Workplace place) {
        Component shop = LocationText.name(place.location());
        return place.desks().isEmpty() ? shop : Component.translatable(KEY + "desk", shop, desk(place));
    }

    /** Whom to ask for. */
    public static Component desk(Workplace place) {
        Identifier role = place.desks().isEmpty() ? null : Identifier.tryParse(place.desks().getFirst());
        return role == null ? Component.empty()
                : Component.translatable("npc." + role.getNamespace() + "." + role.getPath() + ".name.0");
    }

    /** How to get there, and when somebody is in. */
    public static Component way(ServerPlayer player) {
        List<Workplace> places = open(player);
        if (places.isEmpty()) {
            return Component.empty();
        }
        Identifier location = places.getFirst().location();
        Component way = direction(player, location);
        ShopHours hours = hours(location);
        return hours == null ? way : Component.translatable(KEY + "hours", way, ShopHours.clock(hours.opens()),
                ShopHours.clock(hours.closes()));
    }

    /** When the settlement keeper of {@code location} serves, or {@code null} when always or nobody says. */
    private static @Nullable ShopHours hours(Identifier location) {
        LocationDefinition def = Locations.open(location);
        NpcRole keeper = def == null ? null : def.presence().hostRole().map(NpcRoles::get).orElse(null);
        return keeper == null ? null : keeper.hours().orElse(null);
    }

    /** Bearing and distance once the place has been found, else where such a place stands. */
    private static Component direction(ServerPlayer player, Identifier location) {
        GlobalPos spot = player.getData(ModAttachments.KNOWN_PLACES.get()).spots().get(location.toString());
        if (spot != null && spot.dimension().equals(player.level().dimension())) {
            int dx = spot.pos().getX() - player.getBlockX();
            int dz = spot.pos().getZ() - player.getBlockZ();
            int blocks = (int) Math.round(Math.sqrt((double) dx * dx + (double) dz * dz));
            if (blocks < HERE) {
                return Component.translatable(KEY + "here");
            }
            return Component.translatable(KEY + "bearing", blocks, Component.translatable(
                    "ministry.wizards_and_beasts.casework.bearing." + NpcCaseRules.bearing(dx, dz)));
        }
        return Component.translatableWithFallback(
                KEY + "way." + location.getNamespace() + "." + location.getPath(), "");
    }
}
