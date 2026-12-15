package at.koopro.wizardsandbeasts.client.bestiary.gui;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.bestiary.BestiaryEntry;
import at.koopro.wizardsandbeasts.bestiary.BestiaryEntryRegistry;
import at.koopro.wizardsandbeasts.bestiary.BestiaryGroup;
import at.koopro.wizardsandbeasts.bestiary.CreatureProfile;
import at.koopro.wizardsandbeasts.bestiary.DiscoveryTier;
import at.koopro.wizardsandbeasts.bestiary.data.EntryHistory;
import at.koopro.wizardsandbeasts.bestiary.data.PlayerBestiaryData;
import at.koopro.wizardsandbeasts.bestiary.journal.JournalBook;
import at.koopro.wizardsandbeasts.bestiary.journal.JournalFacts;
import at.koopro.wizardsandbeasts.bestiary.journal.JournalLayout;
import at.koopro.wizardsandbeasts.bestiary.journal.JournalSection;
import at.koopro.wizardsandbeasts.bestiary.journal.ResearchProgress;
import at.koopro.wizardsandbeasts.bestiary.journal.ResearchRewards;
import at.koopro.wizardsandbeasts.client.bestiary.ClientBestiaryCache;
import at.koopro.wizardsandbeasts.client.gui.util.GuiScaleHelper;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The Bestiary as a magical naturalist's field journal: green oilcloth, kraft paper, a tab for each of eight
 * sections ({@link BestiaryGroup}), and for each creature a spread — the plate with the animal itself on the left,
 * the notes on the right.
 *
 * <p>The plate is the creature's real model ({@link BestiaryFigure}), turned by dragging and zoomed by the wheel. From
 * the first meeting until the reader has watched it, it is drawn as a solid black shape; then in colour by its own animation; once studied,
 * any clip of its file can be played; once known, its coats can be tried. The Ministry's classification
 * (X to XXXXX, after "Fantastic Beasts and Where to Find Them") is a red stamp on the plate.
 *
 * <p>Nothing here is per-creature. What a page says, and from which depth, is {@link JournalLayout} (datapack) read
 * through {@code JournalReveal}; the words are {@link JournalPageWriter}'s; depth is always the server's word.
 */
public final class BestiaryScreen extends Screen {

    private static final Identifier BOOK = tex("book");
    private static final Identifier MARKS = tex("marks");
    private static final int BOOK_W = 360;
    private static final int BOOK_H = 224;
    private static final int FRAME_W = BOOK_W + 30;
    private static final int FRAME_H = BOOK_H + 16;
    private static final int LEFT_X = 18;
    private static final int RIGHT_X = 192;
    private static final int TEXT_W = 150;
    private static final int BOTTOM_Y = 196;
    private static final int FOOT_Y = 202;
    private static final int LINE_H = 10;
    private static final int ROW_H = 17;
    private static final int ROWS = 8;
    private static final int TAB_H = 22;

    // ink of a field journal: sepia, a dark green for headings, pencil, the Ministry's red
    static final int INK = 0xFF3A281C;
    static final int PENCIL = 0xFF7A6450;
    static final int TITLE = 0xFF24402F;
    static final int RED = 0xFFA3262A;
    static final int GOOD = 0xFF3F6B35;
    static final int HAND = 0xFF24456E;
    static final int PAPER_DARK = 0xFFC6B286;
    static final int PAPER_DEEP = 0xFFA89268;
    static final int PLATE_PAPER = 0xFFF3EAD2;
    static final int HOVER = 0x22000000;

    // the plate, in design space relative to the book
    private static final int PLATE_X = LEFT_X + 12;
    private static final int PLATE_Y = 32;
    private static final int PLATE_W = 126;
    private static final int PLATE_H = 88;

    private enum View { INDEX, ENTRY }

    private GuiScaleHelper.Layout layout = GuiScaleHelper.Layout.fit(1, 1, FRAME_W, FRAME_H);
    private int bx;
    private int by;
    private View view = View.INDEX;
    private BestiaryGroup group = BestiaryGroup.SMALL;
    private int indexPage;
    private @Nullable Identifier open;
    private @Nullable BestiaryFigure figure;
    private boolean dragging;
    private int notesScroll;
    private int plateScroll;
    private int notesMax;
    private int plateMax;
    private int notesPageStep = 1;
    private int platePageStep = 1;

    private String query = "";
    private boolean searching;

    private final List<Hot> hots = new ArrayList<>();
    private List<Component> tooltip = List.of();

    private record Hot(int x0, int y0, int x1, int y1, Runnable click) {
        boolean contains(int x, int y) {
            return x >= x0 && x < x1 && y >= y0 && y < y1;
        }
    }

    public BestiaryScreen() {
        super(Component.translatable("gui.wizards_and_beasts.bestiary.title"));
    }

    /** Opened at one creature's page (the Handbook's cross-references, screenshot captures). */
    public static BestiaryScreen openAt(Identifier entry) {
        BestiaryScreen screen = new BestiaryScreen();
        BestiaryEntry e = BestiaryEntryRegistry.clientGet(entry);
        if (e != null && BestiaryNavigation.isVisible(tierOf(e.id()))) {
            screen.group = BestiaryGroup.of(e.category());
            screen.openEntry(e);
        }
        return screen;
    }

