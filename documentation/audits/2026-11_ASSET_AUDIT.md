# Asset audit

> **Status:** Snapshot · last changed 2026-11-11. Records what was true when it was written; check the code before acting on it.

Date: 2026-11-11. Branch `dev`, working tree (includes the uncommitted Basilisk v2 geo/texture and a
concurrent 2-line edit of `lang/en_us.json`). Nothing was changed by this audit: no asset, code or other
document was touched, Gradle was not run.

## 1. How it was measured

All numbers come from scripts kept in a local scratch folder outside the repo:

| Script | What it does | Output |
|---|---|---|
| `audit.py` | inventory, reference integrity, lang, sounds, duplicates (SHA-1), entity texture facts, clip coverage, bones/cubes | `report.txt`, `report.json` |
| `orphans.py` | stricter "is this texture referenced" pass, mob-effect icon parity, main/generated lang drift | `orphans.txt`, `orphans.json` |
| `reach.py` | model reachability from `items/` + `blockstates/`, strict texture use for `textures/item` and `textures/block`, glowmask lit-pixel counts | `reach.txt` |
| `sheets.py` | contact sheets (nearest-neighbour upscale, labelled) | `entity_1..4.png`, `entity_glowmasks.png`, `entity_simplest15.png`, `items_every5th.png`, `items_sub.png`, `blocks_every2nd.png` |

Scope: `src/main/resources/assets/wizards_and_beasts` ("main") and
`src/generated/resources/assets/wizards_and_beasts` ("generated", tracked datagen output), plus
`data/wizards_and_beasts` and 2,670 Java files under `src/main/java` as the reference corpus (4,588 JSON files).

Limits of the method:

- A texture counts as referenced when its path appears in a model/particle/data JSON or a Java literal, or
  when Java builds paths for its folder by concatenation **and** its file name (minus a known suffix/prefix)
  appears as a token. The second route is weaker; it is reported separately.
- Visual grades in §8 are read off UV texture sheets, not off the model in game. See the evidence note there.

## 2. Inventory

| Category | Files | main | generated | Bytes |
|---|---:|---:|---:|---:|
| `textures/gui` (png) | 521 | 521 | 0 | 1,875,873 |
| `textures/item` (png) | 505 | 505 | 0 | 448,395 |
| `textures/bestiary` (png) | 214 | 214 | 0 | 111,842 |
| `textures/entity` (png) | 211 | 211 | 0 | 335,732 |
| `textures/block` (png) | 201 | 201 | 0 | 215,902 |
| `textures/armor` (png) | 48 | 48 | 0 | 82,975 |
| `textures/mob_effect` (png) | 48 | 48 | 0 | 16,124 |
| `textures/particle` (png) | 33 | 33 | 0 | 5,464 |
| `textures/ability` (png) | 16 | 16 | 0 | 6,958 |
| `textures/misc`, `textures/slot` (png) | 2 | 2 | 0 | 9,440 |
| **All textures (png)** | **1,799** | 1,799 | 0 | 3,108,705 |
| `*.png.mcmeta` | 25 | 25 | 0 | 2,944 |
| `models/block` | 450 | 1 | 449 | 166,784 |
| `models/item` | 503 | 162 | 341 | 747,527 |
| `items/` (item definitions) | 565 | 5 | 560 | 121,412 |
| `blockstates/` | 257 | 2 | 255 | 359,572 |
| GeckoLib geo: entity / item / block / armor | 126 / 32 / 9 / 20 (187) | all | 0 | 2,127,932 |
| GeckoLib animations: entity / item / block / armor | 113 / 31 / 9 / 20 (173) | all | 0 | 3,898,141 |
| `particles/` | 15 | 15 | 0 | 2,007 |
| `post_effect/` | 2 | 2 | 0 | 4,117 |
| `atlases/`, `map_biome_style/`, `map_marker_style/`, `painting_variant/` | 1 / 34 / 22 / 7 | all | 0 | 9,434 |
| Core shaders (`shaders/`) | 0 | | | 0 |
| Own audio (`*.ogg`) | 0 | | | 0 |
| **All asset files** | **4,044** | 2,439 | 1,605 | 11,471,552 |

