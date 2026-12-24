package at.koopro.wizardsandbeasts.snatcher.camp;

import at.koopro.wizardsandbeasts.snatcher.camp.blueprint.CampBlueprint;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.logging.LogUtils;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** One camp as it stands in the world: its drawing, and where the drawing lies. */
@NullMarked
public record SnatcherCamp(BlockPos origin, CampBlueprint plan) {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int DRAWINGS_KEPT = 16;

    private static final Map<Long, CampBlueprint> DRAWINGS = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, CampBlueprint> eldest) {
            return size() > DRAWINGS_KEPT;
        }
    };
    private static final Map<String, BlockState> STATES = new ConcurrentHashMap<>();

    /** The drawing of a seed. Chunks are generated on several threads, and the chunks of one camp ask in a row. */
    public static CampBlueprint drawing(long seed) {
        synchronized (DRAWINGS) {
            return DRAWINGS.computeIfAbsent(seed, CampBlueprint::draw);
        }
    }

    static BlockState state(String text) {
        return STATES.computeIfAbsent(text, unknown -> {
            try {
                return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, unknown, false).blockState();
            } catch (CommandSyntaxException e) {
                LOGGER.error("[WizardsAndBeasts] The Snatcher camp's drawing names an unknown block state: {}", unknown);
                return Blocks.SPRUCE_LOG.defaultBlockState();
            }
        });
    }

    /** The camp with this name in the level's record, or null when there is none. */
    public static @Nullable SnatcherCamp of(ServerLevel level, @Nullable BlockPos origin) {
        SnatcherCampData.Camp camp = SnatcherCampData.get(level).camp(origin);
        return camp == null ? null : new SnatcherCamp(camp.origin(), drawing(camp.seed()));
    }

    /** The camp this block lies in, or null. */
    public static @Nullable SnatcherCamp around(ServerLevel level, BlockPos pos) {
        for (SnatcherCampData.Camp camp : SnatcherCampData.get(level).camps()) {
            int x = pos.getX() - camp.origin().getX();
            int y = pos.getY() - camp.origin().getY();
            int z = pos.getZ() - camp.origin().getZ();
            if (x >= 0 && z >= 0 && y >= 0 && x < CampBlueprint.SIZE && z < CampBlueprint.SIZE && y < CampBlueprint.HEIGHT) {
                return new SnatcherCamp(camp.origin(), drawing(camp.seed()));
            }
        }
        return null;
    }

    public BlockPos at(CampBlueprint.Spot spot) {
        return origin.offset(spot.x(), spot.y(), spot.z());
    }

    public Vec3 middle() {
        return Vec3.atBottomCenterOf(origin.offset(CampBlueprint.SIZE / 2, 1, CampBlueprint.SIZE / 2));
    }

    public boolean inCage(BlockPos feet) {
        return CampBlueprint.inCage(feet.getX() - origin.getX(), feet.getY() - origin.getY(), feet.getZ() - origin.getZ());
    }

    public boolean ofCage(BlockPos pos) {
        return CampBlueprint.ofCage(pos.getX() - origin.getX(), pos.getY() - origin.getY(), pos.getZ() - origin.getZ());
    }

    public boolean isLooseBar(BlockPos pos) {
        return plan.looseBars().stream().anyMatch(bar -> at(bar).equals(pos));
    }

    /**
     * Whether the cage still holds somebody: every block of it is there and there is room to come to in it. The loose
     * bars may be out; the gang puts those back ({@link #mend}). Loads the chunks it stands in.
     */
    public boolean cageHolds(ServerLevel level) {
        for (int x = 0; x < CampBlueprint.SIZE; x++) {
            for (int z = 0; z < CampBlueprint.SIZE; z++) {
                for (int y = 0; y <= 4; y++) {
                    if (!CampBlueprint.ofCage(x, y, z)) {
                        continue;
                    }
                    BlockPos pos = origin.offset(x, y, z);
                    BlockState there = level.getBlockState(pos);
                    boolean asDrawn = there.is(state(plan.state(x, y, z)).getBlock());
                    if (!asDrawn && !(isLooseBar(pos) && there.canBeReplaced())) {
                        return false;
                    }
                }
            }
        }
        return level.noCollision(EntityType.PLAYER.getDimensions().makeBoundingBox(wakingPlace()));
    }

    public Vec3 wakingPlace() {
        return Vec3.atBottomCenterOf(at(plan.prisoner()));
    }

    /** Puts the loose bars back and shuts the door. */
    public void mend(ServerLevel level) {
        for (CampBlueprint.Spot bar : plan.looseBars()) {
            if (level.getBlockState(at(bar)).canBeReplaced()) {
                level.setBlock(at(bar), state(plan.state(bar.x(), bar.y(), bar.z())), Block.UPDATE_ALL);
            }
        }
        for (int x = 0; x < CampBlueprint.SIZE; x++) {
            for (int z = 0; z < CampBlueprint.SIZE; z++) {
                BlockPos pos = origin.offset(x, 1, z);
                if (CampBlueprint.ofCage(x, 1, z) && level.getBlockState(pos).getBlock() instanceof DoorBlock door) {
                    door.setOpen(null, level, level.getBlockState(pos), pos, false);
                }
            }
        }
    }

    /** The box in the chief's tent, or null when it is gone. */
    public @Nullable Container strongbox(ServerLevel level) {
        return level.getBlockEntity(at(plan.strongbox())) instanceof ChestBlockEntity chest ? chest : null;
    }
}
