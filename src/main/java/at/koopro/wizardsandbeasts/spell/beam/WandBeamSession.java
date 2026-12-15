package at.koopro.wizardsandbeasts.spell.beam;

import at.koopro.wizardsandbeasts.spell.core.*;

import net.minecraft.core.BlockPos;

import org.jspecify.annotations.Nullable;
import java.util.Objects;
import java.util.UUID;

/** Per-player state for a held wand-beam channel. */
final class WandBeamSession {

    @Nullable String spellId;
    int beamTicks;
    boolean avadaConsumed;
    @Nullable UUID lastCrucioTarget;
    /** Ticks the current Crucio beam has held its present victim; resets when the target changes. */
    int crucioHoldTicks;
    @Nullable UUID lastLeviosaTarget;
    @Nullable Boolean lastLeviosaHadNoGravity;
    int leviosaMissTicks;
    float leviosaHoldDistance = 6.0f;
    float leviosaLastCommandedSpeed;
    int lastLeviosaSlamTick = -9999;
    /**
     * Set once this hold has thrown what it was lifting. Nothing is lifted again until the button comes
     * up: the thrown target is still under the crosshair, and the next tick's scan would catch it.
     */
    boolean leviosaThrown;
    int lastProficiencyHitTick;
    /**
     * Set the first time this hold's beam does its work (a hit that counts as practice: a kill, a held
     * victim, a lift, water placed). An acted channel owes its cooldown whether or not the release casts
     * (WandBeamChannelLogic#endChannel).
     */
    boolean acted;
    @Nullable UUID cachedTarget;
    @Nullable BlockPos aguamentiWaterAim;
    int aguamentiWaterHold;

    void resetWaterAim() {
        aguamentiWaterAim = null;
        aguamentiWaterHold = 0;
    }

    void syncSpell(String id) {
        if (!Objects.equals(spellId, id)) {
            spellId = id;
            beamTicks = 0;
            avadaConsumed = false;
            lastCrucioTarget = null;
            crucioHoldTicks = 0;
            lastLeviosaTarget = null;
            lastLeviosaHadNoGravity = null;
            leviosaMissTicks = 0;
            leviosaHoldDistance = 6.0f;
            leviosaLastCommandedSpeed = 0f;
            lastLeviosaSlamTick = -9999;
            leviosaThrown = false;
            lastProficiencyHitTick = -9999;
            acted = false;
            cachedTarget = null;
            resetWaterAim();
        }
    }
}
