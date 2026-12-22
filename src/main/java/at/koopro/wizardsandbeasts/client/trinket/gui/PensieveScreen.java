package at.koopro.wizardsandbeasts.client.trinket.gui;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.client.education.gui.ScaledParchmentScreen;
import at.koopro.wizardsandbeasts.client.gui.McStylePanel;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedButton;
import at.koopro.wizardsandbeasts.memory.MemoryEntry;
import at.koopro.wizardsandbeasts.memory.MemoryService;
import at.koopro.wizardsandbeasts.memory.MemoryText;
import at.koopro.wizardsandbeasts.memory.MemoryType;
import at.koopro.wizardsandbeasts.memory.PensieveService;
import at.koopro.wizardsandbeasts.network.trinket.PensieveActionC2SPayload;
import at.koopro.wizardsandbeasts.network.trinket.PensieveOpenS2CPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

/**
 * The Pensieve: three shelves of memories beside the basin they are poured into.
 *
 * <p>Dumbledore keeps his in a cabinet of small crystal phials (HBP). The upper shelf holds the happy ones, the middle
 * one the painful ones, the lower one what was left in the basin and no longer weighs on its owner (GoF ch. 30). How
 * full a phial is says how strongly the memory is felt. A click pours it: the card says where and when it was, who was
 * there and what it does for the Patronus, and offers what can be done with it. Everything done here is asked of the
 * server ({@link PensieveService}), which answers with a new {@link PensieveOpenS2CPayload}.
 */
@NullMarked
public class PensieveScreen extends ScaledParchmentScreen {

