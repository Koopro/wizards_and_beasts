package at.koopro.wizardsandbeasts.client.hud;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.effect.ModEffects;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

/**
 * Full-screen tint layers for select mob effects (client-only).
 */
public final class MobEffectFullscreenOverlays {

    public static final Identifier ID = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "mob_effect_fullscreen");

    private MobEffectFullscreenOverlays() {}

    public static void render(GuiGraphics graphics, DeltaTracker delta) {
        Player player = HudOverlays.overlayTarget();
        if (player == null) {
            return;
        }
        int w = graphics.guiWidth();
        int h = graphics.guiHeight();
        int tick = player.tickCount;

        if (player.hasEffect(ModEffects.OBSCURO)) {
            graphics.fill(0, 0, w, h, 0xF0000000);
            return;
        }

        if (player.hasEffect(ModEffects.FURNUNCULUS)) {
            int edge = Math.min(48, w / 8);
            int c = (0x33 << 24) | 0x663300;
            graphics.fill(0, 0, w, edge, c);
            graphics.fill(0, h - edge, w, h, c);
            graphics.fill(0, 0, edge, h, c);
            graphics.fill(w - edge, 0, w, h, c);
        }

        if (player.hasEffect(ModEffects.CONFUNDO)) {
            int phase = (tick / 10) % 2;
            int tint = phase == 0 ? 0x18FF0000 : 0x180000FF;
            graphics.fill(0, 0, w, h, tint);
        }

        var chillEffect = player.getEffect(ModEffects.DEMENTOR_CHILL);
        if (chillEffect != null) {
            int amp = chillEffect.getAmplifier(); // 0–3
            // Dark blue-grey vignette scaled by amplifier (alpha 0x20..0x50)
            int alpha = 0x20 + amp * 0x10;
            vignette(graphics, w, h, 80 + amp * 24, alpha, 0x1A2A4A);
        }

        if (player.hasEffect(ModEffects.SOUL_DRAINED)) {
            // Pale grey full-screen wash
            int pulse = (int)(Math.sin(tick * 0.03) * 8 + 24);
            graphics.fill(0, 0, w, h, (pulse << 24) | 0xE0E0E0);
        }

        var gazeLock = player.getEffect(ModEffects.BASILISK_GAZE_LOCK);
        if (gazeLock != null) {
            boolean meetsGaze = gazeLock.getAmplifier() >= 1;
            float progress = 1.0f - Math.min(1.0f, Math.max(0.0f,
                    gazeLock.getDuration() / (float) at.koopro.wizardsandbeasts.effect.BasiliskGazeLockEffect.WINDUP_TICKS));
            int edge = (int) (60 + progress * 120);
            int pulse = (int) (Math.sin(tick * 0.6) * 0x20 + 0x60 + progress * 0x60);
            vignette(graphics, w, h, edge, pulse, meetsGaze ? 0x8B0000 : 0x707070);
        }
    }

    private static final int VIGNETTE_STEPS = 16;

    /**
     * Darkens the screen from its rim inwards, in rings that fade out towards the middle. One frame of a single shade
     * left a hard-edged box around the crosshair, and where top and bottom met on a small screen, a bright band.
     *
     * @param alpha strength at the rim, 0 to 255
     */
    private static void vignette(GuiGraphics graphics, int w, int h, int reach, int alpha, int rgb) {
        int depth = Math.min(reach, Math.min(w, h) / 2);
        for (int step = 0; step < VIGNETTE_STEPS; step++) {
            int from = depth * step / VIGNETTE_STEPS;
            int to = depth * (step + 1) / VIGNETTE_STEPS;
            int color = (Math.min(255, alpha * 2) * (VIGNETTE_STEPS - step) / (VIGNETTE_STEPS + 1) << 24) | rgb;
            graphics.fill(from, from, w - from, to, color);
            graphics.fill(from, h - to, w - from, h - from, color);
            graphics.fill(from, to, to, h - to, color);
            graphics.fill(w - to, to, w - from, h - to, color);
        }
    }
}
