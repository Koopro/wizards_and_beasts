# Creatures in the Wild

> **Status:** IMPLEMENTED · last changed 2026-12-25. Source of truth: `creature/spawn/WildHabits.java` (place, hour, rarity,
> room) and `data/wizards_and_beasts/neoforge/biome_modifier/spawn_*.json` (biomes, weight, group). `WildHabitsTest` holds
> the two against each other; this table is a readable copy.

107 of the 114 creatures turn up on their own: the 106 of the table below, and the Inferius. This page says how that works, where each one lives and why.

## 1. Why almost nothing turned up before

| Cause | Effect | Fix |
|---|---|---|
| Every beast was in Minecraft's `CREATURE` category: ten animals around a player, filled with cows and sheep when the land is made, and those never leave. | The game almost never tried to add a beast. | A category of their own, `WIZARDS_AND_BEASTS_WILD` (`META-INF/enumextensions.json`, `WildCategory`): ten beasts around a player, whatever the animals do. |
| World generation did place some beasts, but they follow the despawn rules, unlike animals. | Deleted before anyone could reach them, or about a minute after a player walked 32 blocks away. | World generation no longer places any. A beast stays five minutes with nobody near it, and is let go beyond 128 blocks (`GeoEntityBase`). |
| About 80 creatures had no biome, and `creatureNaturalSpawns = ALPHA_ONLY` held most of the rest back. | 18 kinds were possible in a default world. | Every finished creature is on `AlphaRoster`, and each has a biome or a stated reason not to (section 4). |
| Minecraft turns away any mob whose body touches water, unless the mob says otherwise. | No kelpie, squid, horned serpent, lobalug or Inferius ever spawned. | They say otherwise (`checkSpawnObstruction`). |
| "Night" was tested by darkness at the spot. | Night creatures also filled caves. | Open sky is required, except for the Red Cap, which belongs underground. |
| A companion counted against the ten. | Ten owned beasts at home meant no wild ones there. | Owned beasts are not counted, and never despawn. |

Nothing spawns inside the suitcase (`ModDimensions.EXTENSION_REALM`), and creatures with a `HOSTILE` temperament do not
spawn on Peaceful. Bundimun rot and Ashwinder fire now obey the `mobGriefing` rule, as every other beast already did.

## 2. How a beast is chosen

Every 20 seconds the game picks spots around a player and draws a kind by the biome's weights. Then the habit decides:

1. **Rarity.** A drawn beast comes one time in 3 (common), 5 (uncommon), 8 (rare) or 20 (very rare). The answer is the
   same for a whole group in one 64-block square, so herds arrive together. Weights alone cannot make anything rare: they
   only split the draws of one biome, so the only dragon of a bare peak would come as often as a forest's fairies.
2. **Place and hour.** Day, night, any hour, underground, wizarding stone, beside a fire, or one layer of the water.
3. **Room.** Not more than so many of its kind within so many blocks.
4. **Distance.** Dragons and other killers keep 200 to 800 blocks from the world's spawn point.

## 3. Where each one lives

