# Improvement backlog

> **Status:** Superseded by [`design/visual/VISUAL_PLAN.md`](../design/visual/VISUAL_PLAN.md) (scrapped by the owner on 2026-11-11). Kept for provenance.

Revision 2026-11-11. One list across the mod, so a new session starts here instead of re-auditing. Creature items
keep their `BEAST_RENAISSANCE.md` milestone names (BR-n) and creature-visual names (VC-n); the detail stays in
those documents.

Priority: P0 crash or data loss · P1 major weakness · P2 important · P3 polish.
Gate: **owner** = needs an owner decision or look approval before work starts · **free** = can be built now.

## Open

| # | P | Item | Gate | Depends on | Notes |
|---|---|---|---|---|---|
| R-1 | P1 | Reachability: most creatures cannot be met in survival (13 spawn; 78 have no route) | owner (BR §8 decisions 1–3: roster gate, dragon reserves, Peaceful) | — | BR-3. Highest player impact in the mod. |
| S-1 | P1 | Creature voices: 90 of 107 silent, no own audio | owner (decision 7: audio tool) | — | BR-6. The "remap" tier (curated vanilla samples for all) needs no tool and could start once approved. |
| C-9 | P2 | Combat still unwatched: a fight against a real player; a dedicated server; sound; motion rather than stills; werewolf at night; yeti and dugbog with camouflage held off; spit. Then tune the numbers by play | free, but tuning needs a person | — | Harness: `fight=minecraft:iron_golem gap=N`, action `fight*24:5`; add a night option and a camouflage hold. |
| V-4 | P2 | Sizes seen wrong in the combat captures: nundu no taller than an iron golem (canon: gigantic), graphorn small, pukwudgie tiny | owner (scale is look) | V-1 | `C:/tmp/wb-cv/combat/review/rest_1.png`. |
| C-3 | P2 | Merfolk spear: a fourth `ranged_shot` kind (canon is spears; tridents are film only). Snallygaster still throws a hex bolt | free for the code; the spear's look is owner | — | Needs its own renderer, a flat thrown item will not read as a spear. |
| C-4 | P3 | Canon weaknesses left: centaur warning shot and sparing the young, fire crab flames from its rear, erkling lure. Fire is noticed only when placed or when it burns the creature: spreading fire and fire spells that set blocks without a block-place event are not | free | — | Yeti and red cap done 11-11. |
| C-6 | P2 | Profiles for fliers and bespoke creatures (ten dragons, griffin, hippogriff, basilisk, occamy…) | free | flight framework | Left out on purpose: their fights already run through `WingedPursuitGoal` or their own classes. |
| A-2 | P3 | A `windup` clip per anatomy family | owner for the first of each family | — | Less needed since 11-11: the attack clip now starts with the windup and reads as raise-then-swing on troll, giant and wampus cat. Only for rigs whose attack has no raise. |
| V-1 | P1 | Basilisk v2 look: verdict, then commit with its growth system | owner (look review published 11-06) | — | Uncommitted on `feat/creature-visuals`; untouched by the flight work. |
| V-2 | P1 | Hero looks, one species at a time: Thestral, Bowtruckle, Acromantula, Billywig, then Hippogriff, Centaur, Unicorn, dragons per breed sheet | owner per species | V-1 | VC-2. |
| V-3 | P2 | Griffin and thunderbird wings never open sideways: their `fly` beats about a half-folded wing, so glide and takeoff (derived from it) read weak | owner (rig change = look) | V-2 order | Seen in pose previews 11-10. The clips re-derive themselves once `fly` is rebuilt. |
| F-1 | P2 | See the rest of the flight framework in a client with AI on: a dragon's walk cycle, glide, an idle flight from takeoff to landing, an aerial pass; then on a dedicated-server client | free | — | Partly done 11-10: folded wings on the ground, `takeoff`, `land`, and `walk` on abraxan and griffin were seen with AI off. The capture harness needs a mode that lets the AI run. |
| F-2 | P2 | Flight: `PERCH` activity and a perch clip (percher lands high already, then just idles); `RETURN_TO_HABITAT` | free | F-1 | BR-1 remainder. |
| F-3 | P2 | Flight: save `flying`, so a flier loaded mid-air resumes instead of dropping (it takes no damage today) | free | — | Small. |
| F-4 | P2 | Thestral onto the shared base (`ThestralEntity` still carries its own copy of the winged-walker plumbing) | free | F-1 | Removes the last duplicate; gives it the aerial hunt and startled takeoff. |
| A-1 | P2 | Daily-life clips: 1 sleep / eat / drink clip in 113 rigs; creatures sleep and drink on stand-ins | owner for the first of each anatomy family, then free | — | VC-4. Could be derived per family the way `tools/flight_clips.py` derives flight clips. |
| L-1 | P2 | Lore errors in creature data (33 species; centaur hexes, giant hexes, yeti spores, doxy without venom…) | owner (decision 4: remove vs keep as `[design]`) | — | BR-7. |
| L-2 | P3 | Lore research: large fliers (11-10) and how 35 species fight (11-11) are researched with sources; looks, spells, objects and places are not | free | — | Add a table per species before its look or ability work. |
| M-1 | P1 | Stacked, unpushed branches hold Phases 3a–8, the Apprentice's Path and the Chamber; `dev` has none of them | owner (merge order) | — | Process risk, not code. |
| T-1 | P2 | GameTest suite flakes one to six tests on most full runs. Diagnosed 11-11: scenarios keep apart by height only; anything built at ground level leaks stimuli, sightings and missiles into its neighbours, and under load a scenario's chunks can take seconds to start ticking entities. `CombatIdentityTests` is fixed (own height, missile sweep, wait for a ticking creature). **`FlightFrameworkTests` still builds at ground level** and `settlement_*` and `location_*` fail on chunk or tick-0 timing | free | — | Three full runs on 11-11 evening: 568/568, 562/568, 566/568. Lift the flight scenes the way the combat ones were lifted; give every scenario a "creature has ticked" guard. |
| D-1 | P3 | `documentation/CURRENT_STATE.md` is three weeks stale | free | — | `PROJECT_AUDIT.md` replaces it as the entry point. |

