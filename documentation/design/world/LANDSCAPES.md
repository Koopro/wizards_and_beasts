# Landscapes: the mod's own terrain

> **Status:** Prototype 2027-01-01 (`world/landscape/`): sea cliffs, rock islands, highlands, gorges, the ancient forest, mountain cauldrons and underground lakes, in a world type of their own. All seven drawn landscapes are built.

## What a player gets

The world type **Wizarding Landscapes** (`wizards_and_beasts:landscapes`) in the world creation screen. On a server:
`level-type=wizards_and_beasts\:landscapes`. Along temperate coasts, in about half of all regions, the land rises 60 to 85
blocks out of the sea: banded rock with grassy ledges, slots cut into the edge, stacks in the water, sea caves a boat can enter
with dry ground at the back, heath with a few pines on top. Rivers keep their valleys, which are the way up on foot.

Out in temperate open sea lie groups of rock islands, 11 or 12 of them within 5,000 blocks in the test seeds: a large one of
pale and grey beds with a passage a boat can go right through, a hall with a dry bank in its middle, arches that lead over to
one or two neighbours and can be walked, and needles and skerries around. Each island slopes down on one side, so one can land
and walk up.

Inland, on 6 to 10 percent of the land within 5,000 blocks in the test seeds, the rivers lie in highland glens: long lochs with
small islets, a flat valley floor to walk along, pine groves near the water, and high bare ridges with gullies,
crags and scree above heath. High up some flanks hold a tarn in a bowl of rock (at least three within 5,000 blocks in each test seed), whose water
leaves by one gap and runs down into the glen.

Elsewhere inland, on about 3 percent of the same area, a river runs through a gorge: wooded high ground, and in it walls 40 to 60
blocks high that lean out over the water, in thick grey and dark beds with moss, vines and small waterfalls. A boat goes through.
Natural bridges, 7 to 12 of them within 5,000 blocks, lead over it, and beside each a ledge runs from the rim down to the water.

Away from the rivers, on 4 to 5 percent of the same area, stands the ancient forest: a floor of humps and hollows with needles,
moss and mossy rock, and on it oaks and dark oaks 27 to 41 blocks high, with trunks up to eight blocks thick and roots one can
walk under. Young spruces, oaks and ferns fill the ground between. A narrow brook runs in a gully. Flowers grow only in the
glades, 80 to 100 of them within 5,000 blocks, each with a fallen trunk. Centaurs, unicorns, thestrals, acromantulas and the
other creatures of vanilla's dark forest live here too.

Rarely, two to five times within 5,000 blocks in the test seeds, a ring of snowy peaks some 400 to 700 blocks across closes around a
green valley at height 113: a mountain cauldron. In the valley lie a lake, a brook, a flowering meadow and birches, oaks and
pines. From outside one sees only the mountain. On foot the way in is a narrow winding cleft that climbs from the lowest side and is
half blocked by a mossy rock fall, which a path crosses a block at a time; by broom one comes over the crest. The valley is home
to gentle creatures (mooncalf, unicorn, winged horses, hippogriff, porlock, puffskein, snidget), the crags to graphorns, griffins,
trolls and two dragons.

Under a wooded, craggy hill, 15 to 20 times within 5,000 blocks in the test seeds, lies an underground lake: a dark hall 220 blocks long and
155 wide, up to 40 above the water, with dripstone along its edge and a stepped rock island in its middle. There are three ways in. A boat
comes through a waterway from a cove on a river or the sea; on foot one walks down a dry passage from the hillside; a broom fits
through a shaft in the roof, the only place where daylight, moss and ferns are. In two lakes of three a waterfall drops down that
shaft. Inferi can appear in the hall.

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

| The films' school stands over a Scottish loch among mountains (Black Lake, pictures of the films) | [Harry Potter Wiki](https://harrypotter.fandom.com/wiki/Great_Lake) |