Texture sizes: `textures/item` top level is 343 × 16×16 icons, 47 × 128×128 and 41 × 64×64 UV sheets;
`textures/block` is 169 × 16×16. Three block strips are 16×8192 (512 animation frames each):
`enchanted_ceiling_tile.png`, `floo_grate.png` (66 KB), `warding_stone.png`.

**Lang.** `lang/en_us.json` main: 9,106 keys. Generated `en_us.json`: 869 keys (207 only there). Merged at
build by `build.gradle` (main wins): 9,313 keys. `lang/de_de.json` is `{}` (4 bytes, unchanged since
2026-07-27): 0 of 9,313 keys translated. `LangParityTest` pins "omit the key to fall back", so the empty file
is deliberate, not broken.

**Sounds.** `sounds.json` has 103 events with 167 sample entries. All 167 point at `minecraft:` samples;
0 point at an own `.ogg`; no own sample is missing because none is named. All 103 events have a subtitle
key and every subtitle key exists in `en_us`.

## 3. Reference integrity

### 3.1 Referenced but missing (real defects: 2 paths, 4 files)

| Missing file | Named by |
|---|---|
| `textures/gui/bestiary/entry_placeholder.png` | `data/wizards_and_beasts/bestiary/entries/cornish_pixie.json` lines 24–25 (`iconTexture`, `silhouetteTexture`). **Fixed 2026-11-11 after this audit ran**: the entry now names its own icon and silhouette. |
| `textures/ability/placeholder.png` | `data/wizards_and_beasts/abilities/debug_active.json`, `debug_passive.json`, `debug_toggle.json` (`icon`) |

The Cornish Pixie is the only one of 107 bestiary entries that does not use
`textures/bestiary/icons/<id>.png` + `silhouettes/<id>.png`. Both of those files exist for it
(`textures/bestiary/icons/cornish_pixie.png`, `textures/bestiary/silhouettes/cornish_pixie.png`) and nothing
references them. The three debug abilities are registered from Java (`AbilityDebugBehaviors`,
`DebugAutoGrantSource`); whether a normal player can ever see their icon was not checked.

Not defects (reported by the raw scan, cleared by hand): six `Identifier.withDefaultNamespace(...)` vanilla
textures in `FormModelRenderer` / `VanillaGuiTextures`, and one path that only appears in a Javadoc example
in `JournalArt.java` (`.../journal/signature/mooncalf_dance.png`).

### 3.2 Models, item definitions, blockstates

- 953 model files; **953 reachable** from an item definition or blockstate; 0 dangling `parent`/`model`
  references; 0 models with the removed `builtin/entity` parent.
- 565 item definitions, 257 blockstates, 96 creature definitions: every one has an `en_us` name key.
- No `item.`/`block.`/`entity.` name key in `en_us` belongs to an id that appears nowhere in code or JSON.

### 3.3 Creature definitions

96 files in `data/.../creatures/`. Model, texture and animation path all exist for all 96 (0 broken). The geo's
declared `texture_width/height` equals the PNG size for all 96. Every name in a definition's `clips` list
exists in its animation file (0 missing).

### 3.4 Geo without animation and the reverse

- Animation without a same-name geo: none in any of the four folders.
- Geo without a same-name animation (14), all explained by shared clips:
  7 broom variants `broom_<model>` (share `broom.animation.json`), 4 goblin variants `goblin/<role>` (share
  `goblin_teller`, stated in `GoblinTellerEntity.Variant.assetSubpath`), `kelpie_disguise`, `player`,
  item `elder_wand`.
- 30 entity geos are not named by a creature definition; they belong to bespoke classes, brooms, forms and
  the shield (augurey, bowtruckle, cornish_pixie, dementor, hidebehind, house_elf, mooncalf, niffler,
  phoenix, runespoor, streeler, thestral, veela_harpy, animagus_stag, protego_shield, ...). None is orphaned.

### 3.5 Textures nothing references

Result of the strict pass over all 1,799 PNGs:

