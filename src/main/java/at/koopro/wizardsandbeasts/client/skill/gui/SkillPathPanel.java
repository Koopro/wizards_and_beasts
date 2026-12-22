package at.koopro.wizardsandbeasts.client.skill.gui;

import at.koopro.wizardsandbeasts.career.Profession;
import at.koopro.wizardsandbeasts.client.education.ClientOWLCache;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette.GuiSkin;
import at.koopro.wizardsandbeasts.education.exam.OWLGrade;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.skill.Skill;
import at.koopro.wizardsandbeasts.skill.SkillTrees;
import at.koopro.wizardsandbeasts.skill.build.Archetype;
import at.koopro.wizardsandbeasts.skill.build.BuildRules;
import at.koopro.wizardsandbeasts.skill.build.BuildTier;
import at.koopro.wizardsandbeasts.skill.build.Builds;
import at.koopro.wizardsandbeasts.skill.vocation.VocationDefinition;
import at.koopro.wizardsandbeasts.skill.vocation.VocationRegistry;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * The two columns beside the chart: every path with how far it is walked, and the chosen path's card — how deep the
 * player is in it, what it gives, why it is or is not their vocation, its mastery, and the careers it leads to.
 *
 * <p>The card took over from the vocation screen. Nothing on it is a button: the vocation follows the web.
 */
final class SkillPathPanel {

    private SkillPathPanel() {}

    private static final GuiSkin SKIN = GuiSkin.STAR_CHART;
    private static final int LINE = 10;
    private static final int FAINT = SkillTreeChartTextures.CHART_INK_FAINT;
    static final int TRACK = 0xFFB4BBC4;
    static final int SELECTED = 0xFFC4CAC6;
    static final int GOLD = 0xFF8A6A20;
    private static final String L = "screen.wizards_and_beasts.skill_tree.path.";
    private static final String GIFT = "vocation.wizards_and_beasts.gift.";

    private static final BuildTier[] WALKED = {BuildTier.EARLY, BuildTier.MID, BuildTier.ADVANCED};

    // ── The list ──────────────────────────────────────────────────────────────────────────────

    static void renderList(GuiGraphics g, Font font, SkillWebLayout layout, List<Archetype> paths,
                           @Nullable Archetype chosen, Map<String, Integer> allocated, int mouseX, int mouseY) {
        for (int i = 0; i < paths.size(); i++) {
            Archetype path = paths.get(i);
            SkillWebLayout.Rect row = layout.row(i);
            boolean on = path.equals(chosen);
            if (on) {
                g.fill(row.x() - 2, row.y(), row.right() + 2, row.bottom() - 2, SELECTED);
                g.fill(row.x() - 2, row.y(), row.x(), row.bottom() - 2, GOLD);
            }
            int done = 0;
            int all = 0;
            for (BuildTier tier : WALKED) {
                done += BuildRules.allocatedIn(path, tier, allocated);
                all += BuildRules.sizeOf(path, tier);
            }
            String count = done + "/" + all;
            int countW = font.width(count);
            int x = row.x() + 4;
            int right = row.right() - 1;
            int ink = !on && row.contains(mouseX, mouseY) ? GOLD : SKIN.ink();
            String name = Component.translatable(path.nameKey()).getString();
            boolean roomy = layout.roomyRows();
            int nameW = roomy ? right - x : right - x - countW - 4;
            g.drawString(font, fitted(font, name, nameW), x, row.y() + 2, ink, false);
            int barY = row.y() + (roomy ? 15 : 11);
            int barW = roomy ? right - x - countW - 5 : right - x;
            int barH = roomy ? 3 : 2;
            g.drawString(font, count, right - countW, row.y() + (roomy ? 12 : 2), SKIN.muted(), false);
            if (roomy || layout.rowH() >= 16) {
                g.fill(x, barY, x + barW, barY + barH, TRACK);
                if (done > 0 && all > 0) {
                    g.fill(x, barY, x + Math.max(1, barW * done / all), barY + barH, SKIN.ink());
                }
            }
        }
    }

    // ── The card ──────────────────────────────────────────────────────────────────────────────

