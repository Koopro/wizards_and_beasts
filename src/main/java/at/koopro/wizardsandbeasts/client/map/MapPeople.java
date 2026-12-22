package at.koopro.wizardsandbeasts.client.map;

import at.koopro.wizardsandbeasts.client.map.ink.MapInk;
import at.koopro.wizardsandbeasts.map.TrackedEntityEntry;
import at.koopro.wizardsandbeasts.map.chart.MapStorey;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Everybody the map senses: a dot of ink, the footprints behind it and the name beside it.
 *
 * <p>Whoever is on another floor than the one being read is drawn pale. The map is flat, and paling them is the
 * honest way to say "not in this room".
 */
final class MapPeople {

    /** Share of the way a dot closes to its last known place each frame at sixty frames a second. */
    private static final double CLOSING = 0.18;

    private final Map<UUID, double[]> shown = new HashMap<>();
    private long lastFrame;

    void draw(GuiGraphics g, Font font, MapView view, MapLettering lettering, LocalPlayer holder, MapStorey storey,
              boolean people, boolean beasts, boolean foes) {
        long now = System.currentTimeMillis();
        double closing = 1 - Math.pow(1 - CLOSING, Math.clamp((now - lastFrame) / 16.0, 0, 30));
        lastFrame = now;
        MapTrails.step(holder.getUUID(), holder.getX(), holder.getZ(), now);

        boolean here = view.isCountry() || ClientMapAtlas.storeyOf(holder.getY()) == storey;
        mark(g, font, view, lettering, holder.getUUID(), holder.getX(), holder.getZ(),
                holder.getName().getString(), MapInk.RED, !here, true, now);

        // People before beasts, so that where names crowd it is the beast that goes without.
        for (int pass = 0; pass < 2; pass++) {
            for (TrackedEntityEntry entry : ClientMapAtlas.entities()) {
                boolean person = entry.category() == TrackedEntityEntry.PLAYER;
                if (person != (pass == 0) || entry.uuid().equals(holder.getUUID())) {
                    continue;
                }
                boolean wanted = switch (entry.category()) {
                    case TrackedEntityEntry.PLAYER -> people;
                    case TrackedEntityEntry.HOSTILE -> foes && !view.isCountry();
                    default -> beasts && !view.isCountry();
                };
                if (!wanted) {
                    continue;
                }
                double[] at = shown.computeIfAbsent(entry.uuid(), k -> new double[]{entry.x(), entry.z()});
                if (Math.abs(at[0] - entry.x()) + Math.abs(at[1] - entry.z()) > 24) {
                    at[0] = entry.x();
                    at[1] = entry.z();
                }
                at[0] += (entry.x() - at[0]) * closing;
                at[1] += (entry.z() - at[1]) * closing;
                boolean pale = !view.isCountry() && ClientMapAtlas.storeyOf(entry.y()) != storey;
                mark(g, font, view, lettering, entry.uuid(), at[0], at[1], entry.displayName(), MapInk.INK, pale,
                        person, now);
            }
        }
        if (shown.size() > 512) {
            shown.clear();
        }
    }

    private static void mark(GuiGraphics g, Font font, MapView view, MapLettering lettering, UUID who, double worldX,
                             double worldZ, String name, int colour, boolean pale, boolean mustName, long now) {
        int ink = pale ? MapInk.THIN : colour;
        steps(g, view, who, ink, pale, now);
        int x = view.pageX(worldX);
        int y = view.pageY(worldZ);
        if (!view.contains(x, y)) {
            return;
        }
        g.fill(x - 1, y - 2, x + 2, y + 3, ink);
        g.fill(x - 2, y - 1, x + 3, y + 2, ink);
        lettering.keep(x - 3, y - 3, 7, 7);

        Component text = Component.literal(name);
        int w = font.width(text);
        int[][] beside = {{x + 6, y - 3}, {x - 6 - w, y - 3}, {x - w / 2, y - 13}, {x - w / 2, y + 6}};
        for (int[] at : beside) {
            if (lettering.take(at[0] - 1, at[1] - 1, w + 2, 10)) {
                FoldedSheet.writeClear(g, font, text, at[0], at[1] + 7, ink);
                return;
            }
        }
        if (mustName) {
            int at = x + 6 + w < view.x() + view.w() ? beside[0][0] : beside[1][0];
            FoldedSheet.writeClear(g, font, text, at, y + 4, ink);
            lettering.keep(at - 1, y - 4, w + 2, 10);
        }
    }

    private static void steps(GuiGraphics g, MapView view, UUID who, int ink, boolean pale, long now) {
        // A footprint is five pixels long: further out only every second, fourth ... is set down.
        int every = Math.max(1, (int) Math.ceil(5 / (MapTrails.STEP_BLOCKS * view.scale())));
        int index = 0;
        for (MapTrails.Step step : MapTrails.of(who)) {
            index++;
            if (index % every != 0) {
                continue;
            }
            float age = step.age(now);
            int colour = pale || age > 0.6F ? MapInk.FAINT : age > 0.3F ? MapInk.THIN : ink;
            boolean left = every == 1 ? step.left() : index / every % 2 == 0;
            foot(g, view, view.pageX(step.x()), view.pageY(step.z()), step.heading(), left, colour);
        }
    }

    private static void foot(GuiGraphics g, MapView view, int px, int py, double heading, boolean left, int colour) {
        double fx = Math.cos(heading);
        double fy = Math.sin(heading);
        int side = left ? -1 : 1;
        double x = px - fy * 2 * side;
        double y = py + fx * 2 * side;
        if (!view.contains(x - 3, y - 3) || !view.contains(x + 3, y + 3)) {
            return;
        }
        dot(g, x - fx, y - fy, colour);
        dot(g, x + fx, y + fy, colour);
        dot(g, x + fx * 2, y + fy * 2, colour);
        dot(g, x + fx * 2 - fy, y + fy * 2 + fx, colour);
        dot(g, x + fx - fy, y + fy + fx, colour);
    }

    private static void dot(GuiGraphics g, double x, double y, int colour) {
        int px = (int) Math.round(x);
        int py = (int) Math.round(y);
        g.fill(px, py, px + 1, py + 1, colour);
    }
}
