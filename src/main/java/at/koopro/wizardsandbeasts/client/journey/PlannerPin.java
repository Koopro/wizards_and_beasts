package at.koopro.wizardsandbeasts.client.journey;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.client.gui.McStylePanel;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.client.journey.gui.QuestJournal;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.logging.LogUtils;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.fml.loading.FMLPaths;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The one task pinned from the Homework Planner: a small paper note in the top left corner with its title and how it
 * stands. Which task is a client's own affair, so it is kept in {@code config/wizards_and_beasts/planner_pins.json},
 * one per world or server, and the server never hears of it.
 */
@NullMarked
public final class PlannerPin {

    public static final Identifier ID = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "planner_pin");

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FMLPaths.CONFIGDIR.get().resolve(WizardsAndBeastsMod.MODID + "/planner_pins.json");
    private static final int PAD = 7;
    private static final int MAX_TEXT = 120;
    /** The note is worked out twice a second, not every frame. */
    private static final int REFRESH_TICKS = 10;

    private static @Nullable String world;
    private static @Nullable String pinned;
    private static QuestJournal.@Nullable Entry shown;
    private static long readAt = Long.MIN_VALUE;

    private PlannerPin() {
    }

    public static boolean isPinned(String id) {
        load();
        return id.equals(pinned);
    }

    /** Pins {@code id}, or takes the note down with null. */
    public static void pin(@Nullable String id) {
        load();
        pinned = id;
        readAt = Long.MIN_VALUE;
        save();
    }

    /** Leaving a world: its note must not hang in the next one. */
    static void forget() {
        world = null;
        pinned = null;
        shown = null;
        readAt = Long.MIN_VALUE;
    }

    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui) {
            return;
        }
        load();
        String id = pinned;
        if (id == null) {
            return;
        }
        long now = mc.level.getGameTime();
        if (now < readAt || now - readAt >= REFRESH_TICKS || readAt == Long.MIN_VALUE) {
            readAt = now;
            shown = QuestJournal.todo().stream().filter(e -> e.id().equals(id)).findFirst().orElse(null);
        }
        QuestJournal.Entry entry = shown;
        if (entry == null) {
            return; // done, or not heard of yet after joining: the planner takes a stale pin down when it is opened
        }
        String title = UiText.fit(mc.font, entry.title().getString(), MAX_TEXT);
        Component line = entry.bars().isEmpty() ? entry.status() : Component.empty()
                .append(entry.bars().getFirst().label()).append(" ").append(entry.bars().getFirst().value());
        String status = UiText.fit(mc.font, line.getString(), MAX_TEXT);
        int w = Math.max(mc.font.width(title), mc.font.width(status)) + 2 * PAD;
        McStylePanel.drawThemedSlip(g, 4, 4, w, 2 * PAD + 19);
        g.drawString(mc.font, title, 4 + PAD, 4 + PAD, WizardsPalette.PAGE_INK, false);
        g.drawString(mc.font, status, 4 + PAD, 4 + PAD + 11,
                entry.tone() == QuestJournal.Tone.URGENT ? WizardsPalette.PAGE_RUBRIC : WizardsPalette.PAGE_INK_2, false);
    }

    // -- the file --------------------------------------------------------------------------------

    private static @Nullable String worldKey() {
        Minecraft mc = Minecraft.getInstance();
        IntegratedServer own = mc.getSingleplayerServer();
        if (own != null) {
            return "world:" + own.getWorldData().getLevelName();
        }
        return mc.getCurrentServer() == null ? null : "server:" + mc.getCurrentServer().ip;
    }

    private static void load() {
        if (world != null) {
            return;
        }
        String key = worldKey();
        if (key == null) {
            return;
        }
        world = key;
        JsonObject all = read();
        pinned = all.has(key) && all.get(key).isJsonPrimitive() ? all.get(key).getAsString() : null;
    }

    private static JsonObject read() {
        if (!Files.exists(FILE)) {
            return new JsonObject();
        }
        try {
            JsonObject all = GSON.fromJson(Files.readString(FILE), JsonObject.class);
            return all == null ? new JsonObject() : all;
        } catch (IOException | JsonParseException e) {
            LOGGER.warn("Could not read {}; starting without a pinned task", FILE, e);
            return new JsonObject();
        }
    }

    private static void save() {
        String key = world;
        if (key == null) {
            return;
        }
        JsonObject all = read();
        String id = pinned;
        if (id == null) {
            all.remove(key);
        } else {
            all.addProperty(key, id);
        }
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(all));
        } catch (IOException e) {
            LOGGER.warn("Could not save the pinned task to {}", FILE, e);
        }
    }
}