| Folder | Explicit path | Folder built in Java + name found | Name only | No name found |
|---|---:|---:|---:|---:|
| ability | 16 | 0 | 0 | 0 |
| armor | 11 | 37 | 0 | 0 |
| bestiary | 212 | 0 | 2 | 0 |
| block | 188 | 13 | 0 | 0 |
| entity | 113 | 98 | 0 | 0 |
| gui | 22 | 457 | 0 | 42 |
| item | 453 | 52 | 0 | 0 |
| mob_effect | 0 | 48 | 0 | 0 |
| particle, misc, slot | 35 | 0 | 0 | 0 |
| **Total** | 1,050 | 705 | 2 | 42 |

The 42 "no name found" files were checked by hand and are **all used**; their names are assembled from two
parts, which the scan cannot see:

- 26 × `gui/sprites/<skin>/button_hover.png`, `button_off.png`: `McStylePanel` builds `"button" + state.suffix`.
- 8 × `gui/skill_tree/chart/region_<tree>.png`: `"region_" + tree.getId()`; 12 × `star_{core,ring,flare,locked}_<size>.png`: `"star_core_" + suffix`.
- `gui/sprites/tooltip/night_frame.png`: vanilla tooltip-style convention (`night_background` + `night_frame`).

Folders where Java concatenates the path, so a file-level orphan can hide: `textures/armor/`,
`textures/block/` (`*_rig`, `*_top/_bottom`, `wizarding_cauldron_*`), `textures/entity/` (`*_glowmask`, forms,
`settlement_npc/`, `goblin/`, `hippogriff/`), `textures/gui/artefact/*`, `textures/gui/bestiary/journal/`,
`textures/gui/container/*`, `textures/gui/map/`, `textures/gui/skill_tree/chart/`, `textures/gui/sprites/`,
`textures/gui/theme/`, `textures/item/` (wand sheets), `textures/item/wand/grain_*`, `textures/item/model/`
(`"model/" + id`), `textures/mob_effect/` (by effect id; 48 icons = 48 registered effects, both ways).

**Truly unused (10 files):**

| File(s) | Evidence |
|---|---|
| `textures/item/amortentia.png`, `draught_of_living_death.png`, `felix_felicis.png`, `pepperup_potion.png`, `polyjuice_potion.png`, `skele_gro.png`, `veritaserum.png`, `wolfsbane_potion.png` | no reachable model names them, no Java path names them; the names only occur as brew ids. Every brew renders through the one tinted `brew` item. Already recorded as S7 in `ITEM_ASSET_AUDIT.md` and left for the owner. |
| `textures/bestiary/icons/cornish_pixie.png`, `textures/bestiary/silhouettes/cornish_pixie.png` | see §3.1; unused only because the entry points at a missing placeholder |

### 3.6 Lang

- `en_us` → `de_de`: all 9,313 keys missing (file is empty by design). `de_de` → `en_us`: 0 extra keys.
- Java `Component.translatable("...")` with a complete literal key in the mod namespace: 978 keys, **0 missing**.
  Key-shaped Java literals `<x>.wizards_and_beasts.<y>`: 1,871, 0 missing. Key-shaped strings in asset/data
  JSON: 403, 0 missing. (75 further literals are prefixes completed at runtime and cannot be checked.)
- 7 `en_us` values are empty strings; all are sign lines (`chamber...sign.*.4`, `settlement...sign.*`), which
  reads as intentional blank lines.
- **Datagen drift:** 662 keys exist in both the hand-written and the generated `en_us.json`; 36 of them have
  different text. Main wins at build, so the shipped text is the hand-written one, but the Java language
  providers are out of date. 26 are `.desc` lines; the 10 names are: `block...pocket_configurator`
  ("Pocket Configurator" vs generated "Expansion Focus"), `block...wizarding_copper_cauldron`,
  `item...death_eater_mask_1/_2/_3/_5` (variant names are shifted: main "Classic/Serpentine/Screaming/Cracked",
  generated "Serpent/Skull/Filigree/Weeping"), `item...portkey.linked`, `item...portkey.unlinked`,
  `screen...skill_tree.maxed`, `screen...skill_tree.need_points`.

