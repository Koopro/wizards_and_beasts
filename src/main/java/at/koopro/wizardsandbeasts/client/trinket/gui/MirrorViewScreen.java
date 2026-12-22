package at.koopro.wizardsandbeasts.client.trinket.gui;

import at.koopro.wizardsandbeasts.artefact.mirror.MirrorSessionManager;
import at.koopro.wizardsandbeasts.client.education.gui.ScaledParchmentScreen;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedButton;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedTextField;
import at.koopro.wizardsandbeasts.network.trinket.MirrorCloseC2SPayload;
import at.koopro.wizardsandbeasts.network.trinket.MirrorSpeakC2SPayload;
import com.mojang.authlib.GameProfile;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The other wizard's face in the glass, and what is said through it.
 *
 * <p>It <em>is</em> the mirror: dark glass in the pewter frame the call screen ({@link MirrorCallScreen}) wears, the
 * face from their skin above, the talk below it (your lines on the left, theirs on the right), and a place to speak.
 * Sirius's mirror carried both face and voice (OotP ch. 24 and 38).
 */
@NullMarked
public class MirrorViewScreen extends ScaledParchmentScreen {

    private static final int W = 244;
    private static final int H = 236;
    private static final int EDGE = 18;
    private static final int INNER_W = W - 2 * EDGE;
    /** The face: one skin texel is nine pixels. */
    private static final int FACE = 72;
    private static final int FACE_Y = 14;
    private static final int NAME_Y = FACE_Y + FACE + 6;
    private static final int RULE_Y = NAME_Y + 12;
    private static final int TALK_Y = RULE_Y + 6;
    private static final int LINE_H = 11;
    private static final int TALK_LINES = 5;
    private static final int FIELD_Y = TALK_Y + TALK_LINES * LINE_H + 5;
    private static final int FIELD_H = 17;
    private static final int BUTTON_Y = FIELD_Y + FIELD_H + 8;
    private static final int BUTTON_H = 18;
    /** How far the face follows the other's look, so it reads as alive. */
    private static final int LOOK = 6;
    private static final int MAX_LINES = 60;

    @Nullable
    private static MirrorViewScreen active;

    private record Said(Component words, boolean own) {}

    private final UUID otherUuid;
    private final String otherName;
    private final List<Said> talk = new ArrayList<>();
    private @Nullable ThemedTextField words;
    private float otherYaw;
    private boolean closingFromServer;

    public MirrorViewScreen(UUID otherUuid, String otherName) {
        super(Component.translatable(MirrorCallScreen.KEY + "title"));
        this.otherUuid = otherUuid;
        this.otherName = otherName;
    }

    public static void updatePresence(float yaw, float pitch) {
        if (active != null) {
            active.otherYaw = yaw;
        }
    }

    /** Something was said through the open mirror. */
    public static void hear(String text, boolean own) {
        if (active != null) {
            active.talk.add(new Said(Component.literal(text), own));
            if (active.talk.size() > MAX_LINES) {
                active.talk.removeFirst();
            }
        }
    }

