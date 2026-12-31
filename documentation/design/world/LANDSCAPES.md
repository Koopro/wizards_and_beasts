# Landscapes: the mod's own terrain

> **Status:** Prototype 2026-12-31 (`world/landscape/`): sea cliffs only, in a world type of their own. Six more landscapes are drawn, not built.

## What a player gets

The world type **Wizarding Landscapes** (`wizards_and_beasts:landscapes`) in the world creation screen. On a server:
`level-type=wizards_and_beasts\:landscapes`. Along temperate coasts, in about half of all regions, the land rises 60 to 85
blocks out of the sea: banded rock with grassy ledges, slots cut into the edge, stacks in the water, sea caves a boat can enter
with dry ground at the back, heath with a few pines on top. Rivers keep their valleys, which are the way up on foot.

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
| `LandscapeFunctions` | Wrappers around three functions of vanilla's noise router: `final_density` (the rock, per block), `preliminary_surface_level` (so the sea wins over underground water), `continents` (unchanged; the biome source finds the landscape through it). |
| `LandscapeSurface` | Tilted beds, ledges with turf, rubble; vanilla's rules everywhere else. |
| `LandscapeBiomeSource` | Lays `sea_cliffs` over the vanilla biomes wherever the land is raised. |

`noise_settings/landscapes.json` is vanilla's `overworld` with those three functions wrapped. `LandscapeTests` compares the two,
so a Minecraft update that changes vanilla's file fails there.

Three rules that came out of the test worlds:

- **A wall never leans out.** A column cannot see its neighbours. With overhangs allowed, headland tips lost their foot and
  hung in the air by the thousand blocks.
- **The biome covers the flanks, not only the top.** Otherwise a slope is "plains" to a structure, and Hogsmeade was built into one.
- **The distance to the shore needs a floor under the slope it divides by.** On level ground it leapt, and the land with it.

## Measured (cloud machine, seed 1001)

| | Vanilla | Landscapes |
|---|---|---|
| Generation, cliff coast, ms a chunk (mean of 3 runs each, in turn) | 45.0 | 57.9 |
| Server tick with 338 chunks held, ms | 2.86 | 2.83 |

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
