package at.koopro.wizardsandbeasts.client.wand.gui;

import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.ui.Ui;
import at.koopro.wizardsandbeasts.client.gui.ui.UiSurface;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedButton;
import at.koopro.wizardsandbeasts.client.gui.widget.CyclerWidget;
import at.koopro.wizardsandbeasts.item.wand.WandCoreMaterialItem;
import at.koopro.wizardsandbeasts.network.wand.BenchActPayload;
import at.koopro.wizardsandbeasts.network.wand.SetFlexibilityPayload;
import at.koopro.wizardsandbeasts.wand.bench.BenchMaking;
import at.koopro.wizardsandbeasts.wand.bench.BenchRole;
import at.koopro.wizardsandbeasts.wand.bench.BenchTool;
import at.koopro.wizardsandbeasts.wand.gui.WandmakersBenchMenu;
import at.koopro.wizardsandbeasts.wand.making.BenchCraft;
import at.koopro.wizardsandbeasts.wand.stat.WandFlexibility;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static at.koopro.wizardsandbeasts.wand.gui.WandmakersBenchMenu.BLANK_X;
import static at.koopro.wizardsandbeasts.wand.gui.WandmakersBenchMenu.BLANK_Y;
import static at.koopro.wizardsandbeasts.wand.gui.WandmakersBenchMenu.CORE_X;
import static at.koopro.wizardsandbeasts.wand.gui.WandmakersBenchMenu.CORE_Y;
import static at.koopro.wizardsandbeasts.wand.gui.WandmakersBenchMenu.TOP_H;

/**
 * The wandmaker's bench, seen from above: an artefact screen, as Hermione's bag is a bag (owner, 2026-11-12). The
 * blank lies between the lathe's centres, the core in a glass dish, the finished wand in an open Ollivanders wand box
 * (PS ch.5, "narrow boxes"). The tools sit in a leather roll, the stages are marked on a boxwood rule with the one to
 * do now lit, a note across the whole bench says what to do and what can go wrong, and a button begins it.
 *
 * <p>Art: {@code tools/bench_screen.py} ({@code container/wandmakers_bench/bench_top}); every well in it is placed at
 * {@link WandmakersBenchMenu}'s numbers, which the slots use too. The player's inventory is a parchment strip under
 * the bench's front edge.
 *
 * <p>Owner 2026-11-26: "i like it very much". The Mend and Restyle tags open those roles on the same bench
 * ({@link BenchChrome}).
 */
public class WandmakersBenchScreen extends AbstractContainerScreen<WandmakersBenchMenu> {

    private static final UiSurface PAGE = UiSurface.BOARD;

    // Mirrored from tools/bench_screen.py.
    private static final int PLATE_X = 6, PLATE_Y = 4;
    private static final int TOOL_X0 = 11, TOOL_STEP = 21, TOOL_Y = 25;
    private static final int RULE_X0 = 6, RULE_Y0 = 82, RULE_X1 = 226, RULE_Y1 = 94;
    private static final int NOTE_X0 = 6, NOTE_Y0 = 96, NOTE_X1 = 226;
    private static final int NOTE_PAD = 6;
    /** The foot of the bench, under the note: the button and the flexibility. */
    private static final int FOOT_Y = 130, BUTTON_W = 112, BEND_X = 124, BEND_CYCLER_X = 152;

    /** The rule's five marks: the four stages a making passes, then sealed. */
    private static final String[] RULE_KEYS = {"seated", "turned", "bored", "married", "sealed"};

    private @Nullable CyclerWidget<WandFlexibility> flexCycler;
    private @Nullable ThemedButton begin;

    public WandmakersBenchScreen(WandmakersBenchMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = WandmakersBenchMenu.GUI_W;
        this.imageHeight = WandmakersBenchMenu.GUI_H;
        this.titleLabelX = PLATE_X + 5;
        this.titleLabelY = PLATE_Y + 7;
        this.inventoryLabelX = WandmakersBenchMenu.INV_X;
        this.inventoryLabelY = WandmakersBenchMenu.INV_Y - 11;
    }

    @Override
    protected void init() {
        super.init();
        rebuildWidgets();
    }

