package at.koopro.wizardsandbeasts.client.map;

import at.koopro.wizardsandbeasts.client.map.ink.MapInk;
import at.koopro.wizardsandbeasts.map.TrackedEntityEntry;
import at.koopro.wizardsandbeasts.map.chart.MapStorey;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Everybody the map senses: a dot of ink, the footprints behind it and the name beside it.
 *
 * <p>A person on another floor than the one being read is drawn pale: the map is flat, and paling them is the honest
 * way to say "not in this room". Beasts on another floor are left out.
 */
final class MapPeople {

    /** Share of the way a dot closes to its last known place each frame at sixty frames a second. */
    private static final double CLOSING = 0.18;

    /** Pixels within which animals of one kind share a name. */
    private static final int HERD = 40;

    /** A dot on the page whose name is still to be written. */
    private record Mark(UUID who, int x, int y, String name, int ink, boolean pale, boolean person) {
    }

    /** Where a name goes. */
    private record Writing(Component text, int x, int baseline, int ink) {
    }

    /** Pixels a footprint reaches from its middle. */
    private static final int FOOT = 3;

    private final List<Mark> marks = new ArrayList<>();
    private final Map<UUID, double[]> shown = new HashMap<>();
    private long lastFrame;

    void draw(GuiGraphics g, Font font, MapView view, MapLettering lettering, LocalPlayer holder, MapStorey storey,
              boolean people, boolean beasts, boolean foes) {
        long now = System.currentTimeMillis();
        double closing = 1 - Math.pow(1 - CLOSING, Math.clamp((now - lastFrame) / 16.0, 0, 30));
        lastFrame = now;
        MapTrails.step(holder.getUUID(), holder.getX(), holder.getZ(), now);

        boolean here = view.isCountry() || ClientMapAtlas.holderStorey() == storey;
        mark(view, lettering, holder.getUUID(), holder.getX(), holder.getZ(),
                holder.getName().getString(), MapInk.RED, !here, true);

        // People before beasts, so that where names crowd it is the beast that goes without.
        for (int pass = 0; pass < 2; pass++) {
            for (TrackedEntityEntry entry : ClientMapAtlas.entities()) {
                boolean person = entry.category() == TrackedEntityEntry.PLAYER;
                if (person != (pass == 0) || entry.uuid().equals(holder.getUUID())) {
                    continue;
                }
                boolean elsewhere = !view.isCountry() && entry.storey() != storey;
                boolean wanted = switch (entry.category()) {
                    case TrackedEntityEntry.PLAYER -> people;
                    case TrackedEntityEntry.HOSTILE -> foes && !elsewhere && !view.isCountry();
                    default -> beasts && !elsewhere && !view.isCountry();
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
                mark(view, lettering, entry.uuid(), at[0], at[1], entry.displayName(), MapInk.INK, elsewhere, person);
            }
        }
        // Every name has its place before the first foot is set down, so that nobody walks across the writing.
        List<Writing> names = names(font, view, lettering);
        for (Mark mark : marks) {
            steps(g, view, lettering, mark.who(), mark.ink(), mark.pale(), now);
        }
        // Someone who has walked off the page has left their steps on it, but neither dot nor name.
        for (Mark mark : marks) {
            if (!view.contains(mark.x(), mark.y())) {
                continue;
            }
            g.fill(mark.x() - 1, mark.y() - 2, mark.x() + 2, mark.y() + 3, mark.ink());
            g.fill(mark.x() - 2, mark.y() - 1, mark.x() + 3, mark.y() + 2, mark.ink());
        }
        for (Writing name : names) {
            FoldedSheet.writeClear(g, font, name.text(), name.x(), name.baseline(), name.ink());
        }
        marks.clear();
        if (shown.size() > 512) {
            shown.clear();
        }
    }

    /** Notes a dot. Its name waits until every dot is known, so that none is written over one. */
    private void mark(MapView view, MapLettering lettering, UUID who, double worldX, double worldZ, String name,
                      int colour, boolean pale, boolean person) {
        int x = view.pageX(worldX);
        int y = view.pageY(worldZ);
        if (view.contains(x, y)) {
            lettering.keep(x - 3, y - 3, 7, 7);
        }
        marks.add(new Mark(who, x, y, name, pale ? MapInk.THIN : colour, pale, person));
    }

    /** One name beside each dot. In a herd one name stands for all of its kind close by. */
    private List<Writing> names(Font font, MapView view, MapLettering lettering) {
        List<Writing> names = new ArrayList<>();
        List<Mark> named = new ArrayList<>();
        for (Mark mark : marks) {
            if (!view.contains(mark.x(), mark.y())) {
                continue;
            }
            if (mark.person() || named.stream().noneMatch(other -> other.name().equals(mark.name())
                    && Math.abs(other.x() - mark.x()) + Math.abs(other.y() - mark.y()) < HERD)) {
                Writing name = name(font, view, lettering, mark);
                if (name != null) {
                    names.add(name);
                    named.add(mark);
                }
            }
        }
        return names;
    }

    /** The first free place beside the dot; a person is named even where there is none, a beast goes without. */
    private static @Nullable Writing name(Font font, MapView view, MapLettering lettering, Mark mark) {
        Component text = Component.literal(mark.name());
        int x = mark.x();
        int y = mark.y();
        int w = font.width(text);
        int[][] beside = {{x + 6, y - 3}, {x - 6 - w, y - 3}, {x - w / 2, y - 13}, {x - w / 2, y + 6},
                {x + 6, y - 14}, {x + 6, y + 8}, {x - 6 - w, y - 14}, {x - 6 - w, y + 8},
                {x - w / 2, y - 24}, {x - w / 2, y + 17}};
        for (int[] at : beside) {
            if (lettering.take(at[0] - 1, at[1] - 1, w + 2, 10)) {
                return new Writing(text, at[0], at[1] + 7, mark.ink());
            }
        }
        if (!mark.person()) {
            return null;
        }
        int at = x + 6 + w < view.x() + view.w() ? beside[0][0] : beside[1][0];
        lettering.keep(at - 1, y - 4, w + 2, 10);
        return new Writing(text, at, y + 4, mark.ink());
    }

    private static void steps(GuiGraphics g, MapView view, MapLettering lettering, UUID who, int ink, boolean pale, long now) {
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
            if (lettering.near(view.pageX(step.x()), view.pageY(step.z()), FOOT)) {
                continue;
            }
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
