package at.koopro.wizardsandbeasts.settlement.road;

import at.koopro.wizardsandbeasts.settlement.npc.NpcRole;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import at.koopro.wizardsandbeasts.settlement.road.Road.Cell;
import at.koopro.wizardsandbeasts.settlement.shop.SettlementShops;
import at.koopro.wizardsandbeasts.settlement.street.Shifts;
import net.minecraft.server.level.ServerLevel;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * What a pedlar has on his back: {@link #WARES} things a shift out of all he deals in. The goods of the role's
 * {@code shop} are what it may be, {@code carry} how often each turns up against the others and {@code stock} how many of
 * it he has.
 */
@NullMarked
public record TravellerPack(ServerLevel level, Cell cell, NpcRole.Shop shop, List<String> wares)
        implements SettlementShops.Shelves {

    public static final int WARES = 6;

    /** The pack of {@code npc}, or null for somebody without a {@code shop}, who sells without limit. */
    public static @Nullable TravellerPack at(SettlementNpcEntity npc) {
        NpcRole role = npc.role();
        if (!(npc.level() instanceof ServerLevel level) || role == null || role.shop().isEmpty()) {
            return null;
        }
        Cell cell = Cell.of(npc.blockPosition());
        NpcRole.Shop shop = role.shop().get();
        return new TravellerPack(level, cell, shop, wares(level.getSeed(), cell, Shifts.now(level.getServer()), shop));
    }

    static List<String> wares(long seed, Cell cell, long shift, NpcRole.Shop shop) {
        Map<String, Float> weights = shop.goods().entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, entry -> entry.getValue().carry()));
        return Road.draw(Road.random(seed, cell, shift, 41), weights, WARES);
    }

    @Override
    public boolean carries(String good) {
        return wares.contains(good);
    }

    @Override
    public int left(String good) {
        return carries(good) ? Math.max(0, shop.rule(good).stock()
                - TravellerData.get(level.getServer()).sold(cell, good, Shifts.now(level.getServer()))) : 0;
    }

    @Override
    public void take(String good, int count) {
        TravellerData.get(level.getServer()).sell(cell, good, count, Shifts.now(level.getServer()));
    }
}
