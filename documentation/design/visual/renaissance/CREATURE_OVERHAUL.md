# Creature overhaul

> **Status:** Reference · last changed 2026-11-12. Describes the system as designed; where it disagrees with the code, the code wins.

Revision 2026-11-12. The creature work is the most advanced part of the renaissance; its working document is
`documentation/design/visual/VISUAL_PLAN.md` (tiers, order, the standard a rebuild must meet, per-creature notes and
before/after sheets). This page is the summary and the open list.

## Standard ("film look", approved by the owner 2026-11-11)

- Primary form first: head built in tiers to its real shape, rounded body cross-section, jointed legs.
- Surface in geometry: separate feathers, locks, plates, scales of uneven length, some angled off the body.
- Colour ramps root to tip; real markings only; no ruled stripes, no speckle noise, no large bare flat surface.
- A creature that carries a Minecraft item holds the real item (`BeastHeldItemLayer`, bone `held_item`).
- Every clip the entity's code triggers exists; life-pass bones (head, lids, ears).
- Seen in game, old beside new, before it is called done. One commit per creature.

Shared generators in the local tools repo: `rigkit`, `bodies`, `plumage` (locks, scutes, scale rows),
`winged_horse`, `feline`, `birds`, `fish`, `dragon_model`, `hat_shapes`, `wardrobe_model`.

## Status

| Group | Count | State |
|---|---:|---|
| Approved originals | 3 | Demiguise, Phoenix, Hippogriff (Basilisk v2 uncommitted, verdict pending) |
| Tier C rebuilt (horses, cats, birds, Kelpie, Fire Crab, Doxy, …) | ≈ 35 | committed, seen in game |
| Tier D rebuilt (all placeholder shapes) | 29 | committed, seen in game |
| Serpents | 3 | committed, seen |
| Dragons | 10 | film geometry per breed, seen in game |
| Formerly kept as they read (Salamander, Ashwinder, Toad, Glumbumble, Fairy, Malaclaw, Skrewt, Snallygaster) | 8 | **rebuilt 2026-11-14** (9e345067..7457869e), seen in game |
| Left on purpose | 0 | — (Werewolf rebuilt 2026-11-14, 49687e97 on feat/visual-r6) |
| Bespoke September rigs | 3 | Augurey, Streeler, Cornish Pixie — **rebuilt 2026-11-13** (ab43eaa5), seen in game |
| Tier B refinement | 12 | all done: Niffler, Acromantula, Bowtruckle (6e9b760b); Griffin, Thunderbird, Swooping Evil, Troll, Giant, Erumpent, Occamy, Zouwu, Re'em (2026-11-13), seen in game |
| Camouflaged ones | 9 | boggart, dugbog, hidebehind, moke, mooncalf, pogrebin, rougarou, tebo, yeti — **rebuilt 2026-11-13** (64c1a195..1db993b3), seen in game via `CreatureRevealCapture` (`C:/tmp/wb-cv/hidden_ingame.png`) |

## Behaviour presentation

Animation clips per species and the life pass (blinks, idle actions) were done in BR-1/BR-2
(`documentation/design/creatures/BEAST_RENAISSANCE.md`); the combat identity pass (11-11) gave 20 species profiled attacks and a
ranged shot. Not seen in game for most species: one-shot clips (attack, flinch, call), because the entity
showcase drives activity loops only.

## Open, in order

1. ~~Tier B refinement~~ done 2026-11-13. Since 2026-11-14 every creature in the mod is on the film look except the Werewolf (player-form rig).
2. ~~Camouflaged creatures~~ done 2026-11-13.
3. ~~One-shot clips~~ captured 2026-11-13 (reveal capture: attack, hit, death).
4. Style guide §1 cube budget table updated to the film look (doc only).