## 4. Duplicates (byte-identical textures)

3 groups, 6 files, 952 redundant bytes in total. None is worth a change on size grounds.

| Group | Note |
|---|---|
| `textures/item/demiguise_hair.png` = `textures/item/demiguise_hair_fade_0.png` | fade frame 0 is the base sprite |
| `textures/gui/sprites/marauders_map/scrollbar_thumb.png` = `textures/gui/theme/scrollbar_thumb.png` | skin copy |
| `textures/block/floo_roar.png` = `textures/block/floo_roar_glowmask.png` | the whole sheet is emissive |

## 5. Entity texture facts and placeholder candidates

211 PNGs: 162 colour sheets and 49 glowmasks. Sizes range from 32×16 to 256×248; the commonest are 64×64 (34),
64×32 (22), 64×40 (17). 110 files are not power-of-two and 78 are not a multiple of 16. That is **not a
defect here**: the sizes are packed by the generators and every one matches its geo. Distinct opaque colours
per colour sheet: min 1, median 20, max 40 (one outlier, `protego_shield.png`, 637). The low, even colour
count is the generator palette, so "few colours" alone does not mean placeholder.

Colour sheets under 12 distinct colours (14):

| File | Size | Colours | Reading |
|---|---|---:|---|
| `form/placeholder.png` | 64×64 | 1 | flat white, 100% opaque. Used by `FormModelRenderer` and `PatronusRenderer` as a tint base; the name says placeholder |
| `form/animagus_beetle.png` | 64×32 | 4 | placeholder-grade |
| `form/obscurial_dark.png` | 64×64 | 5 | dark noise fill; plausibly intended |
| `form/animagus_hawk.png` | 32×32 | 6 | 96% opaque with a cream background, unlike every other sheet |
| `boggart.png` | 64×56 | 6 | near-black blob, two eye pixels |
| `ashwinder.png` | 64×16 | 8 | tiny rig |
| `flobberworm.png` | 64×8 | 8 | one segment repeated five times |
| `mackled_malaclaw.png` | 64×32 | 8 | |
| `imp.png`, `lethifold.png`, `matagot.png` | | 9 | lethifold is a near-black rectangle |
| `chizpurfle.png`, `duelling_dummy.png` | | 10 | |
| `bundimun.png` | 64×16 | 11 | |

Glowmasks: none is empty. 24 of 49 light only 2–4 pixels (eyes): acromantula, antipodean_opaleye, boggart,
chimaera, ghoul, glumbumble, grindylow, hebridean_black, hidebehind, imp, kneazle, maledictus, mooncalf,
norwegian_ridgeback, nundu, pogrebin, quintaped, red_cap, rougarou, swedish_short_snout,
ukrainian_ironbelly, wampus_cat, werewolf, yeti. A 2-pixel glow costs a render layer and is hard to see on a
large beast; whether that is wanted is a look question. Four masks light more than 10% of the painted
texels: fairy 59.3%, salamander 31.6%, billywig 18.2%, swooping_evil 12.4%.

`basilisk.png`, `basilisk_glowmask.png` and `basilisk.geo.json` are modified in the working tree (v2 in
progress). Measured as found (128×256, 57 cubes); not judged.

## 6. Animation coverage (113 entity animation files)

| Clip | Files that have it | Files without |
|---|---:|---:|
| idle | 112 | 1 (`protego_shield`, which uses `idle_disc`/`idle_dome`) |
| walk | 88 | 25 |
| run | 8 | 105 |
| fly (also `flap`, `flit`, `hover`, `fly_forward`) | 31 | 82 |
| glide | 19 | 94 |
| takeoff | 19 | 94 |
| land | 19 | 94 |
| swim | 11 | 102 |
| attack / bite / strike / lunge | 74 | 39 |
| hit / hurt / flinch | 106 | 7 |
| death | 103 | 10 |
| sleep (or `rest`) | 1 | 112 |
| eat (`eat` 1, `graze` 31) | 32 | 81 |
| drink | 1 | 112 |
| perch | 0 | 113 |