| Corrieshalloch Gorge: 60 m deep, 10 m wide at the rim | [National Trust for Scotland](https://nts.org.uk/visit/places/corrieshalloch-gorge/highlights/geology), [Wikipedia](https://en.wikipedia.org/wiki/Corrieshalloch_Gorge) |

The gorge follows that real one; no book or film scene is meant by it. The bridges are this mod's own idea.

| The Forbidden Forest: dense, beech, oak and pine, roots and stumps in the dark | [Harry Potter Wiki](https://harrypotter.fandom.com/wiki/Forbidden_Forest) |

The forest takes the thick trunks and the dark from there. It is an old forest like that one, not that one, and its brook and
glades are this mod's own arrangement.

The mountain cauldron is this mod's own idea; no place in a book or film is meant by it.

The underground lake borrows the black lake in a great cavern, its island and the Inferi from the Horcrux cave (HBP ch. 26, same page
as above). It is not that cave: it has no basin, no enchanted boat and no blood door, and its ways in are open.

The highland shape (glen, loch, corrie, scree, heath) is this mod's own reading of Scotland, not a map of a filming place.

A boat does reach the caves here. That is a choice for play, against the book's one cave; none of these caves is that one.

## How it works

| Part | Does |
|---|---|
| `Landscape` | A density function that knows, per column, whose land it is and how far the shore lies. It reads vanilla's continentalness, ridges, depth and temperature and one noise of its own (`landscape_region`), through which the seed arrives. |
| `CliffColumn` | The shape in one column: heath, wall, sea bed, rubble, stack, cave. |
| `Isles`, `IsleColumn` | One group of islands, drawn once from its cell's seed, and its shape in one column. A group only stands where the sea is open and temperate all around and no cliff reaches. It adds rock and never takes vanilla's away, its own openings aside. |
| `Highlands`, `GlenColumn` | The highlands: how far a column lies from vanilla's river decides its height, from loch bed over valley floor to ridge. One corrie with a tarn at most in a cell of 340 blocks, where its banks have room. |
| `Gorges`, `GorgeColumn` | The gorges, in regions the highlands never touch. The walls are a width per height instead of a height per column, so they may overhang. `Gorges.Crossing` is a bridge with the river's line from it on, which the ledge follows. |
| `AncientForest`, `ForestColumn` | The forest floor, its glades (one at most in a cell of 150 blocks) and its brook, which lies at the same height everywhere so that it never has to fall. |
| `Cauldrons`, `CauldronColumn` | The mountains. One at most in a cell of 2,600 blocks, where a place without river, coast or high vanilla mountain is found, turned so that the way in starts on the lowest land around. The other landscapes give way to it. |
| `Caverns`, `CavernColumn` | The underground lakes. One at most in a cell of 2,200 blocks, on dry temperate ground with water in reach, towards which the hall is turned. Hall, waterway, passage and shaft are each a span of heights per column; the hill over them is raised so that the roof stays thick, and leaves rivers open. |
| `ShaftFallFeature` | The spring high in the shaft's wall. |
| `GiantTreeFeature` | The old trees and the fallen trunks. Runs once a chunk over a grid of 22 blocks, draws a tree in full before it sets a block, and drops leaves that would wither. |
| `LandscapeFunctions` | Wrappers around three functions of vanilla's noise router: `final_density` (the rock, per block), `preliminary_surface_level` (so the sea wins over underground water), `continents` (unchanged; the biome source finds the landscape through it). |
| `LandscapeSurface` | Tilted beds, ledges with turf, rubble; vanilla's rules everywhere else. |
| `LandscapeBiomeSource` | Lays `sea_cliffs` over the vanilla biomes wherever the land is raised, and `rocky_isles` over the islands and the ground under them. `highland_heath` and, near the water, `highland_pinewood` cover the highlands. `gorge` (no trees: rim, bridges, walls) and `gorge_woods` lie along the gorges, `ancient_forest` and `forest_glade` in the forest, `cauldron_mountain` and `hidden_valley` at the cauldrons, with the highlands' pinewood at their foot, and `underground_lake` in the hall and its covered ways in, under `gorge_woods` and heath. The deep sea around a group counts as shallow, which keeps Azkaban and ocean monuments out of it. |

`noise_settings/landscapes.json` is vanilla's `overworld` with those three functions wrapped. `LandscapeTests` compares the two,
so a Minecraft update that changes vanilla's file fails there.

Rules that came out of the test worlds:

- **A wall never leans out**, unless its shape is a width that changes with height, as in the gorges. A column cannot see its neighbours. With overhangs allowed, headland tips lost their foot and
  hung in the air by the thousand blocks.
- **The biome covers the flanks, not only the top.** Otherwise a slope is "plains" to a structure, and Hogsmeade was built into one.
- **The distance to the shore needs a floor under the slope it divides by.** On level ground it leapt, and the land with it.

- **The ground under the islands needs their biome too.** Which caves are cut is decided by the biome deep below. With the
  ocean's, a cave took the foot from under a summit.
- **An island keeps clear of the bay an arch stands over.** Its flank would hang there above the opening.

- **The distance to a river explodes at a watershed.** There the ridge noise is flat; without a least slope the ridges grew into needles.
- **A tarn's water comes from the surface rule, not the aquifer.** It gets a tick like any placed water, so it runs out by its gap. Its
  banks must lie wholly in the highlands and clear of the loch, or it runs out on all sides; `LandscapeTests` walks around each one.
- **A path needs an even line.** The nearest point on the river leaps on the inside of a bend, and the path with it; weighing all
  points near by does not. `LandscapeTests` walks up from the water at each bridge. Where a gorge is too short for a path there is no bridge.
- **No springs on walls over a narrow cleft.** One spring covered the whole way in with water.
- **Features must keep vanilla's order.** A berry patch before the mushrooms is a cycle with the old pine taiga, and no chunk loads. `LandscapeTests` asks vanilla's sorter.
- **An underground way out must be followed until the sky is above it.** The first waterway reached the river's old place and ended inside
  the hill raised over it. `LandscapeTests` and the probe now go on until nothing is overhead.
- **The hall needs the sea's own water.** Around it the height of the ground is reported low to the aquifer, or its barriers stand in the lake.
- **Water in the brook needs its neighbours' consent.** Each water block checks that the ground beside it is raised, or the brook ran out
  where the forest ends.

The world type is a prototype and changes with every landscape added. A world of this type explored before the islands, the
highlands, the gorges, the forest, the cauldrons or the lakes came still opens, but gets them only in chunks not yet made, so they can be cut off at the old edge.

## Measured (cloud machine, seed 1001 unless named)

| | Vanilla | Landscapes |
|---|---|---|
| Generation, cliff coast, ms a chunk (mean of 2 runs each, in turn) | 43.2 | 47.2 |
| Generation, rock islands, ms a chunk (2 runs; 1 run) | 39.8 | 39.2 |
| Generation, highlands, seed 4242, ms a chunk (2 runs each, in turn) | 47.6 | 50.5 |
| Generation, gorges, seed 77, ms a chunk (2 runs each, in turn) | 49.0 | 56.3 |
| Generation, ancient forest, ms a chunk (2 runs each, in turn) | 35.0 | 41.9 |
| Generation, mountain cauldron, seed 77, ms a chunk (4 runs each, in turn) | 37.4 | 49.3 |
| Generation, underground lake, seed 77, ms a chunk (2 runs each, in turn) | 42.5 | 53.8 |
| Server tick with 338 chunks held, ms | 2.86 | 2.83 |
| The same in the highlands, seed 4242, one run each | 3.35 | 2.27 |
| The same in the gorges, seed 77, one run each | 4.25 | 3.48 |
| The same at a cauldron, seed 77, 169 chunks, one run each | 1.92 | 1.83 |
| The same at an underground lake, seed 77, 169 chunks, one run each | 1.88 | 1.89 |
| The same in the ancient forest with 169 chunks, one run each | 1.65 | 2.05 |

Most of the first version's extra cost came from working everything out anew for each chunk: `Landscape.mapAll` now hands every
chunk the same instance.

A world of dev opened on this branch and explored on: noise terrain and biomes at 15,376 places are the same. Finished chunks
differ in about one of ten between two runs of the same build, with or without this change, because vanilla places features
in the order chunks happen to be ready.

## Known gaps

- No structure of the mod and no village stands on the cliffs; the heath has room for one.
- The heather is allium; the game has none and the mod has no block for it yet.
- At three of 29 bridges in the test seeds the ledge breaks off before the water.
- A snatcher camp may stand in the ancient forest, but none was met in the test worlds.
- Nothing is built in a hidden valley yet; it has room for one special place.
- A cauldron takes about a third longer to generate than vanilla's land there, which is far lower. They are rare.
- Nothing is built on a lake's island yet; it has room for one special place. The hall is dark: bring light.
- An underground lake takes about a quarter longer to generate than vanilla's land there.
- Some sea caves have no way in by boat.
- Frame rate not measured on real hardware. Not played with two players.
- Other mods that add biomes to the overworld through their own biome source are not seen by this world type.

## Tools

`LandscapeWorldProbe` (run configuration `landscapeProbe`, inert without `WB_LANDSCAPE_PROBE`): finds coasts, islands and glens, times them, draws
maps, sections and views, looks for loose rock and for a boat's way into each cave. Modes `1`, `ticks` and `structures`.
