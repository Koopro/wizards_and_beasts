package at.koopro.wizardsandbeasts.client.form;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.animagus.ritual.AnimagusRitualRules;
import at.koopro.wizardsandbeasts.animagus.ritual.AnimagusVision;
import at.koopro.wizardsandbeasts.client.form.state.ClientFormStates;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.form.def.FormDefinitions;
import at.koopro.wizardsandbeasts.form.def.FormKind;
import at.koopro.wizardsandbeasts.network.animagus.AnimagusSummaryS2CPayload;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * A small parchment chip, top left, for what an Animagus needs to keep in mind (heritage remake P6): in the animal,
 * its name and when the way back opens; during the ritual, the one thing not to forget (the leaf, the recitals, the
 * lightning). Nothing at all otherwise.
 */
@NullMarked
public final class AnimagusHud {

    public static final Identifier ID = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "animagus_hud");
    private static final int PAD = 4;

    private AnimagusHud() {}

    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) {
            return;
        }
        Component[] lines = lines(mc);
        if (lines == null) {
            return;
        }
        Font font = mc.font;
        int w = 0;
        for (Component line : lines) {
            w = Math.max(w, font.width(line));
        }
        w += PAD * 2;
        int h = lines.length * (font.lineHeight + 1) + PAD * 2 - 1;
        int x = 6;
        int y = 6;
        // A slim parchment slip, not the dialog frame: the frame's border is thicker than the chip's padding.
        g.fill(x, y, x + w, y + h, WizardsPalette.BOARD_INK_3);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, WizardsPalette.BOARD);
        g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, WizardsPalette.BOARD_SHADE);
        int ty = y + PAD;
        for (int i = 0; i < lines.length; i++) {
            g.drawString(font, lines[i], x + PAD, ty, i == 0 ? WizardsPalette.BOARD_INK : WizardsPalette.BOARD_INK_2,
                    false);
            ty += font.lineHeight + 1;
        }
    }

    private static Component @Nullable [] lines(Minecraft mc) {
        AnimagusSummaryS2CPayload s = ClientAnimagus.get();
        var state = ClientFormStates.get(mc.player.getUUID());
        boolean inAnimal = state.transformed() && state.form()
                .map(FormDefinitions::clientGet).map(def -> def.kind() == FormKind.ANIMAGUS).orElse(false);
        if (inAnimal) {
            Component name = AnimagusVision.animal(state.form().get().getPath());
            int secs = ClientAnimagus.lockSecondsLeft();
            Component way = s.animalMind() ? Component.translatable("hud.wizards_and_beasts.animagus.animal_mind")
                    : secs > 0 ? Component.translatable("hud.wizards_and_beasts.animagus.beginner", secs)
                    : Component.translatable("hud.wizards_and_beasts.animagus.free");
            return new Component[]{name, way};
        }
        return switch (s.stage()) {
            case "leaf" -> new Component[]{
                    Component.translatable("hud.wizards_and_beasts.animagus.leaf", s.leafDaysLeft()),
                    Component.translatable("hud.wizards_and_beasts.animagus.leaf_warning")};
            case "brewing" -> new Component[]{Component.translatable("hud.wizards_and_beasts.animagus.brewing")};
            case "stored" -> new Component[]{s.heartbeat()
                    ? Component.translatable("hud.wizards_and_beasts.animagus.heartbeat")
                    : Component.translatable("hud.wizards_and_beasts.animagus.recite", s.recitals(),
                    AnimagusRitualRules.RECITALS_FOR_HEARTBEAT)};
            case "brewed" -> new Component[]{Component.translatable("hud.wizards_and_beasts.animagus.lightning")};
            case "draught" -> new Component[]{Component.translatable("hud.wizards_and_beasts.animagus.draught")};
            default -> null;
        };
    }
}
