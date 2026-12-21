package at.koopro.wizardsandbeasts.client.skill.gui;

import at.koopro.wizardsandbeasts.client.gui.McStylePanel;
import at.koopro.wizardsandbeasts.client.gui.McStylePanel.ControlState;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette.GuiSkin;
import at.koopro.wizardsandbeasts.client.gui.util.GuiScaleHelper;
import at.koopro.wizardsandbeasts.client.gui.util.GuiText;
import at.koopro.wizardsandbeasts.client.gui.util.UiContrast;
import at.koopro.wizardsandbeasts.client.education.ClientOWLCache;
import at.koopro.wizardsandbeasts.client.skill.state.ClientVocationCache;
import at.koopro.wizardsandbeasts.network.skill.VocationCommitC2SPayload;
import at.koopro.wizardsandbeasts.education.exam.OWLGrade;
import at.koopro.wizardsandbeasts.skill.Skill;
import at.koopro.wizardsandbeasts.skill.SkillTrees;
import at.koopro.wizardsandbeasts.skill.build.BuildPathway;
import at.koopro.wizardsandbeasts.skill.vocation.VocationDefinition;
import at.koopro.wizardsandbeasts.skill.vocation.VocationRegistry;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Declares a Vocation from the skill screen.
 *
 * <p>Declaration existed only as {@code /wandb player vocation set primary <id>}, which is unreachable on a
 * world with cheats off — the whole specialization layer was invisible to a survival player.
 *
 * <p>A board of constellation plates since 2026-12-15 (GUI redesign A), on the {@code star_chart} skin of the chart it
 * opens from. Each vocation is a plate with its region's constellation glyph, name and star name; the chosen plate
 * rises and the declared one carries the chart's seal. Under the row stands what the screen used to keep to itself
 * and the data already held: the path the vocation names through the web (first, then, at last), the O.W.L. it asks
 * for with the player's own grade beside it, and its description. Picking a plate only reads it; the Declare button
 * declares, so a stray click no longer changes a player's vocation.
 *
 * <p>Drawn in {@link VocationBoardLayout}'s design space and scaled down as a whole on a small window, so the board
 * has no widgets: the two controls are drawn and hit-tested in the same space as everything else.
 */
public class VocationSelectionScreen extends Screen {

    private static final GuiSkin SKIN = GuiSkin.STAR_CHART;
    /** A plate is a piece of night sky set into the vellum. */
    private static final int PLATE = 0xFF2B3658;
    private static final int PLATE_FOCUS = 0xFF1B2444;
    private static final int PLATE_EDGE = 0xFF8E9CB0;
    private static final int PLATE_EDGE_FOCUS = 0xFF18204A;
    private static final int PLATE_INK = 0xFFC8D0E4;
    private static final int PLATE_INK_FOCUS = 0xFFFFF4DC;
    private static final int RUBRIC = 0xFF8E2320;
    private static final int GOOD = 0xFF2F6B2A;
    private static final int BAD = 0xFF8E2320;
    /** Twice the 16px region glyph: a whole-pixel scale keeps the constellation crisp. */
    private static final int GLYPH = 2 * SkillTreeChartTextures.REGION_GLYPH_SIZE;

    private final @Nullable Screen parent;
    private final List<VocationDefinition> vocations = new ArrayList<>();
    private @Nullable VocationDefinition focused;
    /**
     * Optimistic declaration: the id sent to the server whose {@code VocationDataSyncS2CPayload} has not
     * come back yet. Without it the seal would only move on the <em>next</em> interaction.
     */
    private @Nullable Identifier pending;
    private GuiScaleHelper.Layout layout;
    private int bx;
    private int by;
    private float scale = 1f;

