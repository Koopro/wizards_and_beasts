package at.koopro.wizardsandbeasts.client.ministry.gui;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.ministry.building.MinistryBuilding;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.multiplayer.LevelLoadTracker;
import net.minecraft.util.Util;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterDimensionTransitionScreenEvent;
import org.jspecify.annotations.NullMarked;

/**
 * Sinking through the pavement in the telephone box, or rising out of it, while the other side arrives. Never the
 * "Loading terrain" screen. Once the other side is there it shows through the panes, and then the box is gone.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class MinistryDescentScreen extends LevelLoadingScreen {

    /** The ride lasts this long even where the other side is there at once. */
    private static final long RIDE_MS = 1300;
    private static final long FADE_MS = 700;

    private final boolean down;
    private final long openedAt = Util.getMillis();
    /** When the world began to show; 0 while it does not. */
    private long fadingSince;

    private MinistryDescentScreen(LevelLoadTracker tracker, Reason reason, boolean down) {
        super(tracker, reason);
        this.down = down;
        BoxRide.carryOn();
    }

    @SubscribeEvent
    static void onRegisterTransitions(RegisterDimensionTransitionScreenEvent event) {
        event.registerIncomingEffect(MinistryBuilding.LEVEL, (tracker, reason) -> new MinistryDescentScreen(tracker, reason, true));
        event.registerOutgoingEffect(MinistryBuilding.LEVEL, (tracker, reason) -> new MinistryDescentScreen(tracker, reason, false));
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // The earth covers everything until the world may be seen.
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        float f = faded();
        BoxRide.draw(graphics, width, height, down, 1f - BoxRide.ease(f / 0.7f), 1f - BoxRide.ease((f - 0.35f) / 0.65f));
    }

    /** How much of the ride's end is over: 0 until the world begins to show, 1 when nothing covers it. */
    public float faded() {
        return fadingSince == 0 ? 0f : Math.min(1f, (Util.getMillis() - fadingSince) / (float) FADE_MS);
    }

    /** Asked every tick from the moment the level is ready. */
    @Override
    public void onClose() {
        long now = Util.getMillis();
        if (fadingSince == 0) {
            if (now - openedAt >= RIDE_MS) {
                fadingSince = now;
            }
        } else if (now - fadingSince >= FADE_MS) {
            super.onClose();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
