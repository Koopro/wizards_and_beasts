package at.koopro.wizardsandbeasts.client.travel;

import at.koopro.wizardsandbeasts.client.location.LocationScreen;
import at.koopro.wizardsandbeasts.network.travel.BusRideS2CPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import org.jspecify.annotations.NullMarked;

/**
 * The ride on the Knight Bus from the inside: a dark deck, the lights of places going by its windows far too fast, a jolt
 * now and then, and a flash with each of the two bangs. How much it shakes and flashes is the player's own setting for
 * screen distortion.
 */
@NullMarked
public final class KnightBusScreen extends Screen {

    private static final long CLOSING_MS = 450;
    /** The first bang: the bus is off, {@code KnightBusEntity.LEAVE_TICKS} after it began to move. */
    private static final long FIRST_BANG_MS = 1300;
    private static final long FLASH_MS = 350;
    /** The dark lasts a little after the stop is there, so that nothing is seen of it being put together. */
    private static final long DARK_MS = 500;
    private static final long OPENING_MS = 900;
    private static final long GIVE_UP_MS = 40_000;

    private static final int NIGHT = 0x0B0812;
    private static final int GLASS = 0x141026;
    private static final int PANEL = 0x3A1B58;
    private static final int PANEL_SHADE = 0x25103B;
    private static final int BRASS = 0xB88A34;
    private static final int FLOOR = 0x4A3222;
    private static final int CURTAIN = 0x8E2A3A;
    private static final int LINEN = 0xE6DCC4;
    private static final int QUILT = 0x6A3A9A;
    private static final int ROOF = 0x1E1836;
    private static final int WINDOWS = 4;
    private static final int[] LIGHTS = {0xFFD98A, 0xFFB65C, 0xFFF1C4, 0x9FC4FF};

    private final long openedAt = Util.getMillis();
    /** When the world begins to show again; 0 while nobody has said so. */
    private long wakingAt;

    private final boolean night;

    private KnightBusScreen(boolean night) {
        super(CommonComponents.EMPTY);
        this.night = night;
    }

    public static void show(BusRideS2CPayload.Part part) {
        Minecraft minecraft = Minecraft.getInstance();
        switch (part) {
            case ABOARD -> {
                if (minecraft.screen instanceof LocationScreen) {
                    minecraft.setScreen(null);
                }
            }
            case DARK -> minecraft.setScreen(new KnightBusScreen(minecraft.level == null || !minecraft.level.isBrightOutside()));
            case THERE -> {
                if (minecraft.screen instanceof KnightBusScreen screen) {
                    screen.wake();
                }
            }
        }
    }

