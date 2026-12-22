package at.koopro.wizardsandbeasts.client.brew.gui;

import at.koopro.wizardsandbeasts.block.brew.CauldronBlockEntity;
import at.koopro.wizardsandbeasts.brew.Brew;
import at.koopro.wizardsandbeasts.brew.page.BrewStepText;
import at.koopro.wizardsandbeasts.brew.process.BrewProcedure;
import at.koopro.wizardsandbeasts.brew.process.BrewStep;
import at.koopro.wizardsandbeasts.brew.process.HeatLevel;
import at.koopro.wizardsandbeasts.brew.process.PotReading;
import at.koopro.wizardsandbeasts.brew.process.PotState;
import at.koopro.wizardsandbeasts.client.brew.ClientBrewData;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.ui.BookChrome;
import at.koopro.wizardsandbeasts.client.gui.ui.Ui;
import at.koopro.wizardsandbeasts.client.gui.ui.UiSurface;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedButton;
import at.koopro.wizardsandbeasts.network.brew.BrewPageChooseC2SPayload;
import at.koopro.wizardsandbeasts.network.brew.BrewPageOpenS2CPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The brewing page (brewing remake P5, mock in docs/development/brewing_p0b_look.png, owner "Yes ig"): the potions
 * textbook lying open beside the cauldron. The acts stay in the world; the page reads the pot and ticks them off.
 *
 * <p>Two modes. <b>Choosing</b>, while the pot has no recipe: the left page lists the book's recipes, the right page
 * shows the one under the pointer and a "Brew this" button, which holds the pot to it (the server checks the book,
 * {@code BrewPage#choose}). <b>Brewing</b>, once it has one: the left page is the recipe and its ingredients (and the
 * Half-Blood Prince's notes in his copy, HBP9); the right page is the board, done steps struck through, the current one
 * marked, and a readout of the pot: its colour, what it wants now, slips and how it is going.
 *
 * <p>It reads the pot every frame from the synced block entity against the synced recipes, so it never waits for the
 * server; it closes when the pot is gone or out of reach.
 */
@NullMarked
public final class BrewPageScreen extends Screen {

    private static final String KEY = "gui.wizards_and_beasts.brew_page.";
    static final int W = 340;
    static final int H = 210;
    private static final int PAD = 8;
    private static final int ROW = 12;
    private static final int ING_ROW = 18;
    private static final int READOUT_H = 32;
    private static final double REACH = 8.0;
    private static final UiSurface S = UiSurface.PAGE;
    private static final BookChrome.Style STYLE = BookChrome.BREWING_LOG;
    /** The Prince's ink: a cramped blue-black hand in the margins (HBP9). */
    private static final int PRINCE_INK = 0xFF243A78;

    private final BrewPageOpenS2CPayload page;
    private int left;
    private int top;
    private int hovered = -1;
    private int selected = -1;
    private int scroll;
    private @Nullable ThemedButton brewThis;

    private BrewPageScreen(BrewPageOpenS2CPayload page) {
        super(Component.translatable(KEY + "title"));
        this.page = page;
    }

    public static void open(BrewPageOpenS2CPayload pkt) {
        Minecraft.getInstance().setScreen(new BrewPageScreen(pkt));
    }

    private int pageW() {
        return BookChrome.pageW(W);
    }

    private int lx() {
        return BookChrome.leftPageX(left) + PAD;
    }

    private int rx() {
        return BookChrome.rightPageX(left, W) + PAD;
    }

    private int lw() {
        return pageW() - 2 * PAD - 4;
    }

    private int rw() {
        return pageW() - PAD - BookChrome.RIBBON_INSET - 4;
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        brewThis = new ThemedButton(rx(), top + H - BookChrome.BORDER - PAD - 16, rw(), 16,
                Component.translatable(KEY + "brew_this"), this::chooseSelected).paper();
        addRenderableWidget(brewThis);
    }

    // -- the pot ---------------------------------------------------------------------------------

    private @Nullable CauldronBlockEntity pot() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return null;
        if (mc.player.distanceToSqr(page.pos().getCenter()) > REACH * REACH) return null;
        return mc.level.getBlockEntity(page.pos()) instanceof CauldronBlockEntity pot ? pot : null;
    }

    private static @Nullable BrewProcedure procedure(String id) {
        for (BrewProcedure p : ClientBrewData.recipes()) {
            if (p.id().equals(id)) return p;
        }
        return null;
    }

    static Component name(@Nullable BrewProcedure p) {
        if (p == null) return Component.literal("?");
        Brew brew = ClientBrewData.brew(p.brew());
        if (brew != null) return Component.translatable(brew.displayName());
        // the brew table and the recipes sync apart; the name key follows the brew's id by convention
        String ns = p.brew().contains(":") ? p.brew().substring(0, p.brew().indexOf(':')) : "wizards_and_beasts";
        String path = p.brew().substring(p.brew().indexOf(':') + 1);
        return Component.translatableWithFallback("brew." + ns + "." + path + ".name", path.replace('_', ' '));
    }

    private void chooseSelected() {
        if (selected < 0 || selected >= page.recipes().size()) return;
        ClientPacketDistributor.sendToServer(new BrewPageChooseC2SPayload(page.pos(), page.hand(),
                page.recipes().get(selected)));
        click();
    }

    private void click() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0f));
        }
    }

    @Override
    public void tick() {
        if (pot() == null) onClose();
    }

    // -- drawing ---------------------------------------------------------------------------------

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        CauldronBlockEntity pot = pot();
        BookChrome.draw(g, STYLE, left, top, W, H);
        String lockedId = pot == null ? null : pot.lockedRecipe();
        BrewProcedure locked = lockedId == null ? null : procedure(lockedId);
        if (brewThis != null) brewThis.visible = locked == null && selected >= 0;
        super.render(g, mouseX, mouseY, partialTick);
        if (pot == null) return;
        if (locked == null) {
            drawChooser(g, pot, mouseX, mouseY);
            int shown = hovered >= 0 ? hovered : selected;
            BrewProcedure preview = shown >= 0 && shown < page.recipes().size() ? procedure(page.recipes().get(shown)) : null;
            if (preview != null) drawBoard(g, preview, null, false);
            else drawHint(g, pot);
        } else {
            Minecraft mc = Minecraft.getInstance();
            long now = mc.level == null ? 0L : mc.level.getGameTime();
            PotReading reading = pot.reading(ClientBrewData.recipes(), now);
            drawRecipe(g, locked);
            drawBoard(g, locked, reading.state(), true);
            drawReadout(g, pot, locked, reading.state());
        }
    }

    /** Left page while the pot has no recipe: the book's recipes, one per line. */
    private void drawChooser(GuiGraphics g, CauldronBlockEntity pot, int mouseX, int mouseY) {
        int x = lx();
        int w = lw();
        int y = top + BookChrome.BORDER + 4;
        y = UiText.drawWrapped(g, font, S, UiText.Role.HEADING, Component.translatable(KEY + "choose"), x, y, w, 2);
        Component sub = PotReading.touched(pot.events())
                ? Component.translatable(KEY + "choose.started") : Component.translatable(KEY + "choose.fresh");
        y = UiText.drawWrapped(g, font, S, UiText.Role.BODY, sub.copy().withColor(S.ink3() & 0xFFFFFF), x, y + 1, w, 2);
        Ui.hairline(g, S, x, y + 2, w);
        int listTop = y + 6;
        int rows = Math.max(1, (top + H - BookChrome.BORDER - PAD - listTop) / ROW);
        scroll = Mth.clamp(scroll, 0, Math.max(0, page.recipes().size() - rows));
        hovered = -1;
        for (int r = 0; r < rows && scroll + r < page.recipes().size(); r++) {
            int i = scroll + r;
            BrewProcedure p = procedure(page.recipes().get(i));
            int ry = listTop + r * ROW;
            boolean over = mouseX >= x - 2 && mouseX < x + w + 2 && mouseY >= ry - 1 && mouseY < ry + ROW - 1;
            if (over) hovered = i;
            if (i == selected) {
                g.fill(x - 2, ry - 1, x + w + 2, ry + ROW - 1, S.selectWash());
                g.fill(x - 2, ry - 1, x - 1, ry + ROW - 1, WizardsPalette.GILT_DARK);
            } else if (over) {
                g.fill(x - 2, ry - 1, x + w + 2, ry + ROW - 1, S.hoverWash());
            }
            UiText.drawFit(g, font, S, name(p), x + 2, ry + 1, w - 28, p == null ? S.ink3() : S.ink());
            if (p != null) {
                Component year = Component.translatable(KEY + "year_short", p.grade());
                UiText.drawRight(g, font, S, year, x + w, ry + 1, S.ink3());
            }
        }
    }

    private void drawHint(GuiGraphics g, CauldronBlockEntity pot) {
        int x = rx();
        int y = top + BookChrome.BORDER + 6;
        y = UiText.drawWrapped(g, font, S, UiText.Role.HEADING, Component.translatable(KEY + "board"), x, y, rw(), 1);
        Component hint = pot.isFilled() ? Component.translatable(KEY + "hint") : Component.translatable(KEY + "hint.fill");
        UiText.drawWrapped(g, font, S, UiText.Role.BODY, hint.copy().withColor(S.ink2() & 0xFFFFFF), x, y + 4, rw(), 6);
    }

    /** Left page while brewing: the recipe, its grade, what goes in, and the Prince's notes in his copy. */
    private void drawRecipe(GuiGraphics g, BrewProcedure p) {
        int x = lx();
        int w = lw();
        int y = top + BookChrome.BORDER + 4;
        y = UiText.drawWrapped(g, font, S, UiText.Role.HEADING, name(p), x, y, w, 2);
        y = UiText.drawWrapped(g, font, S, UiText.Role.BODY, BrewStepText.grade(p.grade(), p.strictness()).copy()
                .withColor(S.ink3() & 0xFFFFFF), x, y + 1, w, 2);
        Ui.hairline(g, S, x, y + 2, w);
        y += 7;
        Map<String, int[]> ingredients = new LinkedHashMap<>();
        Map<String, BrewStep> firstAdd = new LinkedHashMap<>();
        for (BrewStep s : p.steps()) {
            if (s.kind() != BrewStep.Kind.ADD || s.item().isEmpty()) continue;
            String key = s.item().get() + "|" + s.prep().getSerializedName();
            ingredients.computeIfAbsent(key, k -> new int[1])[0] += s.count();
            firstAdd.putIfAbsent(key, s);
        }
        List<Component> notes = new ArrayList<>();
        if (page.prince()) {
            for (BrewStep s : p.steps()) {
                Component note = BrewStepText.princeNote(s);
                if (note != null) notes.add(note);
            }
        }
        int notesH = notes.isEmpty() ? 0 : 4 + notes.stream().mapToInt(n -> Math.min(3, UiText.lineCount(font, n, w - 2)) * 12).sum();
        int bottom = top + H - BookChrome.BORDER - PAD - notesH;
        int shown = 0;
        for (Map.Entry<String, int[]> e : ingredients.entrySet()) {
            if (y + ING_ROW > bottom) {
                UiText.drawFit(g, font, S, Component.translatable(KEY + "more", ingredients.size() - shown), x, y + 2, w,
                        S.ink3());
                break;
            }
            BrewStep s = firstAdd.get(e.getKey());
            String item = s.item().orElse("");
            // the item's own model, prepared as the step asks: powdered moonstone shows the powdered icon, and a
            // retextured item shows its new texture here too
            ItemStack icon = BrewStepText.stack(item);
            if (!icon.isEmpty() && s.prep() != at.koopro.wizardsandbeasts.brew.process.PrepForm.RAW) {
                icon.set(at.koopro.wizardsandbeasts.registry.ModDataComponents.PREP_FORM.get(), s.prep());
            }
            if (!icon.isEmpty()) g.renderItem(icon, x, y);
            UiText.drawFit(g, font, S, BrewStepText.itemName(item), x + 20, y, w - 20, S.ink());
            Component detail = s.prep() == at.koopro.wizardsandbeasts.brew.process.PrepForm.RAW
                    ? Component.translatable(KEY + "count", e.getValue()[0])
                    : Component.translatable(KEY + "prep_count", BrewStepText.prepAdjective(s.prep()), e.getValue()[0]);
            UiText.drawFit(g, font, S, detail, x + 20, y + 9, w - 20, S.ink3());
            y += ING_ROW;
            shown++;
        }
        if (!notes.isEmpty()) {
            int ny = top + H - BookChrome.BORDER - PAD - notesH + 4;
            for (Component n : notes) {
                ny = UiText.drawWrapped(g, font, S, UiText.Role.BODY, n.copy().withColor(PRINCE_INK & 0xFFFFFF),
                        x + 2, ny, w - 2, 3);
            }
        }
    }

    /**
     * Right page: the board. With a {@code state}, done steps are struck through and ticked and the current one gets
     * the red marker; without (a preview), every step is a plain line.
     */
    private void drawBoard(GuiGraphics g, BrewProcedure p, @Nullable PotState state, boolean live) {
        int x = rx();
        int w = rw();
        int y = top + BookChrome.BORDER + 6;
        y = UiText.drawWrapped(g, font, S, UiText.Role.HEADING, Component.translatable(KEY + "board"), x, y, w, 1);
        if (!live) {
            y = UiText.drawWrapped(g, font, S, UiText.Role.BODY, BrewStepText.grade(p.grade(), p.strictness()).copy()
                    .withColor(S.ink3() & 0xFFFFFF), x, y, w, 2);
        }
        y += 3;
        int bottom = top + H - BookChrome.BORDER - PAD - (live ? READOUT_H + 4 : 20);
        int rows = Math.max(1, (bottom - y) / ROW);
        List<BrewStep> steps = p.steps();
        int current = state == null ? -1 : state.status() == PotState.Status.BREWING ? state.step() : steps.size();
        // keep the current step in view: two done steps above it where they fit
        int first = current < 0 ? 0 : Mth.clamp(current - 2, 0, Math.max(0, steps.size() - rows));
        for (int r = 0; r < rows && first + r < steps.size(); r++) {
            int i = first + r;
            BrewStep s = steps.get(i);
            int ry = y + r * ROW;
            Component text = BrewStepText.line(s);
            if (i < current) {
                tick(g, x, ry + 1);
                UiText.drawFit(g, font, S, text, x + 10, ry, w - 10, S.ink3());
                int tw = Math.min(font.width(text), w - 10);
                g.fill(x + 10, ry + 4, x + 10 + tw, ry + 5, (0xA0 << 24) | (S.ink3() & 0xFFFFFF));
            } else if (i == current) {
                marker(g, x, ry + 1);
                UiText.drawFit(g, font, S, text, x + 10, ry, w - 10, S.ink());
            } else {
                g.fill(x + 3, ry + 4, x + 5, ry + 5, S.ink3());
                UiText.drawFit(g, font, S, text, x + 10, ry, w - 10, state == null ? S.ink() : S.ink2());
            }
            if (s.critical() && i >= Math.max(current, 0)) {
                g.fill(x + w - 2, ry + 1, x + w, ry + 7, WizardsPalette.PAGE_RUBRIC);
            }
        }
        if (current >= steps.size()) {
            UiText.drawFit(g, font, S, Component.translatable(KEY + "ready"), x + 10,
                    y + Math.min(rows, steps.size() - first) * ROW, w - 10, WizardsPalette.PAGE_GOOD);
        }
    }

    /** The pot itself: its colour, what it wants now, slips and how it is going (mock: the box under the board). */
    private void drawReadout(GuiGraphics g, CauldronBlockEntity pot, BrewProcedure p, @Nullable PotState state) {
        int x = rx();
        int w = rw();
        int y = top + H - BookChrome.BORDER - PAD - READOUT_H;
        Ui.inset(g, S, x, y, w, READOUT_H);
        int swatch = 0xFF000000 | pot.cueColour();
        g.fill(x + 4, y + 4, x + 4 + 24, y + READOUT_H - 4, 0xFF2E1F16);
        g.fill(x + 5, y + 5, x + 3 + 24, y + READOUT_H - 5, swatch);
        int tx = x + 32;
        int tw = w - 36;
        Component now;
        Component sub;
        if (!pot.isFilled()) {
            now = Component.translatable(KEY + "now.empty");
            sub = Component.empty();
        } else if (state == null) {
            now = Component.translatable(KEY + "now.water");
            sub = Component.empty();
        } else {
            now = switch (state.status()) {
                case READY, BOTTLED -> Component.translatable(KEY + "now.ready");
                case RUINED, MELTED -> Component.translatable(KEY + "now.ruined");
                case BREWING -> doing(p.steps().get(Math.min(state.step(), p.steps().size() - 1)), state, pot.heat());
            };
            Component quality = Component.translatable(KEY + "quality." + (state.accuracy() >= 95 ? "fine"
                    : state.accuracy() >= 80 ? "good" : state.accuracy() >= 60 ? "fair" : "poor"));
            boolean criticalNext = state.status() == PotState.Status.BREWING && state.step() < p.steps().size()
                    && p.steps().get(state.step()).critical();
            sub = Component.translatable(criticalNext ? KEY + "sub_critical" : KEY + "sub", state.slips().size(), quality);
        }
        UiText.drawFit(g, font, S, now, tx, y + 6, tw, S.ink());
        UiText.drawFit(g, font, S, sub, tx, y + 18, tw, S.ink3());
    }

    /** "stirs 1 / 3 · medium", "simmering 42 s", "wants a high flame". */
    private static Component doing(BrewStep step, PotState state, HeatLevel heat) {
        if (state.wantHeat().isPresent() && state.wantHeat().get() != heat) {
            return Component.translatable(KEY + "now.heat", BrewStepText.heatName(state.wantHeat().get()),
                    BrewStepText.heatName(heat));
        }
        return switch (step.kind()) {
            case ADD -> Component.translatable(KEY + "now.add", state.progress(), step.count());
            case STIR -> Component.translatable(KEY + "now.stir", state.progress(),
                    step.stir().stream().mapToInt(BrewStep.StirRun::count).sum(), BrewStepText.heatName(heat));
            case SIMMER, MATURE -> Component.translatable(KEY + "now.wait." + step.kind().name().toLowerCase(java.util.Locale.ROOT),
                    BrewStepText.duration(state.waitTicks()));
            case HEAT -> Component.translatable(KEY + "now.heat_set", BrewStepText.heatName(heat));
        };
    }

    private static void tick(GuiGraphics g, int x, int y) {
        int c = WizardsPalette.PAGE_GOOD;
        g.fill(x + 1, y + 3, x + 2, y + 4, c);
        g.fill(x + 2, y + 4, x + 3, y + 5, c);
        g.fill(x + 3, y + 1, x + 4, y + 4, c);
        g.fill(x + 4, y, x + 5, y + 2, c);
    }

    private static void marker(GuiGraphics g, int x, int y) {
        int c = WizardsPalette.PAGE_RUBRIC;
        g.fill(x + 1, y, x + 3, y + 6, c);
        g.fill(x + 3, y + 1, x + 5, y + 5, c);
        g.fill(x + 5, y + 2, x + 7, y + 4, c);
    }

    // -- input -----------------------------------------------------------------------------------

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        if (hovered >= 0) {
            selected = hovered;
            click();
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll -= (int) Math.signum(scrollY);
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
