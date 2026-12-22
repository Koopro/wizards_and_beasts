package at.koopro.wizardsandbeasts.client.brew.gui;

import at.koopro.wizardsandbeasts.brew.Brew;
import at.koopro.wizardsandbeasts.brew.knowledge.BrewKnowledgeS2CPayload;
import at.koopro.wizardsandbeasts.brew.knowledge.KnownRecipesView;
import at.koopro.wizardsandbeasts.brew.page.BrewNeeds;
import at.koopro.wizardsandbeasts.brew.page.BrewStepText;
import at.koopro.wizardsandbeasts.brew.prep.PrepStacks;
import at.koopro.wizardsandbeasts.brew.process.BrewProcedure;
import at.koopro.wizardsandbeasts.brew.process.BrewStep;
import at.koopro.wizardsandbeasts.brew.process.Ingredients;
import at.koopro.wizardsandbeasts.brew.process.PrepForm;
import at.koopro.wizardsandbeasts.client.brew.ClientBrewData;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.ui.BookChrome;
import at.koopro.wizardsandbeasts.client.gui.ui.Ui;
import at.koopro.wizardsandbeasts.client.gui.ui.UiSurface;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedChip;
import at.koopro.wizardsandbeasts.registry.ModDataComponents;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The brewing log: an apothecary's notebook in green bookcloth. The left page lists potions, the ones you know or the
 * ones still to learn, each a bottle in its colour with one line that says what matters: whether you can brew it now
 * and how many things are missing, or which book teaches it. The right page is the chosen recipe: what it does, its
 * ingredients with a tick for what you carry, and the steps in order, as the board beside the cauldron has them
 * ({@link BrewStepText}, one writer for both).
 *
 * <p>Read-only over what the server already sends: {@link KnownRecipesView} (known recipes, the count of batches, the
 * grades still lacking) and the synced recipes ({@link ClientBrewData}). What you carry is read from your own
 * inventory twice a second.
 */
@NullMarked
public final class BrewingLogScreen extends Screen {

    private static final String KEY = "gui.wizards_and_beasts.brewing_log.";
    private static final String POT_KEY = "item.wizards_and_beasts.potion_recipes.tier.";
    private static final UiSurface S = UiSurface.PAGE;
    static final int W = 320;
    static final int H = 200;
    private static final int PAD = 8;
    private static final int ROW_H = 25;
    private static final int LIST_TOP = 32;
    private static final int FOOT_H = 14;
    private static final int ING_H = 16;
    private static final int NUMBER_W = 14;
    private static final int REFRESH_TICKS = 10;

    /** One recipe as the page needs it, worked out when the list or the inventory changes rather than every frame. */
    private record Entry(BrewKnowledgeS2CPayload.Line line, Component name, int colour, List<BrewStep> steps,
                         List<BrewNeeds.Need> needs, List<Boolean> met, @Nullable Component barred, Component status,
                         boolean ready) {
    }

    private boolean showKnown = true;
    private @Nullable String selected;
    private List<Entry> entries = List.of();
    private int knownCount;
    private int scroll;
    private int detailScroll;
    private int detailOverflow;
    private int age;
    private int left;
    private int top;

    public BrewingLogScreen() {
        super(Component.translatable(KEY + "title"));
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        int cx = listX();
        for (boolean known : new boolean[]{true, false}) {
            Component label = Component.translatable(KEY + (known ? "known" : "to_learn"));
            int w = ThemedChip.widthFor(font, label);
            addRenderableWidget(new ThemedChip(cx, top + BookChrome.BORDER + 4, w, 13, label, () -> {
                showKnown = known;
                selected = null;
                scroll = 0;
                detailScroll = 0;
                refresh();
            }, () -> showKnown == known));
            cx += w + 3;
        }
        refresh();
    }

    @Override
    public void tick() {
        if (++age % REFRESH_TICKS == 0) {
            refresh();
        }
    }

    // -- what the pages say ----------------------------------------------------------------------

