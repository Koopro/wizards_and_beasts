package at.koopro.wizardsandbeasts.knockturn;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.settlement.npc.NpcRole;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import at.koopro.wizardsandbeasts.settlement.shop.SettlementShops;
import net.minecraft.server.MinecraftServer;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.stream.Collectors;

/**
 * What the hooded stranger has under the cloak: one thing a shift, once. The goods of the role's {@code shop} are the ones
 * it may be, and {@code carry} is how often each comes up against the others.
 */
@NullMarked
public record KnockturnShelves(MinecraftServer server, @Nullable String ware) implements SettlementShops.Shelves {

    private static final String ROLE = WizardsAndBeastsMod.MODID + ":" + KnockturnShifts.STRANGER;

    /** The stranger's one ware, or null at anybody else's side. */
    public static @Nullable KnockturnShelves at(SettlementNpcEntity npc) {
        NpcRole role = npc.role();
        MinecraftServer server = npc.level().getServer();
        if (server == null || role == null || role.shop().isEmpty() || !npc.roleId().equals(ROLE)) {
            return null;
        }
        Map<String, Float> weights = role.shop().get().goods().entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, entry -> entry.getValue().carry()));
        return new KnockturnShelves(server, KnockturnShifts.ware(server.overworld().getSeed(),
                KnockturnAlley.shift(server).index(), weights));
    }

    @Override
    public boolean carries(String good) {
        return good.equals(ware);
    }

    @Override
    public int left(String good) {
        return carries(good) && !KnockturnData.get(server).sold(KnockturnShifts.STRANGER,
                KnockturnAlley.shift(server).index()) ? 1 : 0;
    }

    @Override
    public void take(String good, int count) {
        KnockturnData.get(server).sell(KnockturnShifts.STRANGER, KnockturnAlley.shift(server).index());
    }
}
