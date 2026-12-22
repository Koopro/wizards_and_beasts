package at.koopro.wizardsandbeasts.client.career.gui;

import at.koopro.wizardsandbeasts.client.education.gui.ExamInk;
import at.koopro.wizardsandbeasts.client.education.gui.ScaledParchmentScreen;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.client.gui.McStylePanel;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.ui.ConfirmDialog;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.client.gui.util.GuiText;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedButton;
import at.koopro.wizardsandbeasts.client.education.ClientOWLCache;
import at.koopro.wizardsandbeasts.currency.vault.CurrencyHelper;
import at.koopro.wizardsandbeasts.network.career.ChooseProfessionPacket;
import at.koopro.wizardsandbeasts.education.exam.OWLGrade;
import at.koopro.wizardsandbeasts.education.exam.OWLSubject;
import at.koopro.wizardsandbeasts.career.Profession;
import at.koopro.wizardsandbeasts.career.ProfessionEligibility;
import at.koopro.wizardsandbeasts.career.ProfessionEligibility.Requirement;
import at.koopro.wizardsandbeasts.education.exam.Qualification;
import at.koopro.wizardsandbeasts.career.CareerProfile;
import at.koopro.wizardsandbeasts.career.track.CareerLadder;
import at.koopro.wizardsandbeasts.client.career.ClientCareerState;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Choosing a career after the O.W.L.s, as the careers-advice leaflets spread on a desk (GUI redesign B,
 * 2026-12-15).
 *
 * <p>Lore: before the O.W.L.s every fifth-year sees their Head of House for careers advice, and the common
 * room fills with leaflets and pamphlets about wizarding careers (CANON, OotP ch.29). Every career here is one
 * leaflet; those a player's grades open are crisp and ticked, the rest are faded and name the first grade still
 * missing ("Potions A"), so the list answers "why not?" at a glance instead of saying "Not qualified". The picked
 * leaflet opens on the right: its headline (ORIGINAL DESIGN, one per career), every grade it asks for next to the
 * player's own, and where it leads: the ranks with their wage a day ({@link CareerLadder}). Choosing still goes
 * through the confirm card. A career nobody can take ({@link Profession#offered()}) has no leaflet.
 *
 * <p>Eligibility is {@link ProfessionEligibility}'s, the same rule the server applies on choosing.
 */
public class ProfessionSelectionScreen extends ScaledParchmentScreen {

    private static final int W = 478;
    private static final int H = 290;
    private static final int COLS = 4;
    private static final int LEAF_W = 70;
    private static final int LEAF_H = 60;
    private static final int GAP = 5;
    private static final int GRID_X = 12;
    private static final int GRID_Y = 24;
    private static final int DETAIL_X = 316;
    private static final int DETAIL_Y = 22;
    private static final int BUTTON_H = 16;

    private static final Identifier DESK = Identifier.fromNamespaceAndPath(
            WizardsAndBeastsMod.MODID, "textures/gui/spell_menu/desk.png");
    private static final int DESK_INK = 0xFFE9DCC0;
    private static final int DESK_INK_2 = 0xFFC8B89A;
    private static final int DESK_EDGE = 0xFF1C1410;
    private static final int SHADOW = 0x5A000000;
    private static final int LEAF = 0xFFF1E6C8;
    private static final int LEAF_FADED = 0xFFE2D4AE;
    private static final int LEAF_EDGE = 0xFFB99B63;
    private static final int LEAF_PICKED = 0xFFC9973A;
    private static final int FADE = 0x99E2D4AE;
    private static final int BAND = 0xFF5C2A1E;
    private static final int BAND_INK = 0xFFE9DCC0;
    private static final int BAND_INK_2 = 0xFFEBC874;

    /** The careers with a leaflet, in the order they lie on the desk. */
    private static final List<Profession> LEAFLETS =
            Arrays.stream(Profession.values()).filter(Profession::offered).toList();
    /** From this many grades on, each takes one line instead of two, so the ranks still fit below them. */
    private static final int MANY_GRADES = 4;

    /** What lies on each leaflet's cover: an item of the trade, looked up by id so a missing one falls back to paper. */
    private static final Map<Profession, String> ICONS = new EnumMap<>(Map.ofEntries(
            Map.entry(Profession.AUROR, "auror_robe_chest"),
            Map.entry(Profession.HEALER, "dittany"),
            Map.entry(Profession.WANDMAKER, "wand_blank"),
            Map.entry(Profession.MAGIZOOLOGIST, "monster_book_of_monsters"),
            Map.entry(Profession.CURSE_BREAKER, "galleon"),
            Map.entry(Profession.POTIONEER, "bezoar"),
            Map.entry(Profession.HIT_WIZARD, "dragon_hide_gloves"),
            Map.entry(Profession.OBLIVIATOR, "memory_vial"),
            Map.entry(Profession.UNSPEAKABLE, "time_turner"),
            Map.entry(Profession.PROFESSOR, "quill"),
            Map.entry(Profession.QUIDDITCH_PLAYER, "quaffle"),
            Map.entry(Profession.JOURNALIST, "daily_prophet"),
            Map.entry(Profession.HERBOLOGIST, "mandrake")));

    private final Map<OWLSubject, OWLGrade> grades;
    private final Map<Profession, ItemStack> icons = new EnumMap<>(Profession.class);
    private final ConfirmDialog confirm = new ConfirmDialog();
    private Profession picked;

    public ProfessionSelectionScreen(@NonNull Map<OWLSubject, OWLGrade> grades) {
        super(Component.translatable("owls.screen.profession_title"));
        this.grades = grades;
        Profession first = LEAFLETS.getFirst();
        for (Profession p : LEAFLETS) {
            if (isClientEligible(p)) {
                first = p;
                break;
            }
        }
        this.picked = first;
        for (Profession p : LEAFLETS) {
            Item item = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, ICONS.get(p)));
            icons.put(p, new ItemStack(item == Items.AIR ? Items.PAPER : item));
        }
    }

    @Override
    protected void init() {
        super.init();
        layout(W, H);
        rebuildButtons();
    }

    private int boardX() {
        return width / 2 - W / 2;
    }

    private int boardY() {
        return height / 2 - H / 2;
    }

    private void rebuildButtons() {
        clearWidgets();
        int x0 = boardX() + DETAIL_X + 8;
        int x1 = boardX() + W - 18;
        int y = boardY() + H - 10 - BUTTON_H - 8;
        ThemedButton take = addRenderableWidget(new ThemedButton(sx(x0), sy(y), sw(x1 - x0), sw(BUTTON_H),
                Component.translatable("owls.leaflet.take"), () -> confirmChoose(picked)).paper());
        take.tone(McStylePanel.ButtonTone.CONFIRM);
        take.active = isClientEligible(picked);
    }

    private boolean isClientEligible(Profession prof) {
        // The same rule the server applies (ProfessionEligibility), with the N.E.W.T. sheet and the goblin
        // allowance the server synced, so what is greyed here is exactly what the server would refuse.
        return ProfessionEligibility.isEligible(prof, grades, ClientOWLCache.getNewtGrades(), ClientOWLCache.isGoblin());
    }

    private List<Requirement> requirements(Profession prof) {
        return ProfessionEligibility.requirements(prof, ClientOWLCache.isGoblin());
    }

    private boolean met(Requirement r) {
        return r.metBy(grades, ClientOWLCache.getNewtGrades());
    }

    private void confirmChoose(Profession profession) {
        confirm.open(Component.translatable("owls.confirm.profession_title"),
                Component.translatable("owls.confirm.profession_body", Component.translatable(profession.translationKey())),
                Component.translatable("owls.button.choose"), Component.translatable("gui.cancel"),
                McStylePanel.ButtonTone.CONFIRM, () -> {
                    ClientPacketDistributor.sendToServer(new ChooseProfessionPacket(profession));
                    onClose();
                });
    }

    private int leafX(int i) {
        return boardX() + GRID_X + (i % COLS) * (LEAF_W + GAP);
    }

    private int leafY(int i) {
        return boardY() + GRID_Y + (i / COLS) * (LEAF_H + GAP);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // No renderBackground() here: the screen framework already ran it for this frame.
        int bx = boardX();
        int by = boardY();
        beginScaledPass(g);
        g.fill(bx + 3, by + 3, bx + W + 3, by + H + 3, SHADOW);
        McStylePanel.drawTiled(g, DESK, bx, by, W, H, 32);
        ExamInk.outline(g, bx, by, W, H, DESK_EDGE);
        g.drawString(font, title.getString().toUpperCase(Locale.ROOT), bx + 12, by + 8, DESK_INK, false);
        long open = LEAFLETS.stream().filter(this::isClientEligible).count();
        Component count = Component.translatable("owls.leaflet.count", open, LEAFLETS.size());
        g.drawString(font, count, bx + W - 12 - font.width(count), by + 8, DESK_INK_2, false);

        int hovered = leafAt(mouseX, mouseY);
        for (Profession prof : LEAFLETS) {
            renderLeaflet(g, prof, LEAFLETS.indexOf(prof) == hovered);
        }
        renderPamphlet(g);
        g.pose().popMatrix();

        super.render(g, mouseX, mouseY, partialTick);
        confirm.render(g, font, width, height, mouseX, mouseY);
    }

    private void renderLeaflet(GuiGraphics g, Profession prof, boolean hovered) {
        int i = LEAFLETS.indexOf(prof);
        boolean isPicked = prof == picked;
        int x = leafX(i);
        int y = leafY(i) - (isPicked ? 3 : 0);
        boolean eligible = isClientEligible(prof);
        g.fill(x + 2, y + 2, x + LEAF_W + 2, y + LEAF_H + 2, SHADOW);
        g.fill(x, y, x + LEAF_W, y + LEAF_H, isPicked ? LEAF_PICKED : LEAF_EDGE);
        g.fill(x + 1, y + 1, x + LEAF_W - 1, y + LEAF_H - 1, eligible ? LEAF : LEAF_FADED);
        if (hovered && !isPicked) {
            g.fill(x + 1, y + 1, x + LEAF_W - 1, y + 2, LEAF_PICKED);
        }
        g.renderItem(icons.get(prof), x + (LEAF_W - 16) / 2, y + 6);
        if (!eligible) {
            g.fill(x + (LEAF_W - 16) / 2, y + 6, x + (LEAF_W + 16) / 2, y + 22, FADE);
        }
        // The name on one line where it fits, else broken at its hyphen or space onto two: shortening
        // "Magizoologist" to "Magizoolo…" on a leaflet whose whole point is the name read badly.
        int nameInk = eligible ? WizardsPalette.PAGE_INK : WizardsPalette.PAGE_INK_2;
        String name = Component.translatable(prof.translationKey()).getString();
        int room = LEAF_W - 4;
        int split = Math.max(name.indexOf('-') + 1, name.indexOf(' ') + 1);
        if (font.width(name) > room && split > 0) {
            GuiText.drawFittedCentered(g, font, name.substring(0, split).trim(), x + 2, y + 25, room, nameInk);
            GuiText.drawFittedCentered(g, font, name.substring(split).trim(), x + 2, y + 34, room, nameInk);
        } else {
            GuiText.drawFittedCentered(g, font, name, x + 2, y + 29, room, nameInk);
        }
        int ly = y + LEAF_H - 13;
        if (eligible) {
            GuiText.drawFittedCentered(g, font, "✔", x, ly, LEAF_W, WizardsPalette.PAGE_GOOD);
        } else {
            GuiText.drawFittedCentered(g, font, missingLine(prof), x + 2, ly, LEAF_W - 4, WizardsPalette.PAGE_RUBRIC);
        }
    }

    /** The first grade still missing, as "Potions A"; a Professor needs any Outstanding. */
    private String missingLine(Profession prof) {
        if (prof == Profession.PROFESSOR) {
            return Component.translatable("owls.leaflet.any_o").getString();
        }
        for (Requirement r : requirements(prof)) {
            if (!met(r)) {
                return Component.translatable(r.subject().translationKey() + ".short").getString() + " " + r.minGrade().name();
            }
        }
        return "";
    }

    private void renderPamphlet(GuiGraphics g) {
        int x0 = boardX() + DETAIL_X;
        int y0 = boardY() + DETAIL_Y;
        int x1 = boardX() + W - 10;
        int y1 = boardY() + H - 10;
        int x = x0 + 8;
        int w = x1 - x0 - 16;
        g.fill(x0 + 3, y0 + 3, x1 + 3, y1 + 3, SHADOW);
        McStylePanel.drawPaperPanel(g, x0, y0, x1 - x0, y1 - y0);
        g.fill(x0 + 6, y0 + 6, x1 - 6, y0 + 30, BAND);
        String[] headline = Component.translatable("profession." + picked.name().toLowerCase(Locale.ROOT) + ".leaflet")
                .getString().split("\\|", 2);
        GuiText.drawFittedCentered(g, font, headline[0], x0 + 8, y0 + 9, x1 - x0 - 16, BAND_INK);
        if (headline.length > 1) {
            GuiText.drawFittedCentered(g, font, headline[1], x0 + 8, y0 + 19, x1 - x0 - 16, BAND_INK_2);
        }

        int y = y0 + 36;
        g.renderItem(icons.get(picked), x, y);
        CareerProfile profile = CareerProfile.of(picked);
        GuiText.drawFitted(g, font, Component.translatable(picked.translationKey()).getString(), x + 20, y, w - 20,
                WizardsPalette.PAGE_INK);
        GuiText.drawFitted(g, font, Component.translatable(profile.workKey()).getString(), x + 20, y + 10, w - 20,
                WizardsPalette.PAGE_INK_2);
        y += 24;
        List<FormattedCharSequence> desc = font.split(Component.translatable(picked.descriptionKey()), w);
        for (int i = 0; i < Math.min(3, desc.size()); i++) {
            g.drawString(font, desc.get(i), x, y, WizardsPalette.PAGE_INK_3, false);
            y += 10;
        }
        y += 4;
        y = header(g, x, y, w, "owls.leaflet.asks", null);
        y = renderGrades(g, x, y, w) + 4;
        y = header(g, x, y, w, "owls.leaflet.leads", Component.translatable("owls.leaflet.a_day"));
        renderRanks(g, x, y, w);
        g.drawString(font, UiText.fit(font, Component.translatable("owls.leaflet.task", Component.translatable(
                "profession." + picked.name().toLowerCase(Locale.ROOT) + ".task")).getString(), w), x,
                boardY() + H - 10 - BUTTON_H - 19, WizardsPalette.PAGE_INK_2, false);
    }

    /** A section's name in rubric over a rule, with a quiet word at its right end. Returns the y below it. */
    private int header(GuiGraphics g, int x, int y, int w, String key, @Nullable Component aside) {
        g.drawString(font, Component.translatable(key), x, y, WizardsPalette.PAGE_RUBRIC, false);
        if (aside != null) {
            g.drawString(font, aside, x + w - font.width(aside), y, WizardsPalette.PAGE_INK_3, false);
        }
        g.fill(x, y + 9, x + w, y + 10, WizardsPalette.PAGE_RUBRIC);
        return y + 12;
    }

    private int renderGrades(GuiGraphics g, int x, int y, int w) {
        if (picked == Profession.PROFESSOR) {
            requirementRow(g, x, y, w, Component.translatable("owls.leaflet.any_o_long").getString(), null,
                    isClientEligible(picked));
            return y + (isClientEligible(picked) ? 10 : 19);
        }
        List<Requirement> reqs = requirements(picked);
        if (reqs.isEmpty()) {
            for (FormattedCharSequence seq : font.split(Component.translatable("owls.leaflet.open_to_all"), w)) {
                g.drawString(font, seq, x, y, WizardsPalette.PAGE_INK_3, false);
                y += 10;
            }
            return y;
        }
        boolean brief = reqs.size() >= MANY_GRADES;
        for (Requirement r : reqs) {
            String level = Component.translatable(r.level() == Qualification.OWL ? "education.level.owl"
                    : "education.level.newt").getString();
            Map<OWLSubject, OWLGrade> sheet = r.level() == Qualification.OWL ? grades : ClientOWLCache.getNewtGrades();
            OWLGrade yours = sheet.get(r.subject());
            String subject = Component.translatable(r.subject().translationKey() + (brief ? ".short" : "")).getString();
            String text = level + " " + subject + " " + r.minGrade().name();
            if (font.width(text) > w - 10) {
                // The grade stands at the end: a long subject gives way to its short name, not the grade to dots.
                text = level + " " + Component.translatable(r.subject().translationKey() + ".short").getString()
                        + " " + r.minGrade().name();
            }
            if (brief) {
                briefRow(g, x, y, w, text, yours, met(r));
                y += 10;
            } else {
                requirementRow(g, x, y, w, text, yours, met(r));
                y += 19;
            }
        }
        return y;
    }

    /**
     * The ranks as a chain of small squares, each with its wage a day. The first is inked: it is what taking the
     * leaflet's post gives. A career without a track on this server is one post at one wage.
     */
    private void renderRanks(GuiGraphics g, int x, int y, int w) {
        CareerLadder ladder = ClientCareerState.ladder(picked);
        if (ladder == null) {
            rankRow(g, x, y, w, Component.translatable(picked.translationKey()).getString(),
                    CareerProfile.of(picked).dailyWage(), true);
            return;
        }
        for (int i = 0; i < ladder.steps().size(); i++) {
            CareerLadder.Step step = ladder.steps().get(i);
            if (i > 0) {
                g.fill(x + 2, y - 4, x + 3, y + 2, LEAF_EDGE);
            }
            rankRow(g, x, y, w, rankName(picked, step.rankId()), step.wageKnuts(), i == 0);
            y += 10;
        }
    }

    private void rankRow(GuiGraphics g, int x, int y, int w, String name, long wage, boolean first) {
        // To the nearest Sickle: a leaflet names a round figure, and odd Knuts would crowd out the rank's name.
        String pay = CurrencyHelper.formatFromKnuts(
                Math.round(wage / (double) CurrencyHelper.KNUTS_PER_SICKLE) * CurrencyHelper.KNUTS_PER_SICKLE);
        g.fill(x, y + 2, x + 5, y + 7, first ? BAND : LEAF_EDGE);
        int ink = first ? WizardsPalette.PAGE_INK : WizardsPalette.PAGE_INK_2;
        g.drawString(font, UiText.fit(font, name, w - 9 - font.width(pay) - 4), x + 9, y, ink, false);
        g.drawString(font, pay, x + w - font.width(pay), y, ink, false);
    }

    /** A rank's name, or the short form it has where the full one repeats the career ("Senior Magizoologist"). */
    private static String rankName(Profession career, String rankId) {
        String key = "career.wizards_and_beasts." + career.name().toLowerCase(Locale.ROOT) + ".rank." + rankId;
        return I18n.get(I18n.exists(key + ".short") ? key + ".short" : key);
    }

    /** "✔ N.E.W.T. Defence E" with the player's own grade at the right end. */
    private void briefRow(GuiGraphics g, int x, int y, int w, String text, @Nullable OWLGrade yours, boolean ok) {
        int colour = ok ? WizardsPalette.PAGE_GOOD : WizardsPalette.PAGE_RUBRIC;
        String own = yours == null ? "–" : yours.name();
        g.drawString(font, ok ? "✔" : "✕", x, y, colour, false);
        g.drawString(font, UiText.fit(font, text, w - 14 - font.width(own)), x + 10, y, WizardsPalette.PAGE_INK, false);
        g.drawString(font, own, x + w - font.width(own), y, colour, false);
    }

    /** "✔ O.W.L. Charms A" and under it "yours: O", green when met, red when not. */
    private void requirementRow(GuiGraphics g, int x, int y, int w, String text, @Nullable OWLGrade yours, boolean ok) {
        int colour = ok ? WizardsPalette.PAGE_GOOD : WizardsPalette.PAGE_RUBRIC;
        g.drawString(font, ok ? "✔" : "✕", x, y, colour, false);
        g.drawString(font, UiText.fit(font, text, w - 10), x + 10, y, WizardsPalette.PAGE_INK, false);
        if (yours != null || !ok) {
            Component line = yours == null ? Component.translatable("owls.leaflet.yours_none")
                    : Component.translatable("owls.leaflet.yours", yours.name());
            g.drawString(font, line, x + 10, y + 9, colour, false);
        }
    }

    /** The leaflet under a screen-space point, or -1. */
    private int leafAt(double mouseX, double mouseY) {
        double dx = (mouseX - originX) / guiScale + designLeft;
        double dy = (mouseY - originY) / guiScale + designTop;
        for (Profession prof : LEAFLETS) {
            int i = LEAFLETS.indexOf(prof);
            int x = leafX(i);
            int y = leafY(i);
            if (dx >= x && dx < x + LEAF_W && dy >= y - 3 && dy < y + LEAF_H) {
                return i;
            }
        }
        return -1;
    }

    private void pick(Profession prof) {
        if (prof != picked) {
            picked = prof;
            rebuildButtons();
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (confirm.mouseClicked(event.x(), event.y())) {
            return true;
        }
        int i = leafAt(event.x(), event.y());
        if (i >= 0) {
            pick(LEAFLETS.get(i));
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (confirm.keyPressed(event.key())) {
            return true;
        }
        int step = switch (event.key()) {
            case GLFW.GLFW_KEY_LEFT -> -1;
            case GLFW.GLFW_KEY_RIGHT -> 1;
            case GLFW.GLFW_KEY_UP -> -COLS;
            case GLFW.GLFW_KEY_DOWN -> COLS;
            default -> 0;
        };
        if (step != 0) {
            int next = LEAFLETS.indexOf(picked) + step;
            if (next >= 0 && next < LEAFLETS.size()) {
                pick(LEAFLETS.get(next));
            }
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
