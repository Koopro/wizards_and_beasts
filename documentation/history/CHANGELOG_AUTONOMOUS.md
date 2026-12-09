# Changelog of autonomous work

> **Status:** Superseded by [`CHANGELOG.md`](../CHANGELOG.md); this was a working log of autonomous sessions, kept local until 2026-12-09. Kept for provenance.

What was actually changed, with the level each change was verified to. Levels: **compiled** · **unit** (JUnit) ·
**GameTest** (a running server, no client) · **seen** (looked at in a real client) · **played** (by a person).
Nothing here is committed unless a commit id is given.

## 2026-11-12 · Tier C, the rest in one run

Rebuilt and committed one by one, all seen in game: Chimaera, Hippocampus, Qilin (horse body with switches),
Fwooper, Diricawl, Golden Snidget (`birds.py`), Crup, Jarvey, Nogtail, Knarl, Murtlap, Hodag, Graphorn (`feline.py`
options), Fire Crab (tortoise, a canon correction), Doxy (limbs, hair, wing cases), Kelpie and its guise (horse body,
all clips kept). Shared tools refactored with byte-identical output checked for every creature already approved.
Clip audit: no declared clip lost except synonyms (hit to flinch) and the Fire Crab's groom, restored. Not rebuilt,
with reasons in VISUAL_PLAN.md: Werewolf, Augurey, Streeler, Cornish Pixie, the dragons, and eight creatures judged
already readable. Creature asset tests green. Not verified: one-shot clips in game, Kelpie true form in game, no
playtest, nothing pushed (56 ahead).

## 2026-11-12 · Tier C: winged horses and big cats

Nine creatures, one commit each: Abraxan, Aethonan, Granian on a rebuilt `winged_horse.py` (the Unicorn's approved
horse, scaled; Abraxan heavy with red eyes per GoF; wings of coverts and separate flight feathers on the same bones
the flight framework drives), and Nundu, Wampus cat, Kneazle, Matagot, Manticore, Sphinx on a new `feline.py`.
Verified: emit/uv checks, feet measured at rest and walking, seen in game front/side/back, creature asset tests
green. Not verified: flight and one-shot clips in game, FlightFramework GameTests not rerun (clip names and bones
unchanged), no playtest, not pushed (39 ahead of origin/dev).

## 2026-11-12 · Tier D finished: ten more creatures

Lethifold, Clabbert, Chizpurfle, Jobberknoll, Billywig, Lobalug, Ramora, Shrake, Maledictus, Ghoul rebuilt (one
commit each, generators in the tools repo). Book canon used for all but the Maledictus (film, Nagini) and the
ghoul (book + Deathly Hallows film look). Corrections to canon on the way: Billywig sting moved to the bottom of
the body, Ramora disc moved to the top of the head, Chizpurfle given a crab's build and fangs instead of a
spider's, Lethifold built as cloth. `fish.spindle()` shared by Ramora and Shrake (Ramora output byte-identical
after the refactor).

Verified: every rig through `rigkit.emit` (uv check), feet/lowest point measured through the previewer pipeline,
seen in a real client front/side/back/night; creature asset unit tests green. **Not verified:** one-shot clips in
game, no playtest, not pushed. A commit helper of mine swept three other creatures' skins into one commit; caught
from `git show --stat`, local commits redone by explicit path (lesson recorded).

## 2026-11-12 · Tier D: Quintaped, Flobberworm, Horklump

Continues `VISUAL_PLAN.md` step 6 under the owner's standing film-style approval. Lore from `LORE_RESEARCH.md`
(Fantastic Beasts book; none of the three is in a film).

- **Quintaped** (164ff10e): low-slung shaggy body, hair skirt over the legs, five hairy legs with club feet, a
  near-human face (design call: the transfigured MacBoons). New walk: five-beat ripple, three feet always down.
- **Flobberworm** (f4d7b079): octagonal segments, raised rings, wet sheen, identical ends; squeeze crawl.
- **Horklump** (aea5b719): domed cap with curled lip and gills, bulb stalk, sparse wire bristles, six jointed
  tendrils.
- **Tooling:** `bodies.ground(rig, as_drawn=True)`: `ground()` measured the authored pose, and legs yawed far round
  the body landed 3.94 units under the floor in game. Lesson recorded.

