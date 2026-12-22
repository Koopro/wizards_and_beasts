package at.koopro.wizardsandbeasts.client.gui.character;

import at.koopro.wizardsandbeasts.client.brew.gui.BrewingLogScreen;
import at.koopro.wizardsandbeasts.client.companion.gui.MenagerieScreen;
import at.koopro.wizardsandbeasts.client.heritage.state.ClientHeritageDataState;
import at.koopro.wizardsandbeasts.client.journey.gui.QuestJournalScreen;
import at.koopro.wizardsandbeasts.client.skill.gui.SkillScreenRouter;
import at.koopro.wizardsandbeasts.client.spell.gui.SpellMenuScreen;
import at.koopro.wizardsandbeasts.client.ui.HudVisibilityPolicy;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * The windows a page of the Character Sheet leads to, opened by the button at the top of the page. Each still has its
 * own key; this is how a player finds it without knowing the key, so one key ({@code C}) reaches all of them.
 */
@NullMarked
public enum SheetWindow {
    PLANNER(SheetTab.IDENTITY),
    SPELL_MENU(SheetTab.MAGIC),
    SKILL_WEB(SheetTab.SKILLS),
    COMPANIONS(SheetTab.CREATURES),
    BREWING_LOG(SheetTab.EDUCATION);

    private final SheetTab page;

    SheetWindow(SheetTab page) {
        this.page = page;
    }

    /** The window this page leads to, or null when it has none or this wizard could not open it anyway. */
    public static @Nullable SheetWindow of(SheetTab page) {
        for (SheetWindow window : values()) {
            if (window.page == page) {
                return window.available() ? window : null;
            }
        }
        return null;
    }

    /** The same conditions the window's own key asks. */
    private boolean available() {
        return switch (this) {
            case SPELL_MENU -> HudVisibilityPolicy.canUseWandMagic(ClientHeritageDataState.get());
            case SKILL_WEB -> ModuleManager.isEnabled(Module.SKILL_TREES);
            case COMPANIONS -> ModuleManager.isEnabled(Module.CREATURES);
            case PLANNER, BREWING_LOG -> true;
        };
    }

    public Component label() {
        return Component.translatable("gui.wizards_and_beasts.character_sheet.window." + name().toLowerCase(Locale.ROOT));
    }

    public void open() {
        Minecraft mc = Minecraft.getInstance();
        switch (this) {
            case PLANNER -> mc.setScreen(new QuestJournalScreen());
            case SPELL_MENU -> mc.setScreen(new SpellMenuScreen());
            case SKILL_WEB -> SkillScreenRouter.openForCurrentPlayer();
            case COMPANIONS -> mc.setScreen(new MenagerieScreen());
            case BREWING_LOG -> mc.setScreen(new BrewingLogScreen());
        }
    }
}