    private void refresh() {
        Map<String, BrewProcedure> recipes = new HashMap<>();
        ClientBrewData.recipes().forEach(p -> recipes.put(p.id(), p));
        List<Entry> out = new ArrayList<>();
        int known = 0;
        for (BrewKnowledgeS2CPayload.Line line : KnownRecipesView.lines()) {
            boolean knows = KnownRecipesView.knows(line.recipe());
            if (knows) {
                known++;
            }
            if (knows == showKnown) {
                out.add(entry(line, recipes.get(line.recipe())));
            }
        }
        out.sort(Comparator.comparing(e -> e.name().getString().toLowerCase(Locale.ROOT)));
        knownCount = known;
        entries = List.copyOf(out);
        if (indexOfSelected() < 0) {
            selected = entries.isEmpty() ? null : entries.getFirst().line().recipe();
            detailScroll = 0;
        }
    }

    private Entry entry(BrewKnowledgeS2CPayload.Line line, @Nullable BrewProcedure recipe) {
        Brew brew = ClientBrewData.brew(line.output());
        Component name = brew == null ? Component.literal(line.recipe()) : Component.translatable(brew.displayName());
        int colour = brew == null ? WizardsPalette.PAGE_INK_3 : 0xFF000000 | brew.color();
        List<BrewStep> steps = recipe == null ? List.of() : recipe.steps();
        List<BrewNeeds.Need> needs = BrewNeeds.of(steps);
        if (!showKnown) {
            List<String> books = KnownRecipesView.taughtIn(line.recipe());
            Component where = books.isEmpty() ? Component.translatable(KEY + "in_lesson")
                    : Component.translatable(KEY + "in_book", bookName(books.getFirst()));
            return new Entry(line, name, colour, steps, needs, List.of(), null, where, false);
        }
        List<Boolean> met = BrewNeeds.met(needs, this::carried);
        int missing = (int) met.stream().filter(m -> !m).count();
        Component barred = KnownRecipesView.barred(line.recipe());
        Component status = barred != null ? Component.translatable(KEY + "barred")
                : missing == 0 ? Component.translatable(KEY + "ready")
                : missing == 1 ? Component.translatable(KEY + "missing.one")
                : Component.translatable(KEY + "missing", missing);
        return new Entry(line, name, colour, steps, needs, met, barred, status, barred == null && missing == 0);
    }

    private int carried(String wanted, PrepForm prep) {
        if (minecraft == null || minecraft.player == null) {
            return 0;
        }
        Inventory inventory = minecraft.player.getInventory();
        int count = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.isEmpty() || PrepStacks.form(stack) != prep) {
                continue;
            }
            Set<String> tags = wanted.startsWith("#")
                    ? stack.getTags().map(t -> t.location().toString()).collect(Collectors.toSet()) : Set.of();
            if (Ingredients.matches(wanted, BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), tags)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    private static Component bookName(String path) {
        return BrewStepText.itemName(path.contains(":") ? path : "wizards_and_beasts:" + path);
    }