Verified: generated through `rigkit.emit` (uv check clean), feet measured per leg through the previewer
pipeline at rest and five walk times, seen in a real client front/side/back. Creature asset unit tests green
(only the known `gildedBlocksShareOneGold` baseline fails). **Not verified:** attack/flinch/groan clips in game,
no playtest, not pushed.

## 2026-11-11 (evening) · Committed and pushed; plans scrapped; visuals from scratch; Hippogriff rebuilt

- **Committed and pushed** to `origin/dev` (was d4153071, now 40f45541): `4a326e2e` capture fight mode,
  `f664ee4e` Cornish Pixie bestiary fix, `40f45541` combat profiles. The Basilisk v2 files stayed out (the look is
  not approved); the capture harness was committed without its four Basilisk-only lines.
- **Plans scrapped** on the owner's word: `REDESIGN_PLAN.md` and `IMPROVEMENT_BACKLOG.md` moved to `archive/`.
  New entry point: `VISUAL_PLAN.md`.
- **Analysis from scratch:** all 106 creatures photographed in a client, front and side, beside a villager
  (`C:/tmp/wb-cv/visual/front_*.png`). Three are at the approved standard; about a hundred are box builds.
  Items, blocks, GUI and effects were not re-examined.
- **Hippogriff rebuilt** (`tools/hippogriff_model.py`; geo, default skin and four coat skins regenerated).
  Verified: generator's own checks (UV holes, bones, sheet size); rig and resource unit tests (47 run, only the
  `gildedBlocksShareOneGold` baseline fails); **seen** in game in stills. Not run: the full unit suite and the
  GameTests after this change (no code changed, only assets). **Uncommitted, awaiting the owner's verdict.**
- A correction: the nundu and graphorn are large beside a villager; my earlier "sizes look wrong" was a camera
  artefact.

## 2026-11-11 (fourth pass) · Two canon weaknesses, a better flight, and why the suite flakes (C-4, T-1)

Same tree, still **uncommitted**.

| Change | Where | Verified |
|---|---|---|
| **The Yeti fears fire** [canon FB]. A flame lit, a torch or lit campfire set down, or lava poured within twelve blocks, or being burned, makes it drop its target and run. | `CreatureStimuli.fire`, `isFlame`, the `BLOCK_PLACE` branch of `onGameEvent`, the fire branch of `onDamaged`; `creatures/yeti.json` reaction | GameTest `combat_yeti_runs_from_fire` (a real fire block announced by a block-place event). Flint and steel in a player's hand, a torch and lava were **not** tried; burning was not tried. |
| **A Red Cap is driven off by any spell** [canon FB, PoA ch. 8]: a spell cast within ten blocks makes it drop its target and run. | `creatures/red_cap.json` reaction (the spell stimulus already existed) | GameTest `combat_red_cap_is_driven_off_by_a_spell` |
| A creature that flees from a stimulus drops its target. Before, it kept it and came straight back when the fright ended. | `CreatureStimuli.hold` | both scenarios require the target dropped; 110 creature scenarios green |
| Flight picks the farthest of three candidate spots instead of the first. Traced: a frightened yeti zigzagged for five seconds and ended six blocks away. This is the ecology's flee for **every** creature, not only these two. | `EcologyGoal.fleeFrom` | combat set 8 of 8; creature scenarios green. Not watched in a client. |

### Why the GameTest suite flakes (found while chasing my own failures)

Scenarios share the test ground horizontally (cells are about six blocks apart) and are meant to keep apart by
height (`CreatureArena.at(helper, y)`). Three ways mine broke that, all fixed in `CombatIdentityTests`:

1. **Ground-level scenes leak.** A spell or flame raised in one scenario reached creatures in others, and their
   creatures were seen from mine ("already fleeing", a unicorn regrouping, a creature that would not graze).
   The combat scenes now stand at their own height (230).
2. **Missiles outlive their scenario.** An arrow or boulder loosed in the last tick of one scenario struck the
   next one's target. Each scenario now sweeps leftover projectiles first.
3. **A sheet of floor in the sky is not ground.** A fleeing creature looks for spots a few blocks up and down as
   well as away; over a one-block floor nearly all are air and it stood still three runs in eight. The two
   driven-off scenes stand on seven blocks of ground.

