package at.koopro.wizardsandbeasts.settlement.street;

import at.koopro.wizardsandbeasts.settlement.npc.NpcRole;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import at.koopro.wizardsandbeasts.settlement.shop.SettlementShops;
import net.minecraft.server.MinecraftServer;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.stream.Collectors;

/**
 * What somebody in the street has to sell who carries it all with them: one thing a shift, once, as the hooded stranger of
 * Knockturn Alley has under the cloak and a grandmother in her basket. The goods of the role's {@code shop} are the ones it
 * may be, and {@code carry} is how often each comes up against the others.
 *
 * @param desk the role, as {@link ShiftSales} knows it
 */
@NullMarked
public record OneWare(MinecraftServer server, String desk, @Nullable String ware) implements SettlementShops.Shelves {

    /** The one ware of {@code npc}, or null for somebody without a {@code shop}, who sells without limit. */
    public static @Nullable OneWare at(SettlementNpcEntity npc) {
        NpcRole role = npc.role();
        MinecraftServer server = npc.level().getServer();
        if (server == null || role == null || role.shop().isEmpty()) {
            return null;
        }
        Map<String, Float> weights = role.shop().get().goods().entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, entry -> entry.getValue().carry()));
        return new OneWare(server, npc.roleId().substring(npc.roleId().indexOf(':') + 1),
                Shifts.ware(server.overworld().getSeed(), Shifts.now(server), weights));
    }

    @Override
    public boolean carries(String good) {
        return good.equals(ware);
    }

    @Override
    public int left(String good) {
        return carries(good) && !ShiftSales.get(server).sold(desk, Shifts.now(server)) ? 1 : 0;
    }

    @Override
    public void take(String good, int count) {
        ShiftSales.get(server).sell(desk, Shifts.now(server));
    }
}
