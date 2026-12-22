package at.koopro.wizardsandbeasts.client.equipment.gui;

import at.koopro.wizardsandbeasts.client.equipment.curios.WardrobeCuriosClient;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.ui.Ui;
import at.koopro.wizardsandbeasts.client.gui.ui.UiTooltips;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedTextField;
import at.koopro.wizardsandbeasts.equipment.WardrobeLayout;
import at.koopro.wizardsandbeasts.equipment.curios.WardrobeMenu;
import at.koopro.wizardsandbeasts.equipment.wardrobe.SavedOutfits;
import at.koopro.wizardsandbeasts.network.equipment.WardrobeOutfitPayloads;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * The wardrobe (UI renaissance P6): the player's Curios slots as an open armoire. All item moves go through
 * {@link WardrobeMenu}'s Curios slots on the server; the only extra input is the eye on each look slot, which asks the server
 * to flip Curios' render flag for that slot, and the rail at the bottom, where three outfits can be put by: a click puts
 * one on, Keep writes what hangs in the wardrobe now over the chosen place.
 */
@NullMarked
public final class WardrobeScreen extends AbstractContainerScreen<WardrobeMenu> {

    private static final String KEY = "gui.wizards_and_beasts.wardrobe.";

    /** The place on the rail Keep writes to. */
    private int chosen = -1;
    private @Nullable ThemedTextField nameField;

    public WardrobeScreen(WardrobeMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = WardrobeLook.W;
        this.imageHeight = WardrobeLook.H;
        this.inventoryLabelX = WardrobeLayout.INV_X;
        this.inventoryLabelY = WardrobeLayout.INV_Y - 11;
    }

