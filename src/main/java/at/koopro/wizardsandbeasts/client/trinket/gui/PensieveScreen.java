package at.koopro.wizardsandbeasts.client.trinket.gui;

import net.minecraft.resources.Identifier;
import at.koopro.wizardsandbeasts.client.gui.McStylePanel;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.ui.Ui;
import at.koopro.wizardsandbeasts.client.gui.ui.UiSurface;
import at.koopro.wizardsandbeasts.client.gui.util.GuiScaleHelper;
import at.koopro.wizardsandbeasts.client.gui.util.GuiText;
import at.koopro.wizardsandbeasts.memory.MemoryEntry;
import at.koopro.wizardsandbeasts.memory.MemoryType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.jspecify.annotations.NonNull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The Pensieve: a cabinet of memory phials beside the basin they are poured into.
 *
 * <p>Read-only. It browses the snapshot delivered by
 * {@link at.koopro.wizardsandbeasts.network.trinket.PensieveOpenS2CPayload} and decides nothing.
 *
 * <p>2026-12-16: Dumbledore kept his memories in a cabinet of small crystal phials and poured one into the basin
 * to look at it (HBP); the screen is that now instead of a list on a stone sheet. Each memory is a corked phial on
 * a shelf, newest first: the ribbon round its neck and the colour of what is inside say what kind of memory it is
 * (gold happy, red painful, silver everyday), how full it is says how strongly it is felt. A click pours it: the
 * basin on the card beside the cabinet shows it swirling, with its name, strength and age written underneath.
 * More than three shelves of phials scroll a shelf at a time with the wheel.
 */
public class PensieveScreen extends Screen {

    private static final Identifier WOOD = Identifier.fromNamespaceAndPath(
            at.koopro.wizardsandbeasts.WizardsAndBeastsMod.MODID, "textures/gui/spell_menu/desk.png");
    private static final Identifier MEMORY = Identifier.fromNamespaceAndPath(
            at.koopro.wizardsandbeasts.WizardsAndBeastsMod.MODID, "textures/gui/artefact/pensieve/memory.png");
    private static final UiSurface S = UiSurface.PAGE;

    private static final int W = 380;
    private static final int H = 220;
    private static final int CAB_W = 196;
    private static final int CARD_X = CAB_W + 6;
    private static final int CARD_W = W - CARD_X;

    private static final int PER_SHELF = 6;
    private static final int SHELVES = 3;
    private static final int SHELF_TOP = 28;
    private static final int SHELF_H = 64;
    private static final int SLOT_W = 30;
    private static final int SLOT_X = 16;
    /** A phial: cork, neck, body; the body's inside is where the memory sits. */
    private static final int PHIAL_W = 12;
    private static final int PHIAL_H = 30;

    private static final int CAB_EDGE = 0xFF2E1B10;
    private static final int SHELF = 0xFF6E4630;
    private static final int SHELF_SHADOW = 0xFF2E1B10;
    private static final int PLATE = WizardsPalette.GILT;
    private static final int PLATE_EDGE = WizardsPalette.GILT_DARK;
    private static final int CORK = 0xFF7A5A3A;
    private static final int GLASS = 0x90B8C6CC;
    private static final int GLASS_EDGE = 0xFFDDE6EA;
    private static final int GLINT = 0xB0FFFFFF;
    private static final int SILVER = 0xFFDCE4EC;
    private static final int HAPPY = 0xFFF2D58A;
    private static final int PAINFUL = 0xFFC0504A;
    private static final int EVERYDAY = 0xFFB4C2CE;
    private static final int RIBBON_HAPPY = WizardsPalette.GILT;
    private static final int RIBBON_PAINFUL = 0xFFA3262A;
    private static final int RIBBON_EVERYDAY = 0xFF8A96A0;

    private static final int STONE = 0xFF8C877E;
    private static final int STONE_DARK = 0xFF5C5850;
    private static final int STONE_LIGHT = 0xFFBDB7AC;
    private static final int RUNE = 0xFFE7E2D6;

