package at.koopro.wizardsandbeasts.client.map;

import at.koopro.wizardsandbeasts.client.education.gui.ScaledParchmentScreen;
import at.koopro.wizardsandbeasts.client.map.ink.MapInk;
import at.koopro.wizardsandbeasts.network.map.MapCloseC2SPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.NullMarked;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Locale;

/**
 * The Marauder's Map before the words are said: the same folded sheet, bare (<i>Prisoner of Azkaban</i> ch. 10).
 *
 * <p>The reader touches it with the wand and says what they are up to; the words appear in the Marauders' green as they
 * are typed. "I solemnly swear that I am up to no good" makes the ink run out from the wand's tip and draw the map.
 * Anything else and the parchment insults the reader, as it insulted Snape.
 */
@NullMarked
public class MapOathScreen extends ScaledParchmentScreen {

    private static final String KEY = "screen.wizards_and_beasts.marauders_map.";
    private static final int MAX_WORDS = 64;
    private static final int WOOD = 0xFF4A2E1A;
    private static final int WOOD_LIGHT = 0xFF86603A;

    private final StringBuilder words = new StringBuilder();
    private FoldedSheet sheet = FoldedSheet.at(0, 0, FoldedSheet.MIN_W, FoldedSheet.MIN_H);
    private Component reply = Component.empty();
    private boolean opened;

    public MapOathScreen() {
        super(Component.translatable(KEY + "blank"));
    }

    /** Whether the words a reader typed are the oath, forgiving case, punctuation and the last few words. */
    public static boolean isOath(String typed) {
        String plain = typed.toLowerCase(Locale.ROOT).replaceAll("[^a-z ]", " ").replaceAll("\\s+", " ").trim();
        return plain.startsWith("i solemnly swear");
    }

    /** Where the wand touches the sheet, and the ink starts from. */
    static int tipX(FoldedSheet sheet) {
        return sheet.x + sheet.w / 2;
    }

    static int tipY(FoldedSheet sheet) {
        return sheet.y + sheet.h * 11 / 20;
    }

    @Override
    protected void init() {
        super.init();
        int w = FoldedSheet.widthFor(width);
        int h = FoldedSheet.heightFor(height);
        layout(w, h);
        sheet = FoldedSheet.at(designLeft, designTop, w, h);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderMenuBackground(g);
        beginScaledPass(g);
        sheet.draw(g);
        int middle = tipX(sheet);
        int line = sheet.y + sheet.h / 5;
        if (words.isEmpty() && reply.getString().isEmpty()) {
            FoldedSheet.writeCentred(g, font, Component.translatable(KEY + "blank_line"), middle, line, MapInk.THIN);
        }
        if (words.isEmpty()) {
            FoldedSheet.writeCentred(g, font, Component.translatable(KEY + "speak"), middle, line + 24, MapInk.FAINT);
        } else {
            boolean caret = System.currentTimeMillis() / 500 % 2 == 0;
            writeWords(g, middle, line + 26, caret);
        }
        List<FormattedCharSequence> answer = font.split(reply, 300);
        for (int i = 0; i < answer.size(); i++) {
            g.drawString(font, answer.get(i), middle - font.width(answer.get(i)) / 2, line - 24 + i * 11, MapInk.INK, false);
        }
        wand(g, tipX(sheet), tipY(sheet));
        g.pose().popMatrix();
        super.render(g, mouseX, mouseY, partialTick);
    }

    /** The words in the Marauders' hand, on a second line once they run past the middle of the sheet. */
    private void writeWords(GuiGraphics g, int middle, int baseline, boolean caret) {
        String spoken = words.toString();
        Component whole = FoldedSheet.swash(Component.literal(spoken));
        int split = -1;
        if (font.width(whole) > 200) {
            split = spoken.lastIndexOf(' ', Math.max(1, spoken.length() * 2 / 5 + 6));
        }
        String first = split > 0 ? spoken.substring(0, split) : spoken;
        String second = split > 0 ? spoken.substring(split + 1) : "";
        FoldedSheet.writeCentred(g, font, FoldedSheet.swash(Component.literal(first)), middle, baseline, MapInk.GREEN);
        FoldedSheet.writeCentred(g, font, FoldedSheet.swash(Component.literal(second)), middle, baseline + 21, MapInk.GREEN);
        if (caret) {
            Component last = FoldedSheet.swash(Component.literal(split > 0 ? second : first));
            int x = middle + font.width(last) / 2 + 2;
            int y = split > 0 ? baseline + 21 : baseline;
            g.fill(x, y - 10, x + 1, y + 2, MapInk.GREEN);
        }
    }

    /** The reader's wand, laid on from the lower right with its tip on the parchment. */
    private static void wand(GuiGraphics g, int tipX, int tipY) {
        for (int t = 0; t < 150; t++) {
            int thick = t < 90 ? 2 : 3;
            int x = tipX + 4 + t;
            int y = tipY + 4 + (int) (t * 0.62);
            g.fill(x, y - thick / 2, x + 2, y + thick, WOOD);
            g.fill(x, y - thick / 2, x + 1, y - thick / 2 + 1, WOOD_LIGHT);
        }
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (event.isAllowedChatCharacter() && words.length() < MAX_WORDS) {
            words.append(event.codepointAsString());
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            speak();
            return true;
        }
        if (key == GLFW.GLFW_KEY_BACKSPACE) {
            if (!words.isEmpty()) {
                words.setLength(words.offsetByCodePoints(words.length(), -1));
            }
            return true;
        }
        return super.keyPressed(event);
    }

    private void speak() {
        String spoken = words.toString();
        if (spoken.isBlank()) {
            return;
        }
        if (isOath(spoken)) {
            opened = true;
            MaraudersMapScreen.inkSpreads();
            Minecraft.getInstance().setScreen(new MaraudersMapScreen());
            return;
        }
        // The map answers a stranger in the Marauders' own voices.
        reply = Component.translatable(KEY + "insult." + Math.floorMod(spoken.hashCode(), 4));
        words.setLength(0);
    }

    @Override
    public void removed() {
        if (!opened) {
            // Folded up unread: the server is streaming to an open map, so tell it the map is shut.
            ClientPacketDistributor.sendToServer(new MapCloseC2SPayload());
            ClientMapAtlas.close();
        }
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
