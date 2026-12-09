# Visual roadmap

> **Status:** Reference · last changed 2026-11-12. Describes the system as designed; where it disagrees with the code, the code wins.

Revision 2026-11-12. Ordered by impact on what a player sees, and by what blocks what. Creature detail lives in
`documentation/design/visual/VISUAL_PLAN.md`; this page covers the whole mod. Status: ✅ done · 🟡 example shown, rollout
waits on the owner · ⏳ open · ⛔ owner decision.

## Done before this round (for orientation)

✅ Creatures tiers D and C rebuilt in the film look, dragons per breed, robes second-skin, broom grip, wand ground
pose, signature potion sprites, 73-screen UI review, cast poses from server moments (VR-1a/1b).

## R1 — Spells seen (this round)

| # | Item | Files | Status |
|---|---|---|---|
| R1.1 | Spell-VFX capture harness, every implemented spell cast for real | `client/debug/SpellShowcaseCapture.java` | ✅ |
| R1.2 | Particles with no provider drawn (clash, Protego shatter, AK flash) | `client/particle/FragmentParticle.java`, `ModParticleProviders` | ✅ seen in the `fx` scene |
| R1.3 | Impact bursts use the authored `vfx.impact`/`impactCount` | `SpellProjectileEntity`, `SpellCastTargetedHandler`, `SpellHelper.playSpellImpact(…, Spell)` | ✅ |
| R1.4 | Java spells read for cast type (AK held the wind-up while its beam fired) | `CastAnimationSync.castType` + test | ✅ |
| R1.5 | Bolt redesign: whole-pixel jet instead of a 0.05-block additive comet — **Stupefy as the example** | `client/spell/SpellProjectileRenderer` | ✅ (owner left the rollout to the art pass; R2.1) |

## R2 — Spells read (after the owner's verdict on R1.5)

| # | Item | Depends on | Status |
|---|---|---|---|
| R2.1 | Jet look for the other 14 projectiles; per-spell length/width (thin Diffindo, heavy Confringo) | — | ✅ 9fc1df4d, seen |
| R2.2 | Designed colours for the eight stand-in projectile charms; Expelliarmus scarlet | owner yes | ✅ (icons not yet re-tinted) |
| R2.3 | Impact bursts readable: a flash in the spell's colour opens every burst | — | ✅ 50d21868 + ward ripple (Protego) seen; blast debris kept vanilla (R2.7) |
| R2.4 | Aguamenti reads as water, not a white laser | — | ✅ b7fb7dd8, seen |
| R2.5 | Killing Curse: green core instead of white | — | ✅ b7fb7dd8, seen |
| R2.6 | A cast mark for every non-beam spell: release flash at the wand tip | — | ✅ 50d21868, seen |
| R2.7 | Bombarda/Expulso explosion | — | kept vanilla on purpose: a gameplay explosion reads as one; the spell's embers and flash ride on top |
| R2.8 | Charge at the wand tip while a cast is held | — | ✅ 50d21868 (`CastChargeMotes`), seen |
| R2.10 | Surface answers a bolt: block chips, block hit sound, sparks off metal | — | ✅ subtle, seen |
| R2.9 | Clash, Protego breach, AK through a ward | — | ✅ seen (`fx:duel` real lock vs the dummy, `C:/tmp/wb-cv/vr2_duel.png`; breach/flash forced) |

## R3 — Creatures, remaining (VISUAL_PLAN)

| # | Item | Status |
|---|---|---|
| R3.1 | Tier B refinement, all twelve | ✅ |
| R3.2 | Camouflaged creatures (9) rebuilt and seen via `CreatureRevealCapture` | ✅ |
| R3.3 | One-shot clips captured (attack, hit, death) | ✅ |

## R4 — World and travel

| # | Item | Status |
|---|---|---|
| R4.1 | Broom flight capture (takeoff, banking, speed FX, landing) | ✅ `BroomShowcaseCapture`, 4 brooms seen; no defect found (`C:/tmp/wb-cv/vr2_brooms.png`) |
| R4.2 | Apparition and Floo captured (`TravelShowcaseCapture`); one defect fixed (tint layers drew a solid green cut-out, c7b5a868). Portkey: vanilla cloud replaced by a swirl of motes + mod smoke, seen | ✅ |
| R4.3 | Ambient magic outside locations: fireflies example (ad21dafb), shown; more by verdict | 🟡 |
| R4.4 | Hamlet façades / Wandmaker interior (`C:/tmp/wb-visual` worktree, not in dev) | ⏳ |

## R5 — Owner decisions that unblock work

K1–K3, K5, K6 in `KNOWN_LIMITATIONS.md` (jet rollout, spell colours, HUD under F1, Basilisk v2, audio). K4 resolved.

## Constraints that hold across the roadmap

Spell HUD and wheel frozen. UI stays parchment; any theme shift is one screen shown first. Film is the reference
for anything on screen in the films. One commit per creature or per spell look, each seen in game.

## R6 — Round 2026-11-14 (feat/visual-r6, worktree C:/tmp/wb-r6, unmerged)

| # | Item | Status |
|---|---|---|
| R6.1 | Verification debt: dedicated boot with today's code; particle setting path; shaders | ✅ boot, ✅ by reading; ⛔ shaders need owner OK to load Iris |
| R6.2 | Ambient world magic: gold glints (one example, 6e677936) | 🟡 shown, verdict pending |
| R6.3 | Werewolf on the film look (49687e97) | ✅ seen in game (mob); player form unseen |
| R6.4 | Shop interiors | ✅ by the parallel session (a2b88dea) |
| R6.5 | Navy/gold UI ("midnight vellum") on exp/navy-ui 7ed05239, four screens captured beside parchment | 🟡 shown, verdict pending; nothing rolled out |
