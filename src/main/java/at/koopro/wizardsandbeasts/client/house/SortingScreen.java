package at.koopro.wizardsandbeasts.client.house;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette.GuiSkin;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedButton;
import at.koopro.wizardsandbeasts.house.House;
import at.koopro.wizardsandbeasts.house.SortingChoiceC2SPayload;
import at.koopro.wizardsandbeasts.house.SortingOfferS2CPayload;
import at.koopro.wizardsandbeasts.house.SortingRules;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.NonNull;

/**
 * The Sorting: the Hat's voice in the wearer's ear (<i>Philosopher's Stone</i> ch. 7). It names what the wearer has
 * really done and where that leads it; the wearer lets it decide, or pleads against that house.
 */
public class SortingScreen extends Screen {

    private static final int PANEL_W = 288;
    private static final int PANEL_H = 164;
    /** The black inside of the Hat over the wearer's eyes, its stitched brim below. */
    private static final Identifier INSIDE = art("inside");
    /** The Hat itself, its face in the creases. */
    private static final Identifier HAT = art("hat");
    private static final int HAT_W = 56;
    private static final int HAT_H = 64;
    private static final int TEXT_X = 88;
    private static final int TEXT_W = 190;
    private static final int LINE = 10;
    /** The voice: warm and pale in the dark; the verdict a shade brighter. */
    private static final int VOICE = 0xFFE6D3A8;
    private static final int VERDICT = 0xFFF4E8C8;
    private static final int NAME = 0xFFD9B25A;
    private static final GuiSkin SKIN = GuiSkin.SORTING_HAT;
    private static final String KEY = "gui.wizards_and_beasts.sorting.";
    /** Up to this many steps are said in words. */
    private static final int COUNTED_IN_WORDS = 20;

    private final House lean;
    private final Component opening;
    private final Component seen;
    private final Component verdict;
    private int px;
    private int py;

    public SortingScreen(SortingOfferS2CPayload offer) {
        super(Component.translatable(KEY + "title"));
        House parsed = House.byId(offer.house());
        this.lean = parsed != null ? parsed : House.GRYFFINDOR;
        this.opening = Component.translatable(KEY + (offer.sure() ? "opening.sure" : "opening.unsure"));
        this.seen = seen(offer);
        this.verdict = Component.translatable(KEY + "sees." + lean.id()).append(" ")
                .append(Component.translatable(KEY + (offer.sure() ? "sure" : "unsure")));
    }

    private static Identifier art(String name) {
        return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "textures/gui/artefact/sorting/" + name + ".png");
    }

    /** What the Hat found, in its own words, one sentence per deed. */
    private static Component seen(SortingOfferS2CPayload offer) {
        MutableComponent out = Component.empty();
        for (SortingRules.Deed deed : offer.deeds()) {
            Component steps = deed.amount() >= 1 && deed.amount() <= COUNTED_IN_WORDS
                    ? Component.translatable(KEY + "steps." + deed.amount())
                    : Component.translatable(KEY + "steps.many", deed.amount());
            out.append(Component.translatable(KEY + "deed." + deed.id(), steps)).append(" ");
        }
        if (!offer.creature().isEmpty()) {
            Component creature = Component.translatable(offer.creature());
            String name = creature.getString();
            boolean an = !name.isEmpty() && "AEIO".indexOf(Character.toUpperCase(name.charAt(0))) >= 0;
            out.append(Component.translatable(KEY + (an ? "creature.an" : "creature"), creature));
        }
        if (offer.deeds().isEmpty() && offer.creature().isEmpty()) {
            out.append(Component.translatable(KEY + "nothing_yet"));
        }
        return out;
    }

    @Override
    protected void init() {
        super.init();
        px = (width - PANEL_W) / 2;
        py = (height - PANEL_H) / 2;
        addRenderableWidget(ThemedButton.skinned(px + TEXT_X, py + 122, 92, 18,
                Component.translatable(KEY + "decide"), () -> answer(false), SKIN));
        addRenderableWidget(ThemedButton.skinned(px + TEXT_X + 98, py + 122, 92, 18,
                Component.translatable(KEY + "plead", Component.translatable(lean.nameKey())), () -> answer(true), SKIN));
    }

    private void answer(boolean plead) {
        ClientPacketDistributor.sendToServer(new SortingChoiceC2SPayload(plead));
        onClose();
    }

    @Override
    public void render(@NonNull GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderMenuBackground(g);
        g.blit(RenderPipelines.GUI_TEXTURED, INSIDE, px, py, 0.0F, 0.0F, PANEL_W, PANEL_H, PANEL_W, PANEL_H);
        g.blit(RenderPipelines.GUI_TEXTURED, HAT, px + 16, py + 40, 0.0F, 0.0F, HAT_W, HAT_H, HAT_W, HAT_H);
        g.drawString(font, title, px + TEXT_X, py + 9, NAME, false);
        int y = say(g, opening, py + 22, VOICE);
        y = say(g, seen, y + 3, VOICE);
        say(g, verdict, y + 4, VERDICT);
        super.render(g, mouseX, mouseY, partialTick);
    }

    private int say(GuiGraphics g, Component words, int y, int colour) {
        for (FormattedCharSequence line : font.split(words.copy().withStyle(ChatFormatting.ITALIC), TEXT_W)) {
            g.drawString(font, line, px + TEXT_X, y, colour, false);
            y += LINE;
        }
        return y;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