    private int indexOfSelected() {
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).line().recipe().equals(selected)) {
                return i;
            }
        }
        return -1;
    }

    // -- geometry --------------------------------------------------------------------------------

    private int listX() {
        return BookChrome.leftPageX(left) + PAD;
    }

    private static int listW() {
        return BookChrome.pageW(W) - 2 * PAD - 4;
    }

    private static int visibleRows() {
        return (H - BookChrome.BORDER - LIST_TOP - FOOT_H) / ROW_H;
    }

    private int detailX() {
        return BookChrome.rightPageX(left, W) + PAD;
    }

    private static int detailW() {
        return BookChrome.pageW(W) - PAD - BookChrome.RIBBON_INSET - 4;
    }

    private int detailTop() {
        return top + BookChrome.BORDER + 4;
    }

    private int detailBottom() {
        return top + H - BookChrome.BORDER - 4;
    }

    // -- drawing ---------------------------------------------------------------------------------

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        BookChrome.draw(g, BookChrome.BREWING_LOG, left, top, W, H);
        super.render(g, mouseX, mouseY, partialTick);
        drawList(g, mouseX, mouseY);
        int i = indexOfSelected();
        if (i >= 0) {
            g.enableScissor(detailX() - 1, detailTop(), detailX() + detailW() + 1, detailBottom());
            int end = drawDetail(g, entries.get(i), detailTop() - detailScroll);
            g.disableScissor();
            detailOverflow = Math.max(0, end + detailScroll - detailBottom());
            detailScroll = Mth.clamp(detailScroll, 0, detailOverflow);
            drawScrollMark(g);
        }
    }

    private void drawList(GuiGraphics g, int mouseX, int mouseY) {
        int x = listX();
        int w = listW();
        UiText.drawRight(g, font, S, Component.translatable(KEY + "caption", knownCount, KnownRecipesView.lines().size()),
                x + w, top + BookChrome.BORDER + 7, S.ink3());
        Ui.hairline(g, S, x, top + LIST_TOP - 6, w);
        int foot = top + H - BookChrome.BORDER - 11;
        UiText.drawFit(g, font, S, Component.translatable(KEY + "brewed", KnownRecipesView.brewed()), x, foot, w - 36,
                S.ink3());
        if (entries.isEmpty()) {
            Ui.emptyState(g, font, S, new Ui.Rect(x, top + LIST_TOP, w, visibleRows() * ROW_H),
                    Component.translatable(KEY + (showKnown ? "empty.known" : "empty.to_learn")),
                    Component.translatable(KEY + (showKnown ? "empty.known.hint" : "empty.to_learn.hint")));
            return;
        }
        int rows = visibleRows();
        scroll = Mth.clamp(scroll, 0, Math.max(0, entries.size() - rows));
        for (int r = 0; r < rows && scroll + r < entries.size(); r++) {
            Entry e = entries.get(scroll + r);
            int ry = top + LIST_TOP + r * ROW_H;
            boolean over = rowAt(mouseX, mouseY) == scroll + r;
            if (e.line().recipe().equals(selected)) {
                g.fill(x - 2, ry - 2, x + w + 2, ry + ROW_H - 3, S.selectWash());
                g.fill(x - 2, ry - 2, x - 1, ry + ROW_H - 3, WizardsPalette.PAGE_RUBRIC);
            } else if (over) {
                g.fill(x - 2, ry - 2, x + w + 2, ry + ROW_H - 3, S.hoverWash());
            }
            bottle(g, x + 3, ry + 1, e.colour(), showKnown);
            UiText.drawFit(g, font, S, e.name(), x + 18, ry, w - 18, S.ink());
            UiText.drawFit(g, font, S, e.status(), x + 18, ry + 10, w - 18,
                    e.ready() ? WizardsPalette.PAGE_GOOD : S.ink2());
        }
        if (entries.size() > rows) {
            UiText.drawRight(g, font, S, Component.literal((scroll + rows) + "/" + entries.size()), x + w, foot, S.ink3());
        }
    }

    /** A stoppered bottle in the potion's colour; empty for a recipe not yet learned. */
    private static void bottle(GuiGraphics g, int x, int y, int colour, boolean known) {
        g.fill(x + 2, y, x + 6, y + 3, WizardsPalette.GILT_DARK);
        g.fill(x, y + 3, x + 8, y + 17, WizardsPalette.PAGE_INK);
        g.fill(x + 1, y + 4, x + 7, y + 16, known ? colour : WizardsPalette.PAGE_LIGHT);
        if (known) {
            g.fill(x + 2, y + 5, x + 3, y + 11, 0xFFF4EAD0);
        }
    }

    /** Draws the chosen recipe from {@code y} down and returns where it ends. */
    private int drawDetail(GuiGraphics g, Entry e, int y) {
        int x = detailX();
        int w = detailW();
        y = UiText.drawWrapped(g, font, S, UiText.Role.HEADING, e.name(), x, y + 2, w, 2);
        Ui.hairline(g, S, x, y, w);
        y += 5;
        Brew brew = ClientBrewData.brew(e.line().output());
        String flavour = brew == null ? null : brew.flavorText();
        if (flavour != null && !flavour.isEmpty()) {
            y = UiText.drawWrapped(g, font, S, UiText.Role.LABEL, Component.translatable(flavour), x, y, w, 5) + 2;
        }
        if (!showKnown) {
            List<String> books = KnownRecipesView.taughtIn(e.line().recipe());
            Component where = books.isEmpty() ? Component.translatable(KEY + "learn.elsewhere")
                    : Component.translatable(KEY + "learn.book", bookName(books.getFirst()));
            return UiText.drawWrapped(g, font, S, UiText.Role.BODY, where, x, y + 2, w, 5);
        }
        if (e.barred() != null) {
            y = UiText.drawWrapped(g, font, S, UiText.Role.HEADING, e.barred(), x, y, w, 3) + 2;
        }
        for (int i = 0; i < e.needs().size(); i++) {
            BrewNeeds.Need need = e.needs().get(i);
            ItemStack icon = BrewStepText.stack(need.item());
            if (!icon.isEmpty()) {
                if (need.prep() != PrepForm.RAW) {
                    icon.set(ModDataComponents.PREP_FORM.get(), need.prep());
                }
                g.renderItem(icon, x - 1, y);
            }
            Component name = BrewStepText.itemName(need.item());
            UiText.drawFit(g, font, S, need.count() == 1 ? name : Component.translatable(KEY + "count", need.count(), name),
                    x + 18, y + 4, w - 30, S.ink());
            tickBox(g, x + w - 9, y + 4, e.met().get(i));
            y += ING_H;
        }
        Ui.hairline(g, S, x, y + 2, w);
        y += 7;
        for (int i = 0; i < e.steps().size(); i++) {
            BrewStep step = e.steps().get(i);
            g.drawString(font, Integer.toString(i + 1), x, y, WizardsPalette.PAGE_RUBRIC, false);
            y = UiText.drawWrapped(g, font, S, UiText.Role.BODY, BrewStepText.line(step), x + NUMBER_W, y,
                    w - NUMBER_W, 3);
        }
        String pot = e.line().tier().toLowerCase(Locale.ROOT);
        return UiText.drawWrapped(g, font, S, UiText.Role.LABEL, pot.equals("any")
                ? Component.translatable(KEY + "cauldron.any")
                : Component.translatable(KEY + "cauldron.needs", Component.translatable(POT_KEY + pot)), x, y + 3, w, 2);
    }

    private static void tickBox(GuiGraphics g, int x, int y, boolean ticked) {
        g.fill(x, y, x + 8, y + 8, WizardsPalette.PAGE_INK_2);
        g.fill(x + 1, y + 1, x + 7, y + 7, WizardsPalette.PAGE_LIGHT);
        if (ticked) {
            int ink = WizardsPalette.PAGE_GOOD;
            g.fill(x + 2, y + 3, x + 3, y + 5, ink);
            g.fill(x + 3, y + 4, x + 4, y + 6, ink);
            g.fill(x + 4, y + 3, x + 5, y + 5, ink);
            g.fill(x + 5, y + 2, x + 6, y + 4, ink);
        }
    }

    /** A thin rule in the margin that shows how far down a long recipe is; nothing when all of it fits. */
    private void drawScrollMark(GuiGraphics g) {
        if (detailOverflow <= 0) {
            return;
        }
        int x = detailX() + detailW() + 2;
        int h = detailBottom() - detailTop();
        int mark = Math.max(12, h * h / (h + detailOverflow));
        int y = detailTop() + (h - mark) * detailScroll / detailOverflow;
        g.fill(x, y, x + 1, y + mark, S.ink3());
    }

    // -- input -----------------------------------------------------------------------------------

    private int rowAt(double mouseX, double mouseY) {
        int x = listX();
        int y0 = top + LIST_TOP - 2;
        if (mouseX < x - 2 || mouseX >= x + listW() + 2 || mouseY < y0) {
            return -1;
        }
        int r = (int) ((mouseY - y0) / ROW_H);
        int i = scroll + r;
        return r < visibleRows() && i < entries.size() ? i : -1;
    }

    private void select(int i) {
        if (i < 0 || i >= entries.size()) {
            return;
        }
        selected = entries.get(i).line().recipe();
        detailScroll = 0;
        if (i < scroll) {
            scroll = i;
        } else if (i >= scroll + visibleRows()) {
            scroll = i - visibleRows() + 1;
        }
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0f));
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        int i = rowAt(event.x(), event.y());
        select(i);
        return i >= 0;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_DOWN || event.key() == GLFW.GLFW_KEY_UP) {
            select(indexOfSelected() + (event.key() == GLFW.GLFW_KEY_DOWN ? 1 : -1));
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseX >= BookChrome.rightPageX(left, W)) {
            detailScroll = Mth.clamp(detailScroll - (int) Math.signum(scrollY) * 12, 0, detailOverflow);
        } else {
            scroll -= (int) Math.signum(scrollY);
        }
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
