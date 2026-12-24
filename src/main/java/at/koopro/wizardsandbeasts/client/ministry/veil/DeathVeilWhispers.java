package at.koopro.wizardsandbeasts.client.ministry.veil;

import at.koopro.wizardsandbeasts.client.ability.state.ClientAbilityCache;
import at.koopro.wizardsandbeasts.entity.beast.ThestralEntity;
import at.koopro.wizardsandbeasts.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;

/**
 * The murmuring behind the veil. Harry and Luna hear it, Ron and Hermione do not (CANON, OotP ch. 34 and 38); that it is
 * those who have seen death, who also see thestrals, is INTERPRETATION. It grows while one stands and looks at the
 * cloth, and pulls at nobody: walking on is the player's own affair.
 */
@NullMarked
public final class DeathVeilWhispers {

    private static final double REACH = 12;
    private static final int ENTRANCED = 160;

    private static int looking;
    private static long next;

    private DeathVeilWhispers() {}

    public static void tick(Level level, BlockPos veil) {
        LocalPlayer player = Minecraft.getInstance().player;
        Vec3 cloth = Vec3.atBottomCenterOf(veil).add(0, 2.5, 0);
        if (player == null || player.getEyePosition().distanceToSqr(cloth) > REACH * REACH) {
            looking = 0;
            return;
        }
        if (!ClientAbilityCache.get().abilityFlags().contains(ThestralEntity.WITNESSED_DEATH_FLAG)) {
            return;
        }
        boolean at = player.getViewVector(1f).dot(cloth.subtract(player.getEyePosition()).normalize()) > 0.85;
        looking = Math.clamp(looking + (at ? 1 : -3), 0, ENTRANCED);
        long now = level.getGameTime();
        if (next > now + 400) {
            next = 0;   // another world, whose clock started lower
        }
        if (now < next) {
            return;
        }
        float held = looking / (float) ENTRANCED;
        next = now + 110 - (int) (60 * held) + level.random.nextInt(50);
        level.playLocalSound(cloth.x, cloth.y, cloth.z, ModSounds.DEATH_VEIL_WHISPER.get(), SoundSource.AMBIENT,
                0.3f + 0.6f * held, 0.75f + level.random.nextFloat() * 0.2f, false);
    }
}
