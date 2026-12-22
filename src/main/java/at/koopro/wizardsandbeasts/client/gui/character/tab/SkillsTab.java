package at.koopro.wizardsandbeasts.client.gui.character.tab;

import at.koopro.wizardsandbeasts.client.gui.WizardsMetrics;
import at.koopro.wizardsandbeasts.client.gui.character.SheetCaches;
import at.koopro.wizardsandbeasts.client.gui.character.widget.SheetDraw;
import at.koopro.wizardsandbeasts.client.gui.ui.FamilyIcons;
import at.koopro.wizardsandbeasts.client.gui.ui.UiSurface;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.client.gui.util.UiContrast;
import at.koopro.wizardsandbeasts.client.heritage.state.ClientHeritageDataState;
import at.koopro.wizardsandbeasts.client.skill.gui.SkillTreeRenderHelper;
import at.koopro.wizardsandbeasts.client.skill.state.ClientSkillDataState;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.skill.Skill;
import at.koopro.wizardsandbeasts.skill.SkillTreeId;
import at.koopro.wizardsandbeasts.skill.SkillTrees;
import at.koopro.wizardsandbeasts.skill.build.Archetype;
import at.koopro.wizardsandbeasts.skill.build.BuildProfile;
import at.koopro.wizardsandbeasts.skill.build.BuildRules;
import at.koopro.wizardsandbeasts.skill.build.BuildTier;
import at.koopro.wizardsandbeasts.spell.core.Proficiency;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The Skills page: who the web says this wizard is, the pathways they are walking with the one thing to take next on
 * each, and how much of every tree they hold.
 *
 * <p>Every node held used to be listed here as well; that list is what the skill web draws, a click away on the
 * page's button. Everything is derived from the synced allocation through {@link BuildProfile}, the same model
 * {@code /wandb skill build} prints.
 */
@NullMarked
public final class SkillsTab extends ScrollingTab {

    private static final UiSurface S = UiSurface.BOARD;
    private static final String B = "gui.wizards_and_beasts.character_sheet.build.";
    private static final String K = "gui.wizards_and_beasts.character_sheet.skills.";
    /** Pathways shown at most; past three a sheet is a list, not a portrait. */
    private static final int MAX_PATHWAYS = 3;
    private static final BuildTier[] STEPS = {BuildTier.EARLY, BuildTier.MID, BuildTier.ADVANCED};
    private static final int CARD_H = 28;
    private static final int TREE_GAP = 4;
    private static final int TREE_H = 15;

    @Override
    public String translationKey() {
        return "gui.wizards_and_beasts.character_sheet.tab.skills";
    }

    @Override
    public void onShown() {
        resetScroll();
    }

    @Override
    protected int drawContent(GuiGraphics g, Font font, int x, int y, int w, int mouseX, int mouseY) {
        // Cached on the skill sync: the profile walks every archetype's pathway.
        BuildProfile profile = SheetCaches.build();
        y = buildCard(g, font, x, y, w, profile);
        int points = ClientSkillDataState.get().getSkillPoints();
        y = SheetDraw.head(g, font, x, y, w, Component.translatable(K + "pathways"),
                Component.translatable(K + "to_spend", points), points > 0 ? S.good() : S.ink3());
        if (profile.pathways().isEmpty()) {
            y = UiText.drawWrapped(g, font, S, UiText.Role.CAPTION, Component.translatable(B + "empty"), x, y, w, 6)
                    + WizardsMetrics.SPACE_S;
        }
        int shown = 0;
        for (BuildProfile.PathwayProgress pathway : profile.pathways()) {
            if (shown++ >= MAX_PATHWAYS) {
                break;
            }
            y = pathway(g, font, x, y, w, pathway);
        }
        return trees(g, font, x, y + WizardsMetrics.SPACE_XS, w);
    }

    /** The build's name, how it was decided, and the mastery at the end of it. */
    private static int buildCard(GuiGraphics g, Font font, int x, int y, int w, BuildProfile profile) {
        SheetDraw.card(g, x, y, w, CARD_H);
        Archetype current = profile.current();
        FamilyIcons.proficiency(g, switch (profile.status()) {
            case MASTER -> Proficiency.MASTERED;
            case DECLARED -> Proficiency.PROFICIENT;
            case LEANING, UNDECIDED -> Proficiency.NOVICE;
        }, x + 4, y + 6, 1f);
        int tx = x + 24;
        int right = x + w - 5;
        Component status = Component.translatable(B + "word." + profile.status().name().toLowerCase(Locale.ROOT));
        UiText.drawRight(g, font, S, status, right, y + 4, S.warn());
        Component name = current == null ? Component.translatable(K + "no_build") : Component.translatable(current.nameKey());
        UiText.drawFit(g, font, S, name, tx, y + 4, right - font.width(status) - 6 - tx, S.heading());
        Component second = current == null ? Component.translatable(K + "no_build.hint")
                : profile.progressOf(current.id()).map(SkillsTab::capstone).orElse(Component.empty());
        UiText.drawFit(g, font, S, second, tx, y + 15, right - tx, S.ink());
        return y + CARD_H + WizardsMetrics.SPACE_S;
    }