Not fixed, and the likely cause of the remaining flake (backlog T-1): `FlightFrameworkTests` (11-10) still builds
its scenes at ground level, and under a full suite a scenario's chunks can take seconds to start ticking entities
(`settlement_*` reports exactly that).

### Results (fourth pass)

- Unit: 3,145 run, 1 failed (the `gildedBlocksShareOneGold` baseline).
- Combat GameTests: 11 scenarios; 8 of 8 runs green, then 3 of 3 after one more guard. A fourth run died while
  the server was still loading mods, before any test ran.
- Full suite, three runs: **568 of 568**; then 562 of 568 (six failures, the two shown both `location_*` at
  tick 0; I did not read the other four); then 566 of 568 (`settlement_back_at_dawn_as_the_day_runs`, chunks never
  ticking, and my own `combat_yeti_runs_from_fire`, whose yeti was never ticked either; that scenario now waits
  for the creature to have lived a few ticks, and has not failed since, over three combat-only runs).

### Not done

- Centaur warning shot and sparing the young, fire crab's rear flame, erkling lure, merfolk spear.
- The fire stimulus is raised by block placement and burning only. A fire that spreads, or a spell that sets
  blocks alight without a block-place event, raises nothing.

## 2026-11-11 (third pass) · The other fifteen watched; unprofiled creatures get the two lock fixes (C-7, C-8)

Same tree, still **uncommitted**. Sheets: `C:/tmp/wb-cv/combat/review/rest_1.png`, `rest_2.png` (fifteen species,
one row each, before the ambusher fix) and `ambush_1.png` (hodag, red cap, acromantula after it).

| Change | Where | Verified |
|---|---|---|
| **C-8.** Creatures *without* a combat profile had the same two locks. Vanilla melee now claims the body only, so a ranged or breath goal above it no longer locks it out; and the ecology goal stands aside for any creature that has a living target and can bite (emergencies excepted). | `GenericBeastEntity.wireBehaviourGoals`, `EcologyGoal.yieldsToItsFight` | GameTest `combat_a_caster_without_a_profile_still_closes` (obscurus); 107 creature scenarios green twice. I did not run that scenario against the old code, so "it failed before" is reasoning from the goal flags, not an observation. |
| An ambusher that names no ambush range now only crouches 1.5 s before it pounces; one that names a range (dugbog, nundu) still lies in wait up to 5 s. | `CombatRhythm.CROUCH_TICKS` | unit; **seen**: hodag and red cap now attack within three seconds. Before, hodag, red cap and acromantula stood in plain view for the whole six-second strip. |

### What the fifteen looked like (stills every 5 ticks, 6 s each, against an iron golem)