    /** Opened at a section's list (screenshot captures). */
    public static BestiaryScreen openGroup(BestiaryGroup group) {
        BestiaryScreen screen = new BestiaryScreen();
        screen.group = group;
        return screen;
    }

    private static Identifier tex(String name) {
        return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "textures/gui/bestiary/" + name + ".png");
    }

    @Override
    protected void init() {
        layout = GuiScaleHelper.Layout.fit(width, height, FRAME_W, FRAME_H);
        bx = layout.panelX();
        by = layout.panelY();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        if (figure != null) {
            figure.tick();
        }
    }

    // ══ data ═════════════════════════════════════════════════════════════════

    private static PlayerBestiaryData data() {
        return ClientBestiaryCache.get();
    }

    private static DiscoveryTier tierOf(Identifier id) {
        return data().tiers().getOrDefault(id, DiscoveryTier.UNKNOWN);
    }

    private static List<BestiaryEntry> all() {
        List<BestiaryEntry> out = new ArrayList<>(BestiaryEntryRegistry.clientGetAll());
        out.sort(Comparator.comparing((BestiaryEntry e) -> BestiaryGroup.of(e.category()).ordinal())
                .thenComparing(e -> e.category().ordinal()).thenComparingInt(BestiaryEntry::sortOrder));
        return out;
    }

    private static List<BestiaryEntry> inGroup(BestiaryGroup group) {
        return BestiaryNavigation.visible(orderedInGroup(group), e -> tierOf(e.id()));
    }

    private static List<BestiaryEntry> orderedInGroup(BestiaryGroup group) {
        return all().stream().filter(e -> BestiaryGroup.of(e.category()) == group).toList();
    }

    /** Known creatures whose name holds every word of the query; one never met cannot be found by name. */
    private List<BestiaryEntry> results() {
        String[] words = query.toLowerCase(Locale.ROOT).trim().split("\\s+");
        if (words.length == 0 || words[0].isEmpty()) {
            return List.of();
        }
        List<BestiaryEntry> out = new ArrayList<>();
        for (BestiaryEntry e : all()) {
            if (!BestiaryNavigation.isVisible(tierOf(e.id()))) {
                continue;
            }
            String name = e.displayName().getString().toLowerCase(Locale.ROOT);
            boolean all = true;
            for (String w : words) {
                all &= name.contains(w);
            }
            if (all) {
                out.add(e);
            }
        }
        return out;
    }

    // ══ rendering ════════════════════════════════════════════════════════════

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderMenuBackground(g);
        hots.clear();
        tooltip = List.of();
        layout.applyScale(g);
        int mx = (int) Math.round(layout.unmapX(mouseX));
        int my = (int) Math.round(layout.unmapY(mouseY));
        drawTabs(g, mx, my);
        g.blit(RenderPipelines.GUI_TEXTURED, MARKS, bx + 196, by + BOOK_H - 10, 0, 24, 6, 24, 64, 48);
        g.blit(RenderPipelines.GUI_TEXTURED, BOOK, bx, by, 0, 0, BOOK_W, BOOK_H, BOOK_W, BOOK_H);
        BestiaryEntry entry = open == null ? null : BestiaryEntryRegistry.clientGet(open);
        if (view == View.ENTRY && entry != null) {
            renderEntry(g, entry, mx, my);
        } else {
            view = View.INDEX;
            renderFront(g, mx, my);
            renderList(g, mx, my);
        }
        g.pose().popMatrix();
        if (view == View.ENTRY && entry != null && figure != null) {
            // the creature is a picture-in-picture, placed in real screen pixels over the plate
            int x0 = layout.x(PLATE_X + 2 + (bx - layout.panelX()));
            int y0 = layout.y(PLATE_Y + 2 + (by - layout.panelY()));
            int x1 = layout.x(PLATE_X + PLATE_W - 2 + (bx - layout.panelX()));
            int y1 = layout.y(PLATE_Y + PLATE_H - 2 + (by - layout.panelY()));
            figure.draw(g, x0, y0, x1, y1, partialTick, BestiaryFigure.silhouette(tierOf(entry.id())));
        }
        super.render(g, mouseX, mouseY, partialTick);
        if (!tooltip.isEmpty()) {
            List<FormattedCharSequence> lines = new ArrayList<>();
            for (Component line : tooltip) {
                lines.addAll(font.split(line, 180));
            }
            g.setTooltipForNextFrame(lines, mouseX, mouseY);
        }
    }

    private static boolean over(int x0, int y0, int x1, int y1, int mx, int my) {
        return mx >= x0 && mx < x1 && my >= y0 && my < y1;
    }

    private void hot(int x0, int y0, int x1, int y1, Runnable click) {
        hots.add(new Hot(x0, y0, x1, y1, click));
    }

    private void text(GuiGraphics g, Component text, int x, int y, int colour) {
        g.drawString(font, text, x, y, colour, false);
    }

    private void text(GuiGraphics g, FormattedCharSequence text, int x, int y, int colour) {
        g.drawString(font, text, x, y, colour, false);
    }

    private void centred(GuiGraphics g, Component text, int cx, int y, int colour) {
        g.drawString(font, text, cx - font.width(text) / 2, y, colour, false);
    }

    /** A heading at twice the size, centred: the font is a bitmap, so a whole-number scale stays sharp. */
    private void large(GuiGraphics g, Component text, int cx, int y, int colour) {
        String s = text.getString();
        if (font.width(s) > TEXT_W / 2) {
            // too long to stand twice as large: written once, at the normal size, rather than cut short
            centred(g, Component.literal(fit(s, TEXT_W)), cx, y + 4, colour);
            return;
        }
        g.pose().pushMatrix();
        g.pose().translate(cx - font.width(s), y);
        g.pose().scale(2f, 2f);
        g.drawString(font, s, 0, 0, colour, false);
        g.pose().popMatrix();
    }

    private void rule(GuiGraphics g, int x0, int x1, int y) {
        g.fill(x0, y, x1, y + 1, PAPER_DEEP);
        g.fill(x0 + 1, y + 1, x1 + 1, y + 2, PAPER_DARK);
    }

    private String fit(String text, int width) {
        if (font.width(text) <= width) {
            return text;
        }
        return font.plainSubstrByWidth(text, width - font.width("…")).stripTrailing() + "…";
    }

    private void icon(GuiGraphics g, BestiaryEntry entry, boolean known, int x, int y) {
        g.blit(RenderPipelines.GUI_TEXTURED, known ? entry.iconTexture() : entry.silhouetteTexture(),
                x, y, 0, 0, 16, 16, 32, 32, 32, 32);
    }

    /** Four squares: met, watched, studied, known; green once the study is complete. */
    private void marks(GuiGraphics g, int x, int y, DiscoveryTier tier, boolean complete) {
        for (int i = 1; i <= 4; i++) {
            int u = i <= tier.tierIndex() ? (complete ? 8 : 0) : 16;
            g.blit(RenderPipelines.GUI_TEXTURED, MARKS, x + (i - 1) * 9, y, u, 16, 7, 7, 64, 48);
        }
    }

    private enum Arrow { ON, HOT, OFF }

    private void arrow(GuiGraphics g, int x, int y, boolean right, Arrow state) {
        int u = switch (state) {
            case ON -> 0;
            case HOT -> 10;
            case OFF -> 20;
        };
        g.blit(RenderPipelines.GUI_TEXTURED, MARKS, x, y, u, right ? 0 : 8, 9, 7, 64, 48);
    }

    /** A pair of page arrows at the foot of the spread, with a label between them. */
    private void footer(GuiGraphics g, int mx, int my, @Nullable Component left, @Nullable Runnable prev,
                        @Nullable Component right, @Nullable Runnable next, @Nullable Component middle) {
        int y = by + FOOT_Y;
        int lx = bx + LEFT_X;
        int rx = bx + RIGHT_X + TEXT_W - 9;
        if (prev != null) {
            boolean hotL = over(lx - 2, y - 2, lx + 12 + (left == null ? 0 : font.width(left) + 4), y + 9, mx, my);
            arrow(g, lx, y, false, hotL ? Arrow.HOT : Arrow.ON);
            if (left != null) {
                text(g, left, lx + 13, y, hotL ? TITLE : PENCIL);
            }
            hot(lx - 2, y - 2, lx + 12 + (left == null ? 0 : font.width(left) + 4), y + 9, prev);
        }
        if (next != null) {
            int w = right == null ? 0 : font.width(right) + 4;
            boolean hotR = over(rx - 3 - w, y - 2, rx + 11, y + 9, mx, my);
            arrow(g, rx, y, true, hotR ? Arrow.HOT : Arrow.ON);
            if (right != null) {
                text(g, right, rx - w, y, hotR ? TITLE : PENCIL);
            }
            hot(rx - 3 - w, y - 2, rx + 11, y + 9, next);
        }
        if (middle != null) {
            centred(g, middle, bx + RIGHT_X + TEXT_W / 2, y, PENCIL);
        }
    }

    // ── tabs ──

    private void drawTabs(GuiGraphics g, int mx, int my) {
        int x = bx + BOOK_W - 4;
        int y = by + 12;
        for (BestiaryGroup tab : BestiaryGroup.values()) {
            boolean active = tab == group && !searching;
            boolean hover = over(x, y, x + 24, y + TAB_H - 2, mx, my);
            int w = active ? 25 : hover ? 23 : 21;
            int rgb = tab.tabColour();
            g.fill(x, y, x + w, y + TAB_H - 2, 0xFF000000 | shade(rgb, 0.68f));
            g.fill(x, y, x + w - 1, y + TAB_H - 3, 0xFF000000 | rgb);
            g.fill(x, y, x + w - 1, y + 1, 0xFF000000 | lift(rgb));
            BestiaryEntry iconEntry = BestiaryEntryRegistry.clientGet(
                    Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, tab.iconEntry()));
            if (iconEntry != null) {
                icon(g, iconEntry, true, x + w - 19, y + 1);
            }
            hot(x + 4, y, x + w, y + TAB_H - 2, () -> showGroup(tab));
            if (hover) {
                tooltip = List.of(tab.title());
            }
            y += TAB_H;
        }
    }

    private static int shade(int rgb, float f) {
        return (Math.round(((rgb >> 16) & 0xFF) * f) << 16) | (Math.round(((rgb >> 8) & 0xFF) * f) << 8)
                | Math.round((rgb & 0xFF) * f);
    }

    private static int lift(int rgb) {
        return (Math.min(255, Math.round(((rgb >> 16) & 0xFF) * 1.18f) + 8) << 16)
                | (Math.min(255, Math.round(((rgb >> 8) & 0xFF) * 1.18f) + 8) << 8)
                | Math.min(255, Math.round((rgb & 0xFF) * 1.18f) + 8);
    }

    // ── the index: front matter on the left, the section's creatures on the right ──

    private void renderFront(GuiGraphics g, int mx, int my) {
        int x0 = bx + LEFT_X;
        int cx = x0 + TEXT_W / 2;
        int y = by + 18;
        large(g, Component.translatable("gui.wizards_and_beasts.bestiary.front.title"), cx, y, TITLE);
        y += 20;
        centred(g, Component.translatable("gui.wizards_and_beasts.bestiary.front.subtitle"), cx, y, PENCIL);
        y += 12;
        rule(g, x0 + 10, x0 + TEXT_W - 10, y);
        y += 7;
        y = searchField(g, x0, y, mx, my) + 9;

        PlayerBestiaryData data = data();
        List<BestiaryEntry> entries = all();
        // the creatures most lately written up, newest first
        List<BestiaryEntry> recent = entries.stream()
                .filter(e -> tierOf(e.id()) != DiscoveryTier.UNKNOWN)
                .sorted(Comparator.comparingLong((BestiaryEntry e) -> latestDay(data.historyOf(e.id()))).reversed())
                .limit(3).toList();
        if (!recent.isEmpty()) {
            text(g, Component.translatable("gui.wizards_and_beasts.bestiary.front.recent"), x0, y, TITLE);
            y += 12;
            for (BestiaryEntry e : recent) {
                y = shortRow(g, e, x0, y, mx, my);
            }
            y += 4;
        }
        int written = 0;
        int complete = 0;
        for (BestiaryEntry e : entries) {
            written += tierOf(e.id()) == DiscoveryTier.UNKNOWN ? 0 : 1;
            complete += data.historyOf(e.id()).complete() ? 1 : 0;
        }
        if (y > by + BOTTOM_Y - 40) {
            return;
        }
        text(g, Component.translatable("gui.wizards_and_beasts.bestiary.front.recorded"), x0, y, TITLE);
        y += 11;
        text(g, Component.translatable("gui.wizards_and_beasts.bestiary.front.recorded_of", written, entries.size()), x0, y, INK);
        y += 11;
        int bar = entries.isEmpty() ? 0 : Math.round(TEXT_W * written / (float) entries.size());
        g.fill(x0, y, x0 + TEXT_W, y + 3, PAPER_DARK);
        g.fill(x0, y, x0 + bar, y + 3, TITLE);
        y += 8;
        if (complete > 0) {
            text(g, Component.translatable("gui.wizards_and_beasts.bestiary.front.complete", complete), x0, y, GOOD);
            y += 11;
        }
        if (recent.isEmpty() && y + 30 < by + BOTTOM_Y) {
            for (FormattedCharSequence line : font.split(Component.translatable("bestiary.wizards_and_beasts.journal.front.how"), TEXT_W)) {
                text(g, line, x0, y + 4, PENCIL);
                y += LINE_H;
            }
        }
    }

    private static long latestDay(EntryHistory history) {
        long latest = history.firstSeenDay();
        for (long day : history.reachedDay().values()) {
            latest = Math.max(latest, day);
        }
        return latest;
    }

    private int shortRow(GuiGraphics g, BestiaryEntry e, int x0, int y, int mx, int my) {
        boolean hover = over(x0 - 2, y - 4, x0 + TEXT_W + 2, y + 12, mx, my);
        if (hover) {
            g.fill(x0 - 2, y - 4, x0 + TEXT_W + 2, y + 12, HOVER);
        }
        DiscoveryTier tier = tierOf(e.id());
        icon(g, e, true, x0, y - 4);
        text(g, Component.literal(fit(e.displayName().getString(), TEXT_W - 58)), x0 + 19, y, INK);
        marks(g, x0 + TEXT_W - 35, y + 1, tier, data().historyOf(e.id()).complete());
        hot(x0 - 2, y - 4, x0 + TEXT_W + 2, y + 12, () -> openEntry(e));
        return y + 16;
    }

    private int searchField(GuiGraphics g, int x0, int y, int mx, int my) {
        int x1 = x0 + TEXT_W;
        boolean hover = over(x0, y, x1, y + 13, mx, my);
        g.fill(x0, y, x1, y + 13, PAPER_DEEP);
        g.fill(x0 + 1, y + 1, x1 - 1, y + 12, searching || hover ? 0xFFF8F0DC : PLATE_PAPER);
        if (query.isEmpty() && !searching) {
            text(g, Component.translatable("gui.wizards_and_beasts.bestiary.search_hint"), x0 + 4, y + 3, PENCIL);
        } else {
            String shown = query;
            while (font.width(shown) > x1 - x0 - 10 && !shown.isEmpty()) {
                shown = shown.substring(1);
            }
            text(g, Component.literal(shown), x0 + 4, y + 3, INK);
            if (searching && (Util.getMillis() / 500) % 2 == 0) {
                int cx = x0 + 4 + font.width(shown) + 1;
                g.fill(cx, y + 2, cx + 1, y + 11, INK);
            }
        }
        hot(x0, y, x1, y + 13, () -> searching = true);
        return y + 13;
    }

    private void renderList(GuiGraphics g, int mx, int my) {
        int x0 = bx + RIGHT_X;
        int cx = x0 + TEXT_W / 2;
        int y = by + 18;
        boolean bySearch = !query.isBlank();
        List<BestiaryEntry> list = bySearch ? results() : inGroup(group);
        large(g, bySearch ? Component.translatable("gui.wizards_and_beasts.bestiary.results") : group.title(), cx, y, TITLE);
        y += 22;
        text(g, Component.translatable("gui.wizards_and_beasts.bestiary.col.ministry"), x0, y, PENCIL);
        Component field = Component.translatable("gui.wizards_and_beasts.bestiary.col.field");
        text(g, field, x0 + TEXT_W - font.width(field), y, PENCIL);
        rule(g, x0, x0 + TEXT_W, y + 10);
        y += 18;
        if (list.isEmpty()) {
            for (FormattedCharSequence line : font.split(Component.translatable(bySearch
                    ? "gui.wizards_and_beasts.bestiary.none" : "bestiary.wizards_and_beasts.empty.no_entries"), TEXT_W)) {
                text(g, line, x0, y, PENCIL);
                y += LINE_H;
            }
            return;
        }
        int pages = pageCount(list.size());
        indexPage = Math.max(0, Math.min(indexPage, pages - 1));
        for (int i = indexPage * ROWS; i < Math.min(list.size(), (indexPage + 1) * ROWS); i++) {
            BestiaryEntry e = list.get(i);
            DiscoveryTier tier = tierOf(e.id());
            boolean hover = over(x0 - 2, y - 4, x0 + TEXT_W + 2, y + 12, mx, my);
            if (hover) {
                g.fill(x0 - 2, y - 4, x0 + TEXT_W + 2, y + 12, HOVER);
            }
            icon(g, e, true, x0, y - 4);
            text(g, Component.literal(fit(e.displayName().getString(), 70)), x0 + 19, y, INK);
            String grade = grade(e);
            text(g, Component.literal(grade), x0 + 108 - font.width(grade), y, RED);
            marks(g, x0 + TEXT_W - 35, y + 1, tier, data().historyOf(e.id()).complete());
            hot(x0 - 2, y - 4, x0 + TEXT_W + 2, y + 12, () -> openEntry(e));
            y += ROW_H;
        }
        footer(g, mx, my, null, indexPage > 0 ? () -> indexPage-- : null,
                null, indexPage < pages - 1 ? () -> indexPage++ : null,
                pages > 1 ? Component.translatable("gui.wizards_and_beasts.bestiary.page", indexPage + 1, pages) : null);
    }

    private static String grade(BestiaryEntry e) {
        return e.mmRating().map(r -> "X".repeat(Math.max(1, Math.min(5, r)))).orElse("?");
    }

    // ── one creature ──

    private void renderEntry(GuiGraphics g, BestiaryEntry entry, int mx, int my) {
        DiscoveryTier tier = tierOf(entry.id());
        boolean known = tier != DiscoveryTier.UNKNOWN;
        int x0 = bx + LEFT_X;
        int cx = x0 + TEXT_W / 2;
        large(g, known ? entry.displayName() : Component.translatable("bestiary.wizards_and_beasts.entry.unobserved"),
                cx, by + 14, known ? TITLE : PENCIL);

        // the plate: paper pinned with two strips of tape; the creature itself is drawn over it after the book
        int px = bx + PLATE_X;
        int py = by + PLATE_Y;
        g.fill(px - 1, py - 1, px + PLATE_W + 1, py + PLATE_H + 1, PAPER_DEEP);
        g.fill(px, py, px + PLATE_W, py + PLATE_H, PLATE_PAPER);
        g.blit(RenderPipelines.GUI_TEXTURED, MARKS, px - 4, py - 2, 30, 0, 11, 5, 64, 48);
        g.blit(RenderPipelines.GUI_TEXTURED, MARKS, px + PLATE_W - 7, py - 2, 30, 6, 11, 5, 64, 48);
        boolean overPlate = over(px, py, px + PLATE_W, py + PLATE_H, mx, my);
        if (figure == null || !figure.present()) {
            // no model on this client: the old icon, so the page is never empty
            int s = 64;
            g.blit(RenderPipelines.GUI_TEXTURED, known && !BestiaryFigure.silhouette(tier) ? entry.iconTexture()
                    : entry.silhouetteTexture(), px + (PLATE_W - s) / 2, py + (PLATE_H - s) / 2, 0, 0, s, s, 32, 32, 32, 32);
        } else {
            // the turn mark in the plate's corner says the creature can be handled
            g.blit(RenderPipelines.GUI_TEXTURED, MARKS, px + PLATE_W - 11, py + PLATE_H - 9, 24, 16, 9, 7, 64, 48);
            if (overPlate && !dragging) {
                tooltip = List.of(Component.translatable("gui.wizards_and_beasts.bestiary.turn"));
            }
        }
        stamp(g, entry, tier, px - 3, py + PLATE_H - 7, mx, my);

        // under the plate: the clip and coat switches, as far as the reader has earned them
        int y = py + PLATE_H + 6;
        if (figure != null && figure.present()) {
            if (figure.clipsOpen(tier)) {
                y = switcher(g, x0, y, mx, my, 34, figure.clipLabel(), figure::stepClip,
                        Component.translatable("gui.wizards_and_beasts.bestiary.clip"));
            }
            if (figure.coatsOpen(tier)) {
                y = switcher(g, x0, y, mx, my, 42, figure.coatLabel(), figure::stepCoat,
                        Component.translatable("gui.wizards_and_beasts.bestiary.coat"));
            }
        }
        if (y == py + PLATE_H + 6) {
            y += 4;
        }

        PlayerBestiaryData data = data();
        JournalLayout journal = JournalBook.clientLayout();
        JournalFacts facts = JournalBook.clientFacts(entry.id());
        List<JournalPageWriter.Block> plate = JournalPageWriter.write(JournalLayout.Page.PLATE, entry, tier, data, facts,
                journal, Set.of(JournalSection.CLASSIFICATION));
        int plateBottom = by + BOTTOM_Y + 4;
        platePageStep = BestiaryKeyboardScroll.visibleLines(plateBottom - y, LINE_H);
        plateMax = blocks(g, plate, x0, y, plateBottom, plateScroll);

        List<JournalPageWriter.Block> notes = known
                ? JournalPageWriter.write(JournalLayout.Page.NOTES, entry, tier, data, facts, journal)
                : List.of(new JournalPageWriter.Block(Component.translatable("bestiary.wizards_and_beasts.journal.unrecorded"),
                JournalPageWriter.Ink.QUIET));
        int notesTop = by + 16;
        int notesBottom = by + BOTTOM_Y - 24;
        notesPageStep = BestiaryKeyboardScroll.visibleLines(notesBottom - notesTop, LINE_H);
        notesMax = blocks(g, notes, bx + RIGHT_X, notesTop, notesBottom, notesScroll);
        fieldMarks(g, bx + RIGHT_X, by + BOTTOM_Y - 20, tier, data.historyOf(entry.id()).complete());

        List<BestiaryEntry> order = orderedInGroup(BestiaryGroup.of(entry.category()));
        BestiaryEntry next = BestiaryNavigation.adjacent(order, entry, 1, e -> tierOf(e.id())).orElse(null);
        footer(g, mx, my, BestiaryGroup.of(entry.category()).title(), this::back,
                next == null ? null : nameOf(next), next == null ? null : () -> openEntry(next),
                plateMax > 0 || notesMax > 0 ? Component.translatable("gui.wizards_and_beasts.bestiary.scroll_hint") : null);
    }

    private static Component nameOf(BestiaryEntry e) {
        return tierOf(e.id()) == DiscoveryTier.UNKNOWN
                ? Component.translatable("bestiary.wizards_and_beasts.entry.unknown") : e.displayName();
    }

    /** The Ministry's classification, stamped in red over the plate's corner; its meaning on hover. */
    private void stamp(GuiGraphics g, BestiaryEntry entry, DiscoveryTier tier, int x, int y, int mx, int my) {
        boolean shown = tier != DiscoveryTier.UNKNOWN && entry.mmRating().isPresent();
        Component label = Component.translatable("gui.wizards_and_beasts.bestiary.stamp", shown ? grade(entry) : "?");
        int w = font.width(label) + 7;
        int colour = shown ? RED : PENCIL;
        g.fill(x - 1, y - 1, x + w + 1, y + 13, PLATE_PAPER);
        g.fill(x, y, x + w, y + 1, colour);
        g.fill(x, y + 11, x + w, y + 12, colour);
        g.fill(x, y, x + 1, y + 12, colour);
        g.fill(x + w - 1, y, x + w, y + 12, colour);
        g.fill(x + 2, y + 2, x + w - 2, y + 3, colour);
        g.fill(x + 2, y + 9, x + w - 2, y + 10, colour);
        text(g, label, x + 4, y + 2 + 1, colour);
        if (shown && over(x, y, x + w, y + 12, mx, my)) {
            int r = Math.max(1, Math.min(5, entry.mmRating().get()));
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("gui.wizards_and_beasts.bestiary.ministry." + r));
            entry.profile().map(CreatureProfile::classification).ifPresent(c -> lines.add(c.displayName()));
            tooltip = lines;
        }
    }

    /** "◀ label ▶" with an icon: the arrows step, the label names what is chosen. */
    private int switcher(GuiGraphics g, int x0, int y, int mx, int my, int iconU, Component label,
                         java.util.function.IntConsumer step, Component name) {
        g.blit(RenderPipelines.GUI_TEXTURED, MARKS, x0, y, iconU, 16, 7, 7, 64, 48);
        text(g, name, x0 + 10, y, PENCIL);
        int ax = x0 + 52;
        int bx1 = x0 + TEXT_W - 9;
        boolean hotL = over(ax - 2, y - 2, ax + 11, y + 9, mx, my);
        boolean hotR = over(bx1 - 2, y - 2, bx1 + 11, y + 9, mx, my);
        arrow(g, ax, y, false, hotL ? Arrow.HOT : Arrow.ON);
        arrow(g, bx1, y, true, hotR ? Arrow.HOT : Arrow.ON);
        String shown = fit(label.getString(), bx1 - ax - 16);
        centred(g, Component.literal(shown), (ax + 9 + bx1) / 2, y, INK);
        hot(ax - 2, y - 2, ax + 11, y + 9, () -> step.accept(-1));
        hot(bx1 - 2, y - 2, bx1 + 11, y + 9, () -> step.accept(1));
        return y + 12;
    }

    /** Met, watched, studied, known: two rows of two, a filled square for each depth reached. */
    private void fieldMarks(GuiGraphics g, int x, int y, DiscoveryTier tier, boolean complete) {
        DiscoveryTier[] tiers = {DiscoveryTier.ENCOUNTERED, DiscoveryTier.OBSERVED, DiscoveryTier.STUDIED, DiscoveryTier.KNOWN};
        rule(g, x, x + TEXT_W, y - 5);
        for (int i = 0; i < tiers.length; i++) {
            int cx = x + (i % 2) * 76;
            int cy = y + (i / 2) * 11;
            boolean reached = tier.atLeast(tiers[i]);
            int u = reached ? (complete ? 8 : 0) : 16;
            g.blit(RenderPipelines.GUI_TEXTURED, MARKS, cx, cy + 1, u, 16, 7, 7, 64, 48);
            text(g, tiers[i].displayName(), cx + 10, cy, reached ? INK : PENCIL);
        }
    }

    /**
     * Draws the writer's blocks from {@code skip} lines in, headings with a rule beneath, a locked section as
     * struck pencil lines; returns how many lines could still be scrolled.
     */
    private int blocks(GuiGraphics g, List<JournalPageWriter.Block> blocks, int left, int top, int bottom, int skip) {
        record Line(@Nullable FormattedCharSequence text, int colour, boolean heading, boolean struck) {}
        List<Line> lines = new ArrayList<>();
        for (JournalPageWriter.Block block : blocks) {
            if (block.ink() == JournalPageWriter.Ink.HEADING) {
                if (!lines.isEmpty()) {
                    lines.add(new Line(null, 0, false, false));
                }
            }
            if (block.ink() == JournalPageWriter.Ink.STRUCK) {
                lines.add(new Line(null, PENCIL, false, true));
                continue;
            }
            for (FormattedCharSequence seq : font.split(block.text(), TEXT_W - 4)) {
                lines.add(new Line(seq, switch (block.ink()) {
                    case HEADING -> TITLE;
                    case BODY -> INK;
                    case QUIET, STRUCK -> PENCIL;
                    case DONE -> GOOD;
                }, block.ink() == JournalPageWriter.Ink.HEADING, false));
            }
        }
        int visible = BestiaryKeyboardScroll.visibleLines(bottom - top, LINE_H);
        int max = Math.max(0, lines.size() - visible);
        int y = top;
        for (int i = Math.min(skip, max); i < lines.size() && y + LINE_H <= bottom; i++) {
            Line line = lines.get(i);
            if (line.struck()) {
                g.fill(left, y + 2, left + TEXT_W - 10, y + 3, PENCIL);
                g.fill(left, y + 6, left + TEXT_W - 46, y + 7, PENCIL);
            } else if (line.text() == null) {
                y -= 5;
            } else {
                text(g, line.text(), left, y, line.colour());
                if (line.heading()) {
                    g.fill(left, y + 9, left + TEXT_W - 4, y + 10, PAPER_DARK);
                    y += 2;
                }
            }
            y += LINE_H;
        }
        if (max > 0) {
            // a thin pencil gauge at the page's edge: how far down the notes the reader is
            int track = bottom - top;
            int thumb = Math.max(8, track / (max + 1));
            int ty = top + (track - thumb) * Math.min(skip, max) / max;
            g.fill(left + TEXT_W - 1, top, left + TEXT_W, bottom, PAPER_DARK);
            g.fill(left + TEXT_W - 1, ty, left + TEXT_W, ty + thumb, PENCIL);
        }
        return max;
    }

    // ══ navigation ═══════════════════════════════════════════════════════════

    private void showGroup(BestiaryGroup tab) {
        group = tab;
        indexPage = 0;
        query = "";
        searching = false;
        view = View.INDEX;
        open = null;
        figure = null;
    }

    private void openEntry(BestiaryEntry entry) {
        if (!BestiaryNavigation.isVisible(tierOf(entry.id()))) {
            return;
        }
        open = entry.id();
        group = BestiaryGroup.of(entry.category());
        view = View.ENTRY;
        searching = false;
        notesScroll = 0;
        plateScroll = 0;
        figure = entry.entityType().map(BestiaryFigure::of).orElse(null);
    }

    private void stepIndexPage(int direction) {
        int size = (query.isBlank() ? inGroup(group) : results()).size();
        indexPage = BestiaryKeyboardScroll.page(indexPage, pageCount(size), direction);
    }

    private static int pageCount(int itemCount) {
        return Math.max(1, (itemCount + ROWS - 1) / ROWS);
    }

    private void back() {
        if (view == View.ENTRY) {
            view = View.INDEX;
            open = null;
            figure = null;
        } else if (!query.isEmpty()) {
            query = "";
            searching = false;
        } else {
            onClose();
        }
    }

    private boolean overPlate(int mx, int my) {
        return view == View.ENTRY && over(bx + PLATE_X, by + PLATE_Y, bx + PLATE_X + PLATE_W, by + PLATE_Y + PLATE_H, mx, my);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int mx = (int) Math.round(layout.unmapX(event.x()));
        int my = (int) Math.round(layout.unmapY(event.y()));
        if (event.button() == 1) {
            back();
            return true;
        }
        if (event.button() == 0) {
            for (int i = hots.size() - 1; i >= 0; i--) {
                if (hots.get(i).contains(mx, my)) {
                    hots.get(i).click().run();
                    return true;
                }
            }
            if (overPlate(mx, my) && figure != null) {
                dragging = true;
                return true;
            }
            searching = false;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging && figure != null) {
            figure.turn(dx / layout.scale(), dy / layout.scale());
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (dragging) {
            dragging = false;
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
        int delta = scrollY > 0 ? -1 : 1;
        if (view == View.ENTRY) {
            if (overPlate(mx, my) && figure != null) {
                figure.zoom(scrollY);
            } else if (mx < bx + RIGHT_X - 8) {
                plateScroll = BestiaryKeyboardScroll.offset(plateScroll, plateMax, delta, 2);
            } else {
                notesScroll = BestiaryKeyboardScroll.offset(notesScroll, notesMax, delta, 2);
            }
        } else {
            stepIndexPage(delta);
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_PAGE_UP || event.key() == GLFW.GLFW_KEY_PAGE_DOWN) {
            int direction = event.key() == GLFW.GLFW_KEY_PAGE_UP ? -1 : 1;
            if (view == View.ENTRY) {
                plateScroll = BestiaryKeyboardScroll.offset(plateScroll, plateMax, direction, platePageStep);
                notesScroll = BestiaryKeyboardScroll.offset(notesScroll, notesMax, direction, notesPageStep);
            } else {
                stepIndexPage(direction);
            }
            return true;
        }
        if (searching) {
            if (event.isEscape()) {
                searching = false;
                return true;
            }
            if (event.key() == GLFW.GLFW_KEY_BACKSPACE) {
                if (!query.isEmpty()) {
                    query = event.hasControlDown() ? "" : query.substring(0, query.length() - 1);
                    indexPage = 0;
                }
                return true;
            }
            if (event.isConfirmation()) {
                List<BestiaryEntry> found = results();
                if (!found.isEmpty()) {
                    openEntry(found.getFirst());
                }
                return true;
            }
            return super.keyPressed(event);
        }
        if (event.key() == GLFW.GLFW_KEY_BACKSPACE) {
            back();
            return true;
        }
        if (event.isLeft() || event.isRight()) {
            int delta = event.isLeft() ? -1 : 1;
            if (view == View.ENTRY && open != null) {
                BestiaryEntry entry = BestiaryEntryRegistry.clientGet(open);
                if (entry != null) {
                    List<BestiaryEntry> order = orderedInGroup(BestiaryGroup.of(entry.category()));
                    BestiaryNavigation.adjacent(order, entry, delta, e -> tierOf(e.id())).ifPresent(this::openEntry);
                }
            } else {
                stepIndexPage(delta);
            }
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (!event.isAllowedChatCharacter()) {
            return false;
        }
        if (view == View.INDEX && !searching && event.codepoint() != ' ') {
            searching = true;
        }
        if (searching && query.length() < 30) {
            query += event.codepointAsString();
            indexPage = 0;
            return true;
        }
        return false;
    }

    /** For tests and the research summary: the open entry's research, or null on the index. */
    @Nullable ResearchProgress openResearch() {
        BestiaryEntry entry = open == null ? null : BestiaryEntryRegistry.clientGet(open);
        return entry == null ? null : ResearchRewards.progress(entry, data(), JournalBook.clientFacts(entry.id()));
    }
}