    private void wake() {
        if (wakingAt == 0) {
            wakingAt = Util.getMillis() + DARK_MS;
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
        float dark = ease((now - openedAt) / (float) CLOSING_MS);
        if (wakingAt != 0) {
            dark = Math.min(dark, 1.0f - ease((now - wakingAt) / (float) OPENING_MS));
        }
        float shake = Mth.clamp(minecraft.options.screenEffectScale().get().floatValue(), 0.0f, 1.0f);
        float t = (now - openedAt) / 1000.0f;
        // Every second and a half it goes over something.
        float jolt = (float) Math.exp(-5.0f * (t % 1.5f)) * Mth.sin(t * 60.0f);
        int dy = Math.round(shake * (jolt * 9.0f + Mth.sin(t * 23.0f) * 1.2f));
        int dx = Math.round(shake * Mth.sin(t * 7.0f) * 3.0f);
        graphics.fill(0, 0, width, height, colour(NIGHT, dark));
        // With every jolt the furniture slides, and comes back.
        int slide = dx + Math.round(shake * 26.0f * Mth.sin((t % 1.5f) * 2.1f) * (float) Math.exp(-1.2f * (t % 1.5f)));
        deck(graphics, t, dx, dy, slide, dark);
        float flash = Math.max(flash(now, openedAt + FIRST_BANG_MS), wakingAt == 0 ? 0.0f : flash(now, wakingAt - DARK_MS));
        if (flash > 0.0f) {
            graphics.fill(0, 0, width, height, colour(0xFFF6E0, flash * 0.45f * shake));
        }
    }

    private static float flash(long now, long at) {
        return now < at || now > at + FLASH_MS ? 0.0f : 1.0f - (now - at) / (float) FLASH_MS;
    }

    /**
     * The lower deck: a wall with four windows, what goes by outside them, candles in their brackets, and what the deck is
     * furnished with, brass beds by night and chairs by day. The furniture is not fastened to the floor.
     */
    private void deck(GuiGraphics graphics, float t, int dx, int dy, int slide, float alpha) {
        int margin = 14;
        int top = height / 7 + dy;
        int bottom = height * 11 / 20 + dy;
        graphics.fill(0, 0, width, height, colour(PANEL_SHADE, alpha));
        graphics.fill(0, bottom + 14, width, height * 4 / 5 + dy, colour(PANEL, alpha));
        graphics.fill(0, bottom + 14, width, bottom + 16, colour(BRASS, alpha));
        graphics.fill(0, height * 4 / 5 + dy, width, height, colour(FLOOR, alpha));
        int each = (width + 2 * margin) / WINDOWS;
        for (int i = 0; i < WINDOWS; i++) {
            int left = -margin + i * each + 14 + dx;
            int right = left + each - 28;
            graphics.fill(left - 3, top - 3, right + 3, bottom + 3, colour(BRASS, alpha));
            graphics.fill(left, top, right, bottom, colour(GLASS, alpha));
            graphics.enableScissor(Math.max(0, left), Math.max(0, top), Math.min(width, right), Math.min(height, bottom));
            outside(graphics, t, top, bottom, alpha);
            graphics.disableScissor();
            graphics.fill(left, top, left + 7, bottom, colour(CURTAIN, alpha));
            graphics.fill(right - 7, top, right, bottom, colour(CURTAIN, alpha));
            candle(graphics, right + 14, (top + bottom) / 2, t + i, alpha);
        }
        int wide = Math.max(60, each - 40);
        for (int i = 0; i < WINDOWS; i++) {
            int left = -margin + i * each + 20 + slide;
            if (night) {
                bed(graphics, left, wide, alpha);
            } else {
                chair(graphics, left + wide / 4, wide / 2, alpha);
            }
        }
    }

    private static void candle(GuiGraphics graphics, int x, int y, float t, float alpha) {
        int flicker = Math.round(Mth.sin(t * 11.0f) * 1.5f);
        for (int glow = 26; glow > 6; glow -= 5) {
            graphics.fill(x - glow, y - glow - 6, x + glow, y + glow - 6, colour(LIGHTS[0], alpha * 0.05f));
        }
        graphics.fill(x - 6, y + 8, x + 6, y + 10, colour(BRASS, alpha));
        graphics.fill(x - 1, y + 10, x + 1, y + 18, colour(BRASS, alpha));
        graphics.fill(x - 2, y - 2, x + 2, y + 8, colour(LINEN, alpha));
        graphics.fill(x - 2, y - 9 - flicker, x + 2, y - 3, colour(LIGHTS[1], alpha));
        graphics.fill(x - 1, y - 7, x + 1, y - 3, colour(LIGHTS[2], alpha));
    }

    private void bed(GuiGraphics graphics, int left, int wide, float alpha) {
        int foot = height - height / 12;
        int high = height / 5;
        graphics.fill(left + 3, foot - high / 2, left + wide - 3, foot - 8, colour(LINEN, alpha));
        graphics.fill(left + wide / 4, foot - high / 2 - 3, left + wide - 3, foot - 6, colour(QUILT, alpha));
        for (int bar = 0; bar <= 4; bar++) {
            graphics.fill(left + bar * 5, foot - high, left + bar * 5 + 2, foot - 6, colour(BRASS, alpha));
        }
        graphics.fill(left - 1, foot - high - 2, left + 23, foot - high + 1, colour(BRASS, alpha));
        graphics.fill(left - 1, foot - high - 2, left + 3, foot, colour(BRASS, alpha));
        graphics.fill(left + wide - 4, foot - high * 2 / 3, left + wide, foot, colour(BRASS, alpha));
    }

    private void chair(GuiGraphics graphics, int left, int wide, float alpha) {
        int foot = height - height / 12;
        int high = height / 4;
        graphics.fill(left, foot - high, left + wide, foot - 8, colour(CURTAIN, alpha));
        graphics.fill(left + 4, foot - high + 4, left + wide - 4, foot - high / 2, colour(QUILT, alpha));
        graphics.fill(left - 5, foot - high / 2, left + wide + 5, foot - 8, colour(CURTAIN, alpha));
        graphics.fill(left - 3, foot - 8, left + 1, foot, colour(BRASS, alpha));
        graphics.fill(left + wide - 1, foot - 8, left + wide + 3, foot, colour(BRASS, alpha));
    }

    /** Roofs, and lamps before them, all of it far too fast. */
    private void outside(GuiGraphics graphics, float t, int top, int bottom, float alpha) {
        int run = width + 400;
        for (int i = 0; i < 9; i++) {
            int x = width + 200 - Math.floorMod((int) (t * 620.0f) + i * run / 9, run);
            int high = (bottom - top) * (30 + i * 53 % 45) / 100;
            graphics.fill(x, bottom - high, x + 70 + i * 29 % 60, bottom, colour(ROOF, alpha));
            graphics.fill(x + 18, bottom - high + 10, x + 26, bottom - high + 18, colour(LIGHTS[1], alpha * 0.7f));
        }
        for (int i = 0; i < 14; i++) {
            float speed = 900.0f + i * 577 % 900;
            int x = width + 200 - Math.floorMod((int) (t * speed) + i * 311, run);
            int y = top + 8 + Math.floorMod(i * 47 + (int) (t * speed / run) * 29, Math.max(1, bottom - top - 18));
            int length = 60 + i * 37 % 110;
            int light = LIGHTS[i % LIGHTS.length];
            graphics.fill(x, y - 3, x + length, y + 7, colour(light, alpha * 0.10f));
            graphics.fill(x, y - 1, x + length, y + 5, colour(light, alpha * 0.22f));
            graphics.fill(x, y, x + length * 2 / 3, y + 4, colour(light, alpha * 0.5f));
            graphics.fill(x, y, x + 12, y + 4, colour(light, alpha));
        }
    }

    private static float ease(float f) {
        f = Mth.clamp(f, 0.0f, 1.0f);
        return f * f * (3.0f - 2.0f * f);
    }

    private static int colour(int rgb, float alpha) {
        return ARGB.color(Mth.clamp(Math.round(alpha * 255.0f), 0, 255), rgb);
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