    private static final Identifier WOOD =
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "textures/gui/spell_menu/desk.png");
    private static final Identifier MEMORY =
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "textures/gui/artefact/pensieve/memory.png");
    private static final String KEY = "gui.wizards_and_beasts.pensieve.";

    private static final int W = 440;
    private static final int H = 252;
    private static final int CAB_W = 206;
    private static final int CARD_X = CAB_W + 8;
    private static final int CARD_W = W - CARD_X;

    private static final int PER_SHELF = 6;
    private static final int SHELF_TOP = 8;
    private static final int SHELF_H = 80;
    private static final int SLOT_W = 31;
    private static final int SLOT_X = 14;
    private static final int PHIAL_Y = 21;
    private static final int PHIAL_W = 14;
    private static final int PHIAL_H = 34;
    private static final int BOARD_Y = PHIAL_Y + PHIAL_H;

    private static final int BASIN_Y = 44;
    private static final int NAME_Y = 82;
    private static final int ROWS_Y = 98;
    private static final int ROW_H = 11;
    private static final int BUTTONS_Y = 147;
    private static final int BUTTON_H = 17;
    private static final int BUTTON_STEP = 20;
    private static final int FOOT_Y = 211;

    private static final int CAB_EDGE = 0xFF2E1B10;
    private static final int BOARD = 0xFF6E4630;
    private static final int CORK = 0xFF8A5E38;
    private static final int GLASS = 0xFF6A6E70;
    private static final int GLASS_EDGE = 0xFFDDE6EA;
    private static final int GLASS_NECK = 0xFF9AA2A6;
    private static final int GLINT = 0xFFFFFFFF;
    private static final int HAPPY = 0xFFE2BE58;
    private static final int PAINFUL = 0xFFA3352E;
    private static final int EVERYDAY = 0xFFB4C2CE;
    private static final int LEFT = 0xFFB8C6DA;

    private static final int STONE = 0xFF92907F;
    private static final int STONE_DARK = 0xFF66645A;
    private static final int OUTLINE = 0xFF2E1F16;
    private static final int PICTURE = 0xFF43597A;

    private enum Shelf { HAPPY, PAINFUL, LEFT }

    private PensieveOpenS2CPayload view;
    private final int[] first = new int[Shelf.values().length];
    private String selected = "";
    private boolean looking;

    public PensieveScreen(PensieveOpenS2CPayload view) {
        super(Component.translatable(KEY + "title"));
        this.view = view;
        take(view);
    }

    /** The server's answer to something done here. */
    public void show(PensieveOpenS2CPayload changed) {
        take(changed);
        rebuildButtons();
    }

    private void take(PensieveOpenS2CPayload next) {
        view = next;
        if (!next.selected().isEmpty()) {
            selected = next.selected();
        }
        if (selected() == null) {
            selected = "";
            looking = false;
            for (Shelf shelf : Shelf.values()) {
                List<MemoryEntry> row = on(shelf);
                if (!row.isEmpty()) {
                    selected = row.getFirst().key();
                    break;
                }
            }
        }
        for (Shelf shelf : Shelf.values()) {
            List<MemoryEntry> row = on(shelf);
            first[shelf.ordinal()] = Mth.clamp(first[shelf.ordinal()], 0, Math.max(0, row.size() - PER_SHELF));
            for (int i = 0; i < row.size(); i++) {
                if (row.get(i).key().equals(selected)) {
                    first[shelf.ordinal()] = Mth.clamp(first[shelf.ordinal()], Math.max(0, i - PER_SHELF + 1), i);
                }
            }
        }
    }

    private @Nullable MemoryEntry selected() {
        return view.memories().stream().filter(m -> m.key().equals(selected)).findFirst().orElse(null);
    }

    private static Shelf shelfOf(MemoryEntry memory) {
        if (memory.inBasin()) {
            return Shelf.LEFT;
        }
        return memory.type() == MemoryType.PAINFUL ? Shelf.PAINFUL : Shelf.HAPPY;
    }

    /** The memories on a shelf, the most strongly felt first. */
    private List<MemoryEntry> on(Shelf shelf) {
        return view.memories().stream().filter(m -> shelfOf(m) == shelf)
                .sorted(Comparator.comparing(MemoryEntry::intensity).thenComparing(MemoryEntry::createdGameTime).reversed())
                .toList();
    }

    @Override
    protected void init() {
        super.init();
        layout(W, H);
        rebuildButtons();
    }

    // ---------------------------------------------------------------- what can be done

    private void rebuildButtons() {
        clearWidgets();
        MemoryEntry memory = selected();
        if (memory == null) {
            return;
        }
        button(0, looking ? "back_out" : "look", true, () -> {
            looking = !looking;
            rebuildButtons();
        });
        if (memory.borrowed()) {
            button(1, "pour_away", true, () -> send(PensieveService.Action.POUR_AWAY));
        } else if (memory.type() == MemoryType.PAINFUL) {
            button(1, memory.inBasin() ? "take_back" : "leave", true, () -> send(memory.inBasin()
                    ? PensieveService.Action.TAKE_BACK : PensieveService.Action.LEAVE_IN_BASIN));
        } else {
            button(1, isForPatronus(memory) ? "patronus_let_go" : "patronus", memory.type() == MemoryType.HAPPY,
                    () -> send(PensieveService.Action.PATRONUS));
        }
        button(2, view.emptyVials() > 0 ? "vial" : "vial_none", view.emptyVials() > 0,
                () -> send(PensieveService.Action.FILL_VIAL));
    }

    private void button(int row, String key, boolean active, Runnable action) {
        int x = designLeft + CARD_X + 13;
        int y = designTop + BUTTONS_Y + row * BUTTON_STEP;
        ThemedButton button = addRenderableWidget(new ThemedButton(sx(x), sy(y), sw(CARD_W - 26), sw(BUTTON_H),
                Component.translatable(KEY + "do." + key), action));
        button.active = active;
    }

    private void send(PensieveService.Action action) {
        ClientPacketDistributor.sendToServer(new PensieveActionC2SPayload(action, selected));
    }

    private boolean isForPatronus(MemoryEntry memory) {
        return !view.patronus().isEmpty() && view.patronus().equals(memory.key());
    }

    // ---------------------------------------------------------------- input

    private double designX(double mouseX) {
        return (mouseX - originX) / guiScale;
    }

    private double designY(double mouseY) {
        return (mouseY - originY) / guiScale;
    }

    private @Nullable Shelf shelfAt(double x, double y) {
        int row = Mth.floor((y - SHELF_TOP) / SHELF_H);
        return x >= 0 && x < CAB_W && row >= 0 && row < Shelf.values().length ? Shelf.values()[row] : null;
    }

    /** The memory whose phial is under a point of the panel, or null. */
    private @Nullable MemoryEntry phialAt(double x, double y) {
        Shelf shelf = shelfAt(x, y);
        if (shelf == null) {
            return null;
        }
        double inRow = y - SHELF_TOP - shelf.ordinal() * SHELF_H;
        int column = Mth.floor((x - SLOT_X + 4) / SLOT_W);
        if (inRow < PHIAL_Y - 4 || inRow > BOARD_Y || column < 0 || column >= PER_SHELF
                || x - SLOT_X + 4 - column * SLOT_W > PHIAL_W + 8) {
            return null;
        }
        List<MemoryEntry> row = on(shelf);
        int index = first[shelf.ordinal()] + column;
        return index < row.size() ? row.get(index) : null;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        Shelf shelf = shelfAt(designX(mouseX), designY(mouseY));
        if (shelf != null && scrollY != 0) {
            int last = Math.max(0, on(shelf).size() - PER_SHELF);
            first[shelf.ordinal()] = Mth.clamp(first[shelf.ordinal()] - (int) Math.signum(scrollY), 0, last);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        if (event.button() == 0) {
            MemoryEntry hit = phialAt(designX(event.x()), designY(event.y()));
            if (hit != null) {
                looking = isDoubleClick;
                selected = hit.key();
                rebuildButtons();
                return true;
            }
        }
        return super.mouseClicked(event, isDoubleClick);
    }

    // ---------------------------------------------------------------- drawing

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // No renderBackground() here: the screen framework already ran it for this frame.
        MemoryEntry hovered = phialAt(designX(mouseX), designY(mouseY));
        beginScaledPass(g);
        renderShelves(g, hovered);
        renderCard(g);
        g.pose().popMatrix();
        super.render(g, mouseX, mouseY, partialTick);
        if (hovered != null) {
            g.setTooltipForNextFrame(font, MemoryText.name(hovered), mouseX, mouseY);
        }
    }

    private void renderShelves(GuiGraphics g, @Nullable MemoryEntry hovered) {
        int x = designLeft;
        int y = designTop;
        g.fill(x, y, x + CAB_W, y + H, CAB_EDGE);
        McStylePanel.drawTiled(g, WOOD, x + 2, y + 2, CAB_W - 4, H - 4, 32);
        g.fill(x + 2, y + 2, x + CAB_W - 2, y + H - 2, 0x90000000);
        for (Shelf shelf : Shelf.values()) {
            int sy = y + SHELF_TOP + shelf.ordinal() * SHELF_H;
            List<MemoryEntry> row = on(shelf);
            Component label = Component.translatable(KEY + "shelf." + shelf.name().toLowerCase(java.util.Locale.ROOT));
            g.fill(x + 7, sy, x + 15 + font.width(label), sy + 13, WizardsPalette.GILT);
            g.drawString(font, label, x + 11, sy + 3, OUTLINE, false);
            int from = first[shelf.ordinal()];
            if (row.size() > PER_SHELF) {
                Component range = Component.translatable(KEY + "range", from + 1,
                        Math.min(row.size(), from + PER_SHELF), row.size());
                g.drawString(font, range, x + CAB_W - 9 - font.width(range), sy + 3, WizardsPalette.GILT_LIGHT, false);
            }
            g.fill(x + 6, sy + BOARD_Y, x + CAB_W - 6, sy + BOARD_Y + 3, BOARD);
            g.fill(x + 6, sy + BOARD_Y + 3, x + CAB_W - 6, sy + BOARD_Y + 4, CAB_EDGE);
            if (row.isEmpty()) {
                g.drawString(font, Component.translatable(KEY + "shelf.empty"), x + SLOT_X, sy + PHIAL_Y + 14,
                        WizardsPalette.GILT_DARK, false);
            }
            for (int i = 0; i < PER_SHELF && from + i < row.size(); i++) {
                MemoryEntry memory = row.get(from + i);
                renderPhial(g, x + SLOT_X + i * SLOT_W, sy + PHIAL_Y, memory, memory == hovered);
            }
        }
    }

    private void renderPhial(GuiGraphics g, int x, int y, MemoryEntry memory, boolean isHovered) {
        boolean isSelected = memory.key().equals(selected);
        if (isSelected || isHovered) {
            int frame = isSelected ? WizardsPalette.GILT_LIGHT : WizardsPalette.GILT_DARK;
            g.renderOutline(x - 4, y - 4, PHIAL_W + 8, PHIAL_H + 4, frame);
        }
        g.fill(x + 4, y, x + 10, y + 4, CORK);
        g.fill(x + 5, y + 4, x + 9, y + 8, GLASS_NECK);
        if (isForPatronus(memory)) {
            // A thread of gold round the neck: the one held on to.
            g.fill(x + 4, y + 5, x + 10, y + 7, WizardsPalette.GILT_LIGHT);
            g.fill(x + 10, y + 6, x + 12, y + 11, WizardsPalette.GILT_LIGHT);
        } else if (memory.borrowed()) {
            // A paper label: somebody else's.
            g.fill(x + 10, y + 5, x + 17, y + 10, WizardsPalette.PAGE_INK_3);
            g.fill(x + 11, y + 6, x + 16, y + 9, 0xFFF0E4C4);
        }
        int top = y + 8;
        int bottom = y + PHIAL_H;
        g.fill(x, top, x + PHIAL_W, bottom, GLASS_EDGE);
        g.fill(x + 1, top + 1, x + PHIAL_W - 1, bottom - 1, GLASS);
        int inside = bottom - top - 2;
        int level = Math.max(2, Math.round(inside * Mth.clamp(memory.intensity(), 0.0f, 1.0f)));
        g.fill(x + 1, bottom - 1 - level, x + PHIAL_W - 1, bottom - 1, colour(memory));
        g.fill(x + 3, top + 2, x + 4, bottom - 3, GLINT);
    }

    private static int colour(MemoryEntry memory) {
        if (memory.inBasin()) {
            return LEFT;
        }
        return switch (memory.type()) {
            case HAPPY -> HAPPY;
            case PAINFUL -> PAINFUL;
            case MUNDANE -> EVERYDAY;
        };
    }

    private void renderCard(GuiGraphics g) {
        int x = designLeft + CARD_X;
        int y = designTop;
        McStylePanel.drawThemedPanel(g, x, y, CARD_W, H);
        MemoryEntry memory = selected();
        renderBasin(g, x + CARD_W / 2, y + BASIN_Y, memory);
        int tx = x + 13;
        int tw = CARD_W - 26;
        if (memory == null) {
            paragraph(g, Component.translatable(KEY + "empty"), tx, y + NAME_Y + 4, tw, 5);
        } else {
            int ink = memory.type() == MemoryType.PAINFUL ? WizardsPalette.PAGE_RUBRIC : WizardsPalette.GILT_DARK;
            g.drawString(font, UiText.fit(font, MemoryText.name(memory).getString(), tw), tx, y + NAME_Y, ink, false);
            g.fill(tx, y + NAME_Y + 11, tx + tw, y + NAME_Y + 12, WizardsPalette.PAGE_INK_3);
            if (looking) {
                paragraph(g, MemoryText.scene(memory), tx, y + ROWS_Y, tw, 4);
            } else {
                renderRows(g, memory, tx, y + ROWS_Y, tw);
            }
        }
        renderSum(g, tx, y + FOOT_Y, tw);
    }

    private void renderRows(GuiGraphics g, MemoryEntry memory, int x, int y, int w) {
        row(g, x, y, w, "where", memory.place().isEmpty() ? Component.translatable(KEY + "row.where.unknown")
                : Component.translatable(memory.place()), WizardsPalette.PAGE_INK);
        row(g, x, y + ROW_H, w, "when", MemoryText.when(memory), WizardsPalette.PAGE_INK);
        row(g, x, y + 2 * ROW_H, w, "who", memory.witnesses().isEmpty() ? Component.translatable(KEY + "row.who.nobody")
                : Component.literal(String.join(", ", memory.witnesses())), WizardsPalette.PAGE_INK);
        if (memory.borrowed()) {
            row(g, x, y + 3 * ROW_H, w, "from", Component.literal(memory.from()), WizardsPalette.PAGE_INK);
            return;
        }
        int gives = patronusValue(memory);
        row(g, x, y + 3 * ROW_H, w, "patronus", Component.literal(signed(gives)), gives > 0 ? WizardsPalette.PAGE_GOOD
                : gives < 0 ? WizardsPalette.PAGE_RUBRIC : WizardsPalette.PAGE_INK);
    }

    /** What this memory alone does for the Patronus, before the caps. */
    private int patronusValue(MemoryEntry memory) {
        if (!memory.weighs()) {
            return 0;
        }
        return switch (memory.type()) {
            case HAPPY -> Math.round(memory.intensity() * MemoryService.MEMORY_BONUS_SCALE
                    * (isForPatronus(memory) ? 2 : 1));
            case PAINFUL -> -Math.round(memory.intensity() * MemoryService.PAIN_SCALE);
            case MUNDANE -> 0;
        };
    }

    private static String signed(int value) {
        return value > 0 ? "+" + value : value < 0 ? "−" + -value : "0";
    }

    private void renderSum(GuiGraphics g, int x, int y, int w) {
        g.fill(x, y, x + w, y + 1, WizardsPalette.PAGE_INK_3);
        float happy = 0;
        float painful = 0;
        for (MemoryEntry m : view.memories()) {
            if (m.weighs() && m.type() == MemoryType.HAPPY) {
                happy += m.intensity() * (isForPatronus(m) ? 2 : 1);
            } else if (m.weighs() && m.type() == MemoryType.PAINFUL) {
                painful += m.intensity();
            }
        }
        int joy = Math.round(Math.min(MemoryService.MAX_MEMORY_BONUS, happy * MemoryService.MEMORY_BONUS_SCALE));
        int pain = Math.round(Math.min(MemoryService.MAX_PAIN_PENALTY, painful * MemoryService.PAIN_SCALE));
        Component joyText = Component.translatable(KEY + "joy", signed(joy));
        Component painText = Component.translatable(KEY + "pain", signed(-pain));
        Component sum = Component.translatable(KEY + "patronus", signed(joy - pain));
        g.drawString(font, joyText, x, y + 5, WizardsPalette.PAGE_GOOD, false);
        g.drawString(font, painText, x + font.width(joyText) + 14, y + 5, WizardsPalette.PAGE_RUBRIC, false);
        g.drawString(font, sum, x + w - font.width(sum), y + 5, WizardsPalette.PAGE_INK, false);
        g.drawString(font, UiText.fit(font, Component.translatable(KEY + "foot").getString(), w), x, y + 17,
                WizardsPalette.PAGE_INK_2, false);
    }

    private void paragraph(GuiGraphics g, Component text, int x, int y, int w, int most) {
        List<FormattedCharSequence> lines = font.split(text, w);
        for (int i = 0; i < Math.min(most, lines.size()); i++) {
            g.drawString(font, lines.get(i), x, y + i * ROW_H, WizardsPalette.PAGE_INK_2, false);
        }
    }

    private void row(GuiGraphics g, int x, int y, int w, String key, Component value, int ink) {
        Component label = Component.translatable(KEY + "row." + key);
        int lw = font.width(label);
        String shown = UiText.fit(font, value.getString(), w - lw - 10);
        int vx = x + w - font.width(shown);
        g.drawString(font, label, x, y, WizardsPalette.PAGE_INK_2, false);
        g.drawString(font, shown, vx, y, ink, false);
        for (int dx = x + lw + 3; dx < vx - 3; dx += 3) {
            g.fill(dx, y + 6, dx + 1, y + 7, WizardsPalette.PAGE_INK_3);
        }
    }

    // ---------------------------------------------------------------- the basin

    /**
     * The basin from a little above: a stone rim with runes cut into it and the silver stuff inside, neither liquid
     * nor gas. What is poured in shows as a small picture in ink; looked into, it stands larger.
     */
    private void renderBasin(GuiGraphics g, int cx, int cy, @Nullable MemoryEntry memory) {
        ellipse(g, cx, cy + 6, 75, 31, OUTLINE);
        ellipse(g, cx, cy + 5, 74, 30, STONE_DARK);
        ellipse(g, cx, cy, 75, 31, OUTLINE);
        ellipse(g, cx, cy, 74, 30, STONE);
        ellipse(g, cx, cy, 61, 23, OUTLINE);
        int rx = 60;
        int ry = 22;
        for (int dy = -ry; dy <= ry; dy++) {
            int half = (int) Math.round(rx * Math.sqrt(1.0 - (double) (dy * dy) / (ry * ry)));
            for (int from = -half; from < half; from += 64) {
                int run = Math.min(64, half - from);
                g.blit(RenderPipelines.GUI_TEXTURED, MEMORY, cx + from, cy + dy, (float) Math.floorMod(from, 64),
                        (float) (dy + ry), run, 1, 64, 64);
            }
        }
        for (int k = 0; k < 16; k++) {
            double a = Math.PI * 2 * (k + 0.5) / 16;
            int x = cx + (int) Math.round(67 * Math.cos(a));
            int y = cy + (int) Math.round(26.5 * Math.sin(a));
            g.fill(x, y - 1, x + 1, y + 2, STONE_DARK);
            g.fill(x + 1, y + (k % 3 == 0 ? -1 : 0), x + 3, y + (k % 3 == 0 ? 0 : 1), STONE_DARK);
        }
        if (memory != null) {
            String[] picture = PensievePictures.of(memory.kind());
            int size = looking ? 3 : 2;
            int left = cx - picture[0].length() * size / 2;
            int top = cy - picture.length * size / 2;
            for (int py = 0; py < picture.length; py++) {
                for (int px = 0; px < picture[py].length(); px++) {
                    if (picture[py].charAt(px) == '#') {
                        g.fill(left + px * size, top + py * size, left + (px + 1) * size, top + (py + 1) * size, PICTURE);
                    }
                }
            }
        }
    }

    private static void ellipse(GuiGraphics g, int cx, int cy, int rx, int ry, int colour) {
        for (int dy = -ry; dy <= ry; dy++) {
            int half = (int) Math.round(rx * Math.sqrt(1.0 - (double) (dy * dy) / (ry * ry)));
            g.fill(cx - half, cy + dy, cx + half, cy + dy + 1, colour);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
