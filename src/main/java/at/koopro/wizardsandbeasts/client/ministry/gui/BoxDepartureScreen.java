package at.koopro.wizardsandbeasts.client.ministry.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.util.Util;
import org.jspecify.annotations.NullMarked;

/**
 * The beginning of a ride: the door of the box closes over the world one leaves and the ground rises before its panes.
 * The other world's arrival replaces this with {@link MinistryDescentScreen}; if none comes, it opens again by itself.
 */
@NullMarked
public final class BoxDepartureScreen extends Screen {

    /** The server lets go of whoever goes up after as long ({@code MinistryBuilding.DEPARTURE_TICKS}). */
    private static final long CLOSING_MS = 500;
    private static final long GIVE_UP_MS = 4000;

    private final boolean down;
    private final Runnable closed;
    private final long openedAt = Util.getMillis();
    private boolean told;

    /** @param closed run once, when nothing of the world shows any more */
    public BoxDepartureScreen(boolean down, Runnable closed) {
        super(CommonComponents.EMPTY);
        this.down = down;
        this.closed = closed;
        BoxRide.begin();
    }

    @Override
    public void tick() {
        long age = Util.getMillis() - openedAt;
        if (!told && age >= CLOSING_MS) {
            told = true;
            closed.run();
        } else if (age >= GIVE_UP_MS) {
            onClose();
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        float f = (Util.getMillis() - openedAt) / (float) CLOSING_MS;
        BoxRide.draw(graphics, width, height, down, BoxRide.ease((f - 0.4f) / 0.6f), BoxRide.ease(f / 0.5f));
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // The world itself is behind it.
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