"Native range" is what the Harry Potter Wiki gives, checked on 2026-12-24 through its API
(<https://harrypotter.fandom.com/api.php>, page of the same name). Most of it goes back to *Fantastic Beasts and Where to
Find Them* (official supplementary material). The **biomes are our interpretation** of that range in every case, because
Minecraft has no Wales or Peru. "Room" reads: this many of its kind within this many blocks.

| Creature | Native range | Biomes | Place | Rarity | Group | Room |
|---|---|---|---|---|---|---|
| `abraxan` | no range given | meadow, plains | day | rare | 1-2 | 4 in 128 |
| `acromantula` | Island of Borneo | dark_forest, jungle | night | uncommon | 1-2 | 8 in 48, 200 from spawn |
| `aethonan` | no range given | plains, meadow, windswept_hills | day | rare | 1-2 | 4 in 128 |
| `antipodean_opaleye` | New Zealand | meadow, windswept_savanna | any hour | very rare | 1 | 1 in 256, 400 from spawn |
| `ashwinder` | Worldwide | soul_sand_valley | beside fire or lava | rare | 1 | 2 in 64 |
| `augurey` | Britain and Ireland | all forest | day | uncommon | 1-2 | 3 in 64 |
| `billywig` | Australia | savanna, savanna_plateau, wooded_badlands | day | uncommon | 1-2 | 4 in 64 |
| `bowtruckle` | Western England, Southern Germany, Scandinavia | all forest | day | common | 1-2 | 4 in 48 |
| `bundimun` | Worldwide | all forest | night | uncommon | 1-2 | 3 in 64 |
| `centaur` | Europe, including Greece, Great Britain, Croatia | dark_forest, old_growth_birch_forest, old_growth_spruce_taiga | day | rare | 1-2 | 4 in 128 |
| `chimaera` | Greece | windswept_savanna, savanna_plateau, wooded_badlands | any hour | very rare | 1 | 1 in 256, 400 from spawn |
| `chinese_fireball` | China | cherry_grove, bamboo_jungle, stony_peaks | any hour | very rare | 1 | 1 in 256, 400 from spawn |
| `chizpurfle` | Worldwide | forest, birch_forest, swamp | any hour | uncommon | 1-2 | 4 in 64 |
| `clabbert` | Existing worldwide | mangrove_swamp, swamp, sparse_jungle | day | uncommon | 1-2 | 3 in 64 |
| `common_welsh_green` | Wales | windswept_hills, windswept_gravelly_hills, windswept_forest, jagged_peaks, stony_peaks | any hour | very rare | 1 | 1 in 256, 400 from spawn |
| `cornish_pixie` | Cornwall, England (mostly) | all forest | day | common | 2-4 | 6 in 48 |
| `crup` | England | plains, forest, birch_forest | day | rare | 1-2 | 3 in 96 |
| `demiguise` | Far East | bamboo_jungle, jungle, cherry_grove | day | rare | 1 | 1 in 96 |
| `diricawl` | Mauritius, Indian Ocean | sparse_jungle, jungle | day | uncommon | 1-2 | 4 in 64 |
| `doxy` | North America, Northern Europe | all taiga | night | common | 2-4 | 6 in 64 |
| `dugbog` | North America, South America, Europe | swamp, mangrove_swamp | any hour | uncommon | 1-2 | 3 in 64 |
| `erkling` | Black Forest and Bavaria, Germany | old_growth_spruce_taiga, old_growth_pine_taiga, dark_forest | night | rare | 1 | 1 in 96, 200 from spawn |
| `erumpent` | Africa | savanna, savanna_plateau | day | rare | 1 | 1 in 128 |
| `fairy` | Existing worldwide, Tír na nÓg | forest, flower_forest, birch_forest, old_growth_birch_forest, dark_forest | any hour | common | 2-4 | 8 in 48 |
| `fire_crab` | Fiji | beach | day | uncommon | 1-2 | 4 in 64 |
| `flobberworm` | no range given | swamp, mangrove_swamp | any hour | common | 1-3 | 6 in 48 |
| `fwooper` | Africa | savanna, sparse_jungle | day | uncommon | 1-2 | 4 in 64 |
| `ghost` | Worldwide | all overworld | wizarding stone, night | common | 1 | 2 in 64 |
| `ghoul` | no range given | all forest | night | uncommon | 1 | 1 in 64 |
| `giant` | Europe, North America (1920s) | windswept_forest, grove, old_growth_spruce_taiga | any hour | very rare | 1 | 1 in 256, 400 from spawn |
| `giant_squid` | no range given | all deep_ocean | deep water | very rare | 1 | 1 in 192 |
| `glumbumble` | Northern Europe | dark_forest, old_growth_birch_forest, taiga | day | uncommon | 1-2 | 4 in 64 |
| `gnome` | Europe, North America | plains, sunflower_plains, flower_forest | any hour | common | 2-4 | 6 in 64 |
| `golden_snidget` | Northern Europe | flower_forest, meadow | day | very rare | 1 | 1 in 128 |
| `granian` | no range given | plains, sunflower_plains, meadow | day | rare | 1-2 | 4 in 96 |
| `graphorn` | Mountains of Europe | stony_peaks, windswept_hills, windswept_gravelly_hills | day | rare | 1 | 2 in 128, 200 from spawn |
| `griffin` | Greece | stony_peaks, jagged_peaks, windswept_gravelly_hills | day | rare | 1 | 1 in 128 |
| `grindylow` | Great Britain, Ireland | river, swamp | bottom of the water | common | 1-3 | 5 in 64 |
| `hebridean_black` | Hebrides Islands, Scotland | windswept_hills, windswept_gravelly_hills, stony_shore | any hour | very rare | 1 | 1 in 256, 400 from spawn |
| `hidebehind` | Massachusetts, United States of America, North America | dark_forest, forest | night | rare | 1 | 1 in 96, 200 from spawn |
| `hippocampus` | Greece | lukewarm_ocean, deep_lukewarm_ocean, warm_ocean | water surface | rare | 1-2 | 4 in 128 |
| `hippogriff` | Europe | meadow, windswept_hills, windswept_forest | day | uncommon | 1-3 | 6 in 96 |
| `hodag` | North America, mostly Wisconsin | taiga, old_growth_pine_taiga, swamp | night | rare | 1 | 1 in 96 |
| `horklump` | Scandinavia | taiga, old_growth_pine_taiga, old_growth_spruce_taiga, forest | any hour | common | 1-3 | 5 in 48 |
| `horned_serpent` | North America, Far East, Western Europe (formerly) | river, swamp | water surface | rare | 1 | 1 in 128 |
| `household_elf` | no range given | all overworld | wizarding stone, night | common | 1 | 3 in 48 |
| `hungarian_horntail` | Hungary | stony_peaks, windswept_gravelly_hills | any hour | very rare | 1 | 1 in 256, 400 from spawn |
| `imp` | Britain & Ireland | swamp, river | any hour | uncommon | 1-2 | 4 in 64 |
| `jarvey` | Great Britain, Ireland, North America | plains, forest, birch_forest | day | uncommon | 1-2 | 2 in 64 |
| `jobberknoll` | Northern Europe, North America | forest, birch_forest, taiga | day | common | 1-3 | 5 in 64 |
| `kappa` | Japan | swamp, mangrove_swamp | water surface | rare | 1 | 1 in 96, 200 from spawn |
| `kelpie` | no range given | all river | water surface | uncommon | 1 | 1 in 96 |
| `knarl` | Northern Europe, North America | plains, flower_forest, forest | any hour | uncommon | 1-2 | 3 in 64 |
| `kneazle` | Britain | forest, birch_forest, taiga | any hour | rare | 1-2 | 3 in 96 |
| `leprechaun` | Ireland | flower_forest, forest, meadow | day | rare | 1-2 | 4 in 96 |
| `lethifold` | The tropics | jungle, bamboo_jungle, mangrove_swamp | night | very rare | 1 | 1 in 256, 400 from spawn |
| `lobalug` | North Sea | cold_ocean, deep_cold_ocean | bottom of the water | uncommon | 1-2 | 3 in 64 |
| `mackled_malaclaw` | Europe | stony_shore, beach | any hour | uncommon | 1-2 | 3 in 64 |
| `manticore` | Greece | windswept_savanna, savanna_plateau, wooded_badlands | any hour | very rare | 1 | 1 in 256, 400 from spawn |
| `matagot` | France (possibly) | all overworld | wizarding stone, night | common | 1 | 2 in 64 |
| `merperson` | Originally Greece, now found worldwide | ocean, deep_ocean, lukewarm_ocean, deep_lukewarm_ocean, warm_ocean | bottom of the water | rare | 1-2 | 4 in 128 |
| `moke` | Great Britain, Ireland | plains, forest, meadow | any hour | uncommon | 1-2 | 3 in 64 |
| `mooncalf` | Existing worldwide | meadow, plains, sunflower_plains | night | common | 2-3 | 6 in 64 |
| `murtlap` | Great Britain | beach, snowy_beach, stony_shore | any hour | uncommon | 1-2 | 4 in 64 |
| `niffler` | Great Britain | all badlands | night | uncommon | 1-2 | 3 in 64 |
| `nogtail` | Europe, Russia, North America, South America | plains, sunflower_plains | night | uncommon | 1-2 | 3 in 64 |
| `norwegian_ridgeback` | Norway | snowy_slopes, grove, jagged_peaks | any hour | very rare | 1 | 1 in 256, 400 from spawn |
| `nundu` | East Africa | savanna | any hour | very rare | 1 | 1 in 256, 800 from spawn |
| `occamy` | Far East, India | bamboo_jungle, jungle | day | very rare | 1 | 1 in 128 |
| `owl` | Various, including Great Britain | forest, birch_forest, dark_forest, taiga, old_growth_pine_taiga, old_growth_spruce_taiga | night | uncommon | 1-2 | 3 in 64 |
| `peeves` | no range given | all overworld | wizarding stone, night | common | 1 | 1 in 128 |
| `peruvian_vipertooth` | Peru | jungle, sparse_jungle | any hour | very rare | 1 | 1 in 256, 400 from spawn |
| `phoenix` | Egypt, India, China | stony_peaks, savanna_plateau, windswept_savanna | day | very rare | 1 | 1 in 256 |
| `plimpy` | Worldwide | river | bottom of the water | common | 1-3 | 6 in 64 |
| `pogrebin` | Russia | snowy_taiga, taiga, snowy_plains | night | uncommon | 1 | 2 in 96 |
| `porlock` | England, Southern Ireland | plains, meadow | day | uncommon | 1-2 | 3 in 64 |
| `puffskein` | no range given | plains, forest, birch_forest, meadow | any hour | common | 1-3 | 5 in 64 |
| `pukwudgie` | United States of America | swamp, mangrove_swamp, dark_forest | night | uncommon | 1-2 | 3 in 64 |
| `qilin` | Kweilin, China | cherry_grove, bamboo_jungle | day | very rare | 1 | 1 in 256 |
| `quintaped` | Isle of Drear | stony_shore | any hour | very rare | 1-2 | 3 in 256, 800 from spawn |
| `ramora` | Indian Ocean | warm_ocean, lukewarm_ocean, deep_lukewarm_ocean | water surface | uncommon | 1-2 | 4 in 64 |
| `red_cap` | Northern Europe | all overworld | underground | rare | 1 | 2 in 96 |
| `reem` | North America, Far East | sunflower_plains, windswept_forest | day | very rare | 1 | 2 in 192 |
| `romanian_longhorn` | Romania | windswept_forest, old_growth_spruce_taiga | any hour | very rare | 1 | 1 in 256, 400 from spawn |
| `rougarou` | Swamps in Louisiana, United States of America | swamp, mangrove_swamp | night | uncommon | 1 | 1 in 96 |
| `runespoor` | Burkina Faso, Africa | all savanna | day | rare | 1 | 1 in 96 |
| `salamander` | Existing worldwide | nether_wastes, basalt_deltas | beside fire or lava | common | 1-2 | 4 in 48 |
| `sea_serpent` | Atlantic Ocean, Pacific Ocean, Mediterranean Sea, Great Lake | all deep_ocean | deep water | very rare | 1 | 1 in 256 |
| `shrake` | Atlantic Ocean | ocean, deep_ocean, cold_ocean, deep_cold_ocean | water surface | uncommon | 1-3 | 5 in 64 |
| `snallygaster` | United States of America | old_growth_birch_forest, windswept_forest | day | rare | 1 | 1 in 128, 200 from spawn |
| `sphinx` | Egypt | desert | any hour | rare | 1 | 1 in 192, 200 from spawn |
| `streeler` | Africa | savanna, savanna_plateau, sparse_jungle, mangrove_swamp | day | uncommon | 1-2 | 4 in 64 |
| `swedish_short_snout` | Sweden | frozen_peaks, snowy_slopes | any hour | very rare | 1 | 1 in 256, 400 from spawn |
| `swooping_evil` | no range given | jungle, bamboo_jungle | night | rare | 1 | 1 in 128, 200 from spawn |
| `tebo` | Congo, Zaire | sparse_jungle, savanna | day | rare | 1 | 2 in 128, 200 from spawn |
| `thestral` | British Isles, France, Iberian Peninsula, Ireland | dark_forest, taiga, snowy_taiga, old_growth_pine_taiga, old_growth_spruce_taiga | night | uncommon | 1-2 | 6 in 64 |
| `three_headed_dog` | no range given | windswept_gravelly_hills, stony_peaks, windswept_hills | night | very rare | 1 | 1 in 256, 400 from spawn |
| `thunderbird` | Arizona, United States of America | desert, badlands, eroded_badlands, wooded_badlands | day | rare | 1 | 1 in 192, 200 from spawn |
| `toad` | no range given | swamp, mangrove_swamp | any hour | common | 1-3 | 5 in 48 |
| `troll` | Europe (originally Scandinavia) | windswept_hills, windswept_forest, dark_forest, taiga, old_growth_spruce_taiga | any hour | rare | 1 | 1 in 128, 200 from spawn |
| `ukrainian_ironbelly` | Ukraine | stony_peaks, windswept_gravelly_hills | any hour | very rare | 1 | 1 in 256, 400 from spawn |
| `unicorn` | Northern Europe | old_growth_birch_forest, dark_forest, flower_forest | day | rare | 1 | 2 in 128 |
| `wampus_cat` | Appalachian Mountains, North America | windswept_forest, old_growth_pine_taiga | any hour | rare | 1 | 1 in 128, 300 from spawn |
| `werewolf` | World-wide | forest, dark_forest, taiga, old_growth_pine_taiga | night | uncommon | 1 | 2 in 96 |
| `yeti` | Tibet | snowy_slopes, frozen_peaks, jagged_peaks, ice_spikes | any hour | rare | 1 | 1 in 128, 200 from spawn |
| `zouwu` | China | bamboo_jungle, cherry_grove | any hour | very rare | 1 | 1 in 256 |

`inferius` has a rule of its own: black cave water, no sky, block light 3 or lower, fewer than six within 32 blocks, uncommon.

**Interpretation worth naming**

- `antipodean_opaleye`: the wiki names New Zealand and says it lives in valleys, so it gets green upland, not peaks.
- `ashwinder`, `salamander`: both come from fire. The only place in Minecraft where fire burns by itself is the Nether.
- `quintaped`: lives only on the Isle of Drear. A stony shore, very rare and 800 blocks out, is the nearest thing.
- `three_headed_dog`, `sphinx`, `griffin`: known as guards of treasure; a wild one is our reading of where they came from.
- `centaur`, `merperson`, `giant`, `ghost`, `household_elf`, `peeves`: beings, not beasts. They turn up where they would live.

**Unknown, so our own design:** `swooping_evil` has no recorded homeland. Jungle by night is our choice.

## 4. Never wild

| Creature | Why | How to meet one |
|---|---|---|
| `basilisk` | hatched by a Dark wizard from a hen's egg under a toad; not a wild species | Chamber of Secrets, breeding ritual |
| `boggart` | lives shut in, takes the shape of a fear | comes out of chests |
| `dementor` | bound to Azkaban | Azkaban |
| `obscurus` | a suppressed child's magic, not a species | command, Obscurial heritage |
| `maledictus` | a woman under a blood curse, not a species | command, egg |
| `blast_ended_skrewt` | Hagrid's own crossbreed of Manticore and Fire Crab | command, egg |
| `pygmy_puff` | bred by the Weasley twins for their shop | command, egg |

## 5. Settings

- `creatureNaturalSpawns`: `ALPHA_ONLY` (default, today every creature), `ALL`, `NONE`.
- One creature can be switched off for a world in the Creature Lab (`creature/<id>/natural_spawn`).
- A datapack can replace any `spawn_<id>.json`.

## 6. Checks

- `WildHabitsTest`: every creature has a habit or a reason; habits and files name the same beasts; water beasts live where
  there is water; groups fit their room; every condition has words; rarity comes out as stated.
- GameTests `wild_*`: category and placement, a biome for every beast, how long one stays, the places, the room.
- `WB_WILD_PROBE=all ./gradlew runWildProbe`: a dedicated server on generated land, a stand-in player in each biome, and a
  count of what came (`build/wild-probe/wild_probe_report.txt`). With `WB_WILD_PROBE_SURE=1` rarity and distance are left out and
  every arrival is taken away again, which answers what can come at all rather than how often.
