package at.koopro.wizardsandbeasts.client.gui.widget;

import at.koopro.wizardsandbeasts.client.gui.ui.Ui;
import at.koopro.wizardsandbeasts.client.gui.ui.UiMotion;
import net.minecraft.util.Util;
import at.koopro.wizardsandbeasts.client.gui.McStylePanel;
import at.koopro.wizardsandbeasts.client.gui.McStylePanel.ButtonTone;
import at.koopro.wizardsandbeasts.client.gui.McStylePanel.Sprite;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette.GuiSkin;
import at.koopro.wizardsandbeasts.client.gui.util.GuiText;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * A button wearing this mod's dark-and-brass chrome instead of vanilla's grey stone.
 *
 * <p>The screens that most need it are the ones a player meets first — the heritage gate is the
 * very first screen of a new character, and it was drawing a hand-built dossier panel with vanilla
 * buttons sat on top of it. Two art styles, one screen.
 *
 * <p>Optionally carries an icon to the left of its label, which is how the randomise control reads
 * as "roll" rather than as another word.
 */
public final class ThemedButton extends AbstractButton {

    /** Clearance between the icon and the label, and between the label and the frame. */
    private static final int ICON_GAP = 4;
    private static final int EDGE_PAD = 6;
    /** The clearance a label too long for {@link #EDGE_PAD} may still use. */
    private static final int TIGHT_PAD = 3;
    /** The smallest a label is drawn before it is shortened instead. */
    private static final float MIN_LABEL_SCALE = 0.75f;

    private final Runnable action;
    /**
     * A {@link Sprite} rather than an Identifier: the shared {@code theme/} art is now one atlas,
     * so an icon is a rectangle of a sheet. The skinned sets are still a file each, which
     * {@link Sprite#whole} covers.
     */
    private final @Nullable Sprite icon;
    /**
     * Which material the face is cut from: {@code null} is the shared
     * {@code gui/theme/}, a name is one of the {@code gui/sprites/<skin>/} sets.
     *
     * <p>A skinned screen with a default button on it is the same mismatch this widget exists to
     * fix, one level down: it reads as borrowed from another screen.
     */
    private final @Nullable String skin;
    /** Label colour, so each skin's face gets its own ink. */
    private final int textColor;
    private final int textColorOff;
    /**
     * What pressing this does. Skinned buttons ignore it — a skin is already a material, and
     * tinting one screen's material by meaning would put two colour systems on one button.
     */
    private ButtonTone tone = ButtonTone.NEUTRAL;
    /** Whether the button lies on paper: a form's, a letter's, a book's. */
    private boolean paper;
    /** The hover face fading in and out (parchment faces only; a skin is a file per state). */
    private final UiMotion hover = new UiMotion();
    /** When the button was last pressed, for the one-pixel press nudge; -1 before the first press. */
    private long pressedAt = -1L;

    public ThemedButton(int x, int y, int w, int h, @NonNull Component label, @NonNull Runnable action) {
        this(x, y, w, h, label, action, null);
    }

    public ThemedButton(int x, int y, int w, int h, @NonNull Component label, @NonNull Runnable action,
                        @Nullable Sprite icon) {
        this(x, y, w, h, label, action, icon, null,
                WizardsPalette.BOARD_INK, WizardsPalette.BOARD_INK_3);
    }

    /**
     * The material form: a sprite icon and a {@link GuiSkin}, which carries its own ink.
     *
     * <p>The five-argument form below still takes a folder name and two colours, because a caller
     * can legitimately want a skin's face under a different ink — the skill web wants its own
     * greyer disabled voice rather than the material's saturated blue. This is the form for
     * everyone else, and it is the one that cannot be given the wrong ink.
     */
    public ThemedButton(int x, int y, int w, int h, @NonNull Component label, @NonNull Runnable action,
                        @Nullable Sprite icon, @NonNull GuiSkin skin) {
        this(x, y, w, h, label, action, icon, skin.folder(), skin.ink(), skin.muted());
    }

    public ThemedButton(int x, int y, int w, int h, @NonNull Component label, @NonNull Runnable action,
                        @Nullable Sprite icon,
                        @Nullable String skin, int textColor, int textColorOff) {
        super(x, y, w, h, label);
        this.action = action;
        this.icon = icon;
        this.skin = skin;
        this.textColor = textColor;
        this.textColorOff = textColorOff;
    }

    /**
     * The randomise control: crossed shuffle arrows, then the label. Live but non-committing,
     * so {@code ACCENT}.
     */
    public static ThemedButton randomise(int x, int y, int w, int h, @NonNull Component label,
                                         @NonNull Runnable action) {
        return new ThemedButton(x, y, w, h, label, action, McStylePanel.THEME_ICON_RANDOMISE)
                .tone(ButtonTone.ACCENT);
    }

    /** Sets what pressing this button means. Chainable, so it reads at the call site. */
    public ThemedButton tone(@NonNull ButtonTone tone) {
        this.tone = tone;
        return this;
    }

    /** The same button printed on paper, for a form, a letter or a book. */
    public ThemedButton paper() {
        this.paper = true;
        return this;
    }

