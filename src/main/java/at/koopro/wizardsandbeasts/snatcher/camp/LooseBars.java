package at.koopro.wizardsandbeasts.snatcher.camp;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import org.jspecify.annotations.NullMarked;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The two bars at the back of the cage that somebody has worked at before. Held with an empty hand they come out:
 * unheard while crouching, sooner and with a rattle while standing. From outside it goes the same way.
 */
@NullMarked
final class LooseBars {

    /** Between two rattles of somebody who does not care who hears. */
    private static final int RATTLE_TICKS = 16;
    private static final int CRACKS = 10;

    private static final class Work {
        BlockPos camp = BlockPos.ZERO;
        List<BlockPos> bars = List.of();
        ServerLevel level;
        float done;
        int last;
        int rattled;

        Work(ServerLevel level) {
            this.level = level;
        }
    }

    private static final Map<UUID, Work> WORK = new HashMap<>();

    private LooseBars() {}

    /** @return whether this was a hand on a loose bar */
    static boolean use(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.level();
        if (!player.getMainHandItem().isEmpty() || !(level.getBlockState(pos).getBlock() instanceof FenceBlock)) {
            return false;
        }
        SnatcherCamp camp = SnatcherCamp.around(level, pos);
        if (camp == null || !camp.isLooseBar(pos)) {
            return false;
        }
        int now = level.getServer().getTickCount();
        Work work = WORK.computeIfAbsent(player.getUUID(), id -> new Work(level));
        boolean fresh = now - work.last > CaptureRules.WORK_PAUSE || !work.camp.equals(camp.origin()) || work.level != level;
        work.done = fresh ? 0.0f : CaptureRules.worked(work.done, now - work.last, player.isCrouching());
        work.last = now;
        work.camp = camp.origin();
        work.level = level;
        work.bars = camp.plan().looseBars().stream().map(camp::at).toList();
        boolean loud = !player.isCrouching();
        if (work.done >= 1.0f) {
            WORK.remove(player.getUUID());
            cracks(player.getUUID(), work, -1);
            out(level, camp, work.bars, loud, player);
            return true;
        }
        if (fresh) {
            player.displayClientMessage(Component.translatable("snatcher.wizards_and_beasts.bars."
                    + (loud ? "loud" : "quiet")), true);
            work.rattled = now - RATTLE_TICKS;
        }
        if (loud && now - work.rattled >= RATTLE_TICKS) {
            work.rattled = now;
            SnatcherCaptives.noise(level, camp, pos);
        }
        cracks(player.getUUID(), work, Math.min(CRACKS - 1, (int) (work.done * CRACKS)));
        return true;
    }

    private static void out(ServerLevel level, SnatcherCamp camp, List<BlockPos> bars, boolean loud, ServerPlayer player) {
        for (BlockPos bar : bars) {
            if (!(level.getBlockState(bar).getBlock() instanceof FenceBlock)) {
                continue;
            }
            if (loud) {
                level.destroyBlock(bar, false, player);
            } else {
                level.setBlock(bar, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        if (loud) {
            SnatcherCaptives.noise(level, camp, bars.getFirst());
        } else {
            level.playSound(null, bars.getFirst(), SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.25f, 0.7f);
        }
        player.displayClientMessage(Component.translatable("snatcher.wizards_and_beasts.bars.out"), true);
    }

    /** The damage shows on both bars. The ids are nobody's: a player's own would be hidden from that player. */
    private static void cracks(UUID player, Work work, int stage) {
        int id = 0x40000000 | player.hashCode() & 0x3FFFFFFE;
        for (int i = 0; i < work.bars.size(); i++) {
            work.level.destroyBlockProgress(-(id + i), work.bars.get(i), stage);
        }
    }

    static void tick(MinecraftServer server) {
        if (WORK.isEmpty()) {
            return;
        }
        int now = server.getTickCount();
        WORK.entrySet().removeIf(entry -> {
            boolean over = now - entry.getValue().last > CaptureRules.WORK_PAUSE;
            if (over) {
                cracks(entry.getKey(), entry.getValue(), -1);
            }
            return over;
        });
    }

    static void clear() {
        WORK.clear();
    }
}
