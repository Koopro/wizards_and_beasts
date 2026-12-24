package at.koopro.wizardsandbeasts.ministry.building.veil;

import at.koopro.wizardsandbeasts.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.NullMarked;

/** Saves nothing. It carries the veil's renderer, and on the client remembers when somebody last went through. */
@NullMarked
public final class DeathVeilBlockEntity extends BlockEntity {

    /** Block event: somebody passed; the parameter is 1 if they went towards the positive side. */
    static final int PASSED = 1;
    /** How long the cloth takes to come to rest again. */
    public static final int FLUTTER_TICKS = 44;

    private long passedAt = Long.MIN_VALUE;
    private int towards = 1;

    public DeathVeilBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DEATH_VEIL.get(), pos, state);
    }

    @Override
    public boolean triggerEvent(int id, int parameter) {
        if (id != PASSED) {
            return super.triggerEvent(id, parameter);
        }
        if (level != null && level.isClientSide()) {
            passedAt = level.getGameTime();
            towards = parameter == 1 ? 1 : -1;
        }
        return true;
    }

    static void clientTick(Level level, BlockPos pos, BlockState state, DeathVeilBlockEntity veil) {
        at.koopro.wizardsandbeasts.client.ministry.veil.DeathVeilWhispers.tick(level, pos);
    }

    /**
     * How hard the cloth flutters, 0 at rest to 1: "as though in a high wind" for a moment, then it falls back
     * (CANON, OotP ch. 35).
     */
    public float flutter(float partialTick) {
        if (level == null || passedAt == Long.MIN_VALUE) {
            return 0f;
        }
        return strength(level.getGameTime() - passedAt + partialTick);
    }

    static float strength(float age) {
        if (age < 0f || age >= FLUTTER_TICKS) {
            return 0f;
        }
        float rise = Math.min(1f, age / 5f);
        float fall = Math.max(0f, (age - 14f) / (FLUTTER_TICKS - 14f));
        return rise * (1f - fall * fall * (3f - 2f * fall));
    }

    public int towards() {
        return towards;
    }
}