    /** The same button cut from one of the {@code gui/sprites/<skin>/} materials. */
    public static ThemedButton skinned(int x, int y, int w, int h, @NonNull Component label,
                                       @NonNull Runnable action, @NonNull String skin,
                                       @Nullable Identifier icon, int iconSize,
                                       int textColor, int textColorOff) {
        return new ThemedButton(x, y, w, h, label, action,
                icon == null ? null : Sprite.whole(icon, iconSize, iconSize),
                skin, textColor, textColorOff);
    }

    /**
     * The same button, taking the material itself rather than the name of its folder.
     *
     * <p>The label colours come from the skin, which is the point: a skinned button asked for its
     * ink separately is a button that can be given the wrong ink, and four of the six materials are
     * light enough that the leather palette's {@code TEXT} on them is under 1.5 : 1.
     */
    public static ThemedButton skinned(int x, int y, int w, int h, @NonNull Component label,
                                       @NonNull Runnable action,
                                       @NonNull GuiSkin skin,
                                       @Nullable Identifier icon, int iconSize) {
        return skinned(x, y, w, h, label, action, skin.folder(), icon, iconSize,
                skin.ink(), skin.muted());
    }

    /** {@link #skinned} with no icon — the common case. */
    public static ThemedButton skinned(int x, int y, int w, int h, @NonNull Component label,
                                       @NonNull Runnable action,
                                       @NonNull GuiSkin skin) {
        return skinned(x, y, w, h, label, action, skin, null, 0);
    }

    @Override
    public void onPress(@NonNull InputWithModifiers input) {
        pressedAt = Util.getMillis();
        action.run();
    }

    @Override
    protected void renderContents(@NonNull GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        boolean lit = isHovered() || isFocused();
        McStylePanel.ControlState state = McStylePanel.ControlState.of(active, lit);
        float wash = hover.eased(active && lit, UiMotion.HOVER_MS);
        if (paper) {
            McStylePanel.drawPaperButtonEased(g, getX(), getY(), getWidth(), getHeight(), tone, active, wash);
        } else if (skin == null) {
            McStylePanel.drawThemedButtonEased(g, getX(), getY(), getWidth(), getHeight(), tone, active, wash);
        } else {
            McStylePanel.drawSkinButton(g, skin, getX(), getY(), getWidth(), getHeight(), state);
        }
        // Keyboard focus without the pointer on it: a gilt ring outside the frame, so Tab is never invisible.
        if (active && isFocused() && !isHovered()) {
            Ui.focusRing(g, getX(), getY(), getWidth(), getHeight());
        }
        // Pressed: the contents drop one pixel for a beat, the face stays put.
        int nudge = UiMotion.recentlyPressed(pressedAt) ? 1 : 0;

        Font font = Minecraft.getInstance().font;
        String label = getMessage().getString();
        // The gap only separates an icon from a label; an icon-only button centres the icon itself.
        int iconSpan = icon == null ? 0 : icon.w() + (label.isEmpty() ? 0 : ICON_GAP);
        // The room a label actually has, once the frame and any icon have taken theirs.
        int pad = font.width(label) > getWidth() - 2 * EDGE_PAD - iconSpan ? TIGHT_PAD : EDGE_PAD;
        int room = getWidth() - 2 * pad - iconSpan;
        // Never negative: on a small icon-only button the room is, and that pushed the icon off centre.
        int textW = Math.max(0, Math.min(font.width(label), room));
        // Icon and label are centred as one group, so a button reads as balanced whether or not it
        // carries an icon and whichever language the label is in.
        int groupX = getX() + (getWidth() - (iconSpan + textW)) / 2;
        int textY = getY() + (getHeight() - font.lineHeight) / 2 + nudge;

        if (icon != null) {
            McStylePanel.drawSprite(g, icon, groupX, getY() + (getHeight() - icon.h()) / 2 + nudge);
        }
        // Fitted, not drawn and hoped for. A ThemedButton used to let any label wider than its own
        // frame run straight out the side: Gringotts' "Withdraw all" and "1S -> 29K" both did, and
        // a translated label on a fixed-width button is the same bug in every other locale.
        int colour = skin == null ? McStylePanel.labelColour(tone, active, paper) : active ? textColor : textColorOff;
        int textX = Math.max(getX() + pad, groupX + iconSpan);
        float scale = room <= 0 ? 1.0f : Math.min(1.0f, room / (float) Math.max(1, font.width(label)));
        if (scale == 1.0f || scale < MIN_LABEL_SCALE) {
            GuiText.drawFitted(g, font, label, textX, textY, room, colour);
            return;
        }
        // A form shrunk to a small window shrinks its buttons but not their labels: a slightly smaller word says more
        // than half a word.
        g.pose().pushMatrix();
        g.pose().translate(textX, textY + font.lineHeight * (1.0f - scale) / 2.0f);
        g.pose().scale(scale, scale);
        g.drawString(font, label, 0, 0, colour, false);
        g.pose().popMatrix();
    }

    @Override
    protected void renderDefaultLabel(@NonNull ActiveTextCollector collector) {
        // renderContents draws the label itself, so the group stays centred with the icon.
    }

    @Override
    protected void updateWidgetNarration(@NonNull NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