    /** Ticks in a second, and the units the age readout steps through. */
    private static final long TICKS_PER_SECOND = 20L;
    private static final long SECONDS_PER_MINUTE = 60L;
    private static final long MINUTES_PER_HOUR = 60L;
    private static final long HOURS_PER_DAY = 24L;

    private final List<MemoryEntry> memories;
    private GuiScaleHelper.Layout layout;
    private int panelX;
    private int panelY;
    private int selected;
    private int firstShelf;

    public PensieveScreen(List<MemoryEntry> memories) {
        super(Component.translatable("gui.wizards_and_beasts.pensieve.title"));
        this.memories = new ArrayList<>(memories);
        this.memories.sort(Comparator.comparingLong(MemoryEntry::createdGameTime).reversed());
        this.selected = this.memories.isEmpty() ? -1 : 0;
    }

    @Override
    protected void init() {
        super.init();
        layout = GuiScaleHelper.Layout.fit(width, height, W, H);
        panelX = layout.panelX();
        panelY = layout.panelY();
    }

    private int shelfCount() {
        return Math.max(1, (memories.size() + PER_SHELF - 1) / PER_SHELF);
    }

    private int maxFirstShelf() {
        return Math.max(0, shelfCount() - SHELVES);
    }

    private int slotX(int column) {
        return panelX + SLOT_X + column * SLOT_W;
    }

    private int slotY(int row) {
        return panelY + SHELF_TOP + row * SHELF_H + 10;
    }