    /** One pathway: its name, a square per node in each of its three stretches, and what to take next. */
    private static int pathway(GuiGraphics g, Font font, int x, int y, int w, BuildProfile.PathwayProgress p) {
        UiText.drawFit(g, font, S, Component.translatable(p.archetype().nameKey()), x, y, w, S.ink());
        int colW = w / STEPS.length;
        for (int i = 0; i < STEPS.length; i++) {
            BuildTier tier = STEPS[i];
            int cx = x + i * colW;
            Component label = Component.translatable(K + "tier." + tier.name().toLowerCase(Locale.ROOT));
            g.drawString(font, label, cx, y + 11, S.ink3(), false);
            int px = cx + font.width(label) + 4;
            int size = p.size(tier);
            if (px + size * SheetDraw.PIP_STEP <= cx + colW) {
                SheetDraw.pips(g, px, y + 12, p.count(tier), size);
            } else {
                // More nodes than there is room to count: say it in figures.
                g.drawString(font, p.count(tier) + "/" + size, px, y + 11, S.ink2(), false);
            }
        }
        UiText.drawFit(g, font, S, next(p), x, y + 21, w, p.capstoneHeld() ? S.good() : S.ink2());
        return y + 33;
    }

    /** The one line of advice for a pathway: the next node and its price, or what stands at the end of it. */
    private static Component next(BuildProfile.PathwayProgress p) {
        if (p.capstoneHeld()) {
            return Component.translatable(K + "complete");
        }
        for (String id : p.nextChoices()) {
            Skill node = SkillTrees.clientById(id);
            if (node != null) {
                return Component.translatable(K + (node.getPointCost() == 1 ? "next.one" : "next"),
                        SkillTreeRenderHelper.resolveDisplayName(node.getDisplayName()), node.getPointCost());
            }
        }
        return capstone(p);
    }

    private static Component capstone(BuildProfile.PathwayProgress p) {
        Skill node = SkillTrees.clientById(p.archetype().capstone());
        String name = node == null ? p.archetype().capstone() : SkillTreeRenderHelper.resolveDisplayName(node.getDisplayName());
        if (p.capstoneHeld()) {
            return Component.translatable(B + "capstone.held", name);
        }
        if (p.capstoneRefusal() == null) {
            return Component.translatable(B + "capstone.open", name);
        }
        if (BuildRules.CAPSTONE_SHALLOW.equals(p.capstoneRefusal())) {
            return Component.translatable(B + "capstone.shallow", name, p.advancedStillNeeded());
        }
        if (BuildRules.CAPSTONE_TAKEN.equals(p.capstoneRefusal())) {
            return Component.translatable(B + "capstone.taken", name);
        }
        return Component.translatable(B + "capstone.sealed", name);
    }

    /** The trees of this wizard's own web, two to a row; the webs of other peoples are not theirs to fill. */
    private static int trees(GuiGraphics g, Font font, int x, int y, int w) {
        y = SheetDraw.head(g, font, x, y, w, Component.translatable(K + "trees"));
        var heritage = ClientHeritageDataState.get();
        SkillTreeId.Audience audience = SkillTreeId.audienceForHeritage(
                heritage.getSelectedHeritage(), heritage.getSelectedHeritageVariant());
        Map<String, Integer> unlocked = ClientSkillDataState.get().getUnlockedSkills();
        List<SkillTreeId> own = new ArrayList<>();
        for (SkillTreeId tree : SkillTreeId.values()) {
            if (tree.getAudience() == audience && !SkillTrees.clientGetTree(tree).isEmpty()) {
                own.add(tree);
            }
        }
        int colW = (w - TREE_GAP) / 2;
        for (int i = 0; i < own.size(); i++) {
            SkillTreeId tree = own.get(i);
            int tx = x + (i % 2) * (colW + TREE_GAP);
            int ty = y + i / 2 * TREE_H;
            boolean off = tree == SkillTreeId.DARK_ARTS && !ModuleManager.isEnabled(Module.DARK_ARTS);
            int total = 0;
            int held = 0;
            for (Skill skill : SkillTrees.clientGetTree(tree)) {
                total++;
                if (unlocked.getOrDefault(skill.getId(), 0) > 0) {
                    held++;
                }
            }
            Component count = off ? Component.translatable(K + "off") : Component.literal(held + "/" + total);
            UiText.drawRight(g, font, S, count, tx + colW, ty, off ? S.ink3() : S.ink2());
            UiText.drawFit(g, font, S, Component.literal(tree.getDisplayName()), tx, ty,
                    colW - font.width(count) - 4, off ? S.ink3() : S.ink());
            SheetDraw.bar(g, tx, ty + 10, colW, off || total == 0 ? 0f : held / (float) total,
                    UiContrast.readableOn(tree.getColor(), S.field()));
        }
        return y + (own.size() + 1) / 2 * TREE_H;
    }
}