- **Fight as designed:** nundu (waits, closes, hits), pukwudgie (keeps well away, arrows land), graphorn and
  erumpent (walk in, hit; the erumpent's horn blast shows), manticore, quintaped, chimaera (hit, then fire),
  kneazle and crup (bite, spring back, return), rougarou, hodag and red cap (after the fix).
- **Acromantula:** crouches, throws its web, closes and rears; the bite itself fell after the last frame.
- **Could not be judged:** yeti (camouflaged for the whole strip; one hit was detected), werewolf (it vanished
  three frames in with purple particles: the stage is at noon and it is moon-bound, so this says nothing about
  its fight), dugbog (camouflage).
- **Look findings for the owner track, not acted on:** the nundu stands no taller than an iron golem (canon: a
  gigantic leopard); the graphorn is small for a creature canon calls large; the pukwudgie is tiny and has no
  bow; the giant's rock is small.

### Results (third pass)

- Unit: 3,145 run, 1 failed (the `gildedBlocksShareOneGold` baseline).
- Combat GameTests: 9 scenarios, green 6 runs in a row after one of mine was given a settling second (the dugbog
  was once still sliding at tick 17).
- Full suite, twice: **566 of 566** (the first fully green full run of the day), then 564 of 566 with
  `creature_ai_camouflage_stays_continuous` (a moke) and `companion_niffler_search_fetches_items_and_trains`
  failing; neither creature fights. The flake is real and wider than `settlement_*` (backlog T-1).

### Still not done

- A fight against a real player, a dedicated server, sound, and motion (as opposed to stills).
- Werewolf at night; yeti and dugbog with camouflage held off; spit.
- Numbers are still first guesses for every species; none has been tuned by play.

## 2026-11-11 (second pass) · Combat seen in a client, and what that found (C-5, C-2)

Same tree, still **uncommitted**. Captures: hidden-desktop client, frozen build copy, contact sheets in
`C:/tmp/wb-cv/combat/review/` (`*_fight3.png` and `*_fight4.png` are the current behaviour; `*_fight.png` and
`*_fight2.png` show the bugs below before they were fixed).

Watching the fights found four defects that every server test had passed over. All four are fixed.

| Found in the client | Cause | Fix | Verified |
|---|---|---|---|
| A troll walked up to its target and stood there, never striking, with angry particles over its head. A wampus cat sat beside its target for six seconds. | `EcologyGoal` (priority 3) outranks the fight (priority 4). With a player nearby it held the body to warn the intruder, rejoin a herd or carry on its day, and the fight never started. This was true before today for vanilla melee as well. | For a creature with a combat profile and a living target, the ecology goal stands aside for every intent below the emergency band (it still flees fire, predators and wounds). `EcologyGoal.yieldsToItsFight`. | **seen**: troll strikes, wampus cat bites, backs off, returns. GameTest: 63 ecology / creature-AI / wildlife scenarios green. |
| The troll's club went up *after* its target had flashed red. | The attack clip was triggered by the hit. | The attack clip now starts with the windup (`telegraphBlow`); every rig's attack is a raise then a swing, and each windup is about as long as the raise. The hit no longer restarts it. | **seen**: club raised (frames 24 to 26), swung (27), target flashes (28). |
| A giant threw its boulder and then never walked in. A centaur never took its distance. | `RangedShotGoal` holds the LOOK flag whenever its target is in its band; the combat goal wanted MOVE and LOOK and was locked out. The same lock existed before between the hex goal and vanilla melee. | `CreatureCombatGoal` claims MOVE only. | **seen** + GameTest (the giant scenario now requires both a hit from afar and six blocks of approach). |
| Once moving, the centaur spiralled in to six blocks instead of holding ten. | The station point was re-planned every 10 ticks, so no leg was ever finished, and a wide body's path start is offset half a block each time. | A leg is walked to its end (or 30 ticks) before the next is planned; far off its range the creature goes straight out or in. | **seen**: backs out, shoots, circles behind its target. GameTest: the centaur scenario now requires at least seven blocks after eight seconds (4 runs green). |

Also built:

- **C-2**: an intruder or prey bitten through `EcologyGoal` gets the same windup, miss and recovery as an ordinary
  fight (`EcologyGoal.bite`). GameTest `combat_prey_is_struck_in_the_same_rhythm`. Since the yield rule above, a
  profiled creature with a target fights through the combat goal anyway, so this path now only serves bites the
  ecology starts on its own (a hunt), and the scenario mostly exercises the combat goal. Unit-level proof of the
  ecology path alone is missing.
- Capture harness: `fight=<entity> gap=<blocks>` on an entry line stages a foe and the actions `fight` / `struck`
  turn the subject's AI on (`EntityShowcaseCapture`; this file also carries five unrelated lines of the Basilisk
  work). Subjects are now cleared by tag, not by where they stood. The world named by
  `WB_ENTITY_SHOWCASE_WORLD` must already exist as a save.

### What was seen, and what it looked like

- **Troll**: walks in, raises a club over its head, brings it down, target hit. Reads clearly. The rig has a club.
- **Giant**: both arms up, throw, a dark cube in the air for three frames, hit with stone debris; then walks in.
  The rock is small against a creature that size, but it is visible in flight.
- **Centaur**: backs off, an arrow in the air, target hit, circles round behind. No bow in its hands.
- **Wampus cat**: lunge and bite, pulls right back out, returns and bites again.
- **Not judged**: the dugbog (its camouflage hides it from the camera, which is its design), spit, and every
  other profiled species. Sound was off. Stills every 4 to 5 ticks are not motion: timing *feel* is still unknown.

### Results (second pass)

