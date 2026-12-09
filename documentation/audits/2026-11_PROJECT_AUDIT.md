# Project audit

> **Status:** Snapshot · last changed 2026-11-11. Records what was true when it was written; check the code before acting on it.

Revision 2026-11-11 · branch `dev` @ 24626af9 (11 commits ahead of `origin/dev`; `feat/creature-visuals` is the same commit), plus uncommitted work: Basilisk v2 and the 11-11 combat batch.

This page is the entry point. It does not repeat the detailed audits that already exist under `documentation/`;
it says which of them still describe the code, what was re-measured today, and where each system stands. Every
figure marked ✓ was measured in this session. Everything else is carried from the audit named beside it and is
only as current as that audit's date.

## 1. Size, measured ✓

| | |
|---|---|
| Java (main / unit tests / GameTest classes) | 2,670 / 431 / 95 files |
| Creatures | 107 (96 data-driven `creatures/*.json`, 11 bespoke classes) |
| Ecology profiles | 120 files (106 species + 13 archetypes + shared) |
| Spells / brews / brewing recipes | 152 / 15 / 13 |
| Skill nodes / career tracks / locations / broom definitions | 90 / 4 / 8 / 8 |
| Textures (entity / item / block) | 165 / 505 / 201 |
| GeckoLib geo / animation files | 187 / 173 |
| Own audio files (`.ogg`) | **0** |
| Mixins | 7 |

Entity clip coverage across 113 entity animation files ✓: idle 112, walk 88, graze 31, fly 30, glide 19,
takeoff 19, land 19, run 8, **sleep 1, eat 1, drink 1, perch 0**.

## 2. System by system

Grades: A solid and distinctive · B works, with gaps · C thin or generic · D broken or placeholder.
**Only the three creature rows were inspected in code this session.** Every other row is a summary of the audit in
its last column and of the work log; its grades are a reading of those documents, not a fresh inspection.

| System | Tech | Play | Look | Lore | State and main weakness | Detailed audit |
|---|---|---|---|---|---|---|
| Spellcasting (cast session, clash, Protego, tracing) | A | B | B | B | Server-held session, held duels, four Protego shapes, traced learning. Spell VFX not reviewed in a client since VR-0. | `SPELL_CANON_AUDIT.md`, `VISUAL_RENAISSANCE.md` |
| Wands (identity, allegiance, modular rig, wandmaking) | A | B | B | A | Wood/core/length/flex drive stats and look; bench refinement. Phase-4 work is on an unpushed stacked branch. | `WAND_SYSTEM_AUDIT.md`, `WAND_MODEL.md` |
| Heritage | B | B | C | B | Conditions (werewolf, vampire, Obscurial) on top of heritage; House-Elf is the reference. Other heritages thinner. | `HERITAGE_IDENTITY_STATUS.md` |
| Brewing | B | B | B | B | Recipe book, experiments, brewer quality. 15 brews is a small shelf. | `ADMIN_BREWING.md` |
| Brooms / travel | B | B | B | B | Flight overhaul 09-11, Floo, Apparition test, Portkeys. | `TRAVEL.md` |
| Creatures: behaviour | B | C→B | — | C | Ecology brain, needs, personality for all 106 (BR-2). Combat: 20 ground species fight by a declared profile and three throw real missiles (BR-4, 11-11; seventeen species watched in a client); the other melee creatures, all fliers and prey hunts are still vanilla melee. Flight for large fliers fixed 11-10. | `BEAST_RENAISSANCE.md` |
| Creatures: reachability | B | **D** | — | — | 13 species spawn in a default world; 78 have no spawn route. Blocked on owner decisions 1–3. | `BEAST_RENAISSANCE.md` §0, §8 |
| Creatures: look and animation | B | — | **C** | C | 3 of 107 rebuilt to the approved film look (Demiguise, Phoenix; Basilisk v2 awaiting verdict). One silhouette for ten dragons. 1 sleep clip in the roster. | `tasks/todo_creature_visuals_2026_11_06.md` |
| Creatures: sound | — | — | — | — | **D.** 90 of 107 silent; every event plays a vanilla sample. Blocked on owner decision 7. | `BEAST_RENAISSANCE.md` §4.11 |
| Progression / education | B | B | B | B | O.W.L./N.E.W.T., vocations, Apprentice's Path for the first days. | `PROGRESSION_MAP.md`, `EDUCATION.md` |
| Ministry / law / economy | A | B | B | B | Trace by evidence, casework, Gringotts billing, supply/demand traders. Late-game heavy. | `MINISTRY_LAW.md`, `ECONOMY.md` |
| World / structures | B | C | C | C | Hamlets (371 placed over 12 seeds), Chamber, treasure sites. No school, no wizarding village beyond the hamlet. | `LIVING_WORLD_AUDIT.md` |
| GUI | A | B | A | — | Parchment kit on all 41 screens; object-led artefact screens. Spell HUD frozen by the owner. | `GUI_AUDIT_2026_10.md` |
| Admin / config | A | — | — | — | One settings door, profiles, reports. | `ADMIN_FRAMEWORK.md` |
| Tests | A | — | — | — | ~3,100 unit, ~557 GameTests. Suite takes 3+ min and flakes about one settlement test per run. | — |

## 3. What this session verified and changed

Verified in code ✓ before changing anything:

- All 16 generic fliers at least 1.5 blocks wide (ten dragons, three winged horses, griffin, thunderbird,
  snallygaster) ran one `FlyingMoveControl` and the 3D flying path finder. They had no ground state: they floated
  off ledges, played `fly` while moving along the ground, and never visibly took off or landed.
- None of the 16 rigs had a `walk`, `glide`, `takeoff` or `land` clip.
- `dive_bomb` needs the flier airborne and above its target; nothing ever put a large flier there (D13 remainder).
- A hostile large flier could not reach a player standing three blocks up.

Changed: see `CHANGELOG_AUTONOMOUS.md`.

## 4. Highest-impact weaknesses, in order

1. **Most creatures cannot be met** (reachability D). Needs owner decisions 1–3 in `BEAST_RENAISSANCE.md` §8.
2. **The roster is silent.** Needs owner decision 7 (audio tool).
3. **Iconic looks.** One dragon silhouette for ten breeds; griffin and thunderbird wings never open sideways
   (their `fly` beats about a half-folded wing). Each look needs owner approval before rollout.
4. **Combat is watched but not played.** BR-4 is built for 20 species (11-11). Seventeen were watched fighting an
   iron golem in a client, which found and fixed five defects server tests had missed; yeti, werewolf and dugbog
   could not be judged. No fight against a real player has been seen and no number has been tuned by play.
5. **Daily-life clips are missing.** Creatures sleep, eat and drink (BR-2) with stand-in loops: 1 sleep clip exists.
6. **Stacked unpushed branches** (Phases 3a–8, `feat/apprentice-path`, `feat/chamber-of-secrets`) hold months of
   work that `dev` does not have. Risk is process, not code: they need merging by the owner.

## 4a. Assets, measured 2026-11-11

`ASSET_AUDIT.md` has the detail. In short: 4,044 asset files; every model, creature definition and geo/texture
pair resolves; two dead texture references existed (one fixed, one left in three debug abilities); ten unused
textures; no own audio; `de_de.json` is empty; clip coverage is the weak point (sleep 1, eat 1, drink 1, perch 0
over 113 rigs). Its visual grades come from texture sheets and are weaker evidence than the game.

## 5. Stale documents

`CURRENT_STATE.md` was last touched 2026-10-21 and predates the living world, Beast Renaissance and creature
visuals. Read this page first; treat it as history.