    /** The server ended it; {@code reason} is the key of why. */
    public static void closeFromServer(String reason) {
        if (active != null) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                mc.player.displayClientMessage(Component.translatable(reason).withStyle(ChatFormatting.GRAY), true);
            }
            active.closingFromServer = true;
            active.onClose();
        }
    }

    @Override
    protected void init() {
        super.init();
        active = this;
        layout(W, H);
        String typed = words == null ? "" : words.getValue();
        words = new ThemedTextField(font, sx(designLeft + EDGE + 4), sy(designTop + FIELD_Y), sw(INNER_W - 8),
                sw(FIELD_H), Component.translatable(MirrorCallScreen.KEY + "words"))
                .bare(MirrorChrome.PALE, MirrorChrome.PALE_2, MirrorChrome.PALE)
                .inkHint(Component.translatable(MirrorCallScreen.KEY + "words_hint"));
        words.setMaxLength(MirrorSessionManager.MAX_WORDS);
        words.setValue(typed);
        addRenderableWidget(words);
        setInitialFocus(words);
        int buttonW = (INNER_W - 6) / 2;
        button("speak", designLeft + EDGE, buttonW, this::speak);
        button("close", designLeft + EDGE + INNER_W - buttonW, buttonW, this::onClose);
    }

    private void button(String key, int x, int w, Runnable action) {
        addRenderableWidget(ThemedButton.skinned(sx(x), sy(designTop + BUTTON_Y), sw(w), sw(BUTTON_H),
                Component.translatable(MirrorCallScreen.KEY + key), action, MirrorChrome.BUTTONS, null, 0,
                MirrorChrome.INK, MirrorChrome.INK_OFF));
    }

    private void speak() {
        if (words == null || words.getValue().isBlank()) {
            return;
        }
        ClientPacketDistributor.sendToServer(new MirrorSpeakC2SPayload(words.getValue().strip()));
        words.setValue("");
        setFocused(words);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if ((event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER)
                && words != null && words.isFocused()) {
            speak();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        if (active == this) {
            active = null;
        }
        if (!closingFromServer) {
            ClientPacketDistributor.sendToServer(new MirrorCloseC2SPayload());
        }
        super.onClose();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // No renderBackground() here: the screen framework already ran it for this frame.
        beginScaledPass(graphics);
        int x = designLeft;
        int y = designTop;
        int cx = x + W / 2;
        MirrorChrome.mirror(graphics, x, y, W, H, true);
        int look = (int) Math.max(-LOOK, Math.min(LOOK, otherYaw / 15f));
        Identifier skin = resolveSkin();
        // Face (u8,v8) + hat overlay (u40,v8), 8x8 region on a 64x64 skin.
        graphics.blit(RenderPipelines.GUI_TEXTURED, skin, cx - FACE / 2 + look, y + FACE_Y, 8f, 8f, FACE, FACE, 8, 8, 64, 64);
        graphics.blit(RenderPipelines.GUI_TEXTURED, skin, cx - FACE / 2 + look, y + FACE_Y, 40f, 8f, FACE, FACE, 8, 8, 64, 64);
        graphics.drawString(font, otherName, cx - font.width(otherName) / 2, y + NAME_Y, MirrorChrome.PALE, false);
        MirrorChrome.rule(graphics, x + EDGE, y + RULE_Y, INNER_W, true);
        renderTalk(graphics, x + EDGE, y + TALK_Y);
        MirrorChrome.line(graphics, x + EDGE, y + FIELD_Y, INNER_W, FIELD_H, true);
        graphics.pose().popMatrix();
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    /** The last lines that fit, yours from the left edge, theirs to the right one. */
    private void renderTalk(GuiGraphics graphics, int x, int y) {
        if (talk.isEmpty()) {
            Component silence = Component.translatable(MirrorCallScreen.KEY + "silence");
            graphics.drawString(font, silence, x, y, MirrorChrome.PALE_2, false);
            return;
        }
        List<FormattedCharSequence> rows = new ArrayList<>();
        List<Boolean> own = new ArrayList<>();
        for (Said said : talk) {
            for (FormattedCharSequence row : font.split(said.words(), INNER_W - 24)) {
                rows.add(row);
                own.add(said.own());
            }
        }
        int from = Math.max(0, rows.size() - TALK_LINES);
        for (int i = from; i < rows.size(); i++) {
            boolean mine = own.get(i);
            graphics.drawString(font, rows.get(i), mine ? x : x + INNER_W - font.width(rows.get(i)),
                    y + (i - from) * LINE_H, mine ? MirrorChrome.PALE : MirrorChrome.PALE_2, false);
        }
    }

    /** Their own skin, wherever they are: the player list knows it, the level only when they are close. */
    private Identifier resolveSkin() {
        Minecraft mc = Minecraft.getInstance();
        PlayerInfo info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(otherUuid);
        return (info != null ? info.getSkin() : DefaultPlayerSkin.get(new GameProfile(otherUuid, otherName)))
                .body().texturePath();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
