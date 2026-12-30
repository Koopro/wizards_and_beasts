package at.koopro.wizardsandbeasts.client.settlement;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.NullMarked;

/**
 * When a townsperson's name is read: close by and in plain view. The living-entity renderer they are drawn with would
 * show it always, through every wall of the street.
 */
@NullMarked
public final class NpcNames {

    private static final double RANGE_SQ = 12.0 * 12.0;

    private NpcNames() {}

    static boolean readable(LivingEntity npc, double distanceSq) {
        var viewer = Minecraft.getInstance().player;
        return npc.hasCustomName() && distanceSq <= RANGE_SQ && viewer != null && viewer.hasLineOfSight(npc);
    }
}
