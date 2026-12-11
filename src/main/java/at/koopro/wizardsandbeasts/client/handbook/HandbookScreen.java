package at.koopro.wizardsandbeasts.client.handbook;

import at.koopro.wizardsandbeasts.client.gui.util.GuiScaleHelper;
import at.koopro.wizardsandbeasts.client.handbook.HandbookArt.ArrowState;
import at.koopro.wizardsandbeasts.client.handbook.HandbookArt.NodeState;
import at.koopro.wizardsandbeasts.handbook.HandbookBook;
import at.koopro.wizardsandbeasts.handbook.HandbookCategory;
import at.koopro.wizardsandbeasts.handbook.HandbookEntry;
import at.koopro.wizardsandbeasts.handbook.HandbookPage;
import at.koopro.wizardsandbeasts.handbook.HandbookRecipes;
import at.koopro.wizardsandbeasts.handbook.PlayerHandbookData;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The Ministry Handbook: a bound register in nine Parts, read as a book.
 *
 * <p>Four views share the one book. The <b>contents</b> (a search field, what is new since the reader last looked,
 * their ribbons, and the Parts); a <b>Part</b> as a list of its entries, opened with an illuminated initial; the same
 * Part as a <b>map</b> of entries joined by ink (after Thaumcraft's research table and Modonomicon); and an
 * <b>entry</b> laid out over as many spreads as its text needs. A register tab per Part stands out of the right edge
 * of the book (after Patchouli and Modonomicon), and the first tab returns to the contents.
 *
 * <p>Entries an advancement has not yet opened stay in the book, blacked out with a stamp and a line saying how to
 * open them. Everything the reader sees comes from the synced book ({@link HandbookBook#client()}) and their synced
 * progress ({@link HandbookClient}); the screen never touches server state.
 *
 * <p>The book is drawn in design space and scaled to fit the window; hit areas stay in design space, and the
 * mouse is mapped into it.
 */
@NullMarked
public final class HandbookScreen extends Screen {

    // ── geometry, design space ──
    private static final int BOOK_W = HandbookArt.BOOK_W;
    private static final int BOOK_H = HandbookArt.BOOK_H;
    private static final int FRAME_W = BOOK_W + 26;
    private static final int FRAME_H = BOOK_H + 16;
    /** Inset of the writing from the page's edge. */
    private static final int LEFT_X = 18;
    private static final int RIGHT_X = 192;
    private static final int TEXT_W = 150;
    private static final int TOP_Y = 18;
    /** Lowest a line may start: the footer (arrows, page numbers) lies below it. */
    private static final int BOTTOM_Y = 196;
    private static final int FOOT_Y = 202;
    private static final int LINE_H = HandbookLeaves.LINE_H;
    private static final int ROW_H = 19;
    private static final int ROWS_PER_PAGE = 9;
    private static final int TAB_H = 20;

    private enum View { CONTENTS, PART, MAP, ENTRY }

    /** Whether the reader last looked at a Part as a map; the next Part opens the same way. */
    private static boolean preferMap;

    private GuiScaleHelper.Layout layout = GuiScaleHelper.Layout.fit(1, 1, FRAME_W, FRAME_H);
    private int bx;
    private int by;
    private View view = View.CONTENTS;
    private @Nullable Identifier partId;
    private int partSpread;
    private @Nullable Identifier entryId;
    private HandbookLeaves.@Nullable Laid laid;
    private int spread;

    private String query = "";
    private boolean searching;
    private List<HandbookEntry> results = List.of();
    private final Map<Identifier, String> pageText = new HashMap<>();

    /** Screen-space mouse, for tooltips, which are drawn unscaled. */
    private int screenMouseX;
    private int screenMouseY;
    private final List<Hot> hots = new ArrayList<>();
    private List<Component> tooltip = List.of();

    private @Nullable ConstructionGuide guide;
    private @Nullable Identifier guideEntry;
    private int guidePage = -1;
    private boolean draggingGuide;
    private int @Nullable [] previewRect;

    /** A clickable area, found again each frame. */
    private record Hot(int x0, int y0, int x1, int y1, Runnable click) {
        boolean contains(int x, int y) {
            return x >= x0 && x < x1 && y >= y0 && y < y1;
        }
    }

    public HandbookScreen() {
        super(Component.translatable("gui.wizards_and_beasts.handbook.title"));
    }

    /** Opened at an entry's page, and a build guide's layer on it (screenshot captures). */
    public static HandbookScreen openAt(Identifier entry, int page, int layer) {
        HandbookScreen screen = new HandbookScreen();
        screen.pendingEntry = entry;
        screen.pendingPage = page;
        screen.pendingLayer = layer;
        return screen;
    }

    /** Opened at a Part, as its list or its map (screenshot captures). */
    public static HandbookScreen openPart(Identifier part, boolean map) {
        HandbookScreen screen = new HandbookScreen();
        screen.partId = part;
        screen.view = map ? View.MAP : View.PART;
        return screen;
    }

    private @Nullable Identifier pendingEntry;
    private int pendingPage;
    private int pendingLayer;

    @Override
    protected void init() {
        layout = GuiScaleHelper.Layout.fit(width, height, FRAME_W, FRAME_H);
        bx = layout.panelX();
        by = layout.panelY();
        laid = null; // widths are fixed, but the font may have changed with the window
        if (pendingEntry != null) {
            Identifier id = pendingEntry;
            pendingEntry = null;
            book().entry(id).ifPresent(entry -> {
                openEntry(entry);
                HandbookLeaves.Laid l = laid();
                if (l != null) {
                    spread = l.spreadOfPage(pendingPage);
                    if (entry.pages().get(Math.min(pendingPage, entry.pages().size() - 1)) instanceof HandbookPage.Construction build) {
                        guideFor(entry, build, pendingPage).move(pendingLayer);
                    }
                }
            });
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static HandbookBook book() {
        return HandbookBook.client();
    }

    private static PlayerHandbookData progress() {
        return HandbookClient.progress();
    }

    // ══ rendering ═══════════════════════════════════════════════════════════

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderMenuBackground(g);
        hots.clear();
        tooltip = List.of();
        previewRect = null;
        screenMouseX = mouseX;
        screenMouseY = mouseY;
        layout.applyScale(g);
        int mx = (int) Math.round(layout.unmapX(mouseX));
        int my = (int) Math.round(layout.unmapY(mouseY));

        drawTabs(g, mx, my);
        HandbookArt.ribbon(g, bx + 194, by + BOOK_H - 10);
        HandbookArt.book(g, bx, by);
        switch (view) {
            case CONTENTS -> renderContents(g, mx, my);
            case PART -> renderPart(g, mx, my);
            case MAP -> renderMap(g, mx, my);
            case ENTRY -> renderEntry(g, mx, my);
        }
        g.pose().popMatrix();
        super.render(g, mouseX, mouseY, partialTick);
        if (!tooltip.isEmpty()) {
            List<FormattedCharSequence> lines = new ArrayList<>();
            for (Component line : tooltip) {
                lines.addAll(font.split(line, 180));
            }
            g.setTooltipForNextFrame(lines, mouseX, mouseY);
        }
    }

    private boolean over(int x0, int y0, int x1, int y1, int mx, int my) {
        return mx >= x0 && mx < x1 && my >= y0 && my < y1;
    }

    private void hot(int x0, int y0, int x1, int y1, Runnable click) {
        hots.add(new Hot(x0, y0, x1, y1, click));
    }

    // ── tabs ──

    /** One tab for the contents, then one per Part, down the right edge; the open one stands further out. */
    private void drawTabs(GuiGraphics g, int mx, int my) {
        int x = bx + BOOK_W - 4;
        int y = by + 12;
        Identifier active = view == View.CONTENTS ? null : currentPartId();
        // the contents tab, in the cover's own purple
        y = tab(g, x, y, 0x5C3E66, new ItemStack(item(Identifier.fromNamespaceAndPath("wizards_and_beasts", "ministry_handbook"))),
                view == View.CONTENTS, Component.translatable("gui.wizards_and_beasts.handbook.contents"), mx, my, this::showContents);
        for (HandbookCategory part : book().categories()) {
            Component name = Component.translatable("gui.wizards_and_beasts.handbook.part", part.numeral()).copy()
                    .append(" · ").append(Component.translatable(part.title()));
            y = tab(g, x, y, part.tabColour(), new ItemStack(item(part.icon())), part.id().equals(active), name, mx, my,
                    () -> showPart(part.id()));
        }
    }

    private int tab(GuiGraphics g, int x, int y, int colour, ItemStack icon, boolean open, Component name,
                    int mx, int my, Runnable click) {
        boolean hover = over(x, y, x + 24, y + TAB_H - 2, mx, my);
        int w = open ? 25 : hover ? 23 : 21;
        HandbookArt.tab(g, x, y, w, TAB_H - 2, colour);
        g.renderItem(icon, x + w - 19, y + 1);
        hot(x + 4, y, x + w, y + TAB_H - 2, click);
        if (hover) {
            tooltip = List.of(name);
        }
        return y + TAB_H;
    }

    private @Nullable Identifier currentPartId() {
        if (view == View.ENTRY && entryId != null) {
            return book().entry(entryId).map(HandbookEntry::category).orElse(null);
        }
        return partId;
    }

    // ── contents ──

    private void renderContents(GuiGraphics g, int mx, int my) {
        int x0 = bx + LEFT_X;
        int cx = x0 + TEXT_W / 2;
        int y = by + 16;
        HandbookArt.emblem(g, cx - 12, y, 24);
        y += 28;
        HandbookArt.centred(g, font, Component.translatable("gui.wizards_and_beasts.handbook.masthead"), cx, y, HandbookArt.TITLE);
        y += 11;
        for (FormattedCharSequence line : font.split(Component.translatable("gui.wizards_and_beasts.handbook.subtitle"), TEXT_W)) {
            HandbookArt.text(g, font, line, cx - font.width(line) / 2, y, HandbookArt.INK_THIN);
            y += LINE_H;
        }
        y += 3;
        HandbookArt.rule(g, x0 + 10, x0 + TEXT_W - 10, y);
        y += 7;
        y = searchField(g, x0, y, mx, my) + 8;

        PlayerHandbookData data = progress();
        List<HandbookEntry> fresh = new ArrayList<>();
        HandbookEntry firstUnread = null;
        for (HandbookEntry entry : book().entries()) {
            if (!data.canRead(entry) || data.hasRead(entry.id())) {
                continue;
            }
            if (!entry.isOpen()) {
                fresh.add(entry);
            } else if (firstUnread == null) {
                firstUnread = entry;
            }
        }
        if (!fresh.isEmpty()) {
            y = listHeading(g, x0, y, "gui.wizards_and_beasts.handbook.new");
            for (HandbookEntry entry : fresh.subList(0, Math.min(3, fresh.size()))) {
                y = shortcut(g, x0, y, entry, true, mx, my);
            }
        } else if (firstUnread != null) {
            y = listHeading(g, x0, y, "gui.wizards_and_beasts.handbook.begin");
            y = shortcut(g, x0, y, firstUnread, false, mx, my);
        }
        if (!data.bookmarks().isEmpty() && y < by + BOTTOM_Y - 24) {
            y += 3;
            y = listHeading(g, x0, y, "gui.wizards_and_beasts.handbook.ribbons");
            for (Identifier id : data.bookmarks()) {
                if (y > by + BOTTOM_Y - 12) {
                    break;
                }
                Optional<HandbookEntry> entry = book().entry(id);
                if (entry.isPresent()) {
                    HandbookArt.ribbonTab(g, x0 + 1, y);
                    y = shortcut(g, x0 + 8, y, entry.get(), false, mx, my);
                }
            }
        }
        int read = 0;
        for (HandbookEntry entry : book().entries()) {
            if (data.hasRead(entry.id())) {
                read++;
            }
        }
        Component tally = Component.translatable("gui.wizards_and_beasts.handbook.read_of", read, book().entries().size());
        HandbookArt.centred(g, font, tally, cx, by + FOOT_Y - 2, HandbookArt.INK_THIN);

        if (searching && !query.isBlank()) {
            renderResults(g, mx, my);
        } else {
            renderPartList(g, mx, my);
        }
    }

    private int listHeading(GuiGraphics g, int x0, int y, String key) {
        HandbookArt.text(g, font, Component.translatable(key), x0, y, HandbookArt.TITLE);
        return y + 12;
    }

    /** A line on the contents page that opens an entry: its icon, its title, and a memo aeroplane if it is new. */
    private int shortcut(GuiGraphics g, int x0, int y, HandbookEntry entry, boolean isNew, int mx, int my) {
        int x1 = bx + LEFT_X + TEXT_W;
        boolean hover = over(x0, y - 4, x1, y + 12, mx, my);
        if (hover) {
            g.fill(x0 - 2, y - 4, x1 + 2, y + 12, HandbookArt.HOVER);
        }
        int tx = x0;
        if (isNew) {
            HandbookArt.plane(g, x0, y + 1);
            tx += 10;
        }
        g.renderItem(new ItemStack(item(entry.icon())), tx, y - 4);
        String title = fit(Component.translatable(entry.title()).getString(), x1 - tx - 19);
        HandbookArt.text(g, font, Component.literal(title), tx + 19, y, HandbookArt.INK);
        hot(x0 - 2, y - 4, x1 + 2, y + 12, () -> openEntry(entry));
        return y + 16;
    }

    private int searchField(GuiGraphics g, int x0, int y, int mx, int my) {
        int x1 = x0 + TEXT_W;
        boolean hover = over(x0, y, x1, y + 13, mx, my);
        g.fill(x0, y, x1, y + 13, HandbookArt.PAPER_DARK);
        g.fill(x0 + 1, y + 1, x1 - 1, y + 12, searching || hover ? 0xFFFBF5E4 : 0xFFF7EFD8);
        HandbookArt.magnifier(g, x0 + 3, y + 3);
        if (query.isEmpty() && !searching) {
            HandbookArt.text(g, font, Component.translatable("gui.wizards_and_beasts.handbook.search"), x0 + 14, y + 3, HandbookArt.INK_THIN);
        } else {
            String shown = query;
            while (font.width(shown) > x1 - x0 - 22 && !shown.isEmpty()) {
                shown = shown.substring(1);
            }
            HandbookArt.text(g, font, Component.literal(shown), x0 + 14, y + 3, HandbookArt.INK);
            if (searching && (Util.getMillis() / 500) % 2 == 0) {
                int cx = x0 + 14 + font.width(shown) + 1;
                g.fill(cx, y + 2, cx + 1, y + 11, HandbookArt.INK);
            }
        }
        hot(x0, y, x1, y + 13, () -> searching = true);
        return y + 13;
    }

    /** Right page of the contents: the Parts, each with how much of it is read. */
    private void renderPartList(GuiGraphics g, int mx, int my) {
        int x0 = bx + RIGHT_X;
        int x1 = x0 + TEXT_W;
        int y = by + 16;
        HandbookArt.centred(g, font, Component.translatable("gui.wizards_and_beasts.handbook.contents"), x0 + TEXT_W / 2, y, HandbookArt.TITLE);
        HandbookArt.rule(g, x0 + 14, x1 - 14, y + 11);
        y += 22;
        PlayerHandbookData data = progress();
        int numeralW = 0;
        for (HandbookCategory part : book().categories()) {
            numeralW = Math.max(numeralW, font.width(part.numeral() + "."));
        }
        for (HandbookCategory part : book().categories()) {
            List<HandbookEntry> entries = book().entriesIn(part.id());
            int read = 0;
            for (HandbookEntry entry : entries) {
                if (data.hasRead(entry.id())) {
                    read++;
                }
            }
            boolean hover = over(x0 - 2, y - 4, x1 + 2, y + 13, mx, my);
            if (hover) {
                g.fill(x0 - 2, y - 4, x1 + 2, y + 13, HandbookArt.HOVER);
            }
            g.renderItem(new ItemStack(item(part.icon())), x0, y - 4);
            HandbookArt.text(g, font, Component.literal(part.numeral() + "."), x0 + 19, y, HandbookArt.INK_THIN);
            int tx = x0 + 22 + numeralW;
            String count = read + "/" + entries.size();
            String title = fit(Component.translatable(part.title()).getString(), x1 - tx - font.width(count) - 6);
            HandbookArt.text(g, font, Component.literal(title), tx, y, HandbookArt.INK);
            if (!entries.isEmpty() && read == entries.size()) {
                HandbookArt.smallSeal(g, x1 - 6, y + 1);
            } else {
                HandbookArt.text(g, font, Component.literal(count), x1 - font.width(count), y, HandbookArt.INK_THIN);
            }
            Identifier id = part.id();
            hot(x0 - 2, y - 4, x1 + 2, y + 13, () -> showPart(id));
            y += ROW_H;
        }
    }

    /** {@code text} cut to {@code width} at a word or letter, with an ellipsis, so a long title never runs into a count. */
    private String fit(String text, int width) {
        if (font.width(text) <= width) {
            return text;
        }
        String cut = font.plainSubstrByWidth(text, width - font.width("\u2026"));
        int space = cut.lastIndexOf(' ');
        if (space > cut.length() / 2) {
            cut = cut.substring(0, space);
        }
        return cut.stripTrailing().replaceAll("[&,·-]$", "").stripTrailing() + "\u2026";
    }

    private void renderResults(GuiGraphics g, int mx, int my) {
        int x0 = bx + RIGHT_X;
        int x1 = x0 + TEXT_W;
        int y = by + 16;
        HandbookArt.centred(g, font, Component.translatable("gui.wizards_and_beasts.handbook.search.results"), x0 + TEXT_W / 2, y, HandbookArt.TITLE);
        HandbookArt.rule(g, x0 + 14, x1 - 14, y + 11);
        y += 22;
        if (results.isEmpty()) {
            for (FormattedCharSequence line : font.split(Component.translatable("gui.wizards_and_beasts.handbook.search.none"), TEXT_W)) {
                HandbookArt.text(g, font, line, x0, y, HandbookArt.INK_THIN);
                y += LINE_H;
            }
            return;
        }
        for (HandbookEntry entry : results) {
            if (y > by + BOTTOM_Y - 8) {
                break;
            }
            String numeral = book().category(entry.category()).map(HandbookCategory::numeral).orElse("");
            boolean hover = over(x0 - 2, y - 4, x1 + 2, y + 13, mx, my);
            if (hover) {
                g.fill(x0 - 2, y - 4, x1 + 2, y + 13, HandbookArt.HOVER);
            }
            g.renderItem(new ItemStack(item(entry.icon())), x0, y - 4);
            String title = fit(Component.translatable(entry.title()).getString(), TEXT_W - 22 - font.width(numeral) - 4);
            HandbookArt.text(g, font, Component.literal(title), x0 + 19, y, HandbookArt.INK);
            HandbookArt.text(g, font, Component.literal(numeral), x1 - font.width(numeral), y, HandbookArt.INK_THIN);
            hot(x0 - 2, y - 4, x1 + 2, y + 13, () -> openEntry(entry));
            y += ROW_H;
        }
    }

    // ── a Part as a list ──

    private void renderPart(GuiGraphics g, int mx, int my) {
        HandbookCategory part = part();
        if (part == null) {
            showContents();
            return;
        }
        List<HandbookEntry> entries = book().entriesIn(part.id());
        int lx = bx + LEFT_X;
        int rx = bx + RIGHT_X;
        // first spread: the Part's opening on the left, the first rows on the right; then rows on both sides
        int perFirst = ROWS_PER_PAGE;
        int spreads = 1 + Math.max(0, (entries.size() - perFirst + ROWS_PER_PAGE * 2 - 1) / (ROWS_PER_PAGE * 2));
        partSpread = Math.max(0, Math.min(partSpread, spreads - 1));
        if (partSpread == 0) {
            partOpening(g, part, entries, lx, mx, my);
            rows(g, entries, 0, perFirst, rx, mx, my);
        } else {
            int start = perFirst + (partSpread - 1) * ROWS_PER_PAGE * 2;
            rows(g, entries, start, ROWS_PER_PAGE, lx, mx, my);
            rows(g, entries, start + ROWS_PER_PAGE, ROWS_PER_PAGE, rx, mx, my);
        }
        footerArrows(g, mx, my, partSpread > 0, partSpread < spreads - 1,
                () -> partSpread--, () -> partSpread++);
    }

    /** Where the Part's opening text ended this frame, so the shortcuts beneath it start below. */
    private int partOpeningEnd;

    /** The first unread entry of the Part, then its ribboned entries, as far as {@code bottom} allows. */
    private void partShortcuts(GuiGraphics g, HandbookCategory part, List<HandbookEntry> entries, int x0, int y, int bottom,
                               int mx, int my) {
        PlayerHandbookData data = progress();
        HandbookEntry next = null;
        for (HandbookEntry entry : entries) {
            if (data.canRead(entry) && !data.hasRead(entry.id())) {
                next = entry;
                break;
            }
        }
        if (next != null && y + 26 <= bottom) {
            y = listHeading(g, x0, y, "gui.wizards_and_beasts.handbook.next");
            y = shortcut(g, x0, y, next, false, mx, my);
        }
        boolean headed = false;
        for (Identifier id : data.bookmarks()) {
            Optional<HandbookEntry> entry = book().entry(id).filter(e -> e.category().equals(part.id()));
            if (entry.isEmpty()) {
                continue;
            }
            if (!headed) {
                if (y + 29 > bottom) {
                    return;
                }
                y = listHeading(g, x0, y + 3, "gui.wizards_and_beasts.handbook.ribbons");
                headed = true;
            } else if (y + 16 > bottom) {
                return;
            }
            HandbookArt.ribbonTab(g, x0 + 1, y);
            y = shortcut(g, x0 + 8, y, entry.get(), false, mx, my);
        }
    }

    private void partOpening(GuiGraphics g, HandbookCategory part, List<HandbookEntry> entries, int x0, int mx, int my) {
        int cx = x0 + TEXT_W / 2;
        int y = by + 16;
        HandbookArt.centred(g, font, Component.translatable("gui.wizards_and_beasts.handbook.part", part.numeral()), cx, y, HandbookArt.INK_THIN);
        y += 11;
        for (FormattedCharSequence line : font.split(Component.translatable(part.title()), TEXT_W)) {
            HandbookArt.text(g, font, line, cx - font.width(line) / 2, y, HandbookArt.TITLE);
            y += LINE_H;
        }
        HandbookArt.rule(g, x0 + 14, x0 + TEXT_W - 14, y + 1);
        y += 9;
        if (part.intro().isPresent()) {
            String intro = Component.translatable(part.intro().get()).getString();
            if (!intro.isEmpty()) {
                int size = HandbookArt.initial(g, font, intro.substring(0, 1), x0, y);
                String rest = intro.substring(1);
                // the first lines wrap beside the initial, the rest under it
                List<FormattedCharSequence> beside = font.split(Component.literal(rest), TEXT_W - size - 4);
                int besideLines = Math.min(beside.size(), (size + 2) / LINE_H);
                int yy = y + 1;
                String remaining = rest;
                for (int i = 0; i < besideLines; i++) {
                    HandbookArt.text(g, font, beside.get(i), x0 + size + 4, yy, HandbookArt.INK);
                    yy += LINE_H;
                    remaining = dropLine(remaining, beside.get(i));
                }
                yy = Math.max(yy, y + size + 2);
                for (FormattedCharSequence line : font.split(Component.literal(remaining.stripLeading()), TEXT_W)) {
                    if (yy > by + BOTTOM_Y - 30) {
                        break;
                    }
                    HandbookArt.text(g, font, line, x0, yy, HandbookArt.INK);
                    yy += LINE_H;
                }
                y = yy;
            }
        }
        partOpeningEnd = y;
        // under the opening, where to read next in this Part, and any ribbon laid in it
        int fy = by + BOTTOM_Y - 22;
        partShortcuts(g, part, entries, x0, partOpeningEnd + 6, fy - 6, mx, my);
        // the switch between list and map, and how much of the Part is read
        viewSwitch(g, x0, fy, mx, my);
        int read = 0;
        PlayerHandbookData data = progress();
        for (HandbookEntry entry : entries) {
            if (data.hasRead(entry.id())) {
                read++;
            }
        }
        Component tally = read == entries.size() && !entries.isEmpty()
                ? Component.translatable("gui.wizards_and_beasts.handbook.all_read")
                : Component.translatable("gui.wizards_and_beasts.handbook.read_of", read, entries.size());
        HandbookArt.text(g, font, tally, x0, fy + 12, HandbookArt.INK_THIN);
        int pips = Math.min(entries.size(), 18);
        for (int i = 0; i < pips; i++) {
            int filled = Math.round(read * pips / (float) Math.max(1, entries.size()));
            g.fill(x0 + i * 8, fy + 22, x0 + i * 8 + 6, fy + 25, i < filled ? HandbookArt.GILT : HandbookArt.PAPER_DARK);
        }
    }

    /** What is left of {@code text} after the words {@code line} took. */
    private static String dropLine(String text, FormattedCharSequence line) {
        StringBuilder sb = new StringBuilder();
        line.accept((index, style, cp) -> {
            sb.appendCodePoint(cp);
            return true;
        });
        String taken = sb.toString();
        int at = text.indexOf(taken);
        return at < 0 ? text : text.substring(at + taken.length());
    }

    private void viewSwitch(GuiGraphics g, int x, int y, int mx, int my) {
        boolean listHot = over(x, y, x + 13, y + 10, mx, my);
        boolean mapHot = over(x + 15, y, x + 28, y + 10, mx, my);
        HandbookArt.viewIcon(g, x + 1, y, false, view == View.PART || listHot);
        HandbookArt.viewIcon(g, x + 16, y, true, view == View.MAP || mapHot);
        if (view == View.PART) {
            g.fill(x + 1, y + 10, x + 12, y + 11, HandbookArt.TITLE);
        } else {
            g.fill(x + 16, y + 10, x + 27, y + 11, HandbookArt.TITLE);
        }
        hot(x, y, x + 13, y + 11, () -> setPartView(false));
        hot(x + 15, y, x + 28, y + 11, () -> setPartView(true));
        if (listHot) {
            tooltip = List.of(Component.translatable("gui.wizards_and_beasts.handbook.view.list"));
        } else if (mapHot) {
            tooltip = List.of(Component.translatable("gui.wizards_and_beasts.handbook.view.map"));
        }
    }

    private void rows(GuiGraphics g, List<HandbookEntry> entries, int start, int count, int x0, int mx, int my) {
        int x1 = x0 + TEXT_W;
        int y = by + 20;
        PlayerHandbookData data = progress();
        int stampY = -1;
        for (int i = start; i < Math.min(entries.size(), start + count); i++) {
            HandbookEntry entry = entries.get(i);
            boolean readable = data.canRead(entry);
            boolean hover = over(x0 - 2, y - 4, x1 + 2, y + 13, mx, my);
            if (hover && readable) {
                g.fill(x0 - 2, y - 4, x1 + 2, y + 13, HandbookArt.HOVER);
            }
            if (readable) {
                g.renderItem(new ItemStack(item(entry.icon())), x0, y - 4);
                boolean unread = !data.hasRead(entry.id());
                int room = TEXT_W - 19 - (unread && !entry.isOpen() ? 12 : 0);
                String title = fit(Component.translatable(entry.title()).getString(), room);
                HandbookArt.text(g, font, Component.literal(title), x0 + 19, y, unread ? HandbookArt.TITLE : HandbookArt.INK);
                if (unread && !entry.isOpen()) {
                    HandbookArt.plane(g, x1 - 8, y + 1);
                }
                hot(x0 - 2, y - 4, x1 + 2, y + 13, () -> openEntry(entry));
            } else {
                g.renderItem(new ItemStack(item(Identifier.fromNamespaceAndPath("wizards_and_beasts", "ministry_license_scroll"))), x0, y - 4);
                int w = Math.min(TEXT_W - 22, font.width(Component.translatable(entry.title())));
                HandbookArt.redaction(g, x0 + 19, y, Math.max(40, w));
                if (stampY < 0) {
                    stampY = y;
                }
                if (hover) {
                    tooltip = List.of(Component.translatable("gui.wizards_and_beasts.handbook.restricted"),
                            Component.translatable(entry.hint().orElse("gui.wizards_and_beasts.handbook.restricted")));
                }
            }
            y += ROW_H;
        }
        if (stampY >= 0) {
            HandbookArt.stamp(g, font, Component.translatable("gui.wizards_and_beasts.handbook.restricted"), x0 + 46, stampY - 3);
        }
    }

    // ── a Part as a map ──

    private void renderMap(GuiGraphics g, int mx, int my) {
        HandbookCategory part = part();
        if (part == null) {
            showContents();
            return;
        }
        int x0 = bx + 10;
        int y0 = by + 10;
        HandbookArt.chart(g, x0, y0);
        Component title = Component.translatable("gui.wizards_and_beasts.handbook.part", part.numeral()).copy()
                .append(" · ").append(Component.translatable(part.title()));
        HandbookArt.text(g, font, title, x0 + 12, y0 + 9, HandbookArt.TITLE);
        viewSwitch(g, x0 + HandbookArt.MAP_W - 42, y0 + 8, mx, my);

        List<HandbookEntry> entries = book().entriesIn(part.id());
        Map<Identifier, int[]> at = HandbookMapLayout.place(entries);
        PlayerHandbookData data = progress();
        int half = HandbookMapLayout.NODE / 2;
        // the ink first, so the nodes sit on top of it
        for (HandbookEntry entry : entries) {
            int[] to = at.get(entry.id());
            for (Identifier parent : entry.after()) {
                int[] from = at.get(parent);
                if (from == null || to == null) {
                    continue;
                }
                boolean open = data.canRead(entry);
                inkLine(g, x0 + from[0] + half, y0 + from[1] + half, x0 + to[0] + half, y0 + to[1] + half,
                        open ? HandbookArt.INK_THIN : HandbookArt.PAPER_DEEP, !open);
            }
        }
        for (HandbookEntry entry : entries) {
            int[] p = at.get(entry.id());
            int nx = x0 + p[0];
            int ny = y0 + p[1];
            boolean readable = data.canRead(entry);
            boolean hover = over(nx, ny, nx + HandbookMapLayout.NODE, ny + HandbookMapLayout.NODE, mx, my);
            if (readable) {
                HandbookArt.node(g, nx, ny, data.hasRead(entry.id()) ? NodeState.READ : NodeState.OPEN);
                g.renderItem(new ItemStack(item(entry.icon())), nx + 3, ny + 3);
                if (!data.hasRead(entry.id()) && !entry.isOpen()) {
                    HandbookArt.plane(g, nx + 16, ny - 3);
                }
                hot(nx, ny, nx + HandbookMapLayout.NODE, ny + HandbookMapLayout.NODE, () -> openEntry(entry));
                if (hover) {
                    tooltip = List.of(Component.translatable(entry.title()));
                }
            } else if (anyParentReadable(entry, data)) {
                // in sight but not yet filed: faded under the paper
                HandbookArt.node(g, nx, ny, NodeState.LOCKED);
                g.renderItem(new ItemStack(item(entry.icon())), nx + 3, ny + 3);
                g.fill(nx + 1, ny + 1, nx + HandbookMapLayout.NODE - 1, ny + HandbookMapLayout.NODE - 1, 0xB0E3D4AE);
                if (hover) {
                    tooltip = List.of(Component.translatable("gui.wizards_and_beasts.handbook.restricted"),
                            Component.translatable(entry.hint().orElse("gui.wizards_and_beasts.handbook.restricted")));
                }
            } else {
                // further off than that: only a seal says something is filed here
                HandbookArt.seal(g, nx + 6, ny + 6);
                if (hover) {
                    tooltip = List.of(Component.translatable("gui.wizards_and_beasts.handbook.restricted"));
                }
            }
        }
        HandbookArt.text(g, font, Component.translatable("gui.wizards_and_beasts.handbook.map.hint"), x0 + 12,
                y0 + HandbookArt.MAP_H - 15, HandbookArt.INK_THIN);
    }

    private boolean anyParentReadable(HandbookEntry entry, PlayerHandbookData data) {
        if (entry.after().isEmpty()) {
            return true;
        }
        for (Identifier parent : entry.after()) {
            Optional<HandbookEntry> p = book().entry(parent);
            if (p.isPresent() && data.canRead(p.get())) {
                return true;
            }
        }
        return false;
    }

    /** A hand-ruled line between two nodes, stopping short of both frames; dashed to an entry not yet filed. */
    private void inkLine(GuiGraphics g, int ax, int ay, int bx2, int by2, int colour, boolean dashed) {
        int dx = bx2 - ax;
        int dy = by2 - ay;
        int steps = Math.max(Math.abs(dx), Math.abs(dy));
        int clear = HandbookMapLayout.NODE / 2 + 1;
        for (int i = 0; i <= steps; i++) {
            int px = ax + Math.round(dx * i / (float) steps);
            int py = ay + Math.round(dy * i / (float) steps);
            boolean inA = Math.abs(px - ax) < clear && Math.abs(py - ay) < clear;
            boolean inB = Math.abs(px - bx2) < clear && Math.abs(py - by2) < clear;
            if (inA || inB || (dashed && (i / 3) % 2 == 1)) {
                continue;
            }
            g.fill(px, py, px + 1, py + 1, colour);
        }
    }

    // ── an entry ──

    private void renderEntry(GuiGraphics g, int mx, int my) {
        HandbookEntry entry = entryId == null ? null : book().entry(entryId).orElse(null);
        HandbookLeaves.Laid l = laid();
        if (entry == null || l == null || !progress().canRead(entry)) {
            showContents();
            return;
        }
        spread = Math.max(0, Math.min(spread, l.spreads() - 1));
        int lx = bx + LEFT_X;
        int rx = bx + RIGHT_X;
        int top = by + TOP_Y;
        if (spread == 0) {
            int y = by + 16;
            for (FormattedCharSequence line : font.split(Component.translatable(entry.title()), TEXT_W)) {
                HandbookArt.text(g, font, line, lx + TEXT_W / 2 - font.width(line) / 2, y, HandbookArt.TITLE);
                y += LINE_H;
            }
            HandbookArt.rule(g, lx + 14, lx + TEXT_W - 14, y + 1);
            top = y + 8;
        }
        leaf(g, entry, l.leaf(spread * 2), lx, top, mx, my, true);
        leaf(g, entry, l.leaf(spread * 2 + 1), rx, by + TOP_Y, mx, my, false);
        ribbonToggle(g, entry, mx, my);

        // page numbers, counted within the entry
        HandbookArt.centred(g, font, Component.literal(String.valueOf(spread * 2 + 1)), lx + TEXT_W / 2, by + FOOT_Y, HandbookArt.INK_THIN);
        if (spread * 2 + 1 < l.leaves().size()) {
            HandbookArt.centred(g, font, Component.literal(String.valueOf(spread * 2 + 2)), rx + TEXT_W / 2, by + FOOT_Y, HandbookArt.INK_THIN);
        }
        Optional<HandbookEntry> next = nextEntry(entry);
        boolean last = spread >= l.spreads() - 1;
        footerArrows(g, mx, my, true, !last || next.isPresent(),
                () -> {
                    if (spread > 0) {
                        spread--;
                    } else {
                        back();
                    }
                },
                () -> {
                    if (spread < l.spreads() - 1) {
                        spread++;
                    } else {
                        next.ifPresent(this::openEntry);
                    }
                });
        if (spread == 0 && over(bx + LEFT_X - 2, by + FOOT_Y - 2, bx + LEFT_X + 12, by + FOOT_Y + 9, mx, my)) {
            book().category(entry.category()).ifPresent(part ->
                    tooltip = List.of(Component.translatable("gui.wizards_and_beasts.handbook.back_to_part", part.numeral())));
        }
    }

    /** The next entry in the Part the reader may read, for turning on past an entry's last page. */
    private Optional<HandbookEntry> nextEntry(HandbookEntry entry) {
        List<HandbookEntry> entries = book().entriesIn(entry.category());
        for (int i = entries.indexOf(entry) + 1; i < entries.size(); i++) {
            if (progress().canRead(entries.get(i))) {
                return Optional.of(entries.get(i));
            }
        }
        return Optional.empty();
    }

    private void ribbonToggle(GuiGraphics g, HandbookEntry entry, int mx, int my) {
        int x = bx + RIGHT_X + TEXT_W - 4;
        int y = by + 7;
        boolean laidIn = progress().isBookmarked(entry.id());
        boolean hover = over(x - 2, y, x + 7, y + 13, mx, my);
        if (laidIn || hover) {
            HandbookArt.ribbonTab(g, x, y);
        } else {
            // where a ribbon would go: an empty ribbon drawn in thin ink, swallow-tailed like the real one
            int c = HandbookArt.INK_THIN;
            int t = y + 4;
            g.fill(x, t, x + 5, t + 1, c);
            g.fill(x, t + 1, x + 1, t + 8, c);
            g.fill(x + 4, t + 1, x + 5, t + 8, c);
            g.fill(x + 1, t + 7, x + 2, t + 8, c);
            g.fill(x + 3, t + 7, x + 4, t + 8, c);
            g.fill(x + 2, t + 6, x + 3, t + 7, c);
        }
        hot(x - 2, y, x + 7, y + 13, () -> HandbookClient.toggleRibbon(entry));
        if (hover) {
            tooltip = List.of(Component.translatable(laidIn ? "gui.wizards_and_beasts.handbook.ribbon.lift"
                    : "gui.wizards_and_beasts.handbook.ribbon.lay"));
        }
    }

    private void leaf(GuiGraphics g, HandbookEntry entry, HandbookLeaves.Leaf leaf, int x0, int y0, int mx, int my, boolean left) {
        switch (leaf) {
            case HandbookLeaves.Words words -> {
                int y = y0;
                if (words.heading() != null) {
                    HandbookArt.text(g, font, words.heading(), x0, y, HandbookArt.TITLE);
                    y += LINE_H;
                }
                for (FormattedCharSequence line : words.lines()) {
                    HandbookArt.text(g, font, line, x0, y, HandbookArt.INK);
                    y += LINE_H;
                }
                margin(g, words.margin(), x0, words.lines().isEmpty() ? y : y + 4);
            }
            case HandbookLeaves.Spotlight spot -> {
                int cx = x0 + TEXT_W / 2;
                int fx = cx - 17;
                int y = y0;
                g.fill(fx, y, fx + 34, y + 34, HandbookArt.PAPER_DEEP);
                g.fill(fx + 1, y + 1, fx + 33, y + 33, HandbookArt.PAPER_SHADE);
                g.fill(fx + 2, y + 2, fx + 32, y + 32, 0xFFF4EAD0);
                ItemStack stack = new ItemStack(item(spot.item()));
                g.pose().pushMatrix();
                g.pose().translate(fx + 1f, y + 1f);
                g.pose().scale(2f, 2f);
                g.renderItem(stack, 0, 0);
                g.pose().popMatrix();
                if (over(fx, y, fx + 34, y + 34, mx, my)) {
                    tooltip = List.of(stack.getHoverName());
                }
                Component caption = spot.caption() != null ? spot.caption() : stack.getHoverName();
                HandbookArt.centred(g, font, caption, cx, y + 38, HandbookArt.INK_THIN);
                y += HandbookLeaves.SPOTLIGHT_H;
                for (FormattedCharSequence line : spot.lines()) {
                    HandbookArt.text(g, font, line, x0, y, HandbookArt.INK);
                    y += LINE_H;
                }
                margin(g, spot.margin(), x0, y + 4);
            }
            case HandbookLeaves.Picture picture -> {
                int size = Math.min(TEXT_W, 96);
                g.blit(RenderPipelines.GUI_TEXTURED, picture.texture(), x0 + (TEXT_W - size) / 2, y0, 0f, 0f, size, size, size, size);
                if (picture.caption() != null) {
                    int y = y0 + size + 4;
                    for (FormattedCharSequence line : font.split(picture.caption(), TEXT_W)) {
                        HandbookArt.text(g, font, line, x0, y, HandbookArt.INK_THIN);
                        y += LINE_H;
                    }
                }
            }
            case HandbookLeaves.Recipe recipe -> recipe(g, recipe.recipe(), x0, y0, mx, my);
            case HandbookLeaves.Link link -> {
                int y = y0;
                for (FormattedCharSequence line : link.lines()) {
                    HandbookArt.text(g, font, line, x0, y, HandbookArt.INK);
                    y += LINE_H;
                }
                linkBanner(g, link.entry(), x0, y + 6, mx, my);
            }
            case HandbookLeaves.Bestiary ref -> {
                int y = y0 + 10;
                boolean hover = over(x0, y, x0 + TEXT_W, y + 18, mx, my);
                g.fill(x0, y, x0 + TEXT_W, y + 18, hover ? HandbookArt.HOVER : 0xFFE9DCB8);
                g.fill(x0, y + 17, x0 + TEXT_W, y + 18, HandbookArt.PAPER_DARK);
                g.renderItem(new ItemStack(item(Identifier.fromNamespaceAndPath("wizards_and_beasts", "bestiary"))), x0 + 2, y + 1);
                HandbookArt.text(g, font, Component.translatable("gui.wizards_and_beasts.handbook.see_bestiary"), x0 + 21, y + 5, HandbookArt.TITLE);
                hot(x0, y, x0 + TEXT_W, y + 18, () -> minecraft.setScreen(
                        at.koopro.wizardsandbeasts.client.bestiary.gui.BestiaryScreen.openAt(ref.creature())));
            }
            case HandbookLeaves.BuildSteps steps -> renderBuildSteps(g, guideFor(entry, steps.build(), steps.page()), steps.build(), x0, y0);
            case HandbookLeaves.BuildModel model -> renderBuildPreview(g, guideFor(entry, model.build(), model.page()),
                    x0, by + TOP_Y, x0 + TEXT_W, by + BOTTOM_Y - 14, mx, my);
            case HandbookLeaves.Blank blank -> {
            }
        }
    }

    /** A note in the margin, in the second hand, set off by a bracket. */
    private void margin(GuiGraphics g, List<FormattedCharSequence> lines, int x0, int y) {
        if (lines.isEmpty()) {
            return;
        }
        HandbookArt.bracket(g, x0, y - 1, y + lines.size() * LINE_H - 1);
        for (FormattedCharSequence line : lines) {
            HandbookArt.text(g, font, line, x0 + 6, y, HandbookArt.HAND);
            y += LINE_H;
        }
    }

    private void linkBanner(GuiGraphics g, Identifier target, int x0, int y, int mx, int my) {
        Optional<HandbookEntry> entry = book().entry(target);
        if (entry.isEmpty()) {
            return;
        }
        boolean readable = progress().canRead(entry.get());
        boolean hover = readable && over(x0, y, x0 + TEXT_W, y + 18, mx, my);
        g.fill(x0, y, x0 + TEXT_W, y + 18, hover ? HandbookArt.HOVER : 0xFFE9DCB8);
        g.fill(x0, y + 17, x0 + TEXT_W, y + 18, HandbookArt.PAPER_DARK);
        g.renderItem(new ItemStack(item(entry.get().icon())), x0 + 2, y + 1);
        if (readable) {
            Component label = Component.translatable("gui.wizards_and_beasts.handbook.see", Component.translatable(entry.get().title()));
            HandbookArt.text(g, font, Component.literal(fit(label.getString(), TEXT_W - 24)), x0 + 21, y + 5, HandbookArt.TITLE);
            hot(x0, y, x0 + TEXT_W, y + 18, () -> openEntry(entry.get()));
        } else {
            HandbookArt.redaction(g, x0 + 21, y + 5, TEXT_W - 30);
        }
    }

    private void recipe(GuiGraphics g, Identifier id, int x0, int y0, int mx, int my) {
        Optional<HandbookRecipes.Sketch> found = HandbookClient.recipe(id);
        if (found.isEmpty()) {
            return;
        }
        HandbookRecipes.Sketch sketch = found.get();
        int gx = x0 + 8;
        int gy = y0 + 10;
        long tick = Util.getMillis() / 1200;
        for (int i = 0; i < 9; i++) {
            int sx = gx + (i % 3) * 20;
            int sy = gy + (i / 3) * 20;
            slot(g, sx, sy);
        }
        for (int i = 0; i < sketch.slots().size(); i++) {
            List<Identifier> choices = sketch.slots().get(i);
            if (choices.isEmpty()) {
                continue;
            }
            int col = i % sketch.width();
            int row = i / sketch.width();
            int sx = gx + col * 20;
            int sy = gy + row * 20;
            ItemStack stack = new ItemStack(item(choices.get((int) (tick % choices.size()))));
            g.renderItem(stack, sx + 1, sy + 1);
            if (over(sx, sy, sx + 18, sy + 18, mx, my)) {
                tooltip = List.of(stack.getHoverName());
            }
        }
        int ax = gx + 64;
        int ay = gy + 26;
        HandbookArt.arrow(g, ax, ay, true, ArrowState.ON);
        int rx = ax + 14;
        int ry = gy + 20;
        slot(g, rx, ry);
        ItemStack result = new ItemStack(item(sketch.result()), sketch.count());
        g.renderItem(result, rx + 1, ry + 1);
        g.renderItemDecorations(font, result, rx + 1, ry + 1);
        if (over(rx, ry, rx + 18, ry + 18, mx, my)) {
            tooltip = List.of(result.getHoverName());
        }
        HandbookArt.text(g, font, result.getHoverName(), x0, gy + 66, HandbookArt.INK_THIN);
    }

    private static void slot(GuiGraphics g, int x, int y) {
        g.fill(x, y, x + 18, y + 18, HandbookArt.PAPER_DEEP);
        g.fill(x + 1, y + 1, x + 18, y + 18, 0xFFF4EAD0);
        g.fill(x + 1, y + 1, x + 17, y + 2, HandbookArt.PAPER_SHADE);
    }

    // ── build guide (construction pages) ──

    /** The guide for this page, kept while the page stays open and started afresh when another one opens. */
    private ConstructionGuide guideFor(HandbookEntry entry, HandbookPage.Construction build, int page) {
        if (guide == null || !entry.id().equals(guideEntry) || guidePage != page || !guide.structure().equals(build.structure())) {
            guide = new ConstructionGuide(build.structure());
            guideEntry = entry.id();
            guidePage = page;
        }
        return guide;
    }

    /** Left of a build spread: the page's own words, then what the current layer takes, an icon per material. */
    private void renderBuildSteps(GuiGraphics g, ConstructionGuide guide, HandbookPage.Construction build, int x0, int y) {
        int bottom = by + BOTTOM_Y;
        if (build.heading().isPresent()) {
            for (FormattedCharSequence line : font.split(Component.translatable(build.heading().get()), TEXT_W)) {
                HandbookArt.text(g, font, line, x0, y, HandbookArt.TITLE);
                y += LINE_H;
            }
            y += 2;
        }
        if (build.body().isPresent()) {
            for (FormattedCharSequence line : font.split(Component.translatable(build.body().get()), TEXT_W)) {
                HandbookArt.text(g, font, line, x0, y, HandbookArt.INK);
                y += LINE_H;
            }
            y += 4;
        }
        if (guide.steps() == 0) {
            for (FormattedCharSequence line : font.split(Component.translatable("gui.wizards_and_beasts.handbook.build.missing",
                    guide.structure().toString()), TEXT_W)) {
                HandbookArt.text(g, font, line, x0, y, HandbookArt.INK_THIN);
                y += LINE_H;
            }
            return;
        }
        // the layer is named once, between its arrows under the model on the facing side
        y += 2;
        for (ConstructionGuide.Material m : guide.materials()) {
            if (y > bottom - 34) {
                break;
            }
            if (!m.icon().isEmpty()) {
                g.renderItem(m.icon(), x0, y - 4);
            } else {
                // a space left open: an empty square in thin ink, so the row lines up with the others
                g.fill(x0 + 3, y - 1, x0 + 13, y, HandbookArt.INK_THIN);
                g.fill(x0 + 3, y + 8, x0 + 13, y + 9, HandbookArt.INK_THIN);
                g.fill(x0 + 3, y, x0 + 4, y + 8, HandbookArt.INK_THIN);
                g.fill(x0 + 12, y, x0 + 13, y + 8, HandbookArt.INK_THIN);
            }
            List<FormattedCharSequence> lines = font.split(
                    Component.translatable("gui.wizards_and_beasts.handbook.build.count", m.count(), m.name()), TEXT_W - 20);
            for (FormattedCharSequence line : lines) {
                HandbookArt.text(g, font, line, x0 + 20, y, HandbookArt.INK);
                y += LINE_H;
            }
            y += Math.max(0, 17 - lines.size() * LINE_H);
        }
        HandbookArt.text(g, font, Component.translatable("gui.wizards_and_beasts.handbook.build.hint"), x0, bottom - 12, HandbookArt.INK_THIN);
    }

    /**
     * Right of a build spread: the build in 3D on a turntable, up to the current layer (picture-in-picture, mapped from
     * the book's design space to the screen because the book is drawn scaled), and the layer arrows under it.
     */
    private void renderBuildPreview(GuiGraphics g, ConstructionGuide guide, int x0, int y0, int x1, int y1, int mx, int my) {
        previewRect = new int[]{x0, y0, x1, y1};
        float scale = layout.scale();
        int px = layout.panelX();
        int py = layout.panelY();
        int sx0 = Math.round(px + (x0 - px) * scale);
        int sy0 = Math.round(py + (y0 - py) * scale);
        int sx1 = Math.round(px + (x1 - px) * scale);
        int sy1 = Math.round(py + (y1 - py) * scale);
        float perBlock = Math.min(x1 - x0, y1 - y0) / (float) Math.max(1, guide.extent()) * 1.2f * scale;
        g.pose().pushMatrix();
        g.pose().identity();
        g.submitPictureInPictureRenderState(new StructurePreviewRenderState(guide.blocks(), guide.drop(), guide.yaw(), 22.0f,
                perBlock, sx0, sy0, sx1, sy1, null));
        g.pose().popMatrix();

        int ay = y1 + 4;
        boolean prevHot = guide.hasPrev() && over(x0, ay, x0 + 12, ay + 9, mx, my);
        boolean nextHot = guide.hasNext() && over(x1 - 12, ay, x1, ay + 9, mx, my);
        HandbookArt.arrow(g, x0, ay, false, !guide.hasPrev() ? ArrowState.OFF : prevHot ? ArrowState.HOT : ArrowState.ON);
        HandbookArt.arrow(g, x1 - 9, ay, true, !guide.hasNext() ? ArrowState.OFF : nextHot ? ArrowState.HOT : ArrowState.ON);
        if (guide.hasPrev()) {
            hot(x0, ay - 1, x0 + 12, ay + 9, () -> guide.move(-1));
        }
        if (guide.hasNext()) {
            hot(x1 - 12, ay - 1, x1, ay + 9, () -> guide.move(1));
        }
        Component at = Component.translatable("gui.wizards_and_beasts.handbook.build.layer_short", guide.step() + 1, guide.steps());
        HandbookArt.centred(g, font, at, (x0 + x1) / 2, ay, HandbookArt.INK_THIN);
    }

    // ── shared ──

    private void footerArrows(GuiGraphics g, int mx, int my, boolean hasPrev, boolean hasNext, Runnable prev, Runnable next) {
        int y = by + FOOT_Y;
        int lx = bx + LEFT_X;
        int rx = bx + RIGHT_X + TEXT_W - 9;
        boolean prevHot = hasPrev && over(lx - 2, y - 2, lx + 12, y + 9, mx, my);
        boolean nextHot = hasNext && over(rx - 3, y - 2, rx + 11, y + 9, mx, my);
        if (hasPrev) {
            HandbookArt.arrow(g, lx, y, false, prevHot ? ArrowState.HOT : ArrowState.ON);
            hot(lx - 2, y - 2, lx + 12, y + 9, prev);
        }
        if (hasNext) {
            HandbookArt.arrow(g, rx, y, true, nextHot ? ArrowState.HOT : ArrowState.ON);
            hot(rx - 3, y - 2, rx + 11, y + 9, next);
        }
    }

    private static Item item(Identifier id) {
        Item item = BuiltInRegistries.ITEM.getValue(id);
        return item == Items.AIR ? Items.BOOK : item;
    }

    private @Nullable HandbookCategory part() {
        return partId == null ? null : book().category(partId).orElse(null);
    }

    private HandbookLeaves.@Nullable Laid laid() {
        if (laid == null && entryId != null) {
            laid = book().entry(entryId)
                    .map(entry -> HandbookLeaves.lay(font, entry, TEXT_W, BOTTOM_Y - TOP_Y))
                    .orElse(null);
        }
        return laid;
    }

    // ══ navigation ══════════════════════════════════════════════════════════

    private void showContents() {
        view = View.CONTENTS;
        entryId = null;
        laid = null;
    }

    private void showPart(Identifier id) {
        partId = id;
        partSpread = 0;
        entryId = null;
        laid = null;
        searching = false;
        view = preferMap ? View.MAP : View.PART;
    }

    private void setPartView(boolean map) {
        preferMap = map;
        view = map ? View.MAP : View.PART;
    }

    private void openEntry(HandbookEntry entry) {
        if (!progress().canRead(entry)) {
            return;
        }
        entryId = entry.id();
        partId = entry.category();
        laid = null;
        spread = 0;
        searching = false;
        view = View.ENTRY;
        HandbookClient.read(entry);
    }

    /** One step out: an entry to its Part, a Part to the contents. */
    private void back() {
        switch (view) {
            case ENTRY -> {
                entryId = null;
                laid = null;
                view = preferMap ? View.MAP : View.PART;
            }
            case PART, MAP -> showContents();
            case CONTENTS -> {
                searching = false;
                query = "";
            }
        }
    }

    private void runSearch() {
        HandbookBook book = book();
        PlayerHandbookData data = progress();
        results = HandbookSearch.find(book.entries(), query,
                entry -> Component.translatable(entry.title()).getString(),
                entry -> pageText.computeIfAbsent(entry.id(), id -> textOf(entry)),
                data::canRead);
    }

    private static String textOf(HandbookEntry entry) {
        StringBuilder sb = new StringBuilder();
        for (HandbookPage page : entry.pages()) {
            switch (page) {
                case HandbookPage.Text text -> {
                    text.heading().ifPresent(k -> sb.append(Component.translatable(k).getString()).append(' '));
                    sb.append(Component.translatable(text.body()).getString()).append(' ');
                    text.margin().ifPresent(k -> sb.append(Component.translatable(k).getString()).append(' '));
                }
                case HandbookPage.Spotlight spot -> {
                    spot.body().ifPresent(k -> sb.append(Component.translatable(k).getString()).append(' '));
                    sb.append(new ItemStack(item(spot.item())).getHoverName().getString()).append(' ');
                }
                case HandbookPage.Construction build -> {
                    build.heading().ifPresent(k -> sb.append(Component.translatable(k).getString()).append(' '));
                    build.body().ifPresent(k -> sb.append(Component.translatable(k).getString()).append(' '));
                }
                default -> {
                }
            }
        }
        return sb.toString();
    }

    // ══ input ═══════════════════════════════════════════════════════════════

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int mx = (int) Math.round(layout.unmapX(event.x()));
        int my = (int) Math.round(layout.unmapY(event.y()));
        if (event.button() == 1) {
            // a right click goes back a step, as in most guidebooks
            back();
            return true;
        }
        if (event.button() == 0) {
            boolean wasSearching = searching;
            for (int i = hots.size() - 1; i >= 0; i--) {
                Hot hot = hots.get(i);
                if (hot.contains(mx, my)) {
                    hot.click().run();
                    if (wasSearching && searching && view == View.CONTENTS) {
                        return true;
                    }
                    return true;
                }
            }
            if (previewRect != null && guide != null && mx >= previewRect[0] && mx < previewRect[2]
                    && my >= previewRect[1] && my < previewRect[3]) {
                draggingGuide = true;
                return true;
            }
            searching = false;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (draggingGuide && guide != null) {
            guide.drag(dx / layout.scale() * 2.0);
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (draggingGuide && guide != null) {
            draggingGuide = false;
            guide.release();
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY == 0) {
            return false;
        }
        int mx = (int) Math.round(layout.unmapX(mouseX));
        int my = (int) Math.round(layout.unmapY(mouseY));
        // over a build, the wheel steps through its layers rather than the pages
        if (view == View.ENTRY && guide != null && previewRect != null
                && mx >= previewRect[0] && mx < previewRect[2] && my >= previewRect[1] && my < previewRect[3]) {
            guide.move(scrollY > 0 ? -1 : 1);
            return true;
        }
        turn(scrollY > 0 ? -1 : 1);
        return true;
    }

    /** Turns a spread back or on, in an entry or a Part's list. */
    private void turn(int delta) {
        if (view == View.ENTRY) {
            HandbookLeaves.Laid l = laid();
            if (l != null) {
                spread = Math.max(0, Math.min(l.spreads() - 1, spread + delta));
            }
        } else if (view == View.PART) {
            partSpread = Math.max(0, partSpread + delta);
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (searching) {
            if (event.isEscape()) {
                searching = false;
                return true;
            }
            if (event.key() == GLFW.GLFW_KEY_BACKSPACE) {
                if (!query.isEmpty()) {
                    query = event.hasControlDown() ? "" : query.substring(0, query.length() - 1);
                    runSearch();
                }
                return true;
            }
            if (event.isConfirmation()) {
                if (!results.isEmpty()) {
                    openEntry(results.getFirst());
                }
                return true;
            }
            return super.keyPressed(event);
        }
        if (event.key() == GLFW.GLFW_KEY_BACKSPACE) {
            back();
            return true;
        }
        if (event.isLeft()) {
            turn(-1);
            return true;
        }
        if (event.isRight()) {
            turn(1);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (!event.isAllowedChatCharacter()) {
            return false;
        }
        // on the contents, typing goes straight into the search
        if (view == View.CONTENTS && !searching && event.codepoint() != ' ') {
            searching = true;
        }
        if (searching && query.length() < 40) {
            query += event.codepointAsString();
            runSearch();
            return true;
        }
        return false;
    }
}
