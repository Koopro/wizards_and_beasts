# Implementation log

> **Status:** Reference · last changed 2026-11-13. Describes the system as designed; where it disagrees with the code, the code wins.

Newest first. Each entry: what changed, how it was checked. Earlier visual work is logged in
`documentation/design/visual/VISUAL_PLAN.md`, `documentation/design/visual/renaissance/README.md` (VR-0/1a/1b) and `CHANGELOG_AUTONOMOUS.md`.

## 2026-11-13 — Patronus fixed; held artefacts

- Patronus (d160e6c1): orbit was 0.8 rad/tick (2.5 laps/s, jumping 2 blocks a tick) 2.5 blocks over the caster's
  head and spinning; now a calm lap in ~5 s at ground level, facing its way, a halo shell, a self-lit silver trail.
- Golden Snitch example (ec1b8a0e), owner OK; then Howler, Resurrection Stone (Hallows sign), Philosopher's Stone
  (cut gem), Slytherin's Locket (oval, emerald S), Ravenclaw's Diadem (b043bb35). The coins, Monster Book,
  Omnioculars, Remembrall, Deluminator, Map already read well and were left. Seen in game (first-person hand).
- Augurey / Streeler / Cornish Pixie agent paused mid-work by the usage limit (generators edited, not finished);
  to resume after 22:50.

## 2026-11-13 — tier B finished

Griffin, Thunderbird, Swooping Evil, Troll, Giant, Erumpent, Occamy, Zouwu, Re'em rebuilt (three agents, resumed
after the usage-limit pause), offline before/after (`C:/tmp/wb-cv/tierb_fliers.png`, `tierb_rest.png`), seen in game
with attack/hit/death (`tierb_ingame.png`). Griffin's wings now fold and open fully (backlog V-3). Portraits,
silhouettes, eggs regenerated. 3150 tests, 0 failed. One commit per creature in both repos.

## 2026-11-13 — Basilisk stages, one-shot clips, own sounds, fireflies (examples)

- Owner's earlier WIP committed (Basilisk growth eea68f33, shadow follows size d360b39c, Basilisk v2 29a801b7,
  Pukwudgie clip key 0dc331ef). Seen in game: hatchling, adult and full grown (`C:/tmp/wb-cv/basilisk_ages.png`).
- Reveal capture now fires attack / hit / death through the game events; seen on nine creatures
  (`oneshot_clips.png`).
- Own sounds: `tools/sound_synth.py` (numpy + ffmpeg Vorbis, self-made, licence-free), first batch of 10 events x 3
  variants into `C:/tmp/wb-cv/sounds/`; a click bug in the swept noise found from the spectrum and fixed; reel sent
  to the owner (`sounds_reel.ogg`). **Not wired** into sounds.json until the owner has listened.
- World magic example: fireflies on clear nights over growing ground (`client/world/AmbientMagic`, self-lit
  `firefly` particle, `Config.ambientMagicDensity`), ad21dafb; shown (`ambient_fireflies.png`), verdict pending.
- Tier-B creatures: three agents paused by the account's usage limit, resumed at the reset.

## 2026-11-13 — the hidden nine; a two-player duel; pushed

- Boggart, Dugbog, Hidebehind, Moke, Mooncalf, Pogrebin, Rougarou, Tebo, Yeti rebuilt in the film look (three
  agents in parallel, each on its own generators), offline before/after `C:/tmp/wb-cv/hidden_ba_6.png`,
  `hidden_ba_3.png`; seen in game with camouflage held off (`CreatureRevealCapture`, `hidden_ingame.png`,
  `hidebehind_ingame.png`). Mooncalf lids re-hung from the head (CreatureLifeRigTest). Portraits, silhouettes and
  the Mooncalf spawn egg regenerated. One commit per creature in each repo.
- Two real clients on a dedicated server (`DuelStage` + `DuelPlaytest`): synced cast on one server tick, both hold;
  the clash locks with both arms drawn and ends when they let go, identical on both clients
  (`C:/tmp/wb-cv/vr2_duel_mp.png`). Along the way: the heritage ceremony covers a fresh client (dismissed by the
  harness); a client that sees a synced mark late was fixed by reading the start back from the effect's remaining
  length.
- 3150 tests, 0 failed. `dev` pushed to origin on the owner's word.

## 2026-11-13 — surfaces answer a bolt; menu icons rejected

- `SpellHelper.surfaceImpact`: a bolt on a block throws chips of that block, plays its hit sound, sparks off metal.
  Seen (`fx:surfaces`, `C:/tmp/wb-cv/vr2_surfaces2.png`): subtle chips, clear sound; the spell flash dominates.
- Owner rejected the `spell_glyphs.py` menu icons on sight ("look like i threw up"); not written. Recorded as K7.
- Clash variance: a second `fx:duel` run locked and broke within a few ticks (0 clash entities at the late probe,
  1 in the first run). With neither caster holding, an early break is the rule; not a defect shown.

## 2026-11-13 — a real spell clash; menu icons proposed

- `fx:duel`: Stupefy from the caster and Expelliarmus from the duelling dummy, spawned head-on in one tick, meet
  mid-lane and lock (`SpellClashEntity`, 1 entity logged); red sparks at the joint, the lock ends cleanly. The
  caster's arm of the lock does not draw in this scene because the use key is not held (arms draw only while held).
- Menu icons (16 px, `tools/spell_glyphs.py`) for the nine recoloured charms: comparison sheet
  `C:/tmp/wb-cv/vr2_menu_icons_ba.png`; writing them was held back (owner said "not yet" to icons). HUD sigils
  untouched (frozen).