## Done

| Date | Item |
|---|---|
| 2026-11-11 | **C-4 (part)** yeti fears fire, red cap driven off by spells; fleeing drops the target; flight takes the farthest of three spots. **T-1 diagnosed** and fixed for the combat scenarios. |
| 2026-11-11 | **C-7** the other fifteen profiled species watched (twelve fight as designed, three could not be judged); ambushers without a range no longer stand in view for five seconds. **C-8** unprofiled creatures get the ecology and look-flag fixes. |
| 2026-11-11 | **C-5 combat seen in a client** (troll, giant, centaur, wampus cat) and the four defects it found fixed: ecology goal held creatures beside their target; attack clip played after the hit; ranged goal locked the melee goal out; skirmisher spiralled inward. **C-2** ecology bites use the profile's windup. Capture harness gained a fight mode. |
| 2026-11-11 | **C-1 / BR-4 combat identity**: `CreatureCombatGoal` fights a declared `CombatProfile` (windup, recovery, range, retreat, five styles); `ranged_shot` ability with arrow, boulder and spit; 19 new profiles; centaur, giant, pukwudgie off hex bolts; lobalug spits when struck. See `CHANGELOG_AUTONOMOUS.md`. |
| 2026-11-11 | `ASSET_AUDIT.md` (measured), `LORE_RESEARCH.md` combat section (35 species, sourced), `LORE_COMPARISON.md`, `REDESIGN_PLAN.md`. Cornish Pixie bestiary entry pointed at its real icon and silhouette. |
| 2026-11-10 | **BR-1 §4.6 flight framework** for the 16 large generic fliers + Hippogriff: walk under gravity, bounded flights, startled takeoff, aerial pursuit (closes D24 and the dive-bomb part of D13), landing rules, perchers, `walk`/`glide`/`takeoff`/`land` clips, thunderbird storm tied to flight. See `CHANGELOG_AUTONOMOUS.md`. |
| 2026-11-10 | GameTest filter `-Pwb.gametest.only=<name parts>`. |
