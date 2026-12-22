package at.koopro.wizardsandbeasts.client.map;

import at.koopro.wizardsandbeasts.client.education.gui.ScaledParchmentScreen;
import at.koopro.wizardsandbeasts.client.map.ink.CountrySource;
import at.koopro.wizardsandbeasts.client.map.ink.MapInk;
import at.koopro.wizardsandbeasts.client.map.ink.PlaceDrawing;
import at.koopro.wizardsandbeasts.client.map.style.MapMarkerStyle;
import at.koopro.wizardsandbeasts.client.map.style.MapStyles;
import at.koopro.wizardsandbeasts.map.MapMarker;
import at.koopro.wizardsandbeasts.map.MapMarkerSource;
import at.koopro.wizardsandbeasts.map.MapSession;
import at.koopro.wizardsandbeasts.map.chart.MapSheet;
import at.koopro.wizardsandbeasts.map.chart.MapSheetBook;
import at.koopro.wizardsandbeasts.map.chart.MapStorey;
import at.koopro.wizardsandbeasts.network.map.MapCloseC2SPayload;
import at.koopro.wizardsandbeasts.network.map.MapLookC2SPayload;
import at.koopro.wizardsandbeasts.network.map.MapWaypointC2SPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The Marauder's Map: one folded sheet with its heading on the flap and the world around the holder on the rest.
 *
 * <p>Held close it shows rooms as a floor plan and open country with every tree; pulled back it turns into the country
 * with its coasts, woods and places. There is one drawing at five distances and no second page. Marks are set with the
 * right button and named by writing on the parchment.
 */
@NullMarked
public class MaraudersMapScreen extends ScaledParchmentScreen {

    private static final String KEY = "screen.wizards_and_beasts.marauders_map.";
    private static final int ROW = 12;
    /** A place this near the holder names the flap. */
    private static final int PLACE_REACH = 160;
    private static final int CLOSE_LOOK_MARGIN = 2;
    private static final int INK_TICKS = 34;
    private static final int LIST_ROWS = 7;

    // What is shown stays as the reader left it until the game is closed.
    private static boolean showPeople = true;
    private static boolean showBeasts = true;
    private static boolean showFoes;
    private static boolean showNames = true;

    private static boolean inkPending;

    private final MapView view = new MapView();
    private final MapPeople people = new MapPeople();
    private FoldedSheet sheet = FoldedSheet.at(0, 0, FoldedSheet.MIN_W, FoldedSheet.MIN_H);
    private MapStorey storey = MapStorey.GROUND;
    private MapStorey holderStorey = MapStorey.GROUND;
    private boolean opened;
    private int inkTicks;

    private boolean dragging;
    private boolean listingMarks;
    private int listScroll;
    private int lookedX = Integer.MIN_VALUE;
    private int lookedZ;
    private int lookedRadius;

    /** Something on the flap that answers a click, laid out anew every frame. */
    private record Spot(int x, int y, int w, int h, Runnable action) {
        private boolean holds(double px, double py) {
            return px >= x && py >= y && px < x + w && py < y + h;
        }
    }

    private final List<Spot> spots = new ArrayList<>();

    /** A mark being named: a new one at a spot, or one that is already there. */
    private static final class Writing {
        private final @Nullable MapMarker marker;
        private final int x;
        private final int z;
        private final StringBuilder text;

        private Writing(@Nullable MapMarker marker, int x, int z, String text) {
            this.marker = marker;
            this.x = x;
            this.z = z;
            this.text = new StringBuilder(text);
        }
    }

    private @Nullable Writing writing;
    private @Nullable MapMarker chosen;

    public MaraudersMapScreen() {
        super(Component.translatable(KEY + "title"));
    }

    /** Called by {@link MapOathScreen} just before it opens the map: the ink then runs out from the wand's tip. */
    static void inkSpreads() {
        inkPending = true;
    }

    /** For a picture of the country: opens pulled back. */
    public static MaraudersMapScreen ofTheCountry() {
        MaraudersMapScreen screen = new MaraudersMapScreen();
        screen.view.setZoom(MapView.COUNTRY + 1);
        return screen;
    }

    // -- Layout