- Unit: 3,144 run, 1 failed (the `gildedBlocksShareOneGold` baseline).
- Combat GameTests: 7 scenarios, green 4 runs in a row with the stricter centaur and giant checks.
- Full suite: 564 of 565; the failure was `ecology_life_shelters_from_rain` (a malaclaw, no combat profile),
  which then passed 3 runs alone. Third full run of the day, third different flake. Still no fully green full run.

## 2026-11-11 · Combat identity (C-1 / BR-4), asset audit, combat lore

Branch `dev`, **uncommitted**, beside the Basilisk v2 files that still await their verdict (not touched, do not
commit together). Plan and review: `tasks/todo_combat_identity_2026_11_11.md`.

### Behaviour

| Change | Where | Verified |
|---|---|---|
| A creature that declares `behaviour.combat` fights by it: stops and shows a windup, strikes when it ends, misses a target that left, stands its recovery out. Before: the profile was parsed and only its speed was read. Creatures without a profile keep vanilla melee exactly. | new `entity/creature/ai/CombatRhythm` (pure), `CreatureCombatGoal`; `GenericBeastEntity.wireBehaviourGoals`, `telegraphBlow`, `swingAtNothing` | unit (21 tests) + GameTest `combat_troll_shows_its_blow_before_it_lands`, `combat_a_shown_blow_can_be_stepped_out_of` |
| Five styles: brute; ambusher (lies still until close, struck, or 5 s); harrier (bites, backs off, returns); skirmisher (holds its range, circles, strikes only when closed with); pack hunter (cautious alone, relentless with its kind). Ambusher and harrier lunge. | same | unit; GameTest `combat_dugbog_lies_still_until_stepped_on`, `combat_centaur_shoots_and_keeps_its_distance` |
| Retreat under a health threshold: runs five seconds, drops the target; fights if cornered again; can break again only after healing. | `CombatRhythm` | unit only |
| New ability `ranged_shot`: `arrow` (vanilla arrow, not collectable, optional poison), `boulder`, `spit`; a band of min and max range; shown before release; a `defensive` variant answers a blow. | new `creature/ability/RangedShot`, `entity/creature/ai/RangedShotGoal`, `entity/creature/CreatureMissile`; entity types `thrown_boulder`, `creature_spit` | unit (aim flown at 4 to 16 blocks for every kind) + GameTest `combat_giant_throws_a_boulder_from_afar`, `combat_centaur_shoots_and_keeps_its_distance`, `combat_lobalug_spits_only_when_struck` |
| Centaur, giant and pukwudgie no longer throw hex bolts: arrows, a boulder, poisoned arrows. The lobalug spits venom at whoever strikes it and still never attacks. | `creatures/centaur.json`, `giant.json`, `pukwudgie.json`, `lobalug.json` | GameTest for centaur, giant, lobalug; pukwudgie data only |
| 19 new combat profiles, each with a `_combat_note` saying what is canon and what is design: troll, giant, nundu, dugbog, centaur, pukwudgie, wampus cat, hodag, red cap, graphorn, erumpent, manticore, quintaped, werewolf, rougarou, yeti, chimaera, kneazle, crup. The acromantula's existing profile is now live. | `creatures/*.json` | data loads (creature codec tests green); own scenario only for troll, dugbog, centaur, giant |
| The Cornish Pixie bestiary entry named a texture that does not exist for its icon and silhouette; it now names its own, which were on disk unused. | `bestiary/entries/cornish_pixie.json` | file check only, not seen in the journal |

### Documents

- New: `ASSET_AUDIT.md` (measured by script; made by a sub-agent, its visual grades are from texture sheets, not
  from the game), `LORE_COMPARISON.md`, `REDESIGN_PLAN.md`.
- `LORE_REFERENCE.md` renamed `LORE_RESEARCH.md`; added how 35 species fight, with a level and a "page opened /
  summary only / recalled" mark per row (made by a sub-agent with web access; the fan wiki refused every request,
  so nothing rests on it).
- Updated: `IMPROVEMENT_BACKLOG.md`, `DESIGN_DECISIONS.md`, `PROJECT_AUDIT.md`, `documentation/design/creatures/BEAST_RENAISSANCE.md`.

### Results