Against the creature definitions: all 96 data-driven rigs have `death` and a `hit` or `flinch`; all 26
`FLYING` creatures have `fly`; all 11 `AQUATIC` creatures have `swim`. 20 creature rigs have no `walk` (all
fliers, swimmers or the sessile horklump). 26 creature rigs have no attack-type clip (billywig, bundimun,
clabbert, demiguise, diricawl, fairy, flobberworm, glumbumble, gnome, golden_snidget, hippocampus, horklump,
imp, jobberknoll, knarl, lobalug, moke, plimpy, porlock, puffskein, pygmy_puff, qilin, ramora, salamander,
toad, unicorn); whether each needs one depends on its temperament.

Clips per file: median 8; 27 files have 7, 21 have 8, 19 have 9; the largest are 19 and 16.

- Only `idle`: none.
- Only `idle` + `walk` (2): **`hidebehind`, `runespoor`** (both bespoke classes).
- Three clips (3): `goblin_teller` (bow, idle, walk), `house_elf` (attack, idle, walk), `horklump` (death, flinch, idle).

Daily-life clips are the real gap: sleep 1, drink 1, a true `eat` 1, perch 0, run 8.

### Rig size (126 entity geos)

Median 18 bones and 21 cubes; quartiles for cubes 14 / 21 / 29. Largest: phoenix 85, hungarian_horntail 78,
chinese_fireball 65, obscurus 65, demiguise 59, basilisk 57 (WIP). The 15 simplest creature rigs, 16 rows
because three tie at 11 cubes (`protego_shield`, 2 cubes, is not a creature and is left out):

| Rig | Bones | Cubes | | Rig | Bones | Cubes |
|---|---:|---:|---|---|---:|---:|
| flobberworm | 6 | 5 | | plimpy | 6 | 9 |
| lethifold | 6 | 5 | | streeler | 6 | 9 |
| boggart | 7 | 6 | | toad | 8 | 9 |
| ashwinder | 8 | 7 | | ramora | 8 | 10 |
| horklump | 7 | 7 | | doxy | 11 | 11 |
| lobalug | 3 | 7 | | horned_serpent | 10 | 11 |
| puffskein | 5 | 7 | | pogrebin | 12 | 11 |
| pygmy_puff | 5 | 7 | | golden_snidget | 5 | 8 |

32 of the 126 rigs have 14 cubes or fewer.

## 7. What "no problem" was confirmed

No missing model, no unreachable model, no broken creature path, no geo/PNG size mismatch, no empty
glowmask, no glowmask without a base texture, no animated texture with a bad frame height, no `.mcmeta`
without its PNG, no missing lang key for any complete key the scan could see, no sound event without a
subtitle. The asset tree is technically clean; the two dead references in §3.1 are the only load-time
defects found.

## 8. Visual assessment

**Evidence level: low to medium.** These grades come from looking at contact sheets of flat UV texture
sheets and 16 px sprites. A UV sheet shows palette, shading effort and noise, but not silhouette, proportion,
scale or motion, which decide how a creature reads in game. Items and blocks are judged more reliably
because their sprite is what the player sees. Grades: A deliberate, B acceptable, C generic or noisy,
D placeholder. For in-game evidence use the showcase captures; none was taken for this audit.