    /** The memory under a design-space point, or -1. */
    private int phialAt(double x, double y) {
        for (int row = 0; row < SHELVES; row++) {
            for (int column = 0; column < PER_SHELF; column++) {
                int index = (firstShelf + row) * PER_SHELF + column;
                if (index >= memories.size()) {
                    return -1;
                }
                int px = slotX(column) - 3;
                int py = slotY(row) - 4;
                if (x >= px && x < px + PHIAL_W + 12 && y >= py && y < py + PHIAL_H + 8) {
                    return index;
                }
            }
        }
        return -1;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0 && maxFirstShelf() > 0) {
            firstShelf = Mth.clamp(firstShelf - (int) Math.signum(scrollY), 0, maxFirstShelf());
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(@NonNull MouseButtonEvent event, boolean isDoubleClick) {
        if (event.button() == 0) {
            int index = phialAt(layout.unmapX(event.x()), layout.unmapY(event.y()));
            if (index >= 0) {
                selected = index;
                return true;
            }
        }
        return super.mouseClicked(event, isDoubleClick);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderMenuBackground(graphics);
        layout.applyScale(graphics);
        int hovered = phialAt(layout.unmapX(mouseX), layout.unmapY(mouseY));
        renderCabinet(graphics, hovered);
        renderCard(graphics);
        graphics.pose().popMatrix();
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    // ---------------------------------------------------------------- the cabinet

    private void renderCabinet(GuiGraphics graphics, int hovered) {
        int x = panelX;
        int y = panelY;
        graphics.fill(x, y, x + CAB_W, y + H, CAB_EDGE);
        McStylePanel.drawTiled(graphics, WOOD, x + 2, y + 2, CAB_W - 4, H - 4, 32);
        graphics.fill(x + 2, y + 2, x + CAB_W - 2, y + H - 2, 0x40000000);
        // The brass plate with the cabinet's label.
        Component label = Component.translatable("gui.wizards_and_beasts.pensieve.cabinet");
        int pw = font.width(label) + 16;
        int px = x + (CAB_W - pw) / 2;
        graphics.fill(px, y + 6, px + pw, y + 19, PLATE_EDGE);
        graphics.fill(px + 1, y + 7, px + pw - 1, y + 18, PLATE);
        graphics.drawString(font, label, px + 8, y + 9, CAB_EDGE, false);

        for (int row = 0; row < SHELVES; row++) {
            int sy = panelY + SHELF_TOP + row * SHELF_H + 52;
            graphics.fill(x + 6, sy, x + CAB_W - 6, sy + 4, SHELF);
            graphics.fill(x + 6, sy + 4, x + CAB_W - 6, sy + 5, SHELF_SHADOW);
            for (int column = 0; column < PER_SHELF; column++) {
                int index = (firstShelf + row) * PER_SHELF + column;
                if (index < memories.size()) {
                    renderPhial(graphics, slotX(column), slotY(row), memories.get(index), index == selected,
                            index == hovered);
                }
            }
        }
        if (maxFirstShelf() > 0) {
            // Which shelves are showing, as a column of pips down the cabinet's right edge.
            int count = shelfCount();
            for (int i = 0; i < count; i++) {
                boolean shown = i >= firstShelf && i < firstShelf + SHELVES;
                int py = y + 30 + i * 6;
                graphics.fill(x + CAB_W - 8, py, x + CAB_W - 5, py + 3, shown ? PLATE : SHELF);
            }
        }
    }

    private void renderPhial(GuiGraphics graphics, int x, int y, MemoryEntry memory, boolean isSelected,
                             boolean isHovered) {
        if (isSelected || isHovered) {
            int frame = isSelected ? WizardsPalette.GILT_LIGHT : WizardsPalette.GILT_DARK;
            graphics.renderOutline(x - 3, y - 4, PHIAL_W + 12, PHIAL_H + 8, frame);
            if (isSelected) {
                graphics.renderOutline(x - 2, y - 3, PHIAL_W + 10, PHIAL_H + 6, WizardsPalette.GILT);
            }
        }
        int bx = x + 3;
        // Cork and neck.
        graphics.fill(bx + 3, y, bx + 9, y + 3, CORK);
        graphics.fill(bx + 4, y + 3, bx + 8, y + 9, GLASS);
        int ribbon = switch (memory.type()) {
            case HAPPY -> RIBBON_HAPPY;
            case PAINFUL -> RIBBON_PAINFUL;
            case MUNDANE -> RIBBON_EVERYDAY;
        };
        graphics.fill(bx + 3, y + 5, bx + 9, y + 7, ribbon);
        graphics.fill(bx + 9, y + 7, bx + 10, y + 9, ribbon);
        // Body: glass, then the memory inside it up to how strongly it is felt, then the glass's edge and glint.
        int top = y + 9;
        int bottom = y + PHIAL_H;
        graphics.fill(bx, top, bx + PHIAL_W, bottom, GLASS);
        int inside = bottom - top - 2;
        int level = Math.round(inside * Mth.clamp(memory.intensity(), 0.08f, 1.0f));
        int colour = switch (memory.type()) {
            case HAPPY -> HAPPY;
            case PAINFUL -> PAINFUL;
            case MUNDANE -> EVERYDAY;
        };
        for (int yy = bottom - 1 - level; yy < bottom - 1; yy++) {
            // The stuff of memory is neither liquid nor gas: streaked with silver, never flat.
            boolean streak = ((yy - top) & 3) == 0;
            graphics.fill(bx + 1, yy, bx + PHIAL_W - 1, yy + 1, streak ? SILVER : colour);
        }
        graphics.renderOutline(bx, top, PHIAL_W, bottom - top, GLASS_EDGE);
        graphics.fill(bx + 2, top + 2, bx + 3, bottom - 3, GLINT);
    }

    // ---------------------------------------------------------------- the card

    private void renderCard(GuiGraphics graphics) {
        int x = panelX + CARD_X;
        int y = panelY;
        Ui.panel(graphics, S, x, y, CARD_W, H);
        renderBasin(graphics, x + CARD_W / 2, y + 60);

        int tx = x + 12;
        int tw = CARD_W - 24;
        int ty = y + 118;
        if (selected < 0 || selected >= memories.size()) {
            Component empty = Component.translatable("gui.wizards_and_beasts.pensieve.empty");
            for (var line : font.split(empty, tw)) {
                graphics.drawString(font, line, tx, ty, S.ink3(), false);
                ty += 10;
            }
            return;
        }
        MemoryEntry memory = memories.get(selected);
        long now = Minecraft.getInstance().level != null ? Minecraft.getInstance().level.getGameTime() : 0L;
        Component type = typeLabel(memory.type());
        graphics.drawString(font, type, tx, ty, typeInk(memory.type()), false);
        GuiText.drawFitted(graphics, font, prettySource(memory.source()), tx + font.width(type) + 4, ty,
                tw - font.width(type) - 4, S.ink());
        graphics.fill(tx, ty + 11, tx + tw, ty + 12, S.edge());
        leader(graphics, tx, tx + tw, ty + 18, Component.translatable("gui.wizards_and_beasts.pensieve.strength"),
                Component.translatable("gui.wizards_and_beasts.pensieve.strength_value",
                        Component.translatable(strengthKey(memory.intensity())),
                        Math.round(memory.intensity() * 100.0f)));
        leader(graphics, tx, tx + tw, ty + 30, Component.translatable("gui.wizards_and_beasts.pensieve.drawn_label"),
                ageText(now, memory.createdGameTime()));
        leader(graphics, tx, tx + tw, ty + 42, Component.translatable("gui.wizards_and_beasts.pensieve.in_cabinet"),
                Component.translatable("gui.wizards_and_beasts.pensieve.phials", memories.size()));
        GuiText.drawFitted(graphics, font, Component.translatable("gui.wizards_and_beasts.pensieve.pour").getString(),
                tx, ty + 58, tw, S.ink3());

        // The key to the ribbons.
        int ly = y + H - 22;
        int lx = tx;
        lx = key(graphics, lx, ly, RIBBON_HAPPY, typeLabel(MemoryType.HAPPY));
        lx = key(graphics, lx, ly, RIBBON_PAINFUL, typeLabel(MemoryType.PAINFUL));
        key(graphics, lx, ly, RIBBON_EVERYDAY, typeLabel(MemoryType.MUNDANE));
    }

    private int key(GuiGraphics graphics, int x, int y, int colour, Component label) {
        graphics.fill(x, y + 2, x + 6, y + 5, colour);
        graphics.drawString(font, label, x + 9, y, S.ink2(), false);
        return x + 9 + font.width(label) + 8;
    }

    private void leader(GuiGraphics graphics, int x, int right, int y, Component key, Component value) {
        graphics.drawString(font, key, x, y, S.ink2(), false);
        int vw = font.width(value);
        graphics.drawString(font, value, right - vw, y, S.ink(), false);
        for (int dx = x + font.width(key) + 3; dx < right - vw - 3; dx += 3) {
            graphics.fill(dx, y + 6, dx + 1, y + 7, S.edge());
        }
    }

    /**
     * The basin seen from a little above: a carved stone ring with runes round it, and the silvery stuff inside
     * turning slowly. Drawn with row fills; the memory itself is the tiled memory texture, one row at a time.
     */
    private void renderBasin(GuiGraphics graphics, int cx, int cy) {
        ellipse(graphics, cx, cy + 4, 62, 26, STONE_DARK);
        ellipse(graphics, cx, cy, 62, 26, STONE);
        ellipse(graphics, cx, cy + 1, 52, 20, STONE_DARK);
        int rx = 50;
        int ry = 19;
        for (int dy = -ry; dy <= ry; dy++) {
            int half = (int) Math.round(rx * Math.sqrt(1.0 - (double) (dy * dy) / (ry * ry)));
            if (half > 0) {
                graphics.blit(RenderPipelines.GUI_TEXTURED, MEMORY, cx - half, cy + 1 + dy, (float) (rx - half),
                        (float) (dy + ry), 2 * half, 1, 2 * half, 1, 64, 64);
            }
        }
        // Runes round the lip.
        for (int k = 0; k < 18; k++) {
            double a = Math.PI * 2 * k / 18;
            int x = cx + (int) Math.round(57 * Math.cos(a));
            int y = cy + (int) Math.round(23 * Math.sin(a));
            graphics.fill(x, y, x + 2, y + 1, k % 3 == 0 ? RUNE : STONE_LIGHT);
        }
        // The chosen memory turning in the basin: a spiral of its colour and silver.
        if (selected >= 0 && selected < memories.size()) {
            int colour = typeInk(memories.get(selected).type());
            long t = Minecraft.getInstance().level != null ? Minecraft.getInstance().level.getGameTime() : 0L;
            double turn = t * 0.05;
            for (int i = 0; i < 90; i++) {
                double a = turn + i * 0.21;
                double r = 4 + i * 0.48;
                int x = cx + (int) Math.round(r * Math.cos(a));
                int y = cy + 1 + (int) Math.round(r * 0.38 * Math.sin(a));
                graphics.fill(x, y, x + 1, y + 1, (i & 1) == 0 ? colour : SILVER);
            }
        }
    }

    private static void ellipse(GuiGraphics graphics, int cx, int cy, int rx, int ry, int colour) {
        for (int dy = -ry; dy <= ry; dy++) {
            int half = (int) Math.round(rx * Math.sqrt(1.0 - (double) (dy * dy) / (ry * ry)));
            graphics.fill(cx - half, cy + dy, cx + half + 1, cy + dy + 1, colour);
        }
    }

    private static String strengthKey(float intensity) {
        if (intensity >= 0.75f) {
            return "gui.wizards_and_beasts.pensieve.strength.vivid";
        }
        if (intensity >= 0.45f) {
            return "gui.wizards_and_beasts.pensieve.strength.clear";
        }
        return "gui.wizards_and_beasts.pensieve.strength.faint";
    }

    /** The type's ink on the card: gold-brown, rubric, or the page's second voice. */
    private int typeInk(MemoryType type) {
        return switch (type) {
            case HAPPY -> WizardsPalette.GILT_DARK;
            case PAINFUL -> WizardsPalette.PAGE_RUBRIC;
            case MUNDANE -> S.ink2();
        };
    }

    private Component typeLabel(MemoryType type) {
        return Component.translatable(
                "gui.wizards_and_beasts.pensieve.type." + type.name().toLowerCase(java.util.Locale.ROOT));
    }

    /**
     * A readable name for whatever produced the memory.
     *
     * <p>Still a mechanical transform of an id, and still English-shaped. It is left that way on
     * purpose: sources are arbitrary strings from wherever a memory was captured, so there is no key
     * to translate — unlike the type, the age and the headings, which now have them.
     */
    private static String prettySource(String source) {
        if (source == null || source.isBlank()) {
            return Component.translatable("gui.wizards_and_beasts.pensieve.unknown_source").getString();
        }
        String cleaned = source.contains(":") ? source.substring(source.indexOf(':') + 1) : source;
        return cleaned.replace('_', ' ').replace('.', ' ');
    }

    /**
     * How long ago, in the largest unit that still reads as a number.
     *
     * <p>Was {@code seconds + "s ago"} and three siblings. The unit letters and the word order are a
     * translator's business, so each step is its own key.
     */
    private static Component ageText(long now, long created) {
        long seconds = Math.max(0, now - created) / TICKS_PER_SECOND;
        if (seconds < SECONDS_PER_MINUTE) {
            return Component.translatable("gui.wizards_and_beasts.pensieve.age.seconds", seconds);
        }
        long minutes = seconds / SECONDS_PER_MINUTE;
        if (minutes < MINUTES_PER_HOUR) {
            return Component.translatable("gui.wizards_and_beasts.pensieve.age.minutes", minutes);
        }
        long hours = minutes / MINUTES_PER_HOUR;
        if (hours < HOURS_PER_DAY) {
            return Component.translatable("gui.wizards_and_beasts.pensieve.age.hours", hours);
        }
        return Component.translatable("gui.wizards_and_beasts.pensieve.age.days", hours / HOURS_PER_DAY);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
