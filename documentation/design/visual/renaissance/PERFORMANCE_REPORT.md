# Performance report

> **Status:** Reference · last changed 2026-11-12. Describes the system as designed; where it disagrees with the code, the code wins.

Revision 2026-11-12. Honest state: **no frame-time measurement was taken in this round.** The capture client
runs capped at 30 fps on a shared machine, which says nothing about cost. What is known from code and from the
earlier audits (`documentation/audits/2026-09_PERFORMANCE_AUDIT.md`, VR-0 §11):

## Existing controls

| Control | Effect |
|---|---|
| `Config.perfProfile` LOW/MEDIUM/HIGH (server) | projectile trail interval, clash particles, beam scans, Protego feedback |
| `BeamQuality` LOW/MEDIUM/HIGH (client) | bloom shells, sparks, lightning segments |
| Vanilla particle setting | spell tint types use `overrideLimiter=false`, so they thin with Decreased/Minimal |
| `SpellVfx` caps | impact burst ≤ 48, trail ≤ 6 per tick, enforced at load |
| Broom FX config | wind, speed particles, FOV each switchable |
| Creature AI tiers | FAST/MEDIUM/SLOW/EVENT scheduling (`CREATURE_AI_SCHEDULING.md`) |

## Changes in this round and their cost

| Change | Cost |
|---|---|
| Impact bursts use the authored `impactCount` (12–28) instead of a fixed 18/14 | at most +10 particles per hit, still under the 48 cap; same packet |
| Three particle types now draw (clash, shatter, flash) | they were already sent over the network; now the client also draws them: ≤ 8 (flash), ≤ 66 (Maxima breach), short-lived |
| Stupefy jet | 2 boxes + 2 shells + ≤ 16 spark boxes per bolt per frame, the same geometry a beam draws every frame; replaces 3 layers × 14 quads of the comet |
| Jets for all 15 bolts | same per-frame geometry as the Stupefy row above, per bolt in flight |
| Charge motes | 1–2 particles every other tick per player holding a cast; thin with the particle setting |
| Release + impact flash | one particle per cast and per hit |
| `SpellShowcaseCapture` | dev only, inert unless `WB_SPELL_SHOWCASE` is set and not in production |

Dedicated server boot verified 2026-11-13 (no client classes on the server path).

## Owed

- A measured duel: two clients, Protego + beams + bolts, frame time on low and high settings.
- Large creature populations with the film-look rigs (60–160 cubes) on a low-end GPU.
- `BeamEntityRenderer` re-traces every frame per beam: fine for a few, unmeasured for a crowd.
