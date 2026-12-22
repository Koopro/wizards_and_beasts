package at.koopro.wizardsandbeasts.client.floo.gui;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette.GuiSkin;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.client.gui.widget.ScrollList;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedButton;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedTextField;
import at.koopro.wizardsandbeasts.currency.vault.CurrencyHelper;
import at.koopro.wizardsandbeasts.floo.FlooDestinationDto;
import at.koopro.wizardsandbeasts.network.floo.FlooTravelRequestC2SPayload;
import at.koopro.wizardsandbeasts.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.NonNull;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Locale;

/**
 * Standing in the grate: say where you are going, or point at a grate you know.
 *
 * <p>The line at the top is the way a wizard travels, a name said into the fire, and a mumbled one still connects,
 * only not always to where it was meant. While it is being written the list under it shows the grates it could be;
 * the rest of the name stands there faintly but is never filled in, because saying it right is the traveller's part.
 * Pointing at a row instead is the other door. It cannot be mispronounced, so the server gives it a flat chance of
 * going astray.
 *
 * <p>Nothing is decided here. Whether an address exists, is sealed, may be seen or can be paid for is the server's,
 * and {@code FlooTravelHandler} looks again however long this screen stood open.
 */
public class FlooNetworkScreen extends Screen {

    private static final int PANEL_W = 320;
    private static final int PANEL_H = 228;
    /** Width of the brickwork left and right of the opening. */
    private static final int BRICK = 12;
    private static final int LEFT = 24;
    private static final int CONTENT_W = PANEL_W - 2 * LEFT;
    private static final int FIELD_Y = 37;
    private static final int LIST_Y = 72;
    private static final int ROW_H = 19;
    private static final int ROWS = 6;
    private static final int BUTTON_Y = 190;
    /** Right edge of the column that says whose grate it is, measured from a row's right end. */
    private static final int KIND_RIGHT = 70;

    /** Matches {@code FlooAddress.MAX_LENGTH}; the server validates regardless. */
    private static final int ADDRESS_MAX_LENGTH = 48;

