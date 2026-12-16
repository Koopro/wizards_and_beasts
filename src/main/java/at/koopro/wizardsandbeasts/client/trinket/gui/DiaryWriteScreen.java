package at.koopro.wizardsandbeasts.client.trinket.gui;

import at.koopro.wizardsandbeasts.client.gui.WizardsMetrics;
import net.minecraft.resources.Identifier;
import at.koopro.wizardsandbeasts.client.gui.McStylePanel;
import at.koopro.wizardsandbeasts.client.gui.util.GuiScaleHelper;
import at.koopro.wizardsandbeasts.client.gui.util.UiContrast;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedButton;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedTextField;
import at.koopro.wizardsandbeasts.network.trinket.DiaryWriteC2SPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import org.jspecify.annotations.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * Write-into-the-diary dialogue: T. M. Riddle's diary, open.
 *
 * <p>2026-12-16: an open spread in worn black leather instead of one ruled sheet. The pages are blank, as the
 * diary's were (CoS ch. 13), with only the owner's name and the year in old faded ink at the head of the left one.
 * What you write goes on the left page and sinks: each older line is paler than the one after it, the way Harry's
 * ink "shone brightly on the paper for a second" and was gone. Riddle answers on the right page in ink of his
 * own, darkening tier by tier towards blood red, so the two voices no longer share a column or need a
 * "T. M. Riddle:" label. The possession itself, where the diary swallows the screen, is
 * {@link DiaryPossessionScreen} and stays dark.
 */
public class DiaryWriteScreen extends Screen {

    private static Identifier art(String name) {
        return Identifier.fromNamespaceAndPath(at.koopro.wizardsandbeasts.WizardsAndBeastsMod.MODID,
                "textures/gui/artefact/diary/" + name + ".png");
    }

    @Nullable
    private static DiaryWriteScreen active;

    private static final int PANEL_W = 380;
    private static final int PANEL_H = 220;
    private static final int MAX_LINES = 80;

    /** How much black cover shows round the pages. */
    private static final int COVER = 8;
    /** The spine between the pages, and how far its shadow falls across each. */
    private static final int SPINE = 4;
    private static final int GUTTER_SHADE = 10;
    /** Text clearance from a page's outer edge and from the gutter. */
    private static final int MARGIN_X = 12;
    private static final int TOP = COVER + 10;
    private static final int LINE_H = 12;
    private static final int PAGE_W = (PANEL_W - 2 * COVER - SPINE) / 2;
    private static final int TEXT_W = PAGE_W - 2 * MARGIN_X;
    private static final int LEFT_X = COVER + MARGIN_X;
    private static final int RIGHT_X = PANEL_W / 2 + SPINE / 2 + MARGIN_X;
    private static final int CONTROL_H = 16;
    private static final int CONTROL_Y = PANEL_H - COVER - 10 - CONTROL_H;
    private static final int WRITE_W = 38;
    private static final int FIELD_W = TEXT_W - WRITE_W - 6;
    private static final String KEY = "gui.wizards_and_beasts.diary.";

    private static final Identifier COVER_TEX = art("cover");
    private static final Identifier PAGE_TEX = art("page");
    /** The page's stock, for clamping inks onto it (gui_chrome.py DIARY paper). */
    private static final int PAGE = 0xFFDDD1AF;
    /** The writer's own lines: iron-gall ink, as on any page. */
    private static final int WRITER_INK = 0xFF2A2118;
    private static final int HINT_INK = 0xFF6E6150;
    /** The owner's name and year: old ink, nearly gone. */
    private static final int OLD_INK = 0xFF9A8E72;
    private static final int DOTS = 0xFFA89C7E;
    /** Leather tab label: the page's cream on the cover's black. */
    private static final int TAB_INK = 0xFFE8DEC1;
    private static final int TAB_INK_OFF = 0xFF7A706A;
    /** How much paler each older line of yours is, and the faintest a line gets before it scrolls away. */
    private static final float SINK_STEP = 0.2f;
    private static final float SINK_FLOOR = 0.2f;
    /**
     * Riddle's replies by tier: the grey, dark grey, purple and dark red the transcript used to take
     * from chat codes, kept as hues but lifted onto the page so the calm first tier is still legible.
     */
    private static final int[] REPLY_INK = {
            UiContrast.readableOn(0x6E665A, PAGE, UiContrast.AA_TEXT),
            UiContrast.readableOn(0x4A4038, PAGE, UiContrast.AA_TEXT),
            UiContrast.readableOn(0x6A2A6A, PAGE, UiContrast.AA_TEXT),
            UiContrast.readableOn(0x8A1C1C, PAGE, UiContrast.AA_TEXT),
    };

