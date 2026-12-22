package at.koopro.wizardsandbeasts.client.spell.gui;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.client.gui.McStylePanel;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.character.SheetCaches;
import at.koopro.wizardsandbeasts.client.gui.ui.Ui;
import at.koopro.wizardsandbeasts.client.gui.ui.Ui.Rect;
import at.koopro.wizardsandbeasts.client.gui.ui.UiSurface;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.client.gui.ui.UiTooltips;
import at.koopro.wizardsandbeasts.client.gui.util.GuiText;
import at.koopro.wizardsandbeasts.client.gui.util.UiContrast;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedChip;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedButton;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedTextField;
import at.koopro.wizardsandbeasts.client.heritage.state.ClientHeritageDataState;
import at.koopro.wizardsandbeasts.client.hud.WandHudSprites;
import at.koopro.wizardsandbeasts.client.skill.gui.SkillScreenRouter;
import at.koopro.wizardsandbeasts.client.spell.state.ClientSpellDataState;
import at.koopro.wizardsandbeasts.heritage.obscurial.ObscurialRules;
import at.koopro.wizardsandbeasts.network.spell.SpellAssignC2SPayload;
import at.koopro.wizardsandbeasts.spell.core.Spell;
import at.koopro.wizardsandbeasts.spell.core.SpellCategory;
import at.koopro.wizardsandbeasts.spell.core.Spells;
import at.koopro.wizardsandbeasts.spell.data.PlayerSpellData;
import at.koopro.wizardsandbeasts.util.MathUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The wand loadout: which four spells the wand answers with, and what each of them is.
 *
 * <p>Three regions on the parchment sheet, all placed by {@link SpellMenuLayout}: the <b>library</b> of
 * known spells (search, category filters, a clipped scrolling list), the <b>wand</b> (four sockets in
 * the HUD diamond's order, with a row per socket naming what it holds) and the <b>details</b> of the
 * picked spell (only the fields that spell has). On a narrow screen the details move under the wand.
 *
 * <h2>Direct manipulation, and the paths around it</h2>
 *
 * <p>The menu opens on the spell the wand is set to. Drag a spell onto a socket; right-click a socket to empty it.
 * Click a spell in the list and then a socket still works; a click on a socket with nothing taken from the list only
 * opens that spell's card. The keyboard does it too: up/down walks the list, 1-4 binds the picked spell to
 * up/right/down/left, and typing a letter anywhere starts a search. A socket's row under the diamond
 * is the same target as the socket, only bigger.
 *
 * <h2>Why the list and the sockets are not widgets</h2>
 *
 * <p>They used to be, and the whole set was torn down and rebuilt on every scroll tick -- which took
 * the search box with it and dropped its focus mid-word. Rows and sockets are painted and hit-tested
 * from the layout, so scrolling changes one integer. Only the search box, the filters and the Skills
 * button are widgets, built once in {@link #init()}, at the layout's rectangles.
 */
public class SpellMenuScreen extends Screen {

    private static final UiSurface S = UiSurface.PAGE;

    private static final Identifier DESK = tex("desk.png");
    private static final Identifier PAGE = tex("page.png");
    private static final Identifier VELVET = tex("velvet.png");
    private static final Identifier CARD = tex("card.png");
    /** Writing on the dark desk: the title, and the hint line under the three pieces. */
    private static final int DESK_INK = 0xFFE9DCC0;
    private static final int DESK_INK_2 = 0xFFC8B89A;
    private static final int DESK_RULE = 0xFF5A4030;
    private static final int DESK_EDGE = 0xFF1C1410;
    private static final int DESK_SHADOW = 0x66000000;

    private static Identifier tex(String name) {
        return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "textures/gui/spell_menu/" + name);
    }

    /** Slot order matches the HUD diamond in {@code SpellDiamondOverlay}: up, right, down, left. */
    static final String[] SLOT_KEYS = {"up", "right", "down", "left"};

    /**
     * How far the mouse must move before a press becomes a drag. Below it the press stays a click and
     * selects, which keeps the two-click flow alive.
     */
    private static final double DRAG_THRESHOLD_PX = 4.0;
    /** "Nearly there" stands beside "All": at the end it asked for a third row of chips in the smallest windows. */
    private static final int NEARLY_CHIP = 1;
    private static final int DETAIL_PAD = 6;
    private static final int DETAIL_SCROLL_STEP = 10;

    /** The spell whose card is open. On opening, the one the wand is set to. */
    @Nullable
    private String selectedSpellId = null;
    /**
     * Whether that spell was taken from the list, so that the next click on a place puts it there. A spell only being
     * read -- the one the menu opened on, one looked up on the wand -- is not in hand, and a click on the wand then
     * reads that place instead of overwriting it.
     */
    private boolean inHand = false;
    /** The spells that go with the picked one, worked out when it is picked or the spells change. */
    private List<Spell> related = List.of();
    /** Where the card drew the spells that go with the picked one, for the hit test. */
    private final List<SpellMenuRenderHelper.Link> links = new ArrayList<>();
    /** The category filter; null shows every category under its own heading. */
    @Nullable
    private SpellCategory filter = null;
    /** Shows only the spells already on their way to a next tier, the closest first. */
    private boolean nearlyThere = false;
    private final List<SpellEntry> spellEntries = new ArrayList<>();
    private int scrollOffset = 0;
    private String searchText = "";
    private SpellMenuLayout layout;
    @Nullable
    private ThemedTextField searchBox;

    /** Whether the known-but-not-castable spells are unfolded under their line at the end of the list. */
    private boolean showUnwritten = false;

    private int detailScroll = 0;
    /** Height the details took when last drawn, so the wheel knows how far it may scroll them. */
    private int detailContentH = 0;

    /** Spell under the cursor since the last press, promoted to {@link #draggingSpellId} on move. */
    @Nullable
    private String pressedSpellId = null;
    @Nullable
    private String draggingSpellId = null;
    private double pressX;
    private double pressY;
    /** Where the dragged spell was lifted from, so the thread has somewhere to start. */
    private int dragOriginX;
    private int dragOriginY;
    private boolean draggingScrollbar = false;

    /** The filter chips with the category each stands for (null = all), to re-judge after a sync. */
    private final List<ThemedChip> chips = new ArrayList<>();
    private final List<@Nullable SpellCategory> chipCategories = new ArrayList<>();
    /** {@link ClientSpellDataState#version()} the list was built from. */
    private long seenVersion = -1;

    public SpellMenuScreen() {
        super(Component.translatable("gui.wizards_and_beasts.spell_menu.title"));
    }

    /** Opens with {@code spellId} picked, its details showing. */
    public SpellMenuScreen(@Nullable String spellId) {
        this();
        this.selectedSpellId = spellId;
    }

    @Override
    protected void init() {
        super.init();
        List<@Nullable SpellCategory> filters = new ArrayList<>();
        filters.add(null);
        filters.addAll(List.of(SpellCategory.values()));
        int[] widths = new int[filters.size() + 1];
        List<Component> labels = new ArrayList<>(filters.size());
        for (int i = 0; i < filters.size(); i++) {
            SpellCategory c = filters.get(i);
            Component label = c == null
                    ? Component.translatable("gui.wizards_and_beasts.spell_menu.filter.all")
                    : SpellMenuRenderHelper.categoryName(c);
            labels.add(label);
            widths[chipPlace(i)] = ThemedChip.widthFor(font, label);
        }
        Component nearlyLabel = Component.translatable("gui.wizards_and_beasts.spell_menu.filter.nearly");
        widths[NEARLY_CHIP] = ThemedChip.widthFor(font, nearlyLabel);
        layout = SpellMenuLayout.of(width, height, widths);
        if (selectedSpellId == null) {
            PlayerSpellData data = ClientSpellDataState.get();
            selectedSpellId = data.getLoadoutSpell(data.getActiveSlot());
        }
        rebuildSpellList();
        reveal();
        findRelated();

        // Built once, at the layout's rectangles. Nothing below rebuilds widgets -- see the class doc.
        Rect s = layout.search();
        searchBox = new ThemedTextField(font, s.x(), s.y(), s.w(), s.h(),
                Component.translatable("gui.wizards_and_beasts.spell_menu.search"))
                .inkHint(Component.translatable("gui.wizards_and_beasts.spell_menu.search_hint"));
        searchBox.setValue(searchText);
        searchBox.setResponder(text -> {
            searchText = text;
            scrollOffset = 0;
            rebuildSpellList();
        });
        addRenderableWidget(searchBox);

        chips.clear();
        chipCategories.clear();
        for (int i = 0; i < filters.size(); i++) {
            SpellCategory c = filters.get(i);
            Rect r = layout.chips().get(chipPlace(i));
            ThemedChip chip = new ThemedChip(r.x(), r.y(), r.w(), r.h(), labels.get(i),
                    () -> setFilter(c, false), () -> !nearlyThere && filter == c);
            chips.add(chip);
            chipCategories.add(c);
            addRenderableWidget(chip);
        }
        Rect n = layout.chips().get(NEARLY_CHIP);
        addRenderableWidget(new ThemedChip(n.x(), n.y(), n.w(), n.h(), nearlyLabel,
                () -> setFilter(null, true), () -> nearlyThere));
        judgeChips();
        seenVersion = ClientSpellDataState.version();

        Rect k = layout.skills();
        addRenderableWidget(new ThemedButton(k.x(), k.y(), k.w(), k.h(),
                Component.translatable("gui.wizards_and_beasts.spell_menu.skills"),
                SkillScreenRouter::openForCurrentPlayer));
    }

    /**
     * Nothing is focused on open, so the number keys bind at once; the first letter typed focuses the
     * search box instead ({@link #charTyped}). Vanilla would focus the first widget, the search box,
     * and the number keys would type into it.
     */
    @Override
    protected void setInitialFocus() {
    }

    /**
     * A sync that lands while the screen is open -- a spell learned, a server refusal undoing a socket
     * this screen filled optimistically -- rebuilds the list. Without it the list stayed as it was when
     * the screen opened, and a refused bind looked accepted until the screen was reopened.
     */
    @Override
    public void tick() {
        super.tick();
        if (seenVersion != ClientSpellDataState.version()) {
            seenVersion = ClientSpellDataState.version();
            judgeChips();
            rebuildSpellList();
            findRelated();
        }
    }

    /** Where filter {@code i} (all, then the categories) stands among the chips, leaving room for "Nearly there". */
    private static int chipPlace(int i) {
        return i < NEARLY_CHIP ? i : i + 1;
    }

    /** A category the player knows nothing in cannot be picked: it would only show an empty list. */
    private void judgeChips() {
        for (int i = 0; i < chips.size(); i++) {
            SpellCategory c = chipCategories.get(i);
            chips.get(i).active = c == null || knownIn(c) > 0;
        }
        if (filter != null && knownIn(filter) == 0) {
            filter = null;
        }
    }

    // ── data ─────────────────────────────────────────────────────────────────

    /** Whether the list shows this spell at all: known, and castable by this player's heritage. */
    private static boolean listed(Spell spell, PlayerSpellData data) {
        return data.knowsSpell(spell.getId())
                && !ObscurialRules.isObscurialAbility(spell)
                && ObscurialRules.canHeritageUseSpell(ClientHeritageDataState.get(), spell);
    }

    private static int knownIn(SpellCategory category) {
        PlayerSpellData data = ClientSpellDataState.get();
        int n = 0;
        for (Spell spell : Spells.all()) {
            if (spell.getCategory() == category && listed(spell, data)) {
                n++;
            }
        }
        return n;
    }

    private void setFilter(@Nullable SpellCategory category, boolean nearly) {
        filter = category;
        nearlyThere = nearly;
        scrollOffset = 0;
        rebuildSpellList();
    }

    /**
     * The list: each category's castable spells under its heading, then -- folded into one line until opened --
     * the spells that are known but not castable yet. Those placeholders were a grey "Soon" row each, and with most
     * of the catalogue still unwritten they buried the spells a player can actually use. A search shows every
     * match unfolded, since it was asked for by name.
     */
    private void rebuildSpellList() {
        spellEntries.clear();
        PlayerSpellData data = ClientSpellDataState.get();
        String q = searchText.toLowerCase(Locale.ROOT).trim();
        boolean searching = !q.isEmpty();
        if (nearlyThere) {
            for (SheetCaches.KnownSpell known : SheetCaches.spellbook().nearlyThere()) {
                Spell spell = known.spell();
                if (known.tierProgress() > 0 && spell.isImplemented() && listed(spell, data) && matches(spell, q)) {
                    spellEntries.add(new SpellEntry(spell, spell.getCategory(), 0, known.left()));
                }
            }
            scrollOffset = MathUtils.clampInt(scrollOffset, 0, maxScroll());
            return;
        }
        List<SpellEntry> unwritten = new ArrayList<>();
        for (SpellCategory category : SpellCategory.values()) {
            if (filter != null && category != filter) {
                continue;
            }
            boolean headed = false;
            for (Spell spell : Spells.all()) {
                if (spell.getCategory() != category || !listed(spell, data)) {
                    continue;
                }
                if (!matches(spell, q)) {
                    continue;
                }
                if (!spell.isImplemented() && !searching) {
                    unwritten.add(new SpellEntry(spell, category, 0, -1));
                    continue;
                }
                // Headings only when every category is shown: under a filter the chip already says it.
                if (!headed && filter == null) {
                    spellEntries.add(new SpellEntry(null, category, 0, -1));
                }
                headed = true;
                spellEntries.add(new SpellEntry(spell, category, 0, -1));
            }
        }
        if (!unwritten.isEmpty()) {
            spellEntries.add(new SpellEntry(null, unwritten.get(0).category(), unwritten.size(), -1));
            if (showUnwritten) {
                spellEntries.addAll(unwritten);
            }
        }
        scrollOffset = MathUtils.clampInt(scrollOffset, 0, maxScroll());
    }

    /** Whether the search finds this spell, by its name or its id; an empty search finds every spell. */
    private static boolean matches(Spell spell, String query) {
        return query.isEmpty()
                || GuiText.resolve(spell.getDisplayName()).toLowerCase(Locale.ROOT).contains(query)
                || spell.getId().toLowerCase(Locale.ROOT).contains(query);
    }

    /** Index into {@link #spellEntries} of the folded-placeholders line under the cursor, or -1. */
    private int foldAt(double mouseX, double mouseY) {
        int row = layout.rowAt(mouseX, mouseY);
        if (row < 0) {
            return -1;
        }
        int idx = scrollOffset + row;
        return idx < spellEntries.size() && spellEntries.get(idx).folded() > 0 ? idx : -1;
    }

    /**
     * Opens a spell's card.
     *
     * @param take whether it is also taken in hand, to be put on the wand with the next click there
     */
    private void select(@Nullable String spellId, boolean take) {
        if (spellId != null && !spellId.equals(selectedSpellId)) {
            detailScroll = 0;
        }
        selectedSpellId = spellId;
        inHand = take && spellId != null;
        findRelated();
    }

    private void findRelated() {
        Spell spell = selectedSpellId == null ? null : Spells.byId(selectedSpellId);
        related = spell == null ? List.of() : SpellRelations.of(spell);
    }

    /** Scrolls the list to the picked spell's row, when the list has it and does not show it. */
    private void reveal() {
        for (int i = 0; i < spellEntries.size(); i++) {
            Spell spell = spellEntries.get(i).spell();
            if (spell != null && spell.getId().equals(selectedSpellId)) {
                scrollTo(i);
                return;
            }
        }
    }

    /** Brings list line {@code idx} into view. */
    private void scrollTo(int idx) {
        int visible = layout.visibleRows();
        if (idx < scrollOffset) {
            // One row more when a heading sits right above, so the pick keeps its category in view.
            scrollOffset = idx > 0 && spellEntries.get(idx - 1).spell() == null ? idx - 1 : idx;
        } else if (idx >= scrollOffset + visible) {
            scrollOffset = idx - visible + 1;
        }
        scrollOffset = MathUtils.clampInt(scrollOffset, 0, maxScroll());
    }

    private void assign(int slot, @Nullable String spellId) {
        // The one choke point every assignment passes through -- click, drag, keys -- so refusing a
        // placeholder spell once covers all of them. The server refuses the same assign independently;
        // this only keeps the local mirror from showing a socket filled before the sync undoes it.
        if (spellId != null) {
            Spell spell = Spells.byId(spellId);
            if (spell != null && !spell.isImplemented()) {
                return;
            }
        }
        ClientSpellDataState.get().setLoadoutSpell(slot, spellId);
        // The server reads a blank id as "clear this slot" -- see SpellAssignC2SPayload.handle.
        ClientPacketDistributor.sendToServer(new SpellAssignC2SPayload(slot, spellId == null ? "" : spellId));
    }

    private int maxScroll() {
        return Math.max(0, spellEntries.size() - layout.visibleRows());
    }

    /** Index into {@link #spellEntries} of the spell row under the cursor, or -1. Headings never match. */
    private int entryAt(double mouseX, double mouseY) {
        int row = layout.rowAt(mouseX, mouseY);
        if (row < 0) {
            return -1;
        }
        int idx = scrollOffset + row;
        return idx < spellEntries.size() && spellEntries.get(idx).spell() != null ? idx : -1;
    }

    /** The related spell under the cursor on the card, or null. Only what the card's window shows can be clicked. */
    private @Nullable String linkAt(double mouseX, double mouseY) {
        if (!layout.detail().inset(DETAIL_PAD).contains(mouseX, mouseY)) {
            return null;
        }
        for (SpellMenuRenderHelper.Link link : links) {
            if (link.at().contains(mouseX, mouseY)) {
                return link.spellId();
            }
        }
        return null;
    }

    /** The first socket holding {@code spellId}, or -1. */
    private static int boundSlot(String spellId) {
        PlayerSpellData data = ClientSpellDataState.get();
        for (int i = 0; i < 4; i++) {
            if (spellId.equals(data.getLoadoutSpell(i))) {
                return i;
            }
        }
        return -1;
    }

    private static List<Integer> boundSlots(String spellId) {
        PlayerSpellData data = ClientSpellDataState.get();
        List<Integer> out = new ArrayList<>(4);
        for (int i = 0; i < 4; i++) {
            if (spellId.equals(data.getLoadoutSpell(i))) {
                out.add(i);
            }
        }
        return out;
    }

    // ── input ────────────────────────────────────────────────────────────────

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        int slot = layout.slotAt(mouseX, mouseY);
        if (slot >= 0) {
            setFocused(null);
            if (button == 1) {
                assign(slot, null);
                return true;
            }
            if (button == 0) {
                String there = ClientSpellDataState.get().getLoadoutSpell(slot);
                if (inHand) {
                    assign(slot, selectedSpellId);
                    inHand = false;
                } else if (there != null) {
                    select(there, false);
                    reveal();
                }
                return true;
            }
        }

        if (button == 0) {
            int fold = foldAt(mouseX, mouseY);
            if (fold >= 0) {
                setFocused(null);
                showUnwritten = !showUnwritten;
                rebuildSpellList();
                return true;
            }
            int idx = entryAt(mouseX, mouseY);
            if (idx >= 0) {
                setFocused(null);
                Spell spell = spellEntries.get(idx).spell();
                select(spell.getId(), spell.isImplemented());
                if (spell.isImplemented()) {
                    // Placeholder spells are selectable so their details can be read, but never
                    // draggable: a ghost that can only be dropped onto a refusal is worse than none.
                    pressedSpellId = spell.getId();
                    pressX = mouseX;
                    pressY = mouseY;
                    dragOriginX = (int) mouseX;
                    dragOriginY = (int) mouseY;
                }
                return true;
            }
            String link = linkAt(mouseX, mouseY);
            if (link != null) {
                setFocused(null);
                select(link, false);
                reveal();
                return true;
            }
            if (maxScroll() > 0 && layout.scrollbar().contains(mouseX, mouseY)) {
                draggingScrollbar = true;
                dragScrollbar(mouseY);
                return true;
            }
        }
        return super.mouseClicked(event, isDoubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        double mouseX = event.x();
        double mouseY = event.y();
        if (draggingScrollbar) {
            dragScrollbar(mouseY);
            return true;
        }
        if (pressedSpellId != null && draggingSpellId == null) {
            double dx = mouseX - pressX;
            double dy = mouseY - pressY;
            if (dx * dx + dy * dy >= DRAG_THRESHOLD_PX * DRAG_THRESHOLD_PX) {
                draggingSpellId = pressedSpellId;
            }
        }
        if (draggingSpellId != null) {
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        draggingScrollbar = false;
        if (draggingSpellId != null) {
            int slot = layout.slotAt(event.x(), event.y());
            if (slot >= 0) {
                assign(slot, draggingSpellId);
            }
            // Released anywhere else: the drag is cancelled, which the hint said while it was held.
            draggingSpellId = null;
            pressedSpellId = null;
            return true;
        }
        pressedSpellId = null;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (layout.detail().contains(mouseX, mouseY)) {
            int max = Math.max(0, detailContentH - (layout.detail().h() - 2 * DETAIL_PAD));
            detailScroll = MathUtils.clampInt((int) (detailScroll - scrollY * DETAIL_SCROLL_STEP), 0, max);
            return true;
        }
        scrollOffset = MathUtils.clampInt((int) (scrollOffset - scrollY), 0, maxScroll());
        return true;
    }

    private void dragScrollbar(double mouseY) {
        Rect bar = layout.scrollbar();
        double fraction = (mouseY - bar.y()) / Math.max(1, bar.h());
        scrollOffset = MathUtils.clampInt((int) Math.round(fraction * maxScroll()), 0, maxScroll());
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_UP) {
            moveSelection(key == GLFW.GLFW_KEY_DOWN ? 1 : -1);
            return true;
        }
        boolean typing = searchBox != null && searchBox.isFocused();
        if (!typing && key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_4 && selectedSpellId != null) {
            assign(key - GLFW.GLFW_KEY_1, selectedSpellId);
            inHand = false;
            return true;
        }
        return super.keyPressed(event);
    }

    /** A letter typed with nothing focused starts a search, so the list can be searched without aiming. */
    @Override
    public boolean charTyped(CharacterEvent event) {
        if (searchBox != null && getFocused() == null && Character.isLetter(event.codepoint())) {
            setFocused(searchBox);
            return searchBox.charTyped(event);
        }
        return super.charTyped(event);
    }

    /** Up/down through the spells in the list (headings skipped), keeping the pick on screen. */
    private void moveSelection(int delta) {
        List<Integer> spellRows = new ArrayList<>();
        int current = -1;
        for (int i = 0; i < spellEntries.size(); i++) {
            Spell spell = spellEntries.get(i).spell();
            if (spell != null) {
                if (spell.getId().equals(selectedSpellId)) {
                    current = spellRows.size();
                }
                spellRows.add(i);
            }
        }
        if (spellRows.isEmpty()) {
            return;
        }
        int next = current < 0 ? (delta > 0 ? 0 : spellRows.size() - 1)
                : MathUtils.clampInt(current + delta, 0, spellRows.size() - 1);
        int idx = spellRows.get(next);
        select(spellEntries.get(idx).spell().getId(), true);
        scrollTo(idx);
    }

    // ── painting ─────────────────────────────────────────────────────────────

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderMenuBackground(graphics);
        renderFrame(graphics);
        boolean nameTruncated = renderList(graphics, mouseX, mouseY);
        renderScrollbar(graphics);
        renderWand(graphics, mouseX, mouseY);
        renderDetail(graphics, mouseX, mouseY);
        renderHint(graphics, mouseX, mouseY);

        super.render(graphics, mouseX, mouseY, partialTick);

        renderTooltips(graphics, mouseX, mouseY, nameTruncated);
        renderDragGhost(graphics, mouseX, mouseY);
    }

    /**
     * The desk and the three things lying on it (GUI redesign A, 2026-12-15): the book page the known spells are
     * written on, the open wand box with the sockets seated in its velvet, and the picked spell's index card. The
     * layout is {@link SpellMenuLayout}'s, unchanged; only the material each region is drawn in is.
     */
    private void renderFrame(GuiGraphics g) {
        Rect p = layout.panel();
        McStylePanel.drawTiled(g, DESK, p.x(), p.y(), p.w(), p.h(), 32);
        g.fill(p.x(), p.y(), p.right(), p.y() + 1, DESK_EDGE);
        g.fill(p.x(), p.bottom() - 1, p.right(), p.bottom(), DESK_EDGE);
        g.fill(p.x(), p.y(), p.x() + 1, p.bottom(), DESK_EDGE);
        g.fill(p.right() - 1, p.y(), p.right(), p.bottom(), DESK_EDGE);
        Rect t = layout.title();
        GuiText.drawFitted(g, font, title.getString().toUpperCase(Locale.ROOT), t.x(), t.y() + 3, t.w(), DESK_INK);
        Rect c = layout.content();
        g.fill(c.x(), layout.ruleY(), c.right(), layout.ruleY() + 1, DESK_RULE);

        Rect lib = layout.library();
        g.fill(lib.x() + 2, lib.y() + 2, lib.right() + 2, lib.bottom() + 2, DESK_SHADOW);
        McStylePanel.drawNineSlice(g, PAGE, lib.x(), lib.y(), lib.w(), lib.h(), 32, 5);

        Rect box = velvetBox();
        McStylePanel.drawNineSlice(g, VELVET, box.x(), box.y(), box.w(), box.h(), 32, 6);
        if (!layout.bindings().isEmpty()) {
            Rect first = layout.bindings().get(0);
            Rect last = layout.bindings().get(layout.bindings().size() - 1);
            McStylePanel.drawThemedSlip(g, first.x() - 2, first.y() - 3, first.w() + 4, last.bottom() - first.y() + 6);
        }

        Rect d = layout.detail();
        g.fill(d.x() + 2, d.y() + 2, d.right() + 2, d.bottom() + 2, DESK_SHADOW);
        McStylePanel.drawNineSlice(g, CARD, d.x(), d.y(), d.w(), d.h(), 32, 6);
    }

    /** The open wand box: the diamond and its pips, with a rim around them, inside the wand column. */
    private Rect velvetBox() {
        Rect w = layout.wand();
        Rect up = layout.sockets().get(0);
        Rect down = layout.sockets().get(2);
        Rect right = layout.sockets().get(1);
        int top = Math.max(w.y(), up.y() - 12);
        // Down to just under the bottom socket's pips; the bound-spell slip starts there in the wide arrangement.
        int bottom = Math.min(w.bottom(), down.bottom() + 11);
        // Wide: the whole column. Stacked: only the diamond, since the bound-spell rows sit beside it.
        int x1 = layout.mode() == SpellMenuLayout.Mode.WIDE ? w.right() : Math.min(w.right(), right.right() + 6);
        return new Rect(w.x(), top, x1 - w.x(), bottom - top);
    }

    /** Returns whether the hovered row's name was shortened, for its tooltip. */
    private boolean renderList(GuiGraphics g, int mouseX, int mouseY) {
        Rect list = layout.list();
        if (spellEntries.isEmpty()) {
            boolean searching = !searchText.isBlank();
            if (nearlyThere && !searching) {
                Ui.emptyState(g, font, S, list,
                        Component.translatable("gui.wizards_and_beasts.spell_menu.empty_nearly"),
                        Component.translatable("gui.wizards_and_beasts.spell_menu.empty_nearly_hint"));
                return false;
            }
            Ui.emptyState(g, font, S, list,
                    Component.translatable(searching ? "gui.wizards_and_beasts.spell_menu.empty"
                            : "gui.wizards_and_beasts.spell_menu.empty_none"),
                    searching ? null : Component.translatable("gui.wizards_and_beasts.spell_menu.empty_none_hint"));
            return false;
        }
        int hovered = draggingSpellId == null ? entryAt(mouseX, mouseY) : -1;
        boolean truncatedUnderMouse = false;
        int visible = Math.min(layout.visibleRows(), spellEntries.size() - scrollOffset);
        // Rows are whole by construction (the list is a whole number of rows tall), so no scissor is
        // needed for them; the scissor guards the icon blits against a future change to that.
        g.enableScissor(list.x(), list.y(), list.right(), list.bottom());
        for (int v = 0; v < visible; v++) {
            int idx = scrollOffset + v;
            SpellEntry entry = spellEntries.get(idx);
            Rect r = layout.row(v);
            if (entry.folded() > 0) {
                SpellMenuRenderHelper.renderFold(g, font, r, entry.folded(), showUnwritten,
                        layout.rowAt(mouseX, mouseY) == v && draggingSpellId == null);
                continue;
            }
            if (entry.spell() == null) {
                SpellMenuRenderHelper.renderHeader(g, font, entry.category(), r);
                continue;
            }
            String id = entry.spell().getId();
            boolean truncated = SpellMenuRenderHelper.renderRow(g, font, entry.spell(), r, idx == hovered,
                    id.equals(selectedSpellId), id.equals(draggingSpellId), boundSlot(id),
                    entry.left() < 0 ? null
                            : Component.translatable("gui.wizards_and_beasts.spell_menu.to_go", entry.left()));
            if (idx == hovered) {
                truncatedUnderMouse = truncated;
            }
        }
        g.disableScissor();
        return truncatedUnderMouse;
    }

    /** A groove in the well with the wax ribbon, only when the list is longer than its well. */
    private void renderScrollbar(GuiGraphics g) {
        int max = maxScroll();
        if (max <= 0) {
            return;
        }
        Rect bar = layout.scrollbar();
        g.fill(bar.x() + 1, bar.y(), bar.right() - 1, bar.bottom(), WizardsPalette.PAGE_DEEP);
        int thumbH = Math.max(10, bar.h() * layout.visibleRows() / Math.max(1, spellEntries.size()));
        int thumbY = bar.y() + (bar.h() - thumbH) * scrollOffset / max;
        g.fill(bar.x() + 1, thumbY, bar.right() - 1, thumbY + thumbH, WizardsPalette.WAX);
    }

    /**
     * The diamond: channels first, then the hub, then the sockets on top, so the channels tuck under
     * the metal. A filled socket shows its spell's icon inside a ring of its category's hue and its
     * proficiency pips under it; an empty one shows the chevron of the direction it answers to.
     */
    private void renderWand(GuiGraphics g, int mouseX, int mouseY) {
        Minecraft mc = Minecraft.getInstance();
        PlayerSpellData data = ClientSpellDataState.get();
        float age = mc.level == null ? 0f : mc.level.getGameTime() % 100000L;
        int hovered = layout.slotAt(mouseX, mouseY);

        for (int i = 0; i < 4; i++) {
            Rect s = layout.sockets().get(i);
            String spellId = data.getLoadoutSpell(i);
            SpellSigilRenderer.leyLine(g, layout.hubX(), layout.hubY(), s.x() + s.w() / 2, s.y() + s.h() / 2,
                    spellId != null, accentOf(spellId), age);
        }
        SpellSigilRenderer.hub(g, layout.hubX(), layout.hubY(), 5, age);

        for (int i = 0; i < 4; i++) {
            Rect s = layout.sockets().get(i);
            String spellId = data.getLoadoutSpell(i);
            boolean over = i == hovered;
            SpellSigilRenderer.socket(g, s.x(), s.y(), s.w(), spellId != null, over,
                    over && draggingSpellId != null, accentOf(spellId), age);
            if (spellId != null) {
                int icon = 16;
                g.blitSprite(RenderPipelines.GUI_TEXTURED, WandHudSprites.menuIcon(spellId),
                        s.x() + (s.w() - icon) / 2, s.y() + (s.h() - icon) / 2, icon, icon);
                SpellSigilRenderer.proficiencyPips(g, s.x(), s.y(), s.w(),
                        SpellMenuRenderHelper.proficiencyPips(spellId));
            } else {
                Ui.arrow(g, i, s.x() + (s.w() - Ui.ARROW) / 2, s.y() + (s.h() - Ui.ARROW) / 2,
                        WizardsPalette.PAGE_INK_2);
            }
        }

        for (int i = 0; i < layout.bindings().size(); i++) {
            String spellId = data.getLoadoutSpell(i);
            SpellMenuRenderHelper.renderBinding(g, font, i, layout.bindings().get(i),
                    spellId == null ? null : Spells.byId(spellId),
                    i == hovered && draggingSpellId == null, i == hovered && draggingSpellId != null);
        }
    }

    /**
     * A filled socket is read by hue. The category hues were picked for a dark plate and several all but
     * vanish on paper, so the hue is clamped to the 3 : 1 a ring or a line needs against the page.
     */
    private static int accentOf(@Nullable String spellId) {
        Spell spell = spellId == null ? null : Spells.byId(spellId);
        return spell == null ? WizardsPalette.PAGE_INK_2
                : UiContrast.readableOn(spell.getCategory().getColor(), WizardsPalette.PAGE, UiContrast.AA_LARGE);
    }

    /**
     * The details card, clipped to its well and scrolled by the wheel when it is taller. Empty until a
     * spell is picked, and then it says what it will show.
     */
    private void renderDetail(GuiGraphics g, int mouseX, int mouseY) {
        links.clear();
        Rect area = layout.detail().inset(DETAIL_PAD);
        Spell spell = selectedSpellId == null ? null : Spells.byId(selectedSpellId);
        if (spell == null) {
            detailContentH = 0;
            Ui.emptyState(g, font, S, area,
                    Component.translatable("gui.wizards_and_beasts.spell_menu.no_selection"),
                    Component.translatable("gui.wizards_and_beasts.spell_menu.no_selection_hint"));
            return;
        }
        int max = Math.max(0, detailContentH - area.h());
        detailScroll = MathUtils.clampInt(detailScroll, 0, max);
        g.enableScissor(area.x(), area.y(), area.right(), area.bottom());
        int top = area.y() - detailScroll;
        int bottom = SpellMenuRenderHelper.renderDetail(g, font, spell, area, top, boundSlots(spell.getId()),
                related, links, mouseX, mouseY);
        g.disableScissor();
        detailContentH = bottom - top;

        if (detailContentH > area.h()) {
            // A hairline track on the card's right edge: there is more below, and roughly how much.
            int x = layout.detail().right() - 3;
            int trackTop = area.y();
            g.fill(x, trackTop, x + 1, area.bottom(), WizardsPalette.PAGE_DEEP);
            int thumbH = Math.max(8, area.h() * area.h() / detailContentH);
            int thumbY = trackTop + (area.h() - thumbH) * detailScroll / Math.max(1, detailContentH - area.h());
            g.fill(x, thumbY, x + 1, thumbY + thumbH, WizardsPalette.WAX);
        }
    }

    /**
     * The one line of instruction, and it follows what you are doing: what a drag will do on release
     * where you are holding it, how to bind what you picked, or how to start.
     */
    private void renderHint(GuiGraphics g, int mouseX, int mouseY) {
        Component hint;
        if (draggingSpellId != null) {
            int slot = layout.slotAt(mouseX, mouseY);
            hint = slot >= 0
                    ? Component.translatable("gui.wizards_and_beasts.spell_menu.hint_drop_on",
                    Component.translatable("gui.wizards_and_beasts.spell_menu.slot." + SLOT_KEYS[slot]))
                    : Component.translatable("gui.wizards_and_beasts.spell_menu.hint_drop_cancel");
        } else if (selectedSpellId != null) {
            Spell spell = Spells.byId(selectedSpellId);
            hint = Component.translatable(spell != null && !spell.isImplemented()
                    ? "gui.wizards_and_beasts.spell_menu.hint_unavailable"
                    : inHand ? "gui.wizards_and_beasts.spell_menu.hint_picked"
                    : "gui.wizards_and_beasts.spell_menu.hint_assign");
        } else {
            hint = Component.translatable("gui.wizards_and_beasts.spell_menu.hint_pick");
        }
        Rect r = layout.hint();
        String text = UiText.fit(font, hint.getString(), r.w());
        g.drawString(font, text, r.x() + (r.w() - font.width(text)) / 2, r.y(), DESK_INK_2, false);
    }

    private void renderTooltips(GuiGraphics g, int mouseX, int mouseY, boolean nameTruncated) {
        if (draggingSpellId != null) {
            return;
        }
        int slot = layout.slotAt(mouseX, mouseY);
        if (slot >= 0) {
            String spellId = ClientSpellDataState.get().getLoadoutSpell(slot);
            Spell spell = spellId == null ? null : Spells.byId(spellId);
            Component direction = Component.translatable("gui.wizards_and_beasts.spell_menu.slot." + SLOT_KEYS[slot]);
            if (spell == null) {
                UiTooltips.show(g, font, Component.translatable("gui.wizards_and_beasts.spell_menu.socket_empty", direction),
                        List.of(Component.translatable("gui.wizards_and_beasts.spell_menu.socket_empty_hint")),
                        mouseX, mouseY);
            } else {
                UiTooltips.show(g, font, Component.literal(GuiText.resolve(spell.getDisplayName())),
                        List.of(SpellMenuRenderHelper.categoryName(spell.getCategory()),
                                Component.translatable("gui.wizards_and_beasts.spell_menu.socket_filled_hint", direction)),
                        mouseX, mouseY);
            }
            return;
        }
        int idx = entryAt(mouseX, mouseY);
        if (idx >= 0 && nameTruncated) {
            Spell spell = spellEntries.get(idx).spell();
            UiTooltips.show(g, font, Component.literal(GuiText.resolve(spell.getDisplayName())), mouseX, mouseY);
        }
    }

    /**
     * The spell on the end of a thread. Full strength over a socket that will take it, faded anywhere a
     * release would cancel -- with the hint line saying which, so the fade is not the only cue.
     */
    private void renderDragGhost(GuiGraphics g, int mouseX, int mouseY) {
        if (draggingSpellId == null) {
            return;
        }
        boolean overSocket = layout.slotAt(mouseX, mouseY) >= 0;
        SpellSigilRenderer.dragThread(g, dragOriginX, dragOriginY, mouseX, mouseY, accentOf(draggingSpellId));
        int card = 22;
        Ui.inset(g, S, mouseX - card / 2, mouseY - card / 2, card, card);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, WandHudSprites.menuIcon(draggingSpellId),
                mouseX - 8, mouseY - 8, 16, 16, overSocket ? 1.0f : 0.55f);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /**
     * A list line: a spell, a category heading ({@code spell} null), or the fold over the spells not castable yet
     * ({@code spell} null, {@code folded} their count).
     *
     * @param left good casts to the next tier, said on the row under "Nearly there"; -1 elsewhere
     */
    public record SpellEntry(@Nullable Spell spell, SpellCategory category, int folded, int left) {
    }
}