    @Override
    protected void init() {
        super.init();
        int w = FoldedSheet.widthFor(width);
        int h = FoldedSheet.heightFor(height);
        layout(w, h);
        sheet = FoldedSheet.at(designLeft, designTop, w, h);
        view.setViewport(sheet.x + FoldedSheet.FLAP + 1, sheet.y + 1, w - FoldedSheet.FLAP - 2, h - 2);
        if (!opened) {
            opened = true;
            backToMe();
            if (inkPending) {
                inkTicks = INK_TICKS;
            }
            inkPending = false;
        }
    }

    private double toDesignX(double mouseX) {
        return (mouseX - originX) / guiScale + designLeft;
    }

    private double toDesignY(double mouseY) {
        return (mouseY - originY) / guiScale + designTop;
    }

    private @Nullable LocalPlayer holder() {
        return Minecraft.getInstance().player;
    }

    private void backToMe() {
        LocalPlayer holder = holder();
        if (holder != null) {
            view.lookAt(holder.getX(), holder.getZ());
            storey = holderStorey;
        }
    }

    private boolean isAway() {
        LocalPlayer holder = holder();
        return holder != null && !view.contains(view.pageX(holder.getX()), view.pageY(holder.getZ()));
    }

    @Override
    public void tick() {
        super.tick();
        if (inkTicks > 0) {
            inkTicks--;
        }
        LocalPlayer holder = holder();
        if (holder != null) {
            // Going up a stair turns the page with the holder, unless they are reading another floor on purpose.
            MapStorey now = ClientMapAtlas.storeyOf(holder.getY());
            if (now != holderStorey) {
                if (storey == holderStorey) {
                    storey = now;
                }
                holderStorey = now;
            }
        }
        askForSheets();
    }

    /** Tells the server where the page is, so it sends the close view of that and nothing else. */
    private void askForSheets() {
        if (view.isCountry() || !ClientMapAtlas.isOpen()) {
            return;
        }
        int x = (int) Math.floor(view.middleX()) >> 4;
        int z = (int) Math.floor(view.middleZ()) >> 4;
        int radius = Math.min(MapSession.MAX_LOOK_RADIUS,
                (int) Math.ceil(Math.max(view.w(), view.h()) / 2.0 / view.chunkScale()) + CLOSE_LOOK_MARGIN);
        if (x != lookedX || z != lookedZ || radius != lookedRadius) {
            lookedX = x;
            lookedZ = z;
            lookedRadius = radius;
            ClientPacketDistributor.sendToServer(new MapLookC2SPayload(x, z, radius));
        }
    }