    /** One line on a page, unwrapped; it is split to the page width when drawn. */
    private record Line(Component text, int colour) {}

    private final List<Line> written = new ArrayList<>();
    private final List<Line> answers = new ArrayList<>();
    private ThemedTextField input;
    private GuiScaleHelper.Layout layout;
    private int panelX;
    private int panelY;

    public DiaryWriteScreen() {
        super(Component.translatable(KEY + "title"));
    }

    /** Appends one of Riddle's replies to the right-hand page. */
    public static void appendReply(String line, int tier) {
        if (active != null) {
            int ink = REPLY_INK[Math.max(0, Math.min(REPLY_INK.length - 1, tier))];
            add(active.answers, new Line(Component.literal(line), ink));
        }
    }

    /** Writes a line on the left page as if the player had, without sending it: for the UI capture harness. */
    public static void writeForPreview(String line) {
        if (active != null) {
            add(active.written, new Line(Component.literal(line), WRITER_INK));
        }
    }

    private static void add(List<Line> page, Line line) {
        page.add(line);
        while (page.size() > MAX_LINES) {
            page.remove(0);
        }
    }

    @Override
    protected void init() {
        super.init();
        active = this;
        layout = GuiScaleHelper.Layout.fit(width, height, PANEL_W, PANEL_H);
        panelX = layout.panelX();
        panelY = layout.panelY();
        // Widgets live in screen space, so their bounds are scaled to line up
        // with the pose-scaled panel art drawn in render().
        input = new ThemedTextField(font, layout.x(LEFT_X), layout.y(CONTROL_Y),
                layout.s(FIELD_W), layout.s(CONTROL_H), Component.translatable(KEY + "input"))
                .bare(WRITER_INK, HINT_INK, WRITER_INK)
                .inkHint(Component.translatable(KEY + "hint"));
        input.setMaxLength(80);
        addRenderableWidget(input);
        setInitialFocus(input);
        addRenderableWidget(ThemedButton.skinned(layout.x(LEFT_X + TEXT_W - WRITE_W), layout.y(CONTROL_Y),
                layout.s(WRITE_W), layout.s(CONTROL_H), Component.translatable(KEY + "write"), this::submit,
                "diary", null, 0, TAB_INK, TAB_INK_OFF));
    }