    /**
     * Draws the chosen path's card into {@code box}, scrolled by {@code scroll}.
     *
     * @param held the vocation the player has now
     * @return the height of everything written, so the screen knows how far it can scroll
     */
    static int renderCard(GuiGraphics g, Font font, SkillWebLayout.Rect box, int scroll, Archetype path,
                          Map<String, Integer> allocated, Optional<Identifier> held) {
        Pen pen = new Pen(g, font, box.x(), box.y() - scroll, box.w());
        VocationDefinition vocation = VocationRegistry.get(path.id());
        boolean mine = held.filter(path.id()::equals).isPresent();
        int start = pen.y;

        g.enableScissor(box.x(), box.y(), box.right(), box.bottom());
        pen.title(Component.translatable(path.nameKey()));
        if (vocation != null) {
            pen.text(vocation.pillar(), SKIN.muted());
            pen.y += 4;
        }

        pen.heading(Component.translatable(L + "yours"));
        for (BuildTier tier : WALKED) {
            pen.pips(Component.translatable(L + "tier." + tier.name().toLowerCase(java.util.Locale.ROOT)),
                    path.pathway().nodes(tier), allocated);
        }
        pen.y += 4;

        if (vocation != null && !vocation.grantedAbilities().isEmpty()) {
            pen.heading(Component.translatable(L + (mine ? "gifts_now" : "gifts_later")));
            for (String gift : vocation.grantedAbilities()) {
                pen.bullet(Component.translatable(GIFT + gift), mine ? WizardsPalette.PAGE_GOOD : FAINT);
            }
            pen.y += 2;
        }
        if (vocation != null) {
            renderStanding(pen, path, vocation, mine, held, allocated);
            pen.y += 4;
        }

        Skill capstone = SkillTrees.clientById(path.capstone());
        if (capstone != null) {
            pen.heading(Component.translatable(L + "mastery"));
            pen.text(Component.literal(SkillTreeRenderHelper.resolveDisplayName(capstone.getDisplayName())), SKIN.ink());
            pen.text(Component.literal(SkillTreeRenderHelper.resolveDisplayName(capstone.getDescription())), SKIN.muted());
            renderMasteryStep(pen, path, allocated);
            pen.y += 4;
        }

        if (vocation != null && !vocation.careers().isEmpty()) {
            pen.heading(Component.translatable(L + "leads_to"));
            pen.text(Component.literal(vocation.careers().stream()
                    .map(Profession::translationKey)
                    .map(key -> Component.translatable(key).getString())
                    .collect(Collectors.joining(", "))), SKIN.ink());
        }
        g.disableScissor();

        int written = pen.y - start;
        if (written > box.h()) {
            int thumb = Math.max(12, box.h() * box.h() / written);
            int top = box.y() + (box.h() - thumb) * scroll / (written - box.h());
            g.fill(box.right() + 2, box.y(), box.right() + 4, box.bottom(), TRACK);
            g.fill(box.right() + 2, top, box.right() + 4, top + thumb, SKIN.ink());
        }
        return written;
    }

    /** Whether this path is the player's vocation, and if not, the one thing in the way. */
    private static void renderStanding(Pen pen, Archetype path, VocationDefinition vocation, boolean mine,
                                       Optional<Identifier> held, Map<String, Integer> allocated) {
        boolean owlShort = false;
        if (vocation.owlGate().isPresent() && ModuleManager.isEnabled(Module.OWLS)) {
            VocationDefinition.OwlGate gate = vocation.owlGate().get();
            OWLGrade grade = ClientOWLCache.getGrades().get(gate.subject());
            owlShort = !gate.metBy(ClientOWLCache.getGrades());
            Component subject = Component.translatable(gate.subject().translationKey());
            Component yours = grade == null ? Component.translatable(L + "owl_none") : Component.literal(grade.name());
            pen.text(owlShort
                            ? Component.translatable(L + "owl_short", subject, gate.grade().name(), yours)
                            : Component.translatable(L + "owl_met", subject, yours),
                    owlShort ? WizardsPalette.PAGE_BAD : WizardsPalette.PAGE_GOOD);
        }
        if (mine) {
            pen.text(Component.translatable(L + "vocation"), WizardsPalette.PAGE_GOOD);
            return;
        }
        boolean started = BuildRules.allocatedIn(path, BuildTier.MID, allocated)
                + BuildRules.allocatedIn(path, BuildTier.ADVANCED, allocated) > 0;
        if (!started) {
            pen.text(Component.translatable(L + "take_middle"), SKIN.ink());
        } else if (!owlShort) {
            held.map(VocationRegistry::get).ifPresent(other -> pen.text(
                    Component.translatable(L + "behind", other.displayName()), SKIN.ink()));
        }
    }