    @Override
    protected void init() {
        @Nullable String typed = nameField == null ? null : nameField.getValue();
        nameField = null;
        super.init();
        if (typed != null) {
            openNameField(typed); // resized while writing
        }
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int n = WardrobeLayout.PLACES.size();
        boolean[] worn = new boolean[n];
        boolean[] shown = new boolean[n];
        boolean[] sealed = new boolean[n];
        for (int i = 0; i < n; i++) {
            Slot wornSlot = menu.slots.get(i * 2);
            worn[i] = wornSlot.hasItem();
            shown[i] = menu.shown(i);
            sealed[i] = !wornSlot.isActive();
        }
        WardrobeLook.drawBackground(g, font, leftPos, topPos, title, worn, shown, sealed);
        if (minecraft != null && minecraft.player != null) {
            WardrobeLook.drawReflection(g, leftPos, topPos, minecraft.player, mouseX, mouseY);
        }
        WardrobeLook.drawRail(g, font, leftPos, topPos, keepLabel(),
                WardrobeLook.keep(font, keepLabel(), leftPos, topPos).contains(mouseX, mouseY));
        if (nameField == null) {
            for (int i = 0; i < SavedOutfits.COUNT; i++) {
                SavedOutfits.Saved outfit = menu.outfits().outfits().get(i);
                Ui.Rect r = WardrobeLook.chip(leftPos, topPos, i);
                WardrobeLook.drawChip(g, font, r, outfit.isEmpty() ? null : nameOf(i), menu.wearing(i), i == target(),
                        !menu.missing(i).isEmpty(), r.contains(mouseX, mouseY));
            }
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        // The title is on the brass plate (drawn with the background); only the inventory's label here.
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, WizardsPalette.PAGE_INK_2, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int eye = WardrobeLook.eyeAt(leftPos, topPos, mouseX, mouseY);
        if (eye >= 0 && menu.canToggle(eye)) {
            g.setTooltipForNextFrame(font, Component.translatable(menu.shown(eye)
                    ? "gui.wizards_and_beasts.wardrobe.eye.hide" : "gui.wizards_and_beasts.wardrobe.eye.show"),
                    mouseX, mouseY);
        } else if (hoveredSlot != null && !hoveredSlot.hasItem() && hoveredSlot.isActive()) {
            int index = menu.slots.indexOf(hoveredSlot);
            if (index >= 0 && index < WardrobeLayout.WARDROBE_SLOTS) {
                g.setTooltipForNextFrame(font,
                        WardrobeLook.slotName(WardrobeLayout.PLACES.get(index / 2), index % 2 == 1), mouseX, mouseY);
            }
        }
        railTooltip(g, mouseX, mouseY);
        renderTooltip(g, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int eye = WardrobeLook.eyeAt(leftPos, topPos, event.x(), event.y());
        if (eye >= 0 && event.button() == 0 && menu.canToggle(eye)) {
            WardrobeCuriosClient.toggleRender(eye);
            if (minecraft != null) {
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            }
            return true;
        }
        if (railClicked(event)) {
            if (minecraft != null) {
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            }
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (nameField == null) {
            return super.keyPressed(event);
        }
        if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
            closeNameField();
        } else if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER) {
            saveOutfit();
        } else {
            nameField.keyPressed(event);
        }
        return true; // the inventory key is a letter while a name is being written
    }

    // -- the outfit rail -------------------------------------------------------------------------------------

    private Component keepLabel() {
        return Component.translatable(KEY + (nameField == null ? "outfit.keep" : "outfit.save"));
    }

    /** Where Keep writes: the chosen place, else the one being worn, else the first free one, else the first. */
    private int target() {
        if (chosen >= 0) {
            return chosen;
        }
        int free = -1;
        for (int i = 0; i < SavedOutfits.COUNT; i++) {
            if (menu.wearing(i)) {
                return i;
            }
            if (free < 0 && menu.outfits().outfits().get(i).isEmpty()) {
                free = i;
            }
        }
        return Math.max(0, free);
    }

    private String nameOf(int index) {
        String name = menu.outfits().outfits().get(index).name();
        return name.isEmpty() ? Component.translatable(KEY + "outfit.unnamed", index + 1).getString() : name;
    }

    private boolean railClicked(MouseButtonEvent event) {
        if (WardrobeLook.keep(font, keepLabel(), leftPos, topPos).contains(event.x(), event.y())) {
            if (nameField == null) {
                chosen = target();
                openNameField(menu.outfits().outfits().get(chosen).name());
            } else {
                saveOutfit();
            }
            return true;
        }
        for (int i = 0; nameField == null && i < SavedOutfits.COUNT; i++) {
            if (WardrobeLook.chip(leftPos, topPos, i).contains(event.x(), event.y())) {
                chosen = i;
                if (event.button() == 0 && !menu.outfits().outfits().get(i).isEmpty()) {
                    ClientPacketDistributor.sendToServer(new WardrobeOutfitPayloads.Request(i, false, ""));
                }
                return true;
            }
        }
        return false;
    }

    private void openNameField(String current) {
        Ui.Rect r = WardrobeLook.nameField(leftPos, topPos);
        ThemedTextField field = new ThemedTextField(font, r.x(), r.y(), r.w(), r.h(),
                Component.translatable(KEY + "outfit.name"));
        field.setMaxLength(SavedOutfits.MAX_NAME_LENGTH);
        field.setValue(current);
        nameField = addRenderableWidget(field);
        setFocused(field);
    }

    private void closeNameField() {
        if (nameField != null) {
            removeWidget(nameField);
        }
        nameField = null;
    }

    private void saveOutfit() {
        if (nameField != null && chosen >= 0) {
            ClientPacketDistributor.sendToServer(new WardrobeOutfitPayloads.Request(chosen, true, nameField.getValue()));
        }
        closeNameField();
    }

    private void railTooltip(GuiGraphics g, int mouseX, int mouseY) {
        if (nameField != null) {
            return;
        }
        if (WardrobeLook.keep(font, keepLabel(), leftPos, topPos).contains(mouseX, mouseY)) {
            int target = target();
            UiTooltips.show(g, font, menu.outfits().outfits().get(target).isEmpty()
                    ? Component.translatable(KEY + "outfit.keep.new")
                    : Component.translatable(KEY + "outfit.keep.over", nameOf(target)), mouseX, mouseY);
            return;
        }
        for (int i = 0; i < SavedOutfits.COUNT; i++) {
            if (!WardrobeLook.chip(leftPos, topPos, i).contains(mouseX, mouseY)) {
                continue;
            }
            if (menu.outfits().outfits().get(i).isEmpty()) {
                UiTooltips.show(g, font, Component.translatable(KEY + "outfit.empty.tip"), mouseX, mouseY);
                return;
            }
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable(KEY + (menu.wearing(i) ? "outfit.worn" : "outfit.wear")));
            for (ItemStack piece : menu.missing(i)) {
                lines.add(Component.translatable(KEY + "outfit.missing", piece.getHoverName()));
            }
            lines.add(UiTooltips.lore(Component.translatable(KEY + "outfit.choose")));
            UiTooltips.show(g, font, Component.literal(nameOf(i)), lines, mouseX, mouseY);
            return;
        }
    }
}
