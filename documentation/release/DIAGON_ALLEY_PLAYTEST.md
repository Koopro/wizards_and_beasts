# Diagon Alley Survival playtest

> **Status:** Not yet played by hand · checklist written 2026-12-14. This replaces the retired hamlet checklist for current `dev`.

This is a player-facing check of the Wayfarer's Chart journey, the Leaky Cauldron passage and Diagon Alley. Do not
use creative mode, commands or the development capture harness; note anything confusing or unpleasant as well as
crashes and broken interactions.

## Before you start

- Create a **new** world with the current build, Survival mode and Easy difficulty. Do not reuse a pre-Diagon save.
- Confirm `SETTLEMENTS` is not disabled and `FLOO_NETWORK` is enabled if you plan to test Floo travel.
- For the two-player checks, both players should join the same server and use separate characters.

## The journey

1. **Choose a heritage.** Did the Wayfarer's Chart arrive with the ceremony, was the notification noticeable, and did the
   game make the next step clear? The first wand and books are bought in the alley, so go there without a wand.
2. **Follow the chart to the Leaky Cauldron.** Was the X understandable and the trip reasonable? Could you recognize
   the pub from a distance and find its entrance without hints?
3. **Approach from more than one direction.** Check the terrain, façade, sign and doorway in daylight and at night.
   Note obstructed approaches, awkward sightlines, floating or buried pieces and places where the door is hard to spot.
4. **Enter Diagon Alley through the pub passage.** Did the transition explain where you were? Could you orient yourself
   and find the route back to the pub?
5. **Explore the high street and shops.** Visit Ollivanders, Slug & Jiggers, Madam Malkin's, the Quidditch shop,
   Potages, Flourish and Blotts, Eeylops and Gringotts. Record which doors, counters, people and shop interactions
   work, and whether the street is easy to navigate.
6. **Find the Knockturn Alley entrance.** Try the wand-operated key and arch. Was the interaction discoverable, did the
   arch open and close correctly, and could you return to the main street?
7. **Return to the Leaky Cauldron.** Use the yard door from the alley side. Did you arrive safely in the pub, and could
   you leave the building normally?
8. **Try Floo travel in both directions** if you have a working hearth and the network is enabled. Note the destination
   label, arrival location, safety and whether the pub/alley route is clear afterward.
9. **Save, quit and rejoin.** Check that the pub, passage, alley access and chart state remain consistent. If testing
   multiplayer, repeat the chart, passage and Floo steps with both players and note who sees each notification.

## Record at the end

- Seed, difficulty, module states, player count and build/commit.
- Time to finish the Path, find the pub and reach the alley; where navigation became unclear.
- Any missing or duplicated chart/toast, wrong map target, blocked door, unsafe arrival, stuck player or lost state.
- Best moment, worst moment and one change that would make the journey easier to understand.

## Automated coverage boundary

A dev-only natural-find capture on 2026-12-14 used a fresh Creative/Peaceful world (seed `271828182`). It verified a
valid Leaky Cauldron structure start 604 blocks from spawn and a public Floo registration. It did **not** complete the
Apprentice's Path, deliver/follow a chart, enter the passage or evaluate the Survival experience. A later staged capture
did not reach its harness before the client stalled during startup. Treat the steps above as unverified until a player
has completed them. The natural screenshots are poorly framed: the front view faces a dirt slope, the quarter view is
distant, and the hearth view clips into stone; they do not establish that the pub or its entrance is easy to recognize.

## Played on foot, 2026-12-30

A new Survival world (seed 1010) without one command: ceremony, chart in hand, on foot to the pub (397 blocks, about three minutes), Tom,
the wall opened by Tom and by a knock, first wand at Ollivanders after about six and a half minutes, both first-year books, Lumos learned
and cast after about eight. Twelve seeds were compared by command: eleven new worlds put the pub 280 to 466 blocks from the spawn, each
with a valid structure start; one world from before the change kept its pub at 562. Not played: two players, heritages without a wand,
and everything after the first spell.