    /**
     * (Re)builds the flexibility cycler at the menu's value, and the button. Rebuilt rather than mutated: the menu is the
     * authority and can change under us (another player, the server correcting a value).
     */
    @Override
    protected void rebuildWidgets() {
        clearWidgets();
        List<WandFlexibility> values = Arrays.asList(WandFlexibility.values());
        WandFlexibility current = values.get(Math.floorMod(menu.getFlexibilityOrdinal(), values.size()));
        flexCycler = new CyclerWidget<>(values, current, f -> f.label().getString(),
                f -> ClientPacketDistributor.sendToServer(new SetFlexibilityPayload(menu.containerId, f.ordinal())));
        flexCycler.setBounds(leftPos + BEND_CYCLER_X, topPos + FOOT_Y + 3, NOTE_X1 - BEND_CYCLER_X, 13);
        flexCycler.buttons().forEach(this::addRenderableWidget);
        begin = new ThemedButton(leftPos + NOTE_X0, topPos + FOOT_Y, BUTTON_W, 18,
                buttonLabel(),
                () -> ClientPacketDistributor.sendToServer(new BenchActPayload(menu.containerId)));
        begin.active = canPress();
        addRenderableWidget(begin);
    }

    private boolean canPress() {
        return menu.getStatus() == BenchMaking.Status.READY || menu.getStatus() == BenchMaking.Status.CARVE;
    }

    /** What the button does now: carve the log that lies here, or the next act. */
    private Component buttonLabel() {
        return Component.translatable(menu.getStatus() == BenchMaking.Status.CARVE || menu.getStatus() == BenchMaking.Status.BARK
                ? "wandcraft.bench.carve.do" : menu.getNextAct().key() + ".do");
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (flexCycler != null && flexCycler.selected().ordinal() != menu.getFlexibilityOrdinal()) {
            rebuildWidgets();
        }
        if (begin != null) {
            begin.active = canPress();
            begin.setMessage(buttonLabel());
        }
    }

