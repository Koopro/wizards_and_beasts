package at.koopro.wizardsandbeasts.client.snatcher;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import org.jspecify.annotations.NullMarked;

/**
 * What somebody sees whom the Snatchers have overpowered: the world goes black, and a while later it is another place.
 * Nothing is carried in or out of the hands meanwhile, which is why it is a screen.
 */
@NullMarked
public final class CarriedOffScreen extends Screen {

    /** The server moves them once this is over ({@code CaptureRules.BLACK_TICKS}). */
    private static final long CLOSING_MS = 550;
    /** The dark lasts a little after the other place is there, so that nothing is seen of it being put together. */
    private static final long DARK_MS = 700;
    private static final long OPENING_MS = 1800;
    private static final long GIVE_UP_MS = 5000;

    private final long openedAt = Util.getMillis();
    /** When the world begins to show again; 0 while nobody has said so. */
    private long wakingAt;

    private CarriedOffScreen() {
        super(CommonComponents.EMPTY);
    }

    public static void show(boolean waking) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!waking) {
            minecraft.setScreen(new CarriedOffScreen());
        } else if (minecraft.screen instanceof CarriedOffScreen screen) {
            screen.wake();
        }
    }

    private void wake() {
        if (wakingAt == 0) {
            wakingAt = Math.max(Util.getMillis(), openedAt + CLOSING_MS) + DARK_MS;
        }
    }

    @Override
    public void tick() {
        long now = Util.getMillis();
        if (wakingAt == 0 && now - openedAt >= GIVE_UP_MS) {
            wake();
        } else if (wakingAt != 0 && now - wakingAt >= OPENING_MS) {
            onClose();
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long now = Util.getMillis();
        float dark = Mth.clamp((now - openedAt) / (float) CLOSING_MS, 0.0f, 1.0f);
        if (wakingAt != 0) {
            dark = Math.min(dark, 1.0f - Mth.clamp((now - wakingAt) / (float) OPENING_MS, 0.0f, 1.0f));
        }
        float eased = dark * dark * (3.0f - 2.0f * dark);
        graphics.fill(0, 0, width, height, ARGB.color(Math.round(eased * 255.0f), 0x000000));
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
