package at.koopro.wizardsandbeasts.client.handbook;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.NullMarked;

/**
 * A new handbook entry, announced the way the Ministry sends word between its departments: a pale violet memo
 * stamped "Ministry of Magic" along its edge (<i>Order of the Phoenix</i>, ch. 7), flown in as a paper aeroplane.
 * The aeroplane folds open into the slip over its first half second.
 */
@NullMarked
final class HandbookMemoToast implements Toast {

    private static final long DISPLAY_TIME_MS = 5000L;
    private static final long UNFOLD_MS = 450L;
    /** The memo is as wide as its line needs, within these. */
    private static final int MIN_WIDTH = 160;
    private static final int MAX_WIDTH = 280;
    private static final int MARGINS = 34;

    private static final int PAPER = 0xFFD8CDE6;
    private static final int PAPER_EDGE = 0xFFA898C0;
    private static final int PAPER_LIGHT = 0xFFEDE6F5;
    private static final int STAMP = 0xFF6E5A8C;

    private final Component line;
    private final int width;
    private final ItemStack icon;
    private Visibility wanted = Visibility.HIDE;

    HandbookMemoToast(Component line, Identifier icon) {
        this.line = line;
        this.width = Math.clamp(Minecraft.getInstance().font.width(line) + MARGINS, MIN_WIDTH, MAX_WIDTH);
        this.icon = new ItemStack(BuiltInRegistries.ITEM.getValue(icon));
    }

    @Override
    public Visibility getWantedVisibility() {
        return wanted;
    }

    @Override
    public void update(ToastManager manager, long visibleForMs) {
        wanted = visibleForMs >= DISPLAY_TIME_MS * manager.getNotificationDisplayTimeMultiplier()
                ? Visibility.HIDE : Visibility.SHOW;
    }

    @Override
    public Object getToken() {
        return "handbook_memo " + line.getString();
    }

    @Override
    public int width() {
        return width;
    }

    @Override
    public int height() {
        return SLOT_HEIGHT;
    }

    @Override
    public void render(GuiGraphics g, Font font, long visibleForMs) {
        if (visibleForMs < UNFOLD_MS) {
            // still in flight: the folded aeroplane crosses to where the memo will lie
            float t = visibleForMs / (float) UNFOLD_MS;
            int px = Math.round(width - 16 - t * (width - 40));
            int py = 12 + Math.round((float) Math.sin(t * Math.PI) * -4);
            HandbookArt.plane(g, px, py);
            return;
        }
        g.fill(0, 0, width, SLOT_HEIGHT, PAPER_EDGE);
        g.fill(0, 0, width - 1, SLOT_HEIGHT - 1, PAPER);
        g.fill(0, 0, width - 1, 1, PAPER_LIGHT);
        // the corner that stays folded from flight
        for (int i = 0; i < 6; i++) {
            g.fill(width - 7 + i, 0, width - 6 + i, 6 - i, PAPER_EDGE);
        }
        g.drawString(font, Component.translatable("gui.wizards_and_beasts.handbook.memo.stamp"), 26, 5, STAMP, false);
        g.renderItem(icon, 5, 8);
        g.drawString(font, font.plainSubstrByWidth(line.getString(), width - MARGINS + 2), 26, 17, HandbookArt.INK, false);
    }
}
