package at.koopro.wizardsandbeasts.client.gui.util;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.ministry.trace.NpcCaseRules;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Says where a place lies from where someone stands, the same way on every page that does. */
public final class Whereabouts {

    private static final String KEY = "gui." + WizardsAndBeastsMod.MODID + ".apparition_selector.";
    private static final String BEARING = "ministry." + WizardsAndBeastsMod.MODID + ".casework.bearing.";

    /** Blocks within which a place is simply "here". */
    private static final double HERE = 3.0;

    private Whereabouts() {}

    /** "47 blocks, south-east", or "here". */
    public static Component of(Vec3 self, Vec3 place) {
        double distance = self.distanceTo(place);
        int dx = Mth.floor(place.x) - Mth.floor(self.x);
        int dz = Mth.floor(place.z) - Mth.floor(self.z);
        if (distance < HERE) {
            return Component.translatable(BEARING + "here");
        }
        if (dx == 0 && dz == 0) {
            return Component.translatable(KEY + (place.y > self.y ? "above" : "below"), Mth.floor(distance));
        }
        return Component.translatable(KEY + "away", Mth.floor(distance),
                Component.translatable(BEARING + NpcCaseRules.bearing(dx, dz)));
    }
}
