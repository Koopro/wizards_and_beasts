# Redesign plan

> **Status:** Superseded by [`design/visual/VISUAL_PLAN.md`](../design/visual/VISUAL_PLAN.md) (scrapped by the owner on 2026-11-11). Kept for provenance.

Revision 2026-11-11. What is to be rebuilt, in what order, and what each step waits for. The reasons behind
finished decisions are in `DESIGN_DECISIONS.md`; the task list is `IMPROVEMENT_BACKLOG.md`.

## The rule that orders everything

The owner approves every look before it spreads: one example, shown side by side in game, then rollout. Three looks
were rejected before this rule held (dark GUI theme, Demiguise v1, Basilisk v1). So the plan has two tracks:

- **Free track:** behaviour, data, animation clips on unchanged rigs, tests, technical asset fixes. Built without
  asking.
- **Owner track:** any model, texture or screen change. One species or screen at a time, each starting with a
  rest-pose look review.

## Free track, in order

| Step | What | State |
|---|---|---|
| 1 | Flight framework for large fliers (BR-1 §4.6) | Done 11-10 |
| 2 | Combat identity (BR-4): profile-driven melee, physical missiles | **Done 11-11** for 20 ground species; see below for what is left |
| 2a | Combat seen in a client for four species; four defects found and fixed; ecology bites use the profile (C-5, C-2) | **Done 11-11** |
| 3 | Combat, remainder: a fight against a real player and tuning by play (C-9); merfolk spear (C-3); fire crab rear flame, yeti fire fear, red cap repelled by charms (C-4); dragons and other fliers get profiles once seen in a client | Open |
| 4 | Anticipation clips: a `windup` clip per anatomy family, derived by tool the way flight clips are (A-2) | Open. Clips on unchanged rigs; the first of each family is shown to the owner |
| 5 | Daily-life clips: sleep, eat, drink per family (A-1) | Open, same rule as step 4 |
| 6 | Flight remainder: saved flying state, perch activity, Thestral onto the shared base (F-2 to F-4) | Open |
| 7 | Client check of everything above with AI running (F-1, C-5) | Open. Needs a capture mode that leaves the AI on |

## Owner track, in order

| Step | What | Waits for |
|---|---|---|
| 1 | Basilisk v2 verdict, then commit with its growth system (V-1) | Owner. Review page published 11-06 |
| 2 | Hero looks one at a time: Thestral, Bowtruckle, Acromantula, Billywig, then Hippogriff, Centaur, Unicorn, dragons per breed sheet (V-2) | V-1, then each look |
| 3 | The weakest rigs found by the asset audit (about ten tiny rigs, three player-form sheets, `hidebehind` and `runespoor` with two clips) | Owner picks order; `ASSET_AUDIT.md` §visual |
| 4 | Props that combat now wants: a bow for the centaur and pukwudgie, a club for the troll | Owner (model change) |
| 5 | Reachability (R-1) and voices (S-1) | Owner decisions 1–3 and 7 in `BEAST_RENAISSANCE.md` §8 |

## Systems outside creatures

Not re-inspected in code this session; `PROJECT_AUDIT.md` §2 grades them from the existing audits. None has a
finding that outranks the creature work above, with one exception that is process, not design: Phases 3a–8, the
Apprentice's Path and the Chamber sit on stacked, unpushed branches (M-1). Until the owner sets a merge order,
spell, wand, brewing and heritage work on `dev` would be built on code that is already replaced elsewhere, so this
plan does not schedule any.