    private void submit() {
        String text = input.getValue().trim();
        if (text.isEmpty()) {
            return;
        }
        add(written, new Line(Component.literal(text), WRITER_INK));
        ClientPacketDistributor.sendToServer(new DiaryWriteC2SPayload(text));
        input.setValue("");
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (event.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER && input.isFocused()) {
            submit();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        if (active == this) {
            active = null;
        }
        super.onClose();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderMenuBackground(graphics);
        layout.applyScale(graphics);
        McStylePanel.drawNineSliceTiled(graphics, COVER_TEX, panelX, panelY, PANEL_W, PANEL_H,
                WizardsMetrics.PANEL_SPRITE_SIZE, WizardsMetrics.PANEL_SPRITE_BORDER);
        int leftPage = panelX + COVER;
        int rightPage = panelX + PANEL_W / 2 + SPINE / 2;
        int pageTop = panelY + COVER;
        int pageH = PANEL_H - 2 * COVER;
        // The page art is a nine-slice sheet with its own edge: sliced per page, not tiled, or the edge repeats.
        McStylePanel.drawNineSliceTiled(graphics, PAGE_TEX, leftPage, pageTop, PAGE_W, pageH,
                WizardsMetrics.PANEL_SPRITE_SIZE, WizardsMetrics.PANEL_SPRITE_BORDER);
        McStylePanel.drawNineSliceTiled(graphics, PAGE_TEX, rightPage, pageTop, PAGE_W, pageH,
                WizardsMetrics.PANEL_SPRITE_SIZE, WizardsMetrics.PANEL_SPRITE_BORDER);
        // The pages curve down into the spine: a few bands of shadow either side of it.
        int spineX = panelX + PANEL_W / 2 - SPINE / 2;
        for (int i = 0; i < GUTTER_SHADE; i++) {
            int alpha = 0x30 * (GUTTER_SHADE - i) / GUTTER_SHADE;
            int shade = alpha << 24 | 0x3A2A14;
            graphics.fill(spineX - 1 - i, pageTop, spineX - i, pageTop + pageH, shade);
            graphics.fill(spineX + SPINE + i, pageTop, spineX + SPINE + i + 1, pageTop + pageH, shade);
        }
        graphics.fill(spineX, pageTop - 2, spineX + SPINE, pageTop + pageH + 2, 0xFF16120E);

        // Owner and year, in ink that has had fifty years to fade.
        graphics.drawString(font, Component.translatable(KEY + "owner"), panelX + LEFT_X, panelY + TOP, OLD_INK, false);
        Component year = Component.translatable(KEY + "year");
        graphics.drawString(font, year, panelX + LEFT_X + TEXT_W - font.width(year), panelY + TOP, OLD_INK, false);
        graphics.fill(panelX + LEFT_X, panelY + TOP + 11, panelX + LEFT_X + TEXT_W, panelY + TOP + 12, DOTS);
        for (int x = panelX + LEFT_X; x < panelX + LEFT_X + FIELD_W; x += 3) {
            graphics.fill(x, panelY + CONTROL_Y + CONTROL_H - 1, x + 1, panelY + CONTROL_Y + CONTROL_H, DOTS);
        }

        renderPage(graphics, written, panelX + LEFT_X, panelY + TOP + 20, panelY + CONTROL_Y - 6, true);
        renderPage(graphics, answers, panelX + RIGHT_X, panelY + TOP + 2, panelY + PANEL_H - COVER - 8, false);

        graphics.pose().popMatrix();
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    /**
     * The newest lines that fit between {@code top} and {@code bottom}, oldest at the top, each wrapped to the page.
     * On the writer's page each older line is paler: the ink sinks.
     */
    private void renderPage(GuiGraphics graphics, List<Line> lines, int x, int top, int bottom, boolean sinks) {
        int maxRows = (bottom - top) / LINE_H;
        List<FormattedCharSequence> rows = new ArrayList<>();
        List<Integer> colours = new ArrayList<>();
        for (int i = lines.size() - 1; i >= 0 && rows.size() < maxRows; i--) {
            Line line = lines.get(i);
            int age = lines.size() - 1 - i;
            int colour = sinks ? blend(PAGE, line.colour(), Math.max(SINK_FLOOR, 1.0f - SINK_STEP * age))
                    : line.colour();
            List<FormattedCharSequence> split = font.split(line.text(), TEXT_W);
            for (int j = split.size() - 1; j >= 0 && rows.size() < maxRows; j--) {
                rows.add(split.get(j));
                colours.add(colour);
            }
        }
        int y = top;
        for (int k = rows.size() - 1; k >= 0; k--) {
            graphics.drawString(font, rows.get(k), x, y, colours.get(k), false);
            y += LINE_H;
        }
    }

    /** {@code ink} laid over {@code paper} at strength {@code t}, opaque. */
    private static int blend(int paper, int ink, float t) {
        int r = Math.round(((paper >> 16) & 0xFF) * (1 - t) + ((ink >> 16) & 0xFF) * t);
        int g = Math.round(((paper >> 8) & 0xFF) * (1 - t) + ((ink >> 8) & 0xFF) * t);
        int b = Math.round((paper & 0xFF) * (1 - t) + (ink & 0xFF) * t);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
