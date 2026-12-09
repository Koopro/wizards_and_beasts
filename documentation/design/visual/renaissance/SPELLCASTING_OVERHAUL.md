# Spellcasting overhaul

> **Status:** Reference · last changed 2026-11-12. Describes the system as designed; where it disagrees with the code, the code wins.

Revision 2026-11-12/13. First time every implemented spell was **seen cast in a real client**. Code map:
`RENDERING_ARCHITECTURE.md` §2–4. Lore: `LORE_VISUAL_REFERENCE.md`.

## 1. How the spells were seen

`client/debug/SpellShowcaseCapture` (`WB_SPELL_SHOWCASE=all`) on a frozen build, hidden desktop, 1280x720,
particles ALL. Each of the 44 implemented spells is cast through the use key (real cast session, release funnel,
server cast moments) at a duelling dummy 10 blocks out; the lane (floor, four-material wall, pool) is rebuilt and
particles cleared before each spell. Shots: hold, release (shoulder), flight (wide + close), arrive, hit (target
cam), aftermath. Server log per spell: cast or not.

Runs: **before** `C:/tmp/wb-cv/vr2_before/` (257 shots, HEAD code), **after**
`C:/tmp/wb-lw-alpha/vr2_spells/screenshots/spell_showcase/` (296 shots). Overview sheets
`C:/tmp/wb-cv/vr2_flight.png`, `vr2_hit.png`, `vr2_release.png`; before/after `vr2_stupefy_ba.png`,
`vr2_impacts_ba.png`.

Server result: 38 of 44 counted as cast. Beams (Aguamenti, Crucio, Leviosa, Killing Curse) fire visibly but do
not raise the cast counter on the channel path (not a defect of the look; noted). Obscurus Surge/Grasp are refused
("use the Obscurial…"): they need the Obscurial condition — correct.

## 2. Verdict per family (before the fixes below)

| Family | n | What is seen | Grade |
|---|---:|---|---|
| Beams | 4 | Crucio pink-white lightning, readable. Aguamenti a thin **white** laser — reads as light, not water. Killing Curse a wide white-cored laser with green rim, **fired from behind the caster's head** (defect D-S3). Leviosa draws no beam (by design) | Average |
| Projectiles | 15 | **Near invisible at 10 blocks**: a faint 1–2 px smudge; all 15 the same comet shape in different tints. The bolt's 0.05-block core on additive blending washes out against a day sky | **Poor** |
| Impacts | all | small, short (7–13 ticks), mostly gone or unreadable by the hit frame; all bursts arcane motes whatever the spell authored (D-S2) | Poor |
| Gameplay effects | — | read **well**: Confringo sets the target ablaze, Engorgio/Reducio resize, Flipendo knocks back, Levicorpus lifts, Revelio outlines, Incendio burns, Bombarda/Expulso explode (vanilla grey smoke) | Good |
| Cones | 6 | Accio, Depulso, Glacius, Levicorpus show a sparse line of tinted motes | Average |
| Protego | 1 | translucent pale-blue disc in front of the caster, readable | Good |
| Patronus | 1 | corporeal silver-blue animal above the lane, readable | Good |
| Self | 10 | most show **nothing** at cast (Episkey, Reparo, Frigora, Arresto, Capacious, Claustra, Lumos/Nox only by light level) | Poor |

## 3. Defects found and fixed (not looks)

| # | Defect | Fix | Seen after |
|---|---|---|---|
| D-S1 | `spell_clash`, `protego_shatter`, `ak_bypass_flash` sent by the server, sprites drawn, **no client provider** → never drawn | `FragmentParticle` (shatter/flash, colour from `MagicColours`, honours the spawner's throw) + `spell_clash` on the tinted provider | yes, `WB_SPELL_SHOWCASE=fx` (`C:/tmp/wb-cv/vr2_fx.png`): shards, green flash, red/green sparks; a real two-wizard duel still owed |
| D-S2 | Impact bursts used the spell's *family*, which JSON spells do not set → every burst arcane motes; authored `vfx.impact`/`impactCount` dead on this path | projectile entity/block hits and targeted block hits use `spell.vfx()` | yes: Stupefy now red sparks, Confringo embers |
| D-S3 | `CastAnimationSync` read the cast type from JSON only → the Killing Curse (Java, beam_lethal) held the **wind-up** (wand behind the head) while its beam fired | cast type from `Spell.getProperties()` for every spell; regression test | yes: arm points, beam leaves the wand |

## 4. The example look (awaiting the owner): Stupefy as a jet

Approval rule: one example, side by side, then rollout. **Stupefy only** (`SpellProjectileRenderer.JET_LOOK`):
the bolt is drawn with the beams' own whole-pixel geometry (`Laser` → `BeamGeometry`): a red rod 2 px thick,
1.6 blocks long (never longer than the distance flown), two stepped shells, sparse sparks, **alpha-blended** so
the red stays red against a bright sky. Canon: "a jet of red light" (GoF 9). Seen in game: from 10 blocks a clear
red jet where the old bolt was a faint dot (`C:/tmp/wb-cv/vr2_stupefy_ba.png`).

If approved: the other 14 projectiles move to the jet, each with its own length/width (thin cutting Diffindo,
short heavy Confringo), colours per `LORE_VISUAL_REFERENCE.md` once the owner rules on K2.

## 4b. Rollout and second pass (2026-11-13)

Owner: colours yes (451969c9), jet rollout left to the art pass. Done and seen in game (`C:/tmp/wb-cv/vr2_r3/`,
`vr2_bolts_ba.png`, `vr2_r4_release.png`):

- All 15 bolts are jets in their own build (9fc1df4d): every one now reads from ten blocks.
- Held cast: the spell's trail particle gathers at the wand tip; cast taken: a small flash in the spell's colour at
  the tip, two ticks after the strike payload so it sits where the wand points; hit: one flash in the spell's colour
  opens every burst (50d21868).
- Killing Curse a green alpha-blended jet, Aguamenti water-blue (b7fb7dd8).
- Spell icons still in the old tints for the nine recoloured charms (owner: not yet).

## 5. Open (see `VISUAL_ROADMAP.md` R2)

Impact readability · Aguamenti as water · green-cored Killing Curse · a cast mark for silent self spells ·
mod debris for blasting curses · wand-tip charge glow · two-caster capture for clash and breach.

## 6. Out of scope by owner rule

Spell HUD and wheel. The HUD drew under F1; with the owner's OK it now honours `hideGui` (af15d121), nothing else changed.