    // ── painting ─────────────────────────────────────────────────────────────

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        List<int[]> origins = WandmakersBenchMenu.slotOrigins();
        BenchChrome.back(g, x, y, imageWidth, TOP_H, imageHeight, BenchChrome.TOP_MAKE, BenchRole.MAKE,
                origins.subList(3, origins.size()));
        renderTools(g, x, y);
        renderRule(g, x, y);
        renderCarriedTarget(g, x, y);
    }

    /** Each tool that lies on the bench sits in its pocket of the roll. */
    private void renderTools(GuiGraphics g, int x, int y) {
        int mask = menu.getToolMask();
        for (BenchTool tool : BenchTool.values()) {
            if ((mask & tool.bit()) != 0) {
                g.renderItem(BenchToolsRow.stack(tool), x + TOOL_X0 + tool.ordinal() * TOOL_STEP, y + TOOL_Y);
            }
        }
    }

    /**
     * The boxwood rule: one mark per stage. A stage the making has passed is lettered in brass; the one the next act reaches
     * is lit and ringed in brass.
     */
    private void renderRule(GuiGraphics g, int x, int y) {
        int seg = (RULE_X1 - RULE_X0) / RULE_KEYS.length;
        int reached = menu.getStage().ordinal();           // NONE 0, SEATED 1 ... MARRIED 4
        int next = menu.getStage() == BenchCraft.Stage.NONE ? -1 : menu.getNextAct().ordinal() + 1;
        for (int i = 0; i < RULE_KEYS.length; i++) {
            int sx = x + RULE_X0 + i * seg;
            boolean burnt = i < reached;
            if (burnt) {
                g.fill(sx + 2, y + RULE_Y0 + 3, sx + seg - 1, y + RULE_Y1 - 1, WizardsPalette.BOARD_SHADE);
            }
            if (i == next) {
                g.fill(sx + 2, y + RULE_Y0 + 2, sx + seg - 1, y + RULE_Y1 - 1, WizardsPalette.BOARD_SELECT);
                outline(g, sx + 1, y + RULE_Y0 + 1, seg - 1, RULE_Y1 - RULE_Y0 - 1, WizardsPalette.BOARD_BRASS);
            }
            Component label = Component.translatable("wandcraft.bench.stage." + RULE_KEYS[i]);
            int lx = sx + (seg - font.width(label)) / 2 + 1;
            g.drawString(font, label, lx, y + RULE_Y0 + 3, burnt ? WizardsPalette.BOARD_BRASS_LIGHT
                    : i == next ? WizardsPalette.BOARD_INK : WizardsPalette.BOARD_INK_3, false);
        }
    }

    /** While a blank, a log or a core is carried, its place on the bench is ringed. */
    private void renderCarriedTarget(GuiGraphics g, int x, int y) {
        ItemStack carried = menu.getCarried();
        if (minecraft != null && minecraft.level != null
                && WandmakersBenchMenu.isBlankOrLog(carried, minecraft.level.registryAccess())) {
            Ui.slotTarget(g, x + BLANK_X, y + BLANK_Y, 0, WizardsPalette.BOARD_BRASS_LIGHT);
        } else if (WandCoreMaterialItem.isBenchCore(carried)) {
            Ui.slotTarget(g, x + CORE_X, y + CORE_Y, 0, WizardsPalette.BOARD_BRASS_LIGHT);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        // The title, and the bench's own words.
        UiText.heading(g, font, title, titleLabelX, titleLabelY, 200, WizardsPalette.BOARD_INK);
        BenchChrome.tagLabels(g, font, imageWidth, BenchRole.MAKE);
        renderNote(g);
        g.drawString(font, Component.translatable("wandcraft.bench.bend"), BEND_X, FOOT_Y + 5, WizardsPalette.TEXT, false);
    }

    /** The note: what to do now, what can be lost by it, and in a sentence or two how. */
    private void renderNote(GuiGraphics g) {
        int x = NOTE_X0 + NOTE_PAD;
        int w = NOTE_X1 - NOTE_X0 - 2 * NOTE_PAD;
        BenchMaking.Status status = menu.getStatus();
        boolean ready = status == BenchMaking.Status.READY && menu.getRiskPermille() >= 0;
        BenchCraft.Act act = menu.getNextAct();
        Component heading = Component.translatable(ready ? act.key()
                : status == BenchMaking.Status.CARVE ? "wandcraft.bench.carve" : "wandcraft.bench.not_yet");
        int headingW = w;
        if (ready) {
            Component odds = odds(act);
            headingW = w - font.width(odds) - 6;
            UiText.drawRight(g, font, PAGE, odds, x + w, NOTE_Y0 + 4,
                    act.risk() == BenchCraft.Risk.NONE ? WizardsPalette.BOARD_INK_2 : WizardsPalette.BOARD_BAD);
        }
        UiText.drawFit(g, font, PAGE, heading, x, NOTE_Y0 + 4, headingW, WizardsPalette.BOARD_RUBRIC);
        Component how = ready ? Component.translatable(act.key() + ".how") : Component.translatable(status.key());
        int y = NOTE_Y0 + 14;
        for (var line : font.split(how, w).stream().limit(2).toList()) {
            g.drawString(font, line, x, y, WizardsPalette.BOARD_INK, false);
            y += 9;
        }
    }

    private Component odds(BenchCraft.Act act) {
        String risk = String.format(Locale.ROOT, "%.0f", menu.getRiskPermille() / 10.0f);
        // The window is felt at the bench, not read: the slip says what can be lost and what is forgiven.
        Component odds = act.risk() == BenchCraft.Risk.NONE
                ? Component.translatable("wandcraft.bench.odds.safe")
                : Component.translatable("wandcraft.bench.odds." + act.risk().name().toLowerCase(Locale.ROOT), risk);
        return menu.getForgive() > 0 ? Component.translatable("wandcraft.bench.odds.forgive", odds, menu.getForgive()) : odds;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        if (flexCycler != null) {
            flexCycler.renderLabel(g);
        }
        renderTooltip(g, mouseX, mouseY);
        renderToolTooltip(g, mouseX, mouseY);
    }

    private void renderToolTooltip(GuiGraphics g, int mouseX, int mouseY) {
        int mask = menu.getToolMask();
        for (BenchTool tool : BenchTool.values()) {
            int tx = leftPos + TOOL_X0 + tool.ordinal() * TOOL_STEP;
            int ty = topPos + TOOL_Y;
            if (mouseX >= tx - 1 && mouseX < tx + 17 && mouseY >= ty - 1 && mouseY < ty + 17) {
                boolean here = (mask & tool.bit()) != 0;
                g.setTooltipForNextFrame(font, List.of(
                        BenchToolsRow.stack(tool).getHoverName(),
                        Component.translatable("item.wizards_and_beasts.bench_tool.stage." + tool.getSerializedName()),
                        Component.translatable(here ? "wandcraft.bench.tool_here" : "wandcraft.bench.tool_missing")
                ), java.util.Optional.empty(), mouseX, mouseY);
                return;
            }
        }
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0 && BenchChrome.clickTag(event.x(), event.y(), leftPos, topPos, imageWidth,
                BenchRole.MAKE, menu.containerId)) {
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    private static void outline(GuiGraphics g, int x, int y, int w, int h, int colour) {
        g.fill(x, y, x + w, y + 1, colour);
        g.fill(x, y + h - 1, x + w, y + h, colour);
        g.fill(x, y + 1, x + 1, y + h - 1, colour);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, colour);
    }
}
