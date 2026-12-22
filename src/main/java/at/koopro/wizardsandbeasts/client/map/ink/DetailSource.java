package at.koopro.wizardsandbeasts.client.map.ink;

import at.koopro.wizardsandbeasts.map.chart.MapStorey;

/** What the close view asks of the sheets that have arrived, in block coordinates. */
public interface DetailSource {

    byte surface(int x, int z);

    byte plan(MapStorey storey, int x, int z);

    /** Ground height of the 4x4 patch holding this block, or {@link at.koopro.wizardsandbeasts.map.chart.MapSheet#NO_HEIGHT}. */
    short height(int x, int z);
}
