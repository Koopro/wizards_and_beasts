package at.koopro.wizardsandbeasts.settlement.hours;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.settlement.post.SettlementPostBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Which shop a street door belongs to, for the shops that are loaded, on either side. A door of a shut shop does not open
 * from the street: using it is a knock. From within it always opens, so nobody is ever locked in.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class ShopDoors {

    private static final Map<Level, Map<BlockPos, SettlementPostBlockEntity>> DOORS = new WeakHashMap<>();

    private ShopDoors() {}

    /** {@code post} keeps these doors now, and none it had before. A door somebody else keeps stays theirs. */
    public static synchronized void keep(Level level, SettlementPostBlockEntity post, List<BlockPos> doors) {
        drop(level, post);
        Map<BlockPos, SettlementPostBlockEntity> kept = DOORS.computeIfAbsent(level, any -> new HashMap<>());
        for (BlockPos door : doors) {
            SettlementPostBlockEntity other = kept.get(door);
            if (other == null || other.isRemoved()) {
                kept.put(door, post);
            }
        }
    }

    public static synchronized void drop(Level level, SettlementPostBlockEntity post) {
        Map<BlockPos, SettlementPostBlockEntity> kept = DOORS.get(level);
        if (kept != null) {
            kept.values().removeIf(post::equals);
        }
    }

    /** The shop behind the door whose lower half is at {@code door}. */
    public static synchronized @Nullable SettlementPostBlockEntity at(Level level, BlockPos door) {
        SettlementPostBlockEntity post = DOORS.getOrDefault(level, Map.of()).get(door);
        return post == null || post.isRemoved() ? null : post;
    }

    /** The shops in {@code level} open to the street, whose street door is within {@code range} of {@code from}. */
    public static synchronized List<SettlementPostBlockEntity> open(ServerLevel level, BlockPos from, double range) {
        List<SettlementPostBlockEntity> open = new ArrayList<>();
        for (Map.Entry<BlockPos, SettlementPostBlockEntity> entry : DOORS.getOrDefault(level, Map.of()).entrySet()) {
            SettlementPostBlockEntity post = entry.getValue();
            if (!post.isRemoved() && entry.getKey().equals(post.room().front()) && entry.getKey().closerThan(from, range)
                    && post.serves() && !post.woken()) {
                open.add(post);
            }
        }
        open.sort(java.util.Comparator.comparing(SettlementPostBlockEntity::getBlockPos));
        return open;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onUseDoor(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        BlockState state = level.getBlockState(event.getPos());
        if (!(state.getBlock() instanceof DoorBlock) || state.getValue(DoorBlock.OPEN)) {
            return;
        }
        BlockPos door = state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER ? event.getPos() : event.getPos().below();
        SettlementPostBlockEntity shop = at(level, door);
        if (shop == null || !shop.shut() || !outside(event.getEntity(), door, state)) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getHand() == InteractionHand.MAIN_HAND && event.getEntity() instanceof ServerPlayer player) {
            shop.knock(player);
        }
    }

    /**
     * The shut panel stands at the street's edge of the door's block, so someone pressed against it from within is a
     * little past the middle of the block, and someone in the street is past the edge. This lies between the two.
     */
    private static final double PANEL = 0.4;

    /** Whether {@code player} stands on the street's side of the door. */
    private static boolean outside(Player player, BlockPos door, BlockState state) {
        Direction out = state.getValue(DoorBlock.FACING).getOpposite();
        return (player.getX() - door.getX() - 0.5) * out.getStepX() + (player.getZ() - door.getZ() - 0.5) * out.getStepZ() > PANEL;
    }
}