## 2026-11-13 — dedicated server; reserved particles

- Dedicated server (`tools/Server.ps1`, fresh world) booted with all of this round's code: `Done (6.05s)`, 0 ERROR
  lines, no client class loaded. Stopped by tagged PID.
- 49 calls in 35 systems borrowed `HAPPY_VILLAGER`/`WITCH`/`END_ROD`/`ENCHANT`/`PORTAL` (VR-0 §4.3, recounted). All
  now draw a tinted mod sprite by meaning via `particle/MagicMotes` (healing, light, magic, dark, silver, gold);
  `AbilitySupport`'s four reserved entries keep their data names but draw mod sprites.
  `VisualStyleConformanceTest.reservedVanillaParticlesStayVanillas` guards it. 3150 tests, 0 failed. Not each of the
  35 systems was captured in game (they are minor feedback: sweets, Felix, Deluminator, silvering…).

## 2026-11-13 — Protego ripple

A spell blocked by Protego now leaves two rings of the ward's deflect particle on the ward's surface round the
impact (`ProtegoFeedback.ripple`). Seen edge-on in the `fx:ward` scene (`C:/tmp/wb-cv/vr2_ward.png`); the ring face
is toward the attacker. ~26 one-particle sends per blocked spell. 3149 tests, 0 failed.

## 2026-11-13 — Portkey

Seen in the travel showcase: it travelled, but its only effect was vanilla's cloud puff. Now three rising rings of
charm-colour motes at departure and arrival and a puff of the mod's pale smoke on landing (`vr2_portkey.png`).
The vertical streaks after a Floo arrival are the overlay's designed soot phase, not a fault.

## 2026-11-13 — Apparition and Floo seen

`TravelShowcaseCapture`: a licensed blink (gold target mark on the floor, dark wisps through the charge, a puff on
arrival; jumped 5.5 blocks) and a Floo hop between two registered, lit grates (green flames, spin-up, arrival
overlay; arrived at the east grate). **Defect found and fixed (c7b5a868):** `FlooFlameTintLayer` and
`GillyweedTintLayer` used the short `submitModel` overload, whose last int is the *outline* colour, so a wizard in
Floo fire or on Gillyweed rendered as a solid glowing green cut-out; now their skin, faintly tinted
(`C:/tmp/wb-cv/vr2_floo_tint_ba.png`). Harness lessons: give the traveller powder; stage at y=240 (the reused
world has structures overhead that shade lower stages).

## 2026-11-13 — brooms seen

`BroomShowcaseCapture` flew the starter broom, Cleansweep Seven, Nimbus 2000 and Firebolt through the rider's keys.
Server log: cruise 0.40 / 0.40 / 0.78 / 1.09 blocks per tick, boost up to 1.87 (Firebolt). Seen: astride crouch
pose, bank tilt, dust trail (starter) vs ember trail (Firebolt), third-person camera, landing. No defect found.
Harness note: the reused world has structures overhead that throw a skylight shadow on the floor; not the mod's.

## 2026-11-13 — round 2b: owner answers, rollout

| Change | Commit | Check |
|---|---|---|
| Spell HUD hides on F1 (owner OK) | af15d121 | compiled; no look change |
| Nine designed bolt colours, Expelliarmus scarlet (owner yes) | 451969c9 | shown in game first (`vr2_colours_ba.png`) |
| All bolts as jets, per-spell build | 9fc1df4d | seen, all 15 |
| Charge motes, release flash, impact flash (own sprites) | 50d21868 | seen; release flash moved after a first try sat above the head |
| Killing Curse green, Aguamenti water | b7fb7dd8 | seen; defaults test updated |
| Harness: hold/release shots beside the caster | 40a7081d | — |

`./gradlew test`: 3149 run, 0 failed (one interim failure — the impact flash first reused the AK flash sprite and
`everyParticleHasCrispSpritesOfItsOwn` caught it; it got sprites of its own).

## 2026-11-12/13 — round 2: spells seen

Baseline on `dev` 8625e065: `./gradlew test` 3148 run, 1 failed (`gildedBlocksShareOneGold`; fixed meanwhile by a
parallel session in fb916b89). Working tree carried Basilisk v2 WIP and other uncommitted files that are not part
of this round and were not staged.

| Change | Files | Check |
|---|---|---|
| Spell-VFX capture harness | `client/debug/SpellShowcaseCapture.java`; allowlisted in `NoUntracedLearningTest` | two full runs, 44 spells, 257 + 296 shots |
| Particle providers for clash, Protego shatter, AK flash | `client/particle/FragmentParticle.java`, `ModParticleProviders` | seen in the harness `fx` scene (forced breach, flash, clash sparks) |
| Impacts use authored `vfx.impact`/`impactCount` | `SpellProjectileEntity`, `SpellCastTargetedHandler`, `SpellHelper.playSpellImpact(…, Spell)` | seen after (Stupefy red sparks, Confringo embers) |
| Java spells' cast type for cast poses | `CastAnimationSync.castType` + `CastAnimationSyncTest.aJavaSpellIsReadForItsCastTypeToo` | unit test; seen after (AK) |
| Stupefy jet (example look, owner verdict pending) | `SpellProjectileRenderer` | seen after, before/after sheet |
| Docs | `docs/visual-renaissance/*` | — |

After: `./gradlew test` 3149 run, 0 failed.