| Family | Grade | What the sheets show |
|---|---|---|
| Film-look rebuilds: `demiguise.png`, `phoenix.png` | A− / B+ | visibly different from the rest: stroke-level fur on the Demiguise, a 40-colour flame ramp on the Phoenix, the densest sheets in the folder. Basilisk v2 is in progress and not graded. |
| Hippogriff set (`hippogriff.png` + 4 coats) | B+ | 38–40 colours, feather banding, four real coat variants |
| Settlement NPCs (16), goblins (5), villager professions (5) | B+ | per-person clothing, faces and trim; the most hand-directed entity sheets |
| Dragons (10) | B | distinct hue per breed, wing-membrane pattern, belly plates; large sheets. Speckle is uniform across breeds |
| Kelpie / Niffler variants | B− | the variants are near-identical on the sheet (`kelpie/blue_black` vs `green_black`, `niffler/grey` vs base); the difference may not survive at distance |
| Standard rigkit creatures (~70 sheets, e.g. `crup`, `jarvey`, `kneazle`, `porlock`, `red_cap`, `troll`, `graphorn`) | B− / C | one base hue per body part, a light grain, dot eyes. Consistent and clean, but generic: most sheets differ only in palette |
| Brooms (`broom.png` + 7) | C+ | diagonal hatch grain is noisy; `broom/firebolt_supreme.png` adds yellow speckle. The seven models differ only in colour on the sheet |
| Tiny and formless rigs (§6 list) | C / D | `flobberworm.png`, `lethifold.png`, `boggart.png`, `lobalug.png` (one mint fill), `horklump.png`, `puffskein.png`, `pygmy_puff.png` (one hue + two eye pixels), `ashwinder.png`: placeholder-like on the sheet. `streeler.png` is a garish concentric-square rainbow (C). |
| Player forms (`form/`) | D | `animagus_beetle.png` (4 colours), `animagus_hawk.png` (opaque cream background), `placeholder.png` |
| Glowmasks | B | used as eyes/organs; 24 are 2–4 pixels (§5) |
| Item icons, 16 px (every 5th sampled, 89 seen) | A− / B+ | outlined, readable, vanilla-like shading: `butterbeer`, `baby_mandrake`, `bludger`, `hand_of_glory`, `ravenclaws_diadem`, `flying_ford_anglia`. Weak in the sample: none clearly broken. `elder_wand_glint.png` is nearly empty by design (overlay). |
| Spawn eggs (107) | B | one egg template, two marking stamps, recoloured. Consistent and clearly mass-produced |
| Wizard cards (24) | A | framed portraits with rarity border and name plate |
| Item UV sheets (`*_3d.png`, `item/model/*.png`) | not judged | UV layouts; `ITEM_ASSET_AUDIT.md` judged them in hand |
| Wand grain sheets (`item/wand/grain_*.png`, 10) | not judged | the ten look the same at sheet scale; they are tint bases |
| Blocks (every 2nd sampled, 101 seen) | B+ | wood sets, bricks, Gringotts marble, house banners and trunks are coherent. Weaker: `honeydukes_pastel*.png` (near-flat), the eight `stripped_*_log_top` tops are one concentric-square stamp recoloured |

Honest summary: the mod has no broken-looking sprite in the samples, and items and blocks are in good
shape. The creature folder splits three ways: a few deliberate sheets (the rebuilds, hippogriff, NPCs), a
large generic middle that is clean but palette-swapped, and roughly ten tiny rigs plus three player forms
that still look like placeholders.

## 9. Stale claims in older documents

| Document | Claim | Measured now |
|---|---|---|
| `ENTITY_ART_AUDIT.md` §2 | "Rigs with a `death` clip: 0" | 103 of 113 files, all 96 data-driven rigs |
| `ENTITY_ART_AUDIT.md` §2, §3.7 | "hit/flinch on 38 of 96" | all 96 data-driven rigs (106 of 113 files) |
| `ENTITY_ART_AUDIT.md` §3.3 | Dementor is one cube; geo 64×64 vs PNG 256×256 | 20 bones, 28 cubes; geo and PNG both 128×72 |
| `ENTITY_ART_AUDIT.md` §3.8 | Fairy: 100% of painted texels glow | 59.3% (still the highest of all masks) |
| `ENTITY_ART_AUDIT.md` §2 | 50 creatures with a glowmask | 49 entity glowmask files (the 50th `_glowmask` is `block/floo_roar`) |
| `ITEM_ASSET_AUDIT.md` §2 | 538 item definitions, 483 item PNGs | 565 and 505 |
| `ITEM_ASSET_AUDIT.md` S2 | 6 models parent `builtin/entity` | 0 |
| `ITEM_ASSET_AUDIT.md` S3 | 8 unreachable item models + 6 textures | 0 unreachable models; the named textures no longer exist |
| `ITEM_ASSET_AUDIT.md` S6 | `death_eater_mask_1.png` = `death_eater_mask.png` | no longer identical; only the `demiguise_hair_fade_0` pair remains |
| `ITEM_ASSET_AUDIT.md` S8 | `wand_glowmask.png`, `elder_wand_glowmask.png` painted but unused | both files are gone |
| `ITEM_ASSET_AUDIT.md` S7 | 8 per-potion sprites never drawn | **still true** (§3.5) |
| `BEAST_RENAISSANCE.md` §2.1 | clip counts per species | 17 rows are low after the flight framework: the 10 dragons say 8 (now 12); abraxan, aethonan, granian, griffin, snallygaster, thunderbird say 9 (now 13); demiguise says 6 (now 14) |
| `BEAST_RENAISSANCE.md` §2.1 | Visual: demiguise C, phoenix B | both predate the film-look rebuilds |
| `PROJECT_AUDIT.md` §1 | "Textures (entity) 165" | 165 is the top folder only; 211 with subfolders. Its other figures (505 / 201, 187 geo / 173 animations, 0 `.ogg`, the clip coverage line) are confirmed exactly |
| `VISUAL_RENAISSANCE.md` §4.1, §4.7 | lowest cube counts; 0 audio files, 103 events, 167 entries | confirmed |