    /** What stands between the player and the capstone. */
    private static void renderMasteryStep(Pen pen, Archetype path, Map<String, Integer> allocated) {
        if (allocated.getOrDefault(path.capstone(), 0) > 0) {
            pen.text(Component.translatable(L + "mastery.held"), WizardsPalette.PAGE_GOOD);
            return;
        }
        String refusal = BuildRules.capstoneRefusal(path.capstone(), allocated, Builds.all(), ModuleManager::isEnabled);
        if (BuildRules.CAPSTONE_SHALLOW.equals(refusal)) {
            int missing = path.pathway().capstoneDepth() - BuildRules.allocatedIn(path, BuildTier.ADVANCED, allocated);
            pen.text(Component.translatable(L + (missing == 1 ? "mastery.one" : "mastery.more"), missing), SKIN.ink());
        } else if (BuildRules.CAPSTONE_TAKEN.equals(refusal)) {
            pen.text(Component.translatable(L + "mastery.other"), WizardsPalette.PAGE_BAD);
        } else if (refusal == null) {
            pen.text(Component.translatable(L + "mastery.open"), WizardsPalette.PAGE_GOOD);
        }
    }

    static String fitted(Font font, String text, int width) {
        if (font.width(text) <= width) {
            return text;
        }
        return font.plainSubstrByWidth(text, Math.max(0, width - font.width("..."))) + "...";
    }

    /** Writes down a column, keeping the line. */
    private static final class Pen {
        private final GuiGraphics g;
        private final Font font;
        private final int x;
        private final int w;
        private int y;

        Pen(GuiGraphics g, Font font, int x, int y, int w) {
            this.g = g;
            this.font = font;
            this.x = x;
            this.y = y;
            this.w = w;
        }

        void text(Component text, int colour) {
            indented(text, colour, 0);
        }

        private void indented(Component text, int colour, int indent) {
            for (FormattedCharSequence line : font.split(text, w - indent)) {
                g.drawString(font, line, x + indent, y, colour, false);
                y += LINE;
            }
        }

        /** Twice the size where the name fits, the plain size where it does not. */
        void title(Component text) {
            if (font.width(text) * 2 > w) {
                y += 2;
                text(text, SKIN.ink());
                y += 2;
                return;
            }
            var pose = g.pose();
            pose.pushMatrix();
            pose.translate(x, y);
            pose.scale(2f, 2f);
            g.drawString(font, text, 0, 0, SKIN.ink(), false);
            pose.popMatrix();
            y += 20;
        }

        void heading(Component text) {
            g.drawString(font, text, x, y, WizardsPalette.PAGE_RUBRIC, false);
            g.fill(x, y + 10, x + w, y + 11, FAINT);
            y += 15;
        }

        void bullet(Component text, int mark) {
            g.fill(x, y + 3, x + 3, y + 6, mark);
            indented(text, SKIN.ink(), 7);
        }

        /** One square per node of a tier: full when it is taken. */
        void pips(Component label, List<String> nodes, Map<String, Integer> allocated) {
            g.drawString(font, label, x, y, SKIN.ink(), false);
            int px = x + 60;
            for (String node : nodes) {
                boolean taken = allocated.getOrDefault(node, 0) > 0;
                g.fill(px, y + 1, px + 7, y + 8, taken ? SKIN.ink() : FAINT);
                if (!taken) {
                    g.fill(px + 1, y + 2, px + 6, y + 7, SKIN.base());
                }
                px += 10;
            }
            y += 12;
        }
    }
}
