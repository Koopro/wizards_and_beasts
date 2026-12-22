package at.koopro.wizardsandbeasts.client.gui;

/**
 * Shared client UI constants for WizardsAndBeastsMod screens/overlays.
 */
public final class WizardsAndBeastsUiTokens {

    private WizardsAndBeastsUiTokens() {}

    public static final class BeamDebug {
        private BeamDebug() {}

        public static final int PANEL_WIDTH = 430;
        public static final int PANEL_HEIGHT = 380;

        public static final int COLOR_HIGHLIGHT_TOP = 0xFF555555;
        public static final int COLOR_SHADOW_BOTTOM = 0xFF2D2D2D;
        public static final int COLOR_TITLE = 0xFFFFFFFF;
        public static final int COLOR_LABEL = 0xFFA0A0A0;
        public static final int COLOR_ACTIVE = 0xFFFFFF55;
        public static final int COLOR_DIVIDER = 0xFF373737;

        public static final int LEFT_X = 10;
        public static final int LEFT_WIDTH = 125;
        public static final int LEFT_TO_RIGHT_GAP = 15;
        public static final int RIGHT_WIDTH = 260;

        public static final int PRESET_START_Y = 32;
        public static final int PRESET_BUTTON_X_OFFSET = 14;
        public static final int PRESET_BUTTON_Y_SPACING = 18;
        public static final int PRESET_BUTTON_HEIGHT = 16;

        public static final int LAYER_SECTION_GAP = 18;
        public static final int LAYER_BUTTON_Y_SPACING = 22;
        public static final int LAYER_BUTTON_HEIGHT = 18;
        public static final int LAYER_COUNT = 3;

        public static final int SLIDER_HEIGHT = 20;
        public static final int LAYER_SLIDER_START_Y = 40;
        public static final int LAYER_SLIDER_GAP = 26;
        public static final int RESET_LAYER_WIDTH = 100;
        public static final int RESET_LAYER_HEIGHT = 20;
        public static final int RESET_LAYER_Y_EXTRA = 4;

        public static final int GLOBAL_START_Y = 246;
        public static final int GLOBAL_SLIDER_GAP = 24;

        public static final int BOTTOM_BUTTONS_BOTTOM_OFFSET = 26;
        public static final int BOTTOM_BUTTON_WIDTH = 80;
        public static final int BOTTOM_BUTTON_HEIGHT = 20;
        public static final int RESET_ALL_X_OFFSET = -130;
        public static final int CLOSE_X_OFFSET = 50;

        public static final int TITLE_Y = 8;
        public static final int VDIVIDER_X = 143;
        public static final int VDIVIDER_Y = 25;
        public static final int VDIVIDER_BOTTOM_OFFSET = 30;

        public static final int PRESET_LABEL_Y = 22;
        public static final int PRESET_DOT_X = 12;
        public static final int PRESET_DOT_WIDTH = 10;
        public static final int PRESET_DOT_HEIGHT = 8;
        public static final int PRESET_DOT_Y_OFFSET = 4;

        public static final int LAYER_LABEL_EXTRA = 6;
        public static final int RIGHT_TITLE_Y = 28;
        public static final int SWATCH_X_GAP = 8;
        public static final int SWATCH_Y = 27;
        public static final int SWATCH_WIDTH = 14;
        public static final int SWATCH_HEIGHT = 10;

        public static final int GLOBAL_DIVIDER_Y = 232;
        public static final int GLOBAL_LABEL_Y = 236;
    }

    /** The skill web's star card and marks. Where things stand is {@code SkillWebLayout}'s business. */
    public static final class SkillTree {
        private SkillTree() {}

        public static final int TOOLTIP_WIDTH = 248;
        public static final int TOOLTIP_OFFSET_X = 12;
        public static final int TOOLTIP_OFFSET_Y = 10;

        /** Level pips under a multi-level node, and the zoom below which they are hidden. */
        public static final int PIP_DRAW_SIZE = 5;
        public static final int PIP_SPACING = 6;
        public static final int PIP_GAP = 3;

        /** Constellation label: glyph size and its clearance from the text. */
        public static final int LABEL_GLYPH_SIZE = 12;
        public static final int LABEL_GLYPH_GAP = 3;
    }
}
