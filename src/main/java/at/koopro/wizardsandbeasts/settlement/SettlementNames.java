package at.koopro.wizardsandbeasts.settlement;

import at.koopro.wizardsandbeasts.diagon.DiagonAlley;
import at.koopro.wizardsandbeasts.diagon.DiagonAlleyEvents;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.settlement.street.Streets;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** What a hamlet is called: rolled once from its site's seed, from original names, and the same for everyone. */
@NullMarked
public final class SettlementNames {

    /** Lang keys {@code settlement.wizards_and_beasts.name.<i>}. */
    public static final int NAME_COUNT = 8;

    public static final String HOGSMEADE = "hogsmeade";

    private SettlementNames() {}

    public static Component ofSeed(long seed) {
        return Component.translatable("settlement.wizards_and_beasts.name." + Math.floorMod(seed, NAME_COUNT));
    }

    /**
     * The place at {@code pos} if it is one with a name of its own: {@code diagon_alley}, {@code leaky_cauldron} or
     * {@link #HOGSMEADE}. Null for a hamlet, whose name is rolled.
     */
    public static @Nullable String landmark(ServerLevel level, BlockPos pos) {
        if (level.dimension() == DiagonAlley.LEVEL) {
            return "diagon_alley";
        }
        if (DiagonAlleyEvents.inPub(level, pos)) {
            return "leaky_cauldron";
        }
        return Streets.inVillage(level, pos) ? HOGSMEADE : null;
    }

    /** The name of the place {@code keeper} keeps a post in. */
    public static Component of(ServerPlayer player, Entity keeper) {
        String landmark = landmark(player.level(), keeper.blockPosition());
        if (landmark != null) {
            return Component.translatable("settlement.wizards_and_beasts." + landmark + ".title");
        }
        if (keeper.level() instanceof ServerLevel level && keeper.hasData(ModAttachments.SETTLEMENT_POST.get())) {
            SettlementData.Site site = SettlementData.get(level).site(keeper.getData(ModAttachments.SETTLEMENT_POST.get()).site());
            if (site != null) {
                return ofSeed(site.seed());
            }
        }
        return Component.translatable("settlement.wizards_and_beasts.unnamed");
    }
}
