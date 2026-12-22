package at.koopro.wizardsandbeasts.client.companion.gui;

import at.koopro.wizardsandbeasts.client.gui.ui.Ui;
import at.koopro.wizardsandbeasts.client.gui.ui.UiSurface;
import at.koopro.wizardsandbeasts.creature.companion.CompanionRoster;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/** The little framed likenesses of companions, on the board and on the Character Sheet. One model per species. */
@NullMarked
public final class CompanionPortraits {

    /** How much of its frame a creature's hitbox fills; models outgrow it a little. */
    private static final float FILL = 0.75f;

    private final Map<Identifier, @Nullable LivingEntity> models = new HashMap<>();

    /** The creature in its frame, as large as the frame allows; an empty frame for one that is gone. */
    public void draw(GuiGraphics g, UiSurface surface, Ui.Rect frame, CompanionRoster.Entry e, int mouseX, int mouseY) {
        Ui.inset(g, surface, frame.x(), frame.y(), frame.w(), frame.h());
        LivingEntity model = e.alive() ? model(e.species()) : null;
        if (model == null) {
            return;
        }
        int x = frame.x() + 1;
        int y = frame.y() + 1;
        int size = frame.w() - 2;
        float reach = Math.max(0.5f, Math.max(model.getBbHeight(), model.getBbWidth()));
        g.enableScissor(x, y, x + size, y + size);
        InventoryScreen.renderEntityInInventoryFollowsMouse(g, x, y, x + size, y + size,
                Math.max(4, Math.round(FILL * size / reach)), 0.0625f, mouseX, mouseY, model);
        g.disableScissor();
    }

    /** Lets the models go, when the screen that showed them closes. */
    public void clear() {
        models.clear();
    }

    private @Nullable LivingEntity model(Identifier species) {
        return models.computeIfAbsent(species, id -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) {
                return null;
            }
            Entity entity = BuiltInRegistries.ENTITY_TYPE.getValue(id).create(mc.level, EntitySpawnReason.LOAD);
            return entity instanceof LivingEntity living ? living : null;
        });
    }
}