    // -- Drawing

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderMenuBackground(g);
        beginScaledPass(g);
        double mx = toDesignX(mouseX);
        double my = toDesignY(mouseY);
        spots.clear();
        sheet.draw(g);
        g.enableScissor(view.x(), view.y(), view.x() + view.w(), view.y() + view.h());
        drawMap(g, mx, my);
        g.disableScissor();
        sheet.compass(g, font);
        sheet.heading(g, font);
        drawFlap(g, mx, my);
        if (inkTicks > 0) {
            drawInkRunning(g, 1F - Math.max(0F, inkTicks - partialTick) / INK_TICKS);
        }
        g.pose().popMatrix();
        super.render(g, mouseX, mouseY, partialTick);
    }

    private void drawMap(GuiGraphics g, double mx, double my) {
        MapPages.draw(g, view, storey, view.isCountry() ? places() : List.of());
        MapLettering lettering = new MapLettering(view.x() + 2, view.y() + 2, view.w() - 4, view.h() - 4);
        lettering.keep(sheet.right() - 40, sheet.bottom() - 62, 40, 62);
        drawMarks(g, lettering, mx, my);
        if (showNames) {
            if (!view.isCountry()) {
                drawSigns(g, lettering);
            }
            drawPlaces(g, lettering);
        }
        LocalPlayer holder = holder();
        if (holder != null) {
            people.draw(g, font, view, lettering, holder, storey, showPeople, showBeasts, showFoes);
        }
    }

    /** The found places as the painter needs them, in the drawing's own pixels at this distance. */
    private List<CountrySource.Place> places() {
        List<CountrySource.Place> places = new ArrayList<>();
        for (MapMarker marker : ClientMapAtlas.markers()) {
            if (marker.source() != MapMarkerSource.DISCOVERY) {
                continue;
            }
            MapMarkerStyle style = MapStyles.marker(marker.type());
            places.add(new CountrySource.Place(style.drawing(), (int) Math.floor(marker.x() * view.scale()),
                    (int) Math.floor(marker.z() * view.scale()), showNames ? font.width(name(marker, style)) : 0));
        }
        return places;
    }

    private static Component plainName(MapMarker marker, MapMarkerStyle style) {
        return marker.label().isBlank() ? Component.translatable(style.name())
                : marker.translatable() ? Component.translatable(marker.label()) : Component.literal(marker.label());
    }

    /** The name as it stands on the drawing: a great place in the Marauders' own hand. */
    private static Component name(MapMarker marker, MapMarkerStyle style) {
        Component plain = plainName(marker, style);
        return style.heading() && marker.source() == MapMarkerSource.DISCOVERY ? FoldedSheet.swash(plain) : plain;
    }

    private void drawPlaces(GuiGraphics g, MapLettering lettering) {
        MapMarker home = placeAround();
        for (MapMarker marker : ClientMapAtlas.markers()) {
            // Close to, the place the holder stands in is named on the flap; its name would lie across the street.
            if (marker.source() != MapMarkerSource.DISCOVERY || !view.isCountry() && marker == home) {
                continue;
            }
            MapMarkerStyle style = MapStyles.marker(marker.type());
            Component name = name(marker, style);
            int x = view.pageX(marker.x());
            int y = view.pageY(marker.z());
            int w = font.width(name);
            int down = view.isCountry() && style.drawing() != PlaceDrawing.NONE ? style.heading() ? 16 : 12 : 4;
            int tall = style.heading() ? 16 : 10;
            if (lettering.take(x - w / 2 - 1, y + down - tall + 3, w + 2, tall)) {
                FoldedSheet.writeClear(g, font, name, x - w / 2, y + down, MapInk.INK);
            }
        }
    }

    /** What the signs over the doors say, written beside the rooms they belong to. */
    private void drawSigns(GuiGraphics g, MapLettering lettering) {
        int x0 = (int) Math.floor(view.worldX(view.x())) >> 4;
        int x1 = (int) Math.floor(view.worldX(view.x() + view.w())) >> 4;
        int z0 = (int) Math.floor(view.worldZ(view.y())) >> 4;
        int z1 = (int) Math.floor(view.worldZ(view.y() + view.h())) >> 4;
        for (int cz = z0; cz <= z1; cz++) {
            for (int cx = x0; cx <= x1; cx++) {
                MapSheet close = ClientMapAtlas.sheets().get(MapSheetBook.key(cx, cz));
                if (close == null) {
                    continue;
                }
                for (MapSheet.Label label : close.labels()) {
                    if (label.storey() == storey) {
                        drawSign(g, lettering, label);
                    }
                }
            }
        }
    }

    private void drawSign(GuiGraphics g, MapLettering lettering, MapSheet.Label label) {
        List<Component> lines = new ArrayList<>(2);
        int w = 0;
        for (String line : label.text().split("\n")) {
            Component text = line.startsWith("@") ? Component.translatable(line.substring(1)) : Component.literal(line);
            if (!text.getString().isBlank()) {
                lines.add(text);
                w = Math.max(w, font.width(text));
            }
        }
        int tall = lines.size() * 10;
        int x = view.pageX(label.x() + 0.5);
        int y = view.pageY(label.z());
        int top = label.below() ? y + 3 : y - tall - 1;
        for (int nudge : new int[]{0, -w / 3, w / 3}) {
            if (lettering.take(x + nudge - w / 2 - 1, top - 1, w + 2, tall)) {
                for (int i = 0; i < lines.size(); i++) {
                    FoldedSheet.writeClear(g, font, lines.get(i), x + nudge - font.width(lines.get(i)) / 2,
                            top + i * 10 + 7, MapInk.INK);
                }
                return;
            }
        }
    }

    // -- Marks

    private List<MapMarker> marks() {
        return ClientMapAtlas.markers().stream()
                .filter(marker -> marker.source() == MapMarkerSource.WAYPOINT)
                .sorted(Comparator.comparingLong(MapMarker::discoveredAt).reversed()).toList();
    }

    private void drawMarks(GuiGraphics g, MapLettering lettering, double mx, double my) {
        for (MapMarker marker : ClientMapAtlas.markers()) {
            if (marker.source() == MapMarkerSource.DISCOVERY || writing != null && writing.marker != null
                    && writing.marker.id().equals(marker.id())) {
                continue;
            }
            int x = view.pageX(marker.x());
            int y = view.pageY(marker.z());
            if (!view.contains(x, y)) {
                continue;
            }
            boolean own = marker.source() == MapMarkerSource.WAYPOINT;
            cross(g, x, y, own ? MapInk.RED : MapInk.THIN);
            lettering.keep(x - 4, y - 4, 9, 9);
            Component name = name(marker, MapStyles.marker(marker.type()));
            int w = font.width(name);
            boolean picked = chosen != null && chosen.id().equals(marker.id());
            if (picked || lettering.take(x + 6, y - 4, w + 2, 10)) {
                FoldedSheet.writeClear(g, font, name, x + 7, y + 4, own ? MapInk.RED : MapInk.THIN);
            }
            if (picked) {
                drawChoice(g, marker, x + 7, y + 8, mx, my);
            }
        }
        if (writing != null) {
            int x = view.pageX(writing.x);
            int y = view.pageY(writing.z);
            cross(g, x, y, MapInk.RED);
            boolean caret = System.currentTimeMillis() / 500 % 2 == 0;
            Component text = Component.literal(writing.text + (caret ? "_" : ""));
            if (writing.text.isEmpty()) {
                FoldedSheet.writeClear(g, font, Component.translatable(KEY + "mark.hint"), x + 7, y + 4, MapInk.THIN);
            } else {
                FoldedSheet.writeClear(g, font, text, x + 7, y + 4, MapInk.RED);
            }
            lettering.keep(x - 4, y - 4, Math.max(90, font.width(text)) + 12, 10);
        }
    }

    /** Under a mark that was clicked: how far it is, and what can be done with it. */
    private void drawChoice(GuiGraphics g, MapMarker marker, int x, int y, double mx, double my) {
        LocalPlayer holder = holder();
        int line = y;
        if (holder != null) {
            int away = (int) Math.round(Math.hypot(marker.x() - holder.getX(), marker.z() - holder.getZ()));
            FoldedSheet.writeClear(g, font, Component.translatable(KEY + "distance", away), x, line + 7, MapInk.THIN);
            line += 11;
        }
        int at = x;
        at = word(g, at, line, "mark.rename", mx, my, () -> {
            writing = new Writing(marker, marker.x(), marker.z(), marker.label());
            chosen = null;
        });
        word(g, at + 8, line, "mark.erase", mx, my, () -> {
            ClientPacketDistributor.sendToServer(MapWaypointC2SPayload.delete(marker.id()));
            chosen = null;
        });
    }

    private int word(GuiGraphics g, int x, int y, String key, double mx, double my, Runnable action) {
        Component text = Component.translatable(KEY + key);
        Spot spot = new Spot(x - 1, y - 1, font.width(text) + 2, 10, action);
        spots.add(spot);
        FoldedSheet.writeClear(g, font, text, x, y + 7, spot.holds(mx, my) ? MapInk.RED : MapInk.INK);
        g.fill(x, y + 8, x + font.width(text), y + 9, spot.holds(mx, my) ? MapInk.RED : MapInk.THIN);
        return x + font.width(text);
    }

    private static void cross(GuiGraphics g, int x, int y, int colour) {
        for (int t = -3; t <= 3; t++) {
            g.fill(x + t, y + t, x + t + 2, y + t + 1, colour);
            g.fill(x + t, y - t, x + t + 2, y - t + 1, colour);
        }
    }

    private void finishWriting() {
        Writing done = writing;
        writing = null;
        if (done == null) {
            return;
        }
        String text = done.text.toString().strip();
        if (done.marker == null) {
            ClientPacketDistributor.sendToServer(MapWaypointC2SPayload.create(done.x, done.z, text));
        } else if (!text.equals(done.marker.label())) {
            ClientPacketDistributor.sendToServer(MapWaypointC2SPayload.rename(done.marker.id(), text));
        }
    }

    // -- The flap

    /** The named place the holder is in or beside, the nearest one if there are several. */
    private @Nullable MapMarker placeAround() {
        LocalPlayer holder = holder();
        if (holder == null) {
            return null;
        }
        MapMarker best = null;
        double nearest = PLACE_REACH;
        for (MapMarker marker : ClientMapAtlas.markers()) {
            if (marker.source() != MapMarkerSource.DISCOVERY) {
                continue;
            }
            double reach = MapStyles.marker(marker.type()).heading() ? 1 : 2.5;
            double away = Math.hypot(marker.x() - holder.getX(), marker.z() - holder.getZ()) * reach;
            if (away < nearest) {
                nearest = away;
                best = marker;
            }
        }
        return best;
    }

    private void drawFlap(GuiGraphics g, double mx, double my) {
        int left = sheet.x + 10;
        int y = sheet.y + 148;
        MapMarker place = view.isCountry() ? null : placeAround();
        Component heading = view.isCountry() ? Component.translatable(KEY + "country")
                : place != null ? plainName(place, MapStyles.marker(place.type()))
                : Component.translatable(KEY + "open_country");
        Component large = FoldedSheet.swash(heading);
        FoldedSheet.write(g, font, font.width(large) <= FoldedSheet.FLAP - 16 ? large : heading, left, y + 10, MapInk.INK);

        if (view.isCountry()) {
            List<MapMarker> marks = marks();
            row(g, y + 16, Component.translatable(KEY + "marks", marks.size()), listingMarks, mx, my,
                    () -> listingMarks = !listingMarks);
            row(g, y + 28, Component.translatable(KEY + "back"), false, mx, my, this::backToMe);
            if (listingMarks) {
                drawMarkList(g, marks, y + 46, mx, my);
            }
        } else {
            int at = y + 16;
            for (MapStorey floor : MapStorey.values()) {
                if (floor == MapStorey.UPPER && place == null && storey != floor && holderStorey != floor) {
                    continue; // open country has no upstairs, unless the holder is standing in one
                }
                row(g, at, Component.translatable(KEY + storeyKey(floor, place)), storey == floor, mx, my, () -> storey = floor);
                at += ROW;
            }
            if (isAway()) {
                row(g, at, Component.translatable(KEY + "back"), false, mx, my, this::backToMe);
            }
        }
        if (!view.isCountry() || !listingMarks) {
            int show = y + 66;
            FoldedSheet.write(g, font, FoldedSheet.swash(Component.translatable(KEY + "show")), left, show + 10, MapInk.INK);
            tick(g, show + 15, "show.people", showPeople, mx, my, () -> showPeople = !showPeople);
            tick(g, show + 27, "show.beasts", showBeasts, mx, my, () -> showBeasts = !showBeasts);
            tick(g, show + 39, "show.foes", showFoes, mx, my, () -> showFoes = !showFoes);
            tick(g, show + 51, "show.names", showNames, mx, my, () -> {
                showNames = !showNames;
                MapPages.countryChanged();
            });
        }
        int low = sheet.bottom() - 50;
        key(g, low, view.isCountry() ? "closer" : "whole", MapInk.INK, mx, my, () -> {
            view.setZoom(view.isCountry() ? 0 : MapView.COUNTRY + 1);
            chosen = null;
        });
        key(g, low + 22, "manage", MapInk.RED, mx, my, this::onClose);
    }

    private static String storeyKey(MapStorey floor, @Nullable MapMarker place) {
        return switch (floor) {
            case UPPER -> "storey.upper";
            case GROUND -> place == null ? "storey.above_ground"
                    : switch (MapStyles.marker(place.type()).drawing()) {
                        case STREET, VILLAGE, HAMLET -> "storey.street";
                        default -> "storey.ground";
                    };
            case BELOW -> place == null ? "storey.caves" : "storey.cellars";
        };
    }

    private void drawMarkList(GuiGraphics g, List<MapMarker> marks, int y, double mx, double my) {
        int left = sheet.x + 16;
        if (marks.isEmpty()) {
            int at = y;
            for (var line : font.split(Component.translatable(KEY + "marks.none"), FoldedSheet.FLAP - 30)) {
                g.drawString(font, line, left, at, MapInk.THIN, false);
                at += 10;
            }
            return;
        }
        listScroll = Math.clamp(listScroll, 0, Math.max(0, marks.size() - LIST_ROWS));
        for (int i = 0; i < Math.min(LIST_ROWS, marks.size()); i++) {
            MapMarker marker = marks.get(i + listScroll);
            Component name = name(marker, MapStyles.marker(marker.type()));
            Component fitted = font.width(name) <= FoldedSheet.FLAP - 30 ? name
                    : Component.literal(font.plainSubstrByWidth(name.getString(), FoldedSheet.FLAP - 36) + "…");
            row(g, y + i * ROW, fitted, false, mx, my, () -> {
                view.lookAt(marker.x(), marker.z());
                chosen = marker;
            });
        }
        if (marks.size() > LIST_ROWS) {
            int track = LIST_ROWS * ROW - 4;
            int knob = Math.max(6, track * LIST_ROWS / marks.size());
            int at = y + (track - knob) * listScroll / (marks.size() - LIST_ROWS);
            g.fill(sheet.x + FoldedSheet.FLAP - 9, y, sheet.x + FoldedSheet.FLAP - 8, y + track, MapInk.FAINT);
            g.fill(sheet.x + FoldedSheet.FLAP - 10, at, sheet.x + FoldedSheet.FLAP - 7, at + knob, MapInk.THIN);
        }
    }

    private void row(GuiGraphics g, int y, Component text, boolean chosenRow, double mx, double my, Runnable action) {
        Spot spot = new Spot(sheet.x + 6, y - 2, FoldedSheet.FLAP - 14, ROW, action);
        spots.add(spot);
        if (chosenRow) {
            for (int k = 0; k < 4; k++) {
                g.fill(sheet.x + 7 + k, y + k, sheet.x + 8 + k, y + 7 - k, MapInk.RED);
            }
        }
        g.drawString(font, text, sheet.x + 16, y, spot.holds(mx, my) ? MapInk.RED : MapInk.INK, false);
    }

    private void tick(GuiGraphics g, int y, String key, boolean on, double mx, double my, Runnable action) {
        Spot spot = new Spot(sheet.x + 12, y - 2, FoldedSheet.FLAP - 20, ROW, action);
        spots.add(spot);
        int x = sheet.x + 16;
        g.fill(x, y, x + 7, y + 1, MapInk.THIN);
        g.fill(x, y + 6, x + 7, y + 7, MapInk.THIN);
        g.fill(x, y, x + 1, y + 7, MapInk.THIN);
        g.fill(x + 6, y, x + 7, y + 7, MapInk.THIN);
        if (on) {
            int[][] stroke = {{1, 3}, {2, 4}, {3, 5}, {4, 4}, {5, 2}, {6, 1}, {7, 0}};
            for (int[] at : stroke) {
                g.fill(x + at[0], y + at[1], x + at[0] + 1, y + at[1] + 1, MapInk.RED);
            }
        }
        g.drawString(font, Component.translatable(KEY + key), x + 12, y,
                spot.holds(mx, my) ? MapInk.RED : MapInk.INK, false);
    }

    private void key(GuiGraphics g, int y, String key, int colour, double mx, double my, Runnable action) {
        int x0 = sheet.x + 10;
        int x1 = sheet.x + FoldedSheet.FLAP - 10;
        Spot spot = new Spot(x0, y, x1 - x0, 16, action);
        spots.add(spot);
        boolean under = spot.holds(mx, my);
        int line = under ? MapInk.INK : MapInk.THIN;
        if (under) {
            g.fill(x0, y, x1, y + 16, MapInk.PAPER);
        }
        g.fill(x0, y, x1, y + 1, line);
        g.fill(x0, y + 15, x1, y + 16, line);
        g.fill(x0, y, x0 + 1, y + 16, line);
        g.fill(x1 - 1, y, x1, y + 16, line);
        Component text = Component.translatable(KEY + key);
        g.drawString(font, text, (x0 + x1) / 2 - font.width(text) / 2, y + 4, colour, false);
    }

    // -- The ink

    /** The sheet is bare but for what the ink has reached: it runs out unevenly from where the wand touched. */
    private void drawInkRunning(GuiGraphics g, float gone) {
        int cx = MapOathScreen.tipX(sheet);
        int cy = MapOathScreen.tipY(sheet);
        double far = Math.hypot(Math.max(cx - sheet.x, sheet.right() - cx), Math.max(cy - sheet.y, sheet.bottom() - cy));
        double reach = far * 1.45 * gone * gone * (3 - 2 * gone);
        for (int y = sheet.y + 1; y < sheet.bottom() - 1; y += 3) {
            int y1 = Math.min(y + 3, sheet.bottom() - 1);
            int first = Integer.MAX_VALUE;
            int last = Integer.MIN_VALUE;
            for (int x = sheet.x + 1; x < sheet.right() - 1; x += 3) {
                double angle = Math.atan2(y - cy, x - cx);
                double ragged = 0.80 + 0.12 * Math.sin(angle * 7 + 1) + 0.08 * Math.sin(angle * 17 + 2);
                if (Math.hypot(x - cx, y - cy) < reach * ragged) {
                    first = Math.min(first, x);
                    last = x + 3;
                }
            }
            if (first > last) {
                sheet.paper(g, sheet.x + 1, y, sheet.right() - 1, y1);
            } else {
                sheet.paper(g, sheet.x + 1, y, first, y1);
                sheet.paper(g, last, y, sheet.right() - 1, y1);
            }
        }
    }

    // -- Hands

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        double mx = toDesignX(event.x());
        double my = toDesignY(event.y());
        if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            for (Spot spot : List.copyOf(spots)) {
                if (spot.holds(mx, my)) {
                    spot.action().run();
                    return true;
                }
            }
        }
        if (!view.contains(mx, my)) {
            return super.mouseClicked(event, doubled);
        }
        finishWriting();
        if (event.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            chosen = null;
            writing = new Writing(null, (int) Math.floor(view.worldX(mx)), (int) Math.floor(view.worldZ(my)), "");
            return true;
        }
        if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            chosen = markAt(mx, my);
            dragging = chosen == null;
            return true;
        }
        return super.mouseClicked(event, doubled);
    }

    private @Nullable MapMarker markAt(double mx, double my) {
        for (MapMarker marker : marks()) {
            int x = view.pageX(marker.x());
            int y = view.pageY(marker.z());
            int w = font.width(name(marker, MapStyles.marker(marker.type())));
            if (mx >= x - 5 && mx < x + 8 + w && my >= y - 5 && my < y + 6) {
                return marker;
            }
        }
        return null;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (dragging) {
            view.drag(dragX / guiScale, dragY / guiScale);
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        double mx = toDesignX(mouseX);
        double my = toDesignY(mouseY);
        if (scrollY == 0) {
            return false;
        }
        if (view.contains(mx, my)) {
            view.zoomAbout(mx, my, scrollY > 0 ? -1 : 1);
            return true;
        }
        if (listingMarks && view.isCountry()) {
            listScroll -= (int) Math.signum(scrollY);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (writing != null) {
            if (event.isAllowedChatCharacter() && writing.text.length() < MapMarker.MAX_LABEL_LENGTH) {
                writing.text.append(event.codepointAsString());
            }
            return true;
        }
        return super.charTyped(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (writing != null) {
            // The pen is on the parchment: every key belongs to the name being written.
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                finishWriting();
            } else if (key == GLFW.GLFW_KEY_ESCAPE) {
                writing = null;
            } else if (key == GLFW.GLFW_KEY_BACKSPACE && !writing.text.isEmpty()) {
                writing.text.setLength(writing.text.offsetByCodePoints(writing.text.length(), -1));
            }
            return true;
        }
        double step = 48 / view.scale();
        switch (key) {
            case GLFW.GLFW_KEY_EQUAL, GLFW.GLFW_KEY_KP_ADD -> view.setZoom(view.zoom() - 1);
            case GLFW.GLFW_KEY_MINUS, GLFW.GLFW_KEY_KP_SUBTRACT -> view.setZoom(view.zoom() + 1);
            case GLFW.GLFW_KEY_LEFT -> view.lookAt(view.middleX() - step, view.middleZ());
            case GLFW.GLFW_KEY_RIGHT -> view.lookAt(view.middleX() + step, view.middleZ());
            case GLFW.GLFW_KEY_UP -> view.lookAt(view.middleX(), view.middleZ() - step);
            case GLFW.GLFW_KEY_DOWN -> view.lookAt(view.middleX(), view.middleZ() + step);
            case GLFW.GLFW_KEY_C -> backToMe();
            default -> {
                return super.keyPressed(event);
            }
        }
        return true;
    }

    @Override
    public void onClose() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.displayClientMessage(Component.translatable(KEY + "managed").withStyle(ChatFormatting.ITALIC), true);
        }
        ClientPacketDistributor.sendToServer(new MapCloseC2SPayload());
        ClientMapAtlas.close();
        MapTrails.clear();
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