    public VocationSelectionScreen(@Nullable Screen parent) {
        super(Component.translatable("screen.wizards_and_beasts.vocation.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        super.init();
        vocations.clear();
        vocations.addAll(VocationRegistry.all());
        layout = GuiScaleHelper.Layout.fit(width, height, VocationBoardLayout.W, VocationBoardLayout.H);
        scale = layout.scale();
        bx = layout.panelX();
        by = layout.panelY();
        if (focused == null) {
            Identifier active = activeVocation();
            focused = active != null ? VocationRegistry.get(active)
                    : (vocations.isEmpty() ? null : vocations.get(0));
        }
    }

    // ── state ──────────────────────────────────────────────────────────────

    private void declare(VocationDefinition vocation) {
        ClientPacketDistributor.sendToServer(new VocationCommitC2SPayload(vocation.id().toString()));
        // Sealed at once off the optimistic id; activeVocation() hands back over to the cache once the server's
        // sync confirms it, so a refused commit (its reason arrives as a toast) puts the seal back.
        pending = vocation.id();
    }

    /** The declaration to seal: the un-acknowledged optimistic id, else the synced one. */
    private @Nullable Identifier activeVocation() {
        Optional<Identifier> synced = ClientVocationCache.primary();
        if (pending != null && synced.filter(pending::equals).isPresent()) {
            pending = null;
        }
        return pending != null ? pending : synced.orElse(null);
    }

    /** Whether the focused vocation can be declared now: not already declared, and its O.W.L. held. */
    private boolean canDeclare(VocationDefinition vocation) {
        return !vocation.id().equals(activeVocation()) && owlMet(vocation);
    }

    private static boolean owlMet(VocationDefinition vocation) {
        return vocation.owlGate().map(gate -> gate.metBy(ClientOWLCache.getGrades())).orElse(true);
    }

    // ── drawing ────────────────────────────────────────────────────────────

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // No renderBackground() here: the screen framework already ran it for this frame.
        double mx = toDesignX(mouseX);
        double my = toDesignY(mouseY);
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(bx * (1f - scale), by * (1f - scale));
        pose.scale(scale, scale);

        int pad = VocationBoardLayout.PAD;
        McStylePanel.drawSkinPanel(g, SKIN, bx, by, VocationBoardLayout.W, VocationBoardLayout.H);
        String heading = title.getString().toUpperCase(Locale.ROOT);
        g.drawString(font, heading, bx + (VocationBoardLayout.W - font.width(heading)) / 2,
                by + VocationBoardLayout.TITLE_Y, SKIN.ink(), false);
        Component sub = Component.translatable("screen.wizards_and_beasts.vocation.subtitle");
        GuiText.drawFittedCentered(g, font, sub.getString(), bx + pad, by + VocationBoardLayout.SUBTITLE_Y,
                VocationBoardLayout.W - 2 * pad, SKIN.muted());

        if (vocations.isEmpty()) {
            g.drawString(font, Component.translatable("screen.wizards_and_beasts.vocation.none"),
                    bx + pad, by + VocationBoardLayout.PLATES_Y + 8, SKIN.muted(), false);
        } else {
            renderPlates(g, mx, my);
            McStylePanel.drawSkinDivider(g, SKIN, bx + pad, by + VocationBoardLayout.DETAIL_Y - 6,
                    VocationBoardLayout.W - 2 * pad);
            if (focused != null) {
                renderRecord(g, focused);
            }
        }
        renderButtons(g, mx, my);
        pose.popMatrix();

        int hovered = VocationBoardLayout.plateAt(mx - bx, my - by, vocations.size());
        if (hovered >= 0) {
            VocationDefinition v = vocations.get(hovered);
            g.setTooltipForNextFrame(font, List.of(v.displayName(), v.pillar()), Optional.empty(), mouseX, mouseY);
        }
        super.render(g, mouseX, mouseY, partialTick);
    }

    private void renderPlates(GuiGraphics g, double mx, double my) {
        Identifier active = activeVocation();
        int n = vocations.size();
        int pw = VocationBoardLayout.plateW(n);
        int hovered = VocationBoardLayout.plateAt(mx - bx, my - by, n);
        for (int i = 0; i < n; i++) {
            VocationDefinition v = vocations.get(i);
            boolean isFocused = v == focused;
            int x = bx + VocationBoardLayout.plateX(i, n);
            int y = by + VocationBoardLayout.PLATES_Y - (isFocused ? VocationBoardLayout.PLATE_LIFT : 0);
            int h = VocationBoardLayout.PLATE_H;
            g.fill(x, y, x + pw, y + h, isFocused ? PLATE_EDGE_FOCUS : PLATE_EDGE);
            int plate = isFocused ? PLATE_FOCUS : PLATE;
            g.fill(x + 1, y + 1, x + pw - 1, y + h - 1, plate);
            if (i == hovered && !isFocused) {
                g.fill(x + 1, y + 1, x + pw - 1, y + 2, SkillTreeChartTextures.SILVER);
            }
            int tint = SkillTreeChartTextures.regionTint(v.tree());
            // Region tints are chosen for parchment; on the night-blue plate they are lifted until they read.
            int starInk = UiContrast.readableOn(tint, plate, UiContrast.AA_TEXT);
            int glyphInk = UiContrast.readableOn(tint, plate, UiContrast.AA_LARGE);
            McStylePanel.drawTintedCentered(g, SkillTreeChartTextures.regionGlyph(v.tree()), x + pw / 2, y + 22,
                    GLYPH, isFocused || i == hovered ? glyphInk : SkillTreeChartTextures.withAlpha(glyphInk, 215));

            int ink = isFocused ? PLATE_INK_FOCUS : PLATE_INK;
            drawPlateName(g, v.displayName(), x, y + 44, pw, ink);
            String star = Component.translatable("skilltree.region." + v.tree().getId() + ".constellation").getString();
            GuiText.drawFittedCentered(g, font, star, x + 2, y + h - 13, pw - 4, starInk);
            if (v.id().equals(active)) {
                McStylePanel.drawSkinSeal(g, SKIN, x + pw - 12, y + h - 10);
            }
        }
    }

    /**
     * A plate's vocation name, centred, on up to two lines broken between words. A single word wider than the plate
     * ("Beastmaster" on a seven-plate board) is never broken inside the word: the name is drawn on one line, shrunk
     * just enough to fit.
     */
    private void drawPlateName(GuiGraphics g, Component name, int x, int top, int pw, int ink) {
        int avail = pw - 2;
        int widestWord = 0;
        for (String word : name.getString().split(" ")) {
            widestWord = Math.max(widestWord, font.width(word));
        }
        if (widestWord > avail) {
            float s = avail / (float) font.width(name);
            var pose = g.pose();
            pose.pushMatrix();
            pose.translate(x + pw / 2f, top + 5 + (1f - s) * font.lineHeight / 2f);
            pose.scale(s, s);
            g.drawString(font, name, -font.width(name) / 2, 0, ink, false);
            pose.popMatrix();
            return;
        }
        List<FormattedCharSequence> lines = font.split(name, avail);
        int ty = top + (lines.size() > 1 ? 0 : 5);
        for (int l = 0; l < Math.min(2, lines.size()); l++) {
            g.drawString(font, lines.get(l), x + (pw - font.width(lines.get(l))) / 2, ty, ink, false);
            ty += 10;
        }
    }

    /** The focused vocation's record: name, what it owns, its path through the web, and the O.W.L. it asks for. */
    private void renderRecord(GuiGraphics g, VocationDefinition v) {
        int pad = VocationBoardLayout.PAD;
        int x = bx + pad;
        int y = by + VocationBoardLayout.DETAIL_Y;
        var pose = g.pose();
        String name = v.displayName().getString();
        if (font.width(name) * 2 <= VocationBoardLayout.leftColumnW()) {
            pose.pushMatrix();
            pose.translate(x, y);
            pose.scale(2f, 2f);
            g.drawString(font, name, 0, 0, SKIN.ink(), false);
            pose.popMatrix();
        } else {
            g.drawString(font, name, x, y + 4, SKIN.ink(), false);
        }
        y += 20;
        GuiText.drawFitted(g, font, v.pillar().getString(), x, y, VocationBoardLayout.W - 2 * pad, SKIN.muted());
        y += 14;

        // Left: the path.
        int colW = VocationBoardLayout.leftColumnW();
        int ly = y;
        g.drawString(font, Component.translatable("screen.wizards_and_beasts.vocation.path"), x, ly, RUBRIC, false);
        ly += 11;
        Optional<BuildPathway> pathway = v.pathway();
        if (pathway.isEmpty()) {
            ly = wrapped(g, v.description(), x, ly, colW, 4, SKIN.ink());
        } else {
            String[] stages = {"first", "then", "last"};
            List<List<String>> nodes = List.of(pathway.get().early(), pathway.get().mid(), pathway.get().advanced());
            int labelW = 0;
            for (String s : stages) {
                labelW = Math.max(labelW, font.width(Component.translatable("screen.wizards_and_beasts.vocation.path." + s)));
            }
            for (int i = 0; i < 3; i++) {
                if (nodes.get(i).isEmpty()) continue;
                g.drawString(font, Component.translatable("screen.wizards_and_beasts.vocation.path." + stages[i]),
                        x, ly, SKIN.muted(), false);
                for (FormattedCharSequence line : font.split(Component.literal(nodeNames(nodes.get(i))), colW - labelW - 6)) {
                    g.drawString(font, line, x + labelW + 6, ly, SKIN.ink(), false);
                    ly += 10;
                }
                ly += 2;
            }
        }

        // Right: what it asks, then what it is.
        int rx = bx + VocationBoardLayout.rightColumnX();
        int rw = VocationBoardLayout.W - pad - VocationBoardLayout.rightColumnX();
        int ry = y;
        g.drawString(font, Component.translatable("screen.wizards_and_beasts.vocation.asks"), rx, ry, RUBRIC, false);
        ry += 11;
        if (v.owlGate().isEmpty()) {
            g.drawString(font, Component.translatable("screen.wizards_and_beasts.vocation.asks_nothing"), rx, ry,
                    SKIN.ink(), false);
            ry += 10;
        } else {
            var gate = v.owlGate().get();
            Component need = Component.translatable("vocation.wizards_and_beasts.commit.owl_short",
                    Component.translatable(gate.subject().translationKey()), gate.grade().name());
            for (FormattedCharSequence line : font.split(need, rw)) {
                g.drawString(font, line, rx, ry, SKIN.ink(), false);
                ry += 10;
            }
            OWLGrade held = ClientOWLCache.getGrades().get(gate.subject());
            boolean met = owlMet(v);
            Component yours = held == null
                    ? Component.translatable("screen.wizards_and_beasts.vocation.your_grade_none")
                    : Component.translatable("screen.wizards_and_beasts.vocation.your_grade", held.name());
            // The mark says met or not; the colour only repeats it.
            g.drawString(font, Component.literal(met ? "✔ " : "✕ ").append(yours), rx, ry,
                    met ? GOOD : BAD, false);
            ry += 10;
        }
        ry += 6;
        wrapped(g, v.description(), rx, ry, rw, 3, SKIN.muted());
    }

    /** {@code text} wrapped to {@code w}, at most {@code maxLines} lines; returns the y under it. */
    private int wrapped(GuiGraphics g, Component text, int x, int y, int w, int maxLines, int colour) {
        List<FormattedCharSequence> lines = font.split(text, w);
        for (int i = 0; i < Math.min(maxLines, lines.size()); i++) {
            g.drawString(font, lines.get(i), x, y, colour, false);
            y += 10;
        }
        return y;
    }

    /** Node ids by the web's own names, joined: "Basic casting, Expelliarmus, Stupefy". */
    private static String nodeNames(List<String> ids) {
        StringBuilder out = new StringBuilder();
        for (String id : ids) {
            Skill node = SkillTrees.clientById(id);
            String name = node != null ? SkillTreeRenderHelper.resolveDisplayName(node.getDisplayName())
                    : id.replace('_', ' ');
            if (out.length() > 0) out.append(", ");
            out.append(name);
        }
        return out.toString();
    }

    private void renderButtons(GuiGraphics g, double mx, double my) {
        int y = by + VocationBoardLayout.BUTTON_Y;
        int h = VocationBoardLayout.BUTTON_H;
        if (focused != null) {
            boolean active = focused.id().equals(activeVocation());
            boolean can = canDeclare(focused);
            int x = bx + VocationBoardLayout.declareX();
            int w = VocationBoardLayout.DECLARE_W;
            boolean over = inside(mx, my, x, y, w, h);
            McStylePanel.drawSkinButton(g, SKIN, x, y, w, h, ControlState.of(can, over));
            Component label = active
                    ? Component.translatable("screen.wizards_and_beasts.vocation.declared")
                    : Component.translatable("screen.wizards_and_beasts.vocation.declare", focused.displayName());
            GuiText.drawFittedCentered(g, font, label.getString(), x + 3, y + (h - 8) / 2, w - 6,
                    can ? SKIN.ink() : SKIN.muted());
        }
        int x = bx + VocationBoardLayout.doneX();
        int w = VocationBoardLayout.DONE_W;
        McStylePanel.drawSkinButton(g, SKIN, x, y, w, h, ControlState.of(true, inside(mx, my, x, y, w, h)));
        GuiText.drawFittedCentered(g, font, Component.translatable("gui.done").getString(), x + 3, y + (h - 8) / 2,
                w - 6, SKIN.ink());
    }

    // ── input ──────────────────────────────────────────────────────────────

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        if (event.button() == 0) {
            double mx = toDesignX(event.x());
            double my = toDesignY(event.y());
            int plate = VocationBoardLayout.plateAt(mx - bx, my - by, vocations.size());
            if (plate >= 0) {
                focused = vocations.get(plate);
                return true;
            }
            int y = by + VocationBoardLayout.BUTTON_Y;
            int h = VocationBoardLayout.BUTTON_H;
            if (focused != null && canDeclare(focused)
                    && inside(mx, my, bx + VocationBoardLayout.declareX(), y, VocationBoardLayout.DECLARE_W, h)) {
                declare(focused);
                return true;
            }
            if (inside(mx, my, bx + VocationBoardLayout.doneX(), y, VocationBoardLayout.DONE_W, h)) {
                onClose();
                return true;
            }
        }
        return super.mouseClicked(event, isDoubleClick);
    }

    /** Left and right walk the plates, so the board reads without the mouse. */
    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!vocations.isEmpty() && (event.key() == GLFW.GLFW_KEY_LEFT || event.key() == GLFW.GLFW_KEY_RIGHT)) {
            int i = Math.max(0, vocations.indexOf(focused));
            int step = event.key() == GLFW.GLFW_KEY_RIGHT ? 1 : vocations.size() - 1;
            focused = vocations.get((i + step) % vocations.size());
            return true;
        }
        return super.keyPressed(event);
    }

    private double toDesignX(double screenX) {
        return bx + (screenX - bx) / scale;
    }

    private double toDesignY(double screenY) {
        return by + (screenY - by) / scale;
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public void onClose() {
        if (minecraft != null && parent != null) {
            minecraft.setScreen(parent);
            return;
        }
        super.onClose();
    }
}
