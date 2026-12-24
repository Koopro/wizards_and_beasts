package at.koopro.wizardsandbeasts.travel.knightbus;

import at.koopro.wizardsandbeasts.location.LocationPresence;
import at.koopro.wizardsandbeasts.location.LocationService;
import at.koopro.wizardsandbeasts.location.LocationServices;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** The conductor's board ({@code locations/knight_bus.json}): the ticket, which turns through three fares, and the stops. */
@NullMarked
public final class KnightBusServices {

    private static final String KEY = "knight_bus.wizards_and_beasts.";

    private KnightBusServices() {}

    public static void register(LocationServices.Sink sink) {
        sink.register("bus_ticket", new Ticket());
        for (BusStop stop : BusStop.values()) {
            sink.register("bus_" + stop.id(), new Destination(stop));
        }
    }

    private record Ticket() implements LocationService {
        @Override
        public Quote quote(ServerPlayer player, Use use) {
            BusFare fare = KnightBus.fare(player);
            return Quote.yes(Component.translatable(KEY + "fare." + fare.id(),
                    Use.billed() ? fare.sickles() : 0));
        }

        @Override
        public boolean perform(ServerPlayer player, Use use) {
            KnightBus.turnFare(player);
            return true;
        }
    }

    private record Destination(BusStop stop) implements LocationService {
        @Override
        public Quote quote(ServerPlayer player, Use use) {
            BlockPos to = KnightBus.where(player, stop);
            Component refusal = KnightBus.cannot(player, stop);
            return to == null || refusal != null ? Quote.no(refusal == null ? Component.empty() : refusal)
                    : Quote.yes(Component.translatable(KEY + "to", (int) Math.sqrt(to.distToCenterSqr(player.getX(), to.getY(), player.getZ()))));
        }

        @Override
        public boolean perform(ServerPlayer player, Use use) {
            KnightBusEntity bus = bus(player, use);
            return bus != null && KnightBus.board(player, bus, stop);
        }
    }

    private static @Nullable KnightBusEntity bus(ServerPlayer player, LocationService.Use use) {
        var host = LocationPresence.host(player, use.def());
        return host == null ? null : player.level().getEntitiesOfClass(KnightBusEntity.class, host.getBoundingBox().inflate(8.0))
                .stream().filter(bus -> bus.conductor() == host).findFirst().orElse(null);
    }
}