- Unit: 3,144 run, 1 failed, the long-standing baseline `VisualStyleConformanceTest.gildedBlocksShareOneGold`.
- GameTests, combat: the six scenarios passed 3 filtered runs in a row, after one test bug of mine was fixed (the
  target was a cow, which is prey and is bitten by the ecology goal: see `tasks/lessons.md`).
- GameTests, full suite, two runs: 563 of 564 each time, with a **different** failure each run.
  Run 1: `flight_startled_flier_takes_off_and_lands` ("the granian never stood still to be struck"); it then
  passed 3 filtered runs. Run 2: `companion_niffler_search_fetches_items_and_trains` ("would not search on tick
  0"); it then passed 2 filtered runs. Neither creature has a combat profile. I read both as the suite's known
  load flake (about one test per full run), but there was **no fully green full run** this session, and the flake
  is no longer only in `settlement_*` tests as the backlog said.

### Limits, stated plainly

- **Nothing here has been seen in a client or played.** Not the windup (which today is the creature stopping and
  playing its threat call, since no rig has a clip made for it), not the boulder (a cobblestone item at 2.6x), not
  the spit, not a centaur circling. Whether a 16-tick troll windup feels fair is unknown. Backlog C-5.
- Not run against a dedicated server with a client attached. The goal and the missiles are server-side and the
  clips go through the existing synced trigger, so no new packet exists; that is reasoning, not a test.
- 15 of the 19 new profiles have no scenario of their own. Their numbers are first guesses.
- Retreat, harrier, pack hunter: unit tests of the rhythm only, no world scenario.
- An animal hunted as prey is still bitten without a windup (backlog C-2).
- The centaur has no bow in its model and gives no warning shot; the troll has no club (owner track, model work).
- The giant's boulder is a design choice with no canon source.
- Merpeople still throw a hex bolt of bubbles (C-3).
- No fliers or bespoke creatures were given profiles (C-6).

## 2026-11-10 · One flight framework for large fliers (BR-1 §4.6)

Branch `feat/creature-visuals`, uncommitted, beside the unrelated Basilisk v2 work that is still awaiting its
verdict. Plan and review: `tasks/todo_flight_framework_2026_11_10.md`.

### Behaviour

| Change | Where | Verified |
|---|---|---|
| The 16 generic fliers ≥ 1.5 blocks wide (ten dragons, abraxan, aethonan, granian, griffin, thunderbird, snallygaster) stand and walk under gravity on ground navigation and fly only during a flight. Before: one flying control, no ground state. | `entity/creature/GenericFlyingBeastEntity` (`walksTheGround`, implements `WingedWalker`) | GameTest `flight_large_fliers_stand_on_the_ground` |
| Bounded idle flights: up, three to five waypoints at a height that scales with body size, down. | `entity/flight/WingedWalkerFlightGoal` | GameTest (takeoff and landing observed) |
| A flier hurt by something it will not fight takes off instead of running. | `WingedWalkerFlightGoal.startled` | unit + GameTest `flight_startled_flier_takes_off_and_lands` |
| It never chooses water or a treetop to land on; a `PERCHER` (griffin, thunderbird) takes the highest spot it looked at. | `WingedWalkerFlightGoal.landingScore`, `Trait.PERCHER` | unit only |
| Aerial pursuit: a target more than 2.5 blocks up or 12 away is hunted in passes (climb, stoop, strike, pull up). No 3D path search (closes D24). | new `entity/flight/WingedPursuitGoal` | unit + GameTest `flight_hunter_reaches_a_target_on_a_pillar` |
| `dive_bomb` can now start: the pursuit leaves the flier airborne above its target (D13 remainder). Its goal priority moved 3 → 2. | `creature/ability/DiveBomb` | GameTest (indirect: the griffin's strike on the pillar) |
| The thunderbird takes off for every fight and calls its storm only on the wing ("creates storms as it flies"). | `WingedWalker.fightsFromTheAir`, `creature/ability/ThunderbirdStorm` | GameTest `flight_thunderbird_storms_only_on_the_wing` |
| Large fliers step over a full block. | `GenericFlyingBeastEntity.applyDefinition` | compiled |
| Hippogriff inherits all of the above instead of carrying its own copy; it gains the aerial pursuit and startled takeoff. Its respect, riding and coats are untouched. | `entity/creature/HippogriffEntity` | GameTest (existing hippogriff scenarios green) |
| `DirectFlightWanderGoal` deleted: nothing hovers-to-wander any more. | — | — |

### Animation

| Change | Where | Verified |
|---|---|---|
| On the ground a large flier plays `walk` (and its sleep/eat/run activity loops); in the air `fly`, and `glide` while sinking on the move. A rig without the clips is never asked for them. | new `entity/flight/FlightLoop` | unit (every activity × state against an old rig) |
| `takeoff` and `land` one-shots fire from the server's ground state. | `FlightBeats` through `GenericFlyingBeastEntity.flightBeat` | clips seen in a client when triggered by hand; the server trigger itself only compiled |
| `walk`, `glide`, `takeoff`, `land` added to all 16 rigs. No geometry or texture touched. | `tools/flight_clips.py` (new), `tools/dragon_model.py`, `winged_horse.py`, `griffin_model.py`, `thunderbird_model.py`, `snallygaster_model.py`; 16 `*.animation.json`; `takeoff`/`land` declared in 16 `creatures/*.json` | offline pose previews looked at for horntail, ridgeback, abraxan, griffin, thunderbird; client capture: see Review in the task file |

### Tooling and tests

- `-Pwb.gametest.only=<part>[,<part>]` runs only the GameTest scenarios whose names contain a part
  (`build.gradle`, `WizardTestSupport.Registrar`).
- New: `FlightFrameworkTest` (12 unit tests), `FlightFrameworkTests` (4 GameTests, each removing the ground it lays).
- Changed: `creature_ai_large_flier_still_wanders` and `creature_ai_flying_predator_chases_by_sight` now give the
  dragon ground to stand on and assert no 3D flying navigation.

### Results

- Unit: 3,124 run, 1 failed, the long-standing baseline `VisualStyleConformanceTest.gildedBlocksShareOneGold`.
- GameTests: 558 of 558 passed on the full run. The four flight scenarios passed 4 consecutive filtered runs after
  two test bugs of my own were fixed (floors left behind in neighbours' cells; a blow counted before the
  attacker's chunk was up).

### Limits, stated plainly

- **Seen in a real client** (hidden desktop, frames in `C:/tmp/wb-cv/flight/review/`): horntail, abraxan and
  griffin stand with wings folded instead of flapping; `takeoff` and `land` play on all three; `walk` plays on
  abraxan and griffin. **Not seen:** the dragon's walk cycle (offline pose preview only), `glide` being chosen, an
  AI-driven flight or aerial pass.
- **No person has played this.** Whether a dragon's walk and takeoff *feel* right is open.
- Not run against a dedicated server with a client attached.
- The griffin's and thunderbird's glide and takeoff open the wings very little, because their `fly` does. That is
  a rig rebuild, which is look work and waits for approval (backlog V-3).
- A flier saved mid-air comes down on load instead of resuming (backlog F-3).
- No `PERCH` activity or clip: a percher lands high and then simply idles (F-2).
- The Thestral still runs its own copy of the plumbing (F-4).
- Lore sources were read as search summaries, not opened in full (`LORE_RESEARCH.md` says which rows).

### Documents

New: the five files in `docs/development/`. Updated: `documentation/design/creatures/BEAST_RENAISSANCE.md` (D13, D24, BR-1 status).

## 2026-11-12 — UI review (owner request: inventory textures, Imperio, Floo and the rest)

- Full UI capture, 73 screens at GUI scale 3. The parchment family holds; object-led screens (bag, pouch, mirror,
  Pensieve, Marauder's Map, star chart) keep their identity.
- Apparition: the night card is deliberate; its key hint was cut at "Esc to s…". The list now widens to the hint.
- Imperio: rubric "An Unforgivable Curse", a line naming the bound victim, the hovered order's effect written at the
  foot (was a tooltip over the next button), keys 1-5. Shown before/after; no other screen restyled.
- Floo Registration stays on Ministry memo paper (it is a form filed with the Floo Network Authority, not the grate).
- Open: the admin_control_center capture step shows the Ollivander screen (harness bug); vocation selection is pale
  grey instead of parchment (proposal, not changed).
