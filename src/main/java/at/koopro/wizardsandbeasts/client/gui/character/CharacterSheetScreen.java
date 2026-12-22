package at.koopro.wizardsandbeasts.client.gui.character;

import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.character.tab.AttributesTab;
import at.koopro.wizardsandbeasts.client.gui.character.tab.BeastsTab;
import at.koopro.wizardsandbeasts.client.gui.character.tab.CareerTab;
import at.koopro.wizardsandbeasts.client.gui.character.tab.CharacterTab;
import at.koopro.wizardsandbeasts.client.gui.character.tab.EducationTab;
import at.koopro.wizardsandbeasts.client.gui.character.tab.IdentityTab;
import at.koopro.wizardsandbeasts.client.gui.character.tab.RecordTab;
import at.koopro.wizardsandbeasts.client.gui.character.tab.SkillsTab;
import at.koopro.wizardsandbeasts.client.gui.character.tab.SpellsTab;
import at.koopro.wizardsandbeasts.client.gui.character.tab.TravelTab;
import at.koopro.wizardsandbeasts.client.gui.character.tab.WandTab;
import at.koopro.wizardsandbeasts.client.gui.character.widget.HeritageBlockWidget;
import at.koopro.wizardsandbeasts.client.gui.character.widget.PlayerModelViewport;
import at.koopro.wizardsandbeasts.client.gui.character.widget.SheetDraw;
import at.koopro.wizardsandbeasts.client.gui.ui.Ui;
import at.koopro.wizardsandbeasts.client.gui.ui.UiSurface;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.client.gui.util.GuiScaleHelper;
import at.koopro.wizardsandbeasts.client.gui.util.GuiText;
import at.koopro.wizardsandbeasts.client.heritage.state.ClientHeritageDataState;
import at.koopro.wizardsandbeasts.heritage.Heritage;
import at.koopro.wizardsandbeasts.heritage.HeritageVariant;
import at.koopro.wizardsandbeasts.heritage.data.PlayerHeritageData;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The Character Sheet: the one place a player reads who their wizard is and what they are becoming.
 *
 * <p>One dark board since 2026-12-23, laid out by {@link SheetLayout} ({@value SheetLayout#W} x
 * {@value SheetLayout#H} design space):
 * <pre>
 *    (o)  (o)  (o)  (o)  (o)  (O)  (o)  (o)  (o)  (o)
 *  ┌──────────────────────────────────────────────────────┐
 *  │    _____           Creatures           [Companions]  │
 *  │   /     \      ─────────────◆─────────────────────   │
 *  │  | figure |                                          │
 *  │  |________|     the open page                        │
 *  │     Name                                             │
 *  │  health, level                                       │
 *  │  house, Patronus                                     │
 *  └──────────────────────────────────────────────────────┘
 * </pre>
 *
 * <p>The figure stands in an arched window and follows the cursor. The pages are medallions along the top edge (icon on
 * the medallion, the name as the page's title and on hover).
 *
 * <p>Read-only by design except where a page sends an intent (contract buttons, companion orders, travel actions):
 * every number on every page is synced or server-built state, and the sheet never edits its own copy.
 */
public final class CharacterSheetScreen extends Screen {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final int COLOR_HEALTH = 0xFFA6342C;
    private static final int COLOR_XP = 0xFF7E9A4A;
    /** Corner mark on a tab whose page is fed by a PREVIEW module. Amber: a caution, not an error. */
    private static final int COLOR_PREVIEW_DOT = WizardsPalette.BOARD_BRASS;

    private SheetTab activeTab = SheetTab.IDENTITY;
    /** The hovered tab's card this frame, or null. */
    private @Nullable List<Component> railTooltip;
    /** Whether the opening page has been told it is showing; {@code init} runs again on every resize. */
    private boolean opened;

    /**
     * Screen to hand back to when the inventory key is pressed, or null when the sheet was opened some other way
     * (the {@code C} keybind, a server packet). Only set when the sheet was reached from the inventory, so {@code E}
     * returns you exactly where you were instead of dumping you into the world.
     */
    private final @Nullable Screen returnTo;

    private final Map<SheetTab, CharacterTab> pages = new EnumMap<>(SheetTab.class);

    private final PlayerModelViewport viewport = new PlayerModelViewport();

    // Cached screen origin (clamped) and shrink factor for small screens
    private int bgX, bgY;
    private float guiScale = 1.0f;

    private boolean previewLogged;

    public CharacterSheetScreen() {
        this(null);
    }

    /** @param returnTo screen the inventory key hands back to, or null to just close. */
    public CharacterSheetScreen(@Nullable Screen returnTo) {
        super(Component.translatable("gui.wizards_and_beasts.character_sheet.title"));
        this.returnTo = returnTo;
        pages.put(SheetTab.IDENTITY, new IdentityTab(this::select));
        pages.put(SheetTab.ATTRIBUTES, new AttributesTab());
        pages.put(SheetTab.MAGIC, new SpellsTab());
        pages.put(SheetTab.WAND, new WandTab());
        pages.put(SheetTab.SKILLS, new SkillsTab());
        pages.put(SheetTab.CREATURES, new BeastsTab());
        pages.put(SheetTab.EDUCATION, new EducationTab());
        pages.put(SheetTab.PROFESSION, new CareerTab());
        pages.put(SheetTab.REPUTATION, new RecordTab());
        pages.put(SheetTab.TRAVEL, new TravelTab());
    }

    /** The sheet opened on a given page. */
    public static CharacterSheetScreen onTab(SheetTab tab) {
        CharacterSheetScreen sheet = new CharacterSheetScreen();
        sheet.activeTab = tab;
        return sheet;
    }

    /** The sheet opened on its Creatures page. */
    public static CharacterSheetScreen onBeastsTab() {
        return onTab(SheetTab.CREATURES);
    }

    /** The sheet opened on its Education page: subjects, grades and the next qualification. */
    public static CharacterSheetScreen onEducationTab() {
        return onTab(SheetTab.EDUCATION);
    }

    /** The sheet opened on its Profession page: where a promotion or a new contract is read. */
    public static CharacterSheetScreen onCareerTab() {
        return onTab(SheetTab.PROFESSION);
    }

    @Override
    protected void init() {
        // Layout.fit, not Layout.panel. panel() magnifies to 1.35x on a large window, and since everything here is
        // text that magnified the font too — the sheet's labels came out a third larger than the inventory's, which
        // is the screen a player compares it against. fit() never upscales, so the text is exactly the size vanilla
        // draws at, and still shrinks the sheet to fit a small window.
        GuiScaleHelper.Layout layout = GuiScaleHelper.Layout.fit(width, height, SheetLayout.W, SheetLayout.H);
        guiScale = layout.scale();
        bgX = layout.panelX();
        bgY = layout.panelY();

        // Probe the bespoke tab art once per open rather than every frame. A pack that overrides this namespace
        // without shipping the medallions would otherwise paint them in the missing-texture checkerboard.
        CharacterSheetTextures.refresh();

        if (!opened) {
            opened = true;
            page().onShown();
        }

        if (ModuleManager.isPreview(Module.CHARACTER_SHEET) && !previewLogged) {
            LOGGER.debug("[W&B] CharacterSheetScreen opened in PREVIEW mode.");
            previewLogged = true;
        }
    }

    /** Opens a page; the Identity page's cards call this. */
    private void select(SheetTab tab) {
        if (activeTab != tab) {
            activeTab = tab;
            page().onShown();
        }
    }

    // ── layout ─────────────────────────────────────────────────────────────

    /** The open page's rect, as {@code {x, y, w, h}}: one definition for drawing, clicking and scrolling. */
    private int[] contentRect() {
        return new int[] {bgX + SheetLayout.CONTENT_X, bgY + SheetLayout.CONTENT_Y,
                SheetLayout.CONTENT_W, SheetLayout.CONTENT_H};
    }

    @NonNull
    private CharacterTab page() {
        return pages.get(activeTab);
    }

    // ── drawing ────────────────────────────────────────────────────────────

    @Override
    public void render(@NonNull GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Dim background is drawn by the framework's own renderBackground() call (overridden below); calling it
        // again here would draw twice.

        // All panel drawing anchors at (bgX, bgY), so a transform that keeps that point fixed while scaling lets
        // the design-space code run unchanged.
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(bgX * (1.0f - guiScale), bgY * (1.0f - guiScale));
        pose.scale(guiScale, guiScale);

        CharacterSheetTextures.drawBoard(g, bgX, bgY);

        float designX = (float) toDesignX(mouseX);
        float designY = (float) toDesignY(mouseY);
        renderPortrait(g, partialTick, designX, designY);
        renderTabs(g, (int) designX, (int) designY);
        renderHeading(g, (int) designX, (int) designY);
        int[] r = contentRect();
        page().render(g, r[0], r[1], r[2], r[3], (int) designX, (int) designY, partialTick);

        pose.popMatrix();

        // Outside the scale transform on purpose. The framework draws a deferred tooltip after the whole screen, in
        // screen space; a card positioned inside the pose above would land correctly only at scale 1.0.
        List<Component> tooltip = page().consumeTooltip();
        if (tooltip == null || tooltip.isEmpty()) {
            tooltip = railTooltip;
        }
        if (tooltip != null && !tooltip.isEmpty()) {
            g.setTooltipForNextFrame(minecraft.font, tooltip, java.util.Optional.empty(), mouseX, mouseY);
        }

        super.render(g, mouseX, mouseY, partialTick);
    }

    /** Map a screen-space coordinate into the unscaled design space anchored at (bgX, bgY). */
    private double toDesignX(double screenX) {
        return bgX + (screenX - bgX) / guiScale;
    }

    private double toDesignY(double screenY) {
        return bgY + (screenY - bgY) / guiScale;
    }

    /**
     * The open page's name as its heading, and across from it the button to the window that page leads to: the sheet
     * is where a player starts, and {@link SheetWindow} is how they get to everything else from it.
     */
    private void renderHeading(@NonNull GuiGraphics g, int mouseX, int mouseY) {
        Font font = minecraft.font;
        int x = bgX + SheetLayout.CONTENT_X;
        int buttonW = 0;
        SheetWindow window = SheetWindow.of(activeTab);
        if (window != null) {
            Component label = window.label();
            buttonW = SheetDraw.buttonWidth(font, label);
            SheetDraw.button(g, font, x + SheetLayout.CONTENT_W, bgY + SheetLayout.WINDOW_Y, SheetLayout.WINDOW_H, label,
                    overWindowButton(mouseX, mouseY, buttonW));
        }
        int middle = x + SheetLayout.CONTENT_W / 2;
        Component title = UiText.title(activeTab.label());
        int room = SheetLayout.CONTENT_W - 2 * (buttonW + (buttonW > 0 ? 6 : 0));
        if (font.width(title) > room) {
            title = UiText.small(activeTab.label());
        }
        int titleW = font.width(title);
        // Centred over its diamond; a long title beside a button gives way to the left rather than running under it.
        int titleX = titleW <= room ? middle - titleW / 2 : Math.max(x, x + SheetLayout.CONTENT_W - buttonW - 6 - titleW);
        g.drawString(font, title, titleX, bgY + SheetLayout.HEADING_Y, WizardsPalette.BOARD_INK, false);
        Ui.diamondRule(g, UiSurface.BOARD, x, bgY + SheetLayout.RULE_Y, SheetLayout.CONTENT_W);
    }

    /** Whether a point in design space is on the window button, {@code w} wide and flush with the page's right. */
    private boolean overWindowButton(double x, double y, int w) {
        int right = bgX + SheetLayout.CONTENT_X + SheetLayout.CONTENT_W;
        int top = bgY + SheetLayout.WINDOW_Y;
        return x >= right - w && x < right && y >= top && y < top + SheetLayout.WINDOW_H;
    }

    /**
     * The figure in its window, the name under it, and the two readouts of its condition right now. Vitals live here
     * rather than on a page: health and level are things about the body in the window, and they change while you watch.
     */
    private void renderPortrait(@NonNull GuiGraphics g, float partialTick, float mouseX, float mouseY) {
        if (!(minecraft.player instanceof LocalPlayer lp)) return;
        Font font = minecraft.font;
        viewport.renderFigure(g, bgX + SheetLayout.CANVAS_X, bgY + SheetLayout.CANVAS_Y + 2,
                SheetLayout.CANVAS_W, SheetLayout.CANVAS_H - 2, partialTick, lp, mouseX, mouseY);
        g.nextStratum();
        CharacterSheetTextures.drawArch(g, bgX, bgY);

        int x = bgX + SheetLayout.VITALS_X;
        int w = SheetLayout.VITALS_W;
        int middle = x + w / 2;
        Component name = UiText.title(lp.getName());
        if (font.width(name) > w + 8) {
            name = UiText.small(lp.getName());
        }
        if (font.width(name) > w + 8) {
            GuiText.drawFittedCentered(g, font, lp.getName().getString(), x, bgY + SheetLayout.NAME_Y, w, WizardsPalette.BOARD_INK);
        } else {
            g.drawString(font, name, middle - font.width(name) / 2, bgY + SheetLayout.NAME_Y, WizardsPalette.BOARD_INK, false);
        }
        GuiText.drawFittedCentered(g, font, plaqueLine(), x, bgY + SheetLayout.UNDER_NAME_Y, w, WizardsPalette.BOARD_INK_2);

        int y = bgY + SheetLayout.VITALS_Y;
        float hp = lp.getHealth();
        float maxHp = Math.max(1f, lp.getMaxHealth());
        ribbon(g, font, x, y, w, Component.translatable("gui.wizards_and_beasts.character_sheet.health").getString(),
                Math.round(hp) + " / " + Math.round(maxHp), hp / maxHp, COLOR_HEALTH);
        ribbon(g, font, x, y + SheetLayout.VITALS_STEP, w,
                Component.translatable("gui.wizards_and_beasts.character_sheet.level", lp.experienceLevel).getString(),
                Math.round(lp.experienceProgress * 100) + "%", lp.experienceProgress, COLOR_XP);
        fact(g, font, x, bgY + SheetLayout.FACTS_Y, w, "house", HeritageBlockWidget.houseName());
        fact(g, font, x, bgY + SheetLayout.FACTS_Y + SheetLayout.FACTS_STEP, w, "patronus",
                HeritageBlockWidget.patronusName());
    }

    /** One fact about the wizard: its name, and what it is or that it has not happened yet. */
    private static void fact(@NonNull GuiGraphics g, @NonNull Font font, int x, int y, int w, @NonNull String key,
                             @Nullable String value) {
        String label = Component.translatable("gui.wizards_and_beasts.character_sheet.identity." + key).getString();
        String shown = value != null ? value
                : Component.translatable("gui.wizards_and_beasts.character_sheet.identity." + key + ".none").getString();
        int room = w - font.width(label) - 6;
        int valueW = Math.min(room, font.width(shown));
        g.drawString(font, label, x, y, WizardsPalette.BOARD_INK_2, false);
        GuiText.drawFitted(g, font, shown, x + w - valueW, y, valueW,
                value != null ? WizardsPalette.BOARD_INK : WizardsPalette.BOARD_INK_3);
    }

    /** A label and a value on one line, the bar under them. */
    private static void ribbon(@NonNull GuiGraphics g, @NonNull Font font, int x, int y, int w, @NonNull String label,
                               @NonNull String value, float fraction, int fill) {
        g.drawString(font, label, x, y, WizardsPalette.BOARD_INK_2, false);
        g.drawString(font, value, x + w - font.width(value), y, WizardsPalette.BOARD_INK, false);
        g.fill(x, y + 9, x + w, y + 11, WizardsPalette.BOARD_SHADE);
        int filled = Math.round(w * Math.max(0f, Math.min(1f, fraction)));
        if (filled > 0) {
            g.fill(x, y + 9, x + filled, y + 11, fill);
        }
    }

    /** The line under the name: the lineage when one is chosen, else the heritage, else nothing. */
    @NonNull
    private static String plaqueLine() {
        PlayerHeritageData data = ClientHeritageDataState.get();
        HeritageVariant variant = data.getSelectedHeritageVariant();
        if (variant != null) return variant.getDisplayName();
        Heritage heritage = data.getSelectedHeritage();
        return heritage != null ? heritage.getDisplayName() : "";
    }

    /**
     * The medallions: one per page, the open one larger and brighter. Hovering one names the page and says what
     * it holds, so a player can find "where do I see my wand's bond" without opening every page.
     */
    private void renderTabs(@NonNull GuiGraphics g, int mouseX, int mouseY) {
        railTooltip = null;
        SheetTab[] tabs = SheetTab.values();
        int hovered = SheetLayout.tabAt(mouseX - bgX, mouseY - bgY, tabs.length);
        for (int i = 0; i < tabs.length; i++) {
            SheetTab tab = tabs[i];
            int x = bgX + SheetLayout.tabX(i);
            int y = bgY + SheetLayout.TAB_Y;
            int state = tab == activeTab ? 2 : i == hovered ? 1 : 0;
            CharacterSheetTextures.drawTab(g, x, y, state);
            int in = (SheetLayout.TAB_SIZE - SheetIcons.SIZE) / 2;
            SheetIcons.draw(g, tab, x + in, y + in);
            // A page whose data comes from a PREVIEW module is marked, so a player reading half-finished numbers
            // knows they are half-finished rather than wrong.
            if (tab.previewSourced()) {
                g.fill(x + SheetLayout.TAB_SIZE - 6, y + 4, x + SheetLayout.TAB_SIZE - 4, y + 6, COLOR_PREVIEW_DOT);
            }
            if (i == hovered) {
                railTooltip = List.of(tab.label(), tab.description());
            }
        }
    }

    // ── input ──────────────────────────────────────────────────────────────

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        double mouseX = toDesignX(event.x());
        double mouseY = toDesignY(event.y());
        if (event.button() == 0) {
            SheetTab[] tabs = SheetTab.values();
            int i = SheetLayout.tabAt(mouseX - bgX, mouseY - bgY, tabs.length);
            if (i >= 0) {
                select(tabs[i]);
                return true;
            }
            SheetWindow window = SheetWindow.of(activeTab);
            if (window != null && overWindowButton(mouseX, mouseY, SheetDraw.buttonWidth(font, window.label()))) {
                minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                        net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0f));
                window.open();
                return true;
            }
        }
        int[] r = contentRect();
        if (mouseX >= r[0] && mouseX < r[0] + r[2] && mouseY >= r[1] && mouseY < r[1] + r[3]
                && page().mouseClicked(mouseX, mouseY, event.button())) {
            return true;
        }
        return super.mouseClicked(event, isDoubleClick);
    }

    /**
     * The arrow keys step through the pages, so the sheet can be read without the mouse. Closes on the inventory key
     * as well as Escape, mirroring {@code AbstractContainerScreen#keyPressed}: reached from the inventory, {@code E}
     * hands you back to it rather than closing out to the world.
     */
    @Override
    public boolean keyPressed(@NonNull KeyEvent event) {
        // The page first: while a name is being written on it, Escape and E belong to the name.
        if (page().keyPressed(event) || super.keyPressed(event)) return true;
        boolean on = event.key() == GLFW.GLFW_KEY_RIGHT || event.key() == GLFW.GLFW_KEY_DOWN;
        if (on || event.key() == GLFW.GLFW_KEY_LEFT || event.key() == GLFW.GLFW_KEY_UP) {
            SheetTab[] tabs = SheetTab.values();
            int step = on ? 1 : tabs.length - 1;
            select(tabs[(activeTab.ordinal() + step) % tabs.length]);
            return true;
        }
        if (minecraft != null
                && minecraft.options.keyInventory.isActiveAndMatches(InputConstants.getKey(event))) {
            if (returnTo != null) {
                minecraft.setScreen(returnTo);
            } else {
                onClose();
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean charTyped(net.minecraft.client.input.@NonNull CharacterEvent event) {
        return page().charTyped(event) || super.charTyped(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        double dmx = toDesignX(mouseX);
        double dmy = toDesignY(mouseY);
        // The wheel scrolls page content and nothing else. It used to zoom the player preview, which let the figure
        // be resized out of the framing the columns are composed around.
        int[] r = contentRect();
        if (dmx >= r[0] && dmx < r[0] + r[2] && dmy >= r[1] && dmy < r[1] + r[3]) {
            return page().mouseScrolled(dmx, dmy, scrollY);
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Deliberately no blur pass: the board reads well over a crisp world. Dim overlay only. (In
        // 1.21.11 the framework calls this before render(), and blurring twice a frame throws — see lessons.md.)
        renderMenuBackground(g);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
