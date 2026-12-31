# Landscapes: the mod's own terrain

> **Status:** Prototype 2026-12-31 (`world/landscape/`): sea cliffs and rock islands, in a world type of their own. Five more landscapes are drawn, not built.

## What a player gets

The world type **Wizarding Landscapes** (`wizards_and_beasts:landscapes`) in the world creation screen. On a server:
`level-type=wizards_and_beasts\:landscapes`. Along temperate coasts, in about half of all regions, the land rises 60 to 85
blocks out of the sea: banded rock with grassy ledges, slots cut into the edge, stacks in the water, sea caves a boat can enter
with dry ground at the back, heath with a few pines on top. Rivers keep their valleys, which are the way up on foot.

Out in temperate open sea lie groups of rock islands, 11 or 12 of them within 5,000 blocks in the test seeds: a large one of
pale and grey beds with a passage a boat can go right through, a hall with a dry bank in its middle, arches that lead over to
one or two neighbours and can be walked, and needles and skerries around. Each island slopes down on one side, so one can land
and walk up.

Any other world type, and every world made before, generates exactly as it did: those worlds name `minecraft:overworld`,
which this mod does not touch. A world cannot be switched over later.

The game calls worlds of this type experimental and asks once before opening one. That is vanilla's rule for any generator that
is not its own.

## Sources

The shape follows real places. That the films' cave outing was shot at the first one is fact; that the wizarding world's
coasts look like this in general is this mod's own idea.

| What | Source |
|---|---|
| The cliffs outside the Horcrux cave in the sixth film | [Cliffs of Moher as filming place](https://thirdeyetraveller.com/cliffs-of-moher-harry-potter-cave-horcrux/) |
| The cave lies in sea cliffs, in water too rough for a boat (HBP ch. 26) | [Harry Potter Wiki](https://harrypotter.fandom.com/wiki/Crystal_Cave) |

A boat does reach the caves here. That is a choice for play, against the book's one cave; none of these caves is that one.

## How it works

| Part | Does |
|---|---|
| `Landscape` | A density function that knows, per column, whose land it is and how far the shore lies. It reads vanilla's continentalness, ridges, depth and temperature and one noise of its own (`landscape_region`), through which the seed arrives. |
| `CliffColumn` | The shape in one column: heath, wall, sea bed, rubble, stack, cave. |
| `Isles`, `IsleColumn` | One group of islands, drawn once from its cell's seed, and its shape in one column. A group only stands where the sea is open and temperate all around and no cliff reaches. It adds rock and never takes vanilla's away, its own openings aside. |
| `LandscapeFunctions` | Wrappers around three functions of vanilla's noise router: `final_density` (the rock, per block), `preliminary_surface_level` (so the sea wins over underground water), `continents` (unchanged; the biome source finds the landscape through it). |
| `LandscapeSurface` | Tilted beds, ledges with turf, rubble; vanilla's rules everywhere else. |
| `LandscapeBiomeSource` | Lays `sea_cliffs` over the vanilla biomes wherever the land is raised, and `rocky_isles` over the islands and the ground under them. The deep sea around a group counts as shallow, which keeps Azkaban and ocean monuments out of it. |

`noise_settings/landscapes.json` is vanilla's `overworld` with those three functions wrapped. `LandscapeTests` compares the two,
so a Minecraft update that changes vanilla's file fails there.

Rules that came out of the test worlds:

- **A wall never leans out.** A column cannot see its neighbours. With overhangs allowed, headland tips lost their foot and
  hung in the air by the thousand blocks.
- **The biome covers the flanks, not only the top.** Otherwise a slope is "plains" to a structure, and Hogsmeade was built into one.
- **The distance to the shore needs a floor under the slope it divides by.** On level ground it leapt, and the land with it.

- **The ground under the islands needs their biome too.** Which caves are cut is decided by the biome deep below. With the
  ocean's, a cave took the foot from under a summit.
- **An island keeps clear of the bay an arch stands over.** Its flank would hang there above the opening.

The world type is a prototype and changes with every landscape added. A world of this type explored before the islands came
still opens, but gets them only in chunks not yet made, so a group can be cut off at the old edge.

## Measured (cloud machine, seed 1001)

| | Vanilla | Landscapes |
|---|---|---|
| Generation, cliff coast, ms a chunk (mean of 2 runs each, in turn) | 43.2 | 47.2 |
| Generation, rock islands, ms a chunk (2 runs; 1 run) | 39.8 | 39.2 |
| Server tick with 338 chunks held, ms | 2.86 | 2.83 |

Most of the first version's extra cost came from working everything out anew for each chunk: `Landscape.mapAll` now hands every
chunk the same instance.

A world of dev opened on this branch and explored on: noise terrain and biomes at 15,376 places are the same. Finished chunks
differ in about one of ten between two runs of the same build, with or without this change, because vanilla places features
in the order chunks happen to be ready.

## Known gaps

- No structure of the mod and no village stands on the cliffs; the heath has room for one.
- Some sea caves have no way in by boat.
- Frame rate not measured on real hardware. Not played with two players.
- Other mods that add biomes to the overworld through their own biome source are not seen by this world type.

## Tools

`LandscapeWorldProbe` (run configuration `landscapeProbe`, inert without `WB_LANDSCAPE_PROBE`): finds coasts, times them, draws
maps, sections and views, looks for loose rock and for a boat's way into each cave. Modes `1`, `ticks` and `structures`.