`VISUAL_CONSISTENCY_AUDIT.md` makes in-game claims (scale, particles, shading) that a file scan cannot check;
it was not reconciled beyond its mob-effect note (48 icons, 48 effects).

## 10. What to fix

### Free (technical, no look approval needed)

1. `src/main/resources/data/wizards_and_beasts/bestiary/entries/cornish_pixie.json` lines 24–25: point
   `iconTexture` / `silhouetteTexture` at the existing
   `textures/bestiary/icons/cornish_pixie.png` and `textures/bestiary/silhouettes/cornish_pixie.png` instead of
   the missing `textures/gui/bestiary/entry_placeholder.png`. Fixes one dead reference and two unused files.
2. `src/main/resources/data/wizards_and_beasts/abilities/debug_active.json`, `debug_passive.json`,
   `debug_toggle.json`: `icon` names the missing `textures/ability/placeholder.png`. Point them at an existing
   ability icon (or confirm the debug abilities never reach a client UI).
3. Language providers behind `src/generated/resources/assets/wizards_and_beasts/lang/en_us.json`: bring the
   36 drifted keys (§3.6) in line with the hand-written file, or drop them from datagen. No shipped text
   changes, because main already wins.
4. `JournalArt.java`: the Javadoc example names a file that does not exist (`mooncalf_dance.png`). Comment only.
5. Correct the stale lines listed in §9 in the older documents (or mark those documents as history).

### Owner (changes how something looks, or deletes art)

1. The 8 unused potion sprites in `textures/item/` (§3.5): wire them to brews or delete them. Open since
   2026-09-25.
2. Player forms: `textures/entity/form/animagus_beetle.png`, `animagus_hawk.png`, `placeholder.png` are the
   weakest entity sheets.
3. Tiny and formless creatures (flobberworm, lethifold, boggart, lobalug, horklump, puffskein, pygmy_puff,
   ashwinder, streeler): decide which deserve a rebuild and which are fine as small background life.
4. Daily-life clips: sleep, drink, eat and perch exist on 1, 1, 1 and 0 of 113 rigs; `hidebehind` and
   `runespoor` have only idle and walk.
5. The generic middle of the creature roster: continue the film-look rebuilds in roster order; the sheets
   alone do not say which species is worst, the in-game captures do.
6. 24 glowmasks that light only 2–4 pixels: keep, enlarge or drop.
7. Kelpie and Niffler coat variants that barely differ; broom sheets that differ only by colour.
8. Sound: all 103 events play vanilla samples; there is no own audio.
9. German: `de_de.json` is empty. Translate or remove the language from scope.
10. Death Eater mask variant names disagree between the hand-written and generated lang (§3.6); confirm
    which set matches the mask art.

Not on this list by instruction: the spell HUD design is frozen and was not assessed for redesign.