    private static final Identifier HEARTH = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID,
            "textures/gui/artefact/floo/hearth.png");
    private static final GuiSkin SKIN = GuiSkin.FLOO;

    // Lettering on the soot of the opening, and the enamel plates of the grates.
    private static final int MANTEL_TEXT = 0xFFF0E0B8;
    private static final int SOOT_TEXT = 0xFFDCE8D0;
    private static final int SOOT_HINT = 0xFF7AA486;
    private static final int FIELD_EDGE = 0xFF2C6A44;
    private static final int FIELD_FACE = 0xFF0E2418;
    private static final int PLATE = 0xFFD9CBA0;
    private static final int PLATE_HOVER = 0xFFE8DDB8;
    private static final int PLATE_EDGE = 0xFF3A3028;
    private static final int PLATE_SEALED = 0xFF8A8270;
    private static final int PLATE_SEALED_TEXT = 0xFF3E382C;

    private final List<FlooDestinationDto> all;
    /** The rows on show: those that fit what is being said, or all of them. */
    private List<FlooDestinationDto> shown;
    private final String originAddress;
    private final ScrollList list = new ScrollList(ROW_H);

    private String said = "";
    /** The row pointed at in {@link #shown}, or -1 while the traveller is speaking. */
    private int selected = -1;
    private int px;
    private int py;
    private ThemedButton go;
    private ThemedTextField field;

    public FlooNetworkScreen(@NonNull List<FlooDestinationDto> destinations, @NonNull String originAddress) {
        super(Component.translatable("floo.wizards_and_beasts.gui.title.network"));
        this.all = List.copyOf(destinations);
        this.shown = this.all;
        this.originAddress = originAddress;
    }

    @Override
    protected void init() {
        super.init();
        px = (width - PANEL_W) / 2;
        py = (height - PANEL_H) / 2;
        list.setBounds(px + LEFT, py + LIST_Y, CONTENT_W, ROWS * ROW_H);

        field = new ThemedTextField(font, px + LEFT, py + FIELD_Y, CONTENT_W, 18,
                Component.translatable("floo.wizards_and_beasts.gui.speak.prompt"))
                .bare(SOOT_TEXT, SOOT_HINT, FIELD_EDGE)
                .inkHint(Component.translatable("floo.wizards_and_beasts.gui.speak.hint"));
        field.setMaxLength(ADDRESS_MAX_LENGTH);
        field.setValue(said);
        field.setResponder(this::onSaid);
        addRenderableWidget(field);

        go = addRenderableWidget(ThemedButton.skinned(px + LEFT, py + BUTTON_Y, 176, 18,
                Component.translatable("floo.wizards_and_beasts.gui.button.travel"), this::onConfirm, SKIN));
        addRenderableWidget(ThemedButton.skinned(px + LEFT + 182, py + BUTTON_Y, CONTENT_W - 182, 18,
                Component.translatable("floo.wizards_and_beasts.gui.button.cancel"), this::onClose, SKIN));
        setInitialFocus(field);
        refresh();
    }

    /** Speaking lets go of the row pointed at and narrows the list to the grates this could be. */
    private void onSaid(String text) {
        said = text;
        selected = -1;
        shown = matching(all, text);
        list.setScrollOffset(0);
        refresh();
    }

    private static List<FlooDestinationDto> matching(List<FlooDestinationDto> rows, String text) {
        String wanted = text.trim().toLowerCase(Locale.ROOT);
        return wanted.isEmpty() ? rows : rows.stream()
                .filter(row -> row.networkAddress().toLowerCase(Locale.ROOT).contains(wanted)).toList();
    }

    /**
     * Whether there is anything to confirm. For a spoken name only whether something was said: lighting up for
     * addresses that exist would give away the private ones.
     */
    private void refresh() {
        list.setItemCount(shown.size());
        if (field != null) {
            field.setSuggestion(selected < 0 ? rest(said) : null);
        }
        if (go != null) {
            go.active = selected >= 0 ? shown.get(selected).isEnabled() : !said.isBlank();
        }
    }

    /** What is missing from the name, if the list knows one that starts this way. */
    private String rest(String text) {
        if (text.isEmpty()) {
            return null;
        }
        for (FlooDestinationDto row : shown) {
            String name = row.networkAddress();
            if (name.length() > text.length() && name.regionMatches(true, 0, text, 0, text.length())) {
                return name.substring(text.length());
            }
        }
        return null;
    }

    // -- rendering -------------------------------------------------------------------------------

    @Override
    public void render(@NonNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderMenuBackground(graphics);
        graphics.blit(RenderPipelines.GUI_TEXTURED, HEARTH, px, py, 0.0F, 0.0F, PANEL_W, PANEL_H, PANEL_W, PANEL_H);
        drawFloorFire(graphics);

        Component heading = originAddress.isBlank() ? this.title
                : Component.translatable("floo.wizards_and_beasts.gui.heading", this.title, originAddress);
        String fitted = UiText.fit(font, heading.getString(), PANEL_W - 24);
        graphics.drawString(font, fitted, px + (PANEL_W - font.width(fitted)) / 2, py + 8, MANTEL_TEXT, false);

        graphics.drawString(font, Component.translatable("floo.wizards_and_beasts.gui.speak.prompt"),
                px + LEFT, py + 26, SOOT_TEXT, false);
        graphics.fill(px + LEFT, py + FIELD_Y, px + LEFT + CONTENT_W, py + FIELD_Y + 18, FIELD_EDGE);
        graphics.fill(px + LEFT + 1, py + FIELD_Y + 1, px + LEFT + CONTENT_W - 1, py + FIELD_Y + 17, FIELD_FACE);
        graphics.drawString(font, UiText.fit(font,
                Component.translatable("floo.wizards_and_beasts.gui.speak.warning").getString(), CONTENT_W),
                px + LEFT, py + 59, SOOT_HINT, false);

        if (shown.isEmpty()) {
            renderNothing(graphics);
        } else {
            renderList(graphics, mouseX, mouseY);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    /** An empty network has one cause and one cure, so it says both; a name the list does not know may still work. */
    private void renderNothing(GuiGraphics graphics) {
        String[] keys = all.isEmpty()
                ? new String[] {"floo.wizards_and_beasts.gui.empty", "floo.wizards_and_beasts.gui.empty_hint"}
                : new String[] {"floo.wizards_and_beasts.gui.no_match"};
        int y = py + LIST_Y + 24;
        for (String key : keys) {
            for (var line : font.split(Component.translatable(key), CONTENT_W)) {
                graphics.drawString(font, line, px + LEFT, y, SOOT_HINT, false);
                y += font.lineHeight + 2;
            }
        }
    }

    private void renderList(GuiGraphics graphics, int mouseX, int mouseY) {
        int rowW = list.rowWidth() - (list.scrollable() ? 2 : 0);
        Integer hover = list.indexAt(mouseX, mouseY);
        for (int i = list.firstVisible(); i < list.lastVisibleExclusive(); i++) {
            FlooDestinationDto row = shown.get(i);
            int x = list.rowLeft();
            int y = list.rowTop(i);
            boolean open = row.isEnabled();
            graphics.fill(x, y, x + rowW, y + ROW_H - 2, i == selected ? WizardsPalette.GILT_LIGHT : PLATE_EDGE);
            graphics.fill(x + 1, y + 1, x + rowW - 1, y + ROW_H - 3, !open ? PLATE_SEALED
                    : i == selected || hover != null && hover == i ? PLATE_HOVER : PLATE);

            int text = open ? WizardsPalette.PAGE_INK : PLATE_SEALED_TEXT;
            int quiet = open ? WizardsPalette.PAGE_INK_2 : PLATE_SEALED_TEXT;
            Component toll = !open ? Component.translatable("floo.wizards_and_beasts.gui.closed")
                    : row.tollKnuts() > 0 ? Component.literal(CurrencyHelper.formatFromKnuts(row.tollKnuts()))
                    : Component.translatable("floo.wizards_and_beasts.gui.free");
            int right = x + rowW - 6;
            graphics.drawString(font, toll, right - font.width(toll), y + 5,
                    open && row.tollKnuts() <= 0 ? WizardsPalette.PAGE_GOOD : quiet, false);

            Component kind = Component.translatable("floo.wizards_and_beasts.gui.mark."
                    + (row.has(FlooDestinationDto.MINE) ? "mine" : row.has(FlooDestinationDto.PUBLIC) ? "public" : "friend"));
            int kindX = Math.min(right - KIND_RIGHT, right - font.width(toll) - 8) - font.width(kind);
            graphics.drawString(font, kind, kindX, y + 5, quiet, false);

            String name = row.networkAddress() + formatDimension(row.dimensionName());
            graphics.drawString(font, UiText.fit(font, name, kindX - x - 12), x + 6, y + 5, text, false);
        }
        if (list.scrollable()) {
            list.renderScrollbar(graphics, SKIN);
        }
    }

    private static @NonNull String formatDimension(@NonNull String dimensionId) {
        if (dimensionId.equals("minecraft:overworld")) return "";
        int colon = dimensionId.lastIndexOf(':');
        return colon >= 0 ? ", " + dimensionId.substring(colon + 1).replace('_', ' ') : "";
    }

    /** The hearth's own green fire (tools/floo_hearth_art.py): 16 px frames stacked in a strip, one per tick. */
    private static final Identifier[] FLOOR_FIRE = {
            Identifier.fromNamespaceAndPath(
                    WizardsAndBeastsMod.MODID, "textures/gui/floo/floor_fire_0.png"),
            Identifier.fromNamespaceAndPath(
                    WizardsAndBeastsMod.MODID, "textures/gui/floo/floor_fire_1.png")};
    private static final int FIRE_FRAMES = 32;

    /**
     * The same emerald fire the traveller is standing in, burning along the hearth floor under the buttons: a row of
     * 16 px tiles of the animated sprite, each tile a frame apart so the row never flickers in step. Drawn tiles
     * rather than drawn tongues: hand-drawn green blades along a bottom edge read as grass (11-26 look gate).
     */
    private void drawFloorFire(GuiGraphics graphics) {
        long tick = System.currentTimeMillis() / 50L;
        int tile = 16;
        int floor = py + PANEL_H;
        int left = px + BRICK;
        int right = px + PANEL_W - BRICK;
        graphics.enableScissor(left, floor - tile, right, floor);
        for (int x = left, i = 0; x < right; x += tile, i++) {
            int frame = (int) Math.floorMod(tick + i * 7L, FIRE_FRAMES);
            graphics.blit(RenderPipelines.GUI_TEXTURED, FLOOR_FIRE[i & 1], x, floor - tile,
                    0.0F, frame * (float) tile, tile, tile, tile, tile, tile, tile * FIRE_FRAMES);
        }
        graphics.disableScissor();
    }

    // -- input -----------------------------------------------------------------------------------

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN) {
            int dir = key == GLFW.GLFW_KEY_UP ? -1 : 1;
            int next = (selected < 0 ? (dir > 0 ? -1 : shown.size()) : selected) + dir;
            while (next >= 0 && next < shown.size() && !shown.get(next).isEnabled()) {
                next += dir;
            }
            if (next >= 0 && next < shown.size()) {
                select(next);
                list.scrollTo(next);
            }
            return true;
        }
        if ((key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) && go.active
                && !(getFocused() instanceof ThemedButton)) {
            onConfirm();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return list.mouseScrolled(scrollY) || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        Integer index = event.button() == 0 ? list.indexAt(event.x(), event.y()) : null;
        if (index == null) {
            return super.mouseClicked(event, isDoubleClick);
        }
        if (shown.get(index).isEnabled()) {
            boolean again = index == selected;
            select(index);
            if (isDoubleClick && again) {
                onConfirm();
            }
        }
        return true;
    }

    private void select(int index) {
        boolean changed = selected != index;
        selected = index;
        refresh();
        if (changed) {
            playTick(1.8f);
        }
    }

    /** The soft tick of a name catching in the fire. Local only — nobody else hears you browse. */
    private void playTick(float pitch) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.player != null) {
            mc.level.playLocalSound(mc.player.getX(), mc.player.getY(), mc.player.getZ(),
                    ModSounds.FLOO_WHOOSH.get(), net.minecraft.sounds.SoundSource.BLOCKS,
                    0.22f, pitch, false);
        }
    }

    // -- confirm ---------------------------------------------------------------------------------

    private void onConfirm() {
        String address;
        boolean spoken = selected < 0;
        if (spoken) {
            address = field.getValue().trim();
            if (address.isEmpty()) return;
        } else {
            if (selected < 0 || selected >= shown.size()) return;
            FlooDestinationDto dto = shown.get(selected);
            // Belt and braces against a sealed row being confirmed: the button is already disabled
            // for one, and the server refuses one, and this is the third. A sealed destination is the
            // one thing this screen must never be able to send.
            if (!dto.isEnabled()) return;
            address = dto.networkAddress();
        }

        ClientPacketDistributor.sendToServer(new FlooTravelRequestC2SPayload(address, spoken));
        predictSwirl();
        onClose();
    }

    /**
     * A puff of green the instant the button is pressed.
     *
     * <p>Purely cosmetic and purely local. The server is the authority on whether this journey
     * happens at all — it may refuse for a dozen reasons this screen cannot see — so the prediction
     * is deliberately a <em>flourish at the grate</em> and not the departure itself. If the hop is
     * refused a second later the player has seen some sparks, which is honest; predicting the
     * travel would mean animating a journey that never happened.
     */
    private void predictSwirl() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null
                || at.koopro.wizardsandbeasts.Config.reduceScreenEffects) {
            return;
        }
        DustParticleOptions emerald = at.koopro.wizardsandbeasts.floo.FlooCues.emerald(1.3f);
        double cx = mc.player.getX();
        double cy = mc.player.getY() + 0.4;
        double cz = mc.player.getZ();
        for (int i = 0; i < 28; i++) {
            double angle = (Mth.TWO_PI / 28) * i;
            double radius = 0.35 + mc.level.random.nextDouble() * 0.3;
            mc.level.addParticle(emerald,
                    cx + Math.cos(angle) * radius,
                    cy + mc.level.random.nextDouble() * 1.1,
                    cz + Math.sin(angle) * radius,
                    0, 0.05, 0);
        }
        mc.level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, cx, cy, cz, 0, 0.08, 0);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
