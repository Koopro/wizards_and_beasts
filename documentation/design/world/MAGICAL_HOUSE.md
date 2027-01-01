# The magical house: living portraits and moving staircases

> **Status:** Prototype 2027-01-01 (`artefact/portrait/`, `artefact/staircase/`, `client/artefact/portrait/`, `client/artefact/staircase/`).

## Lore

| What | Source |
|---|---|
| People in portraits walk into each other's pictures and gossip | book, PS ch. 8 ([Lexicon](https://www.hp-lexicon.org/about/books/ps/ps8/)), [Wiki: Portrait](https://harrypotter.fandom.com/wiki/Portrait) |
| A portrait guards a door, asks for a password and swings forward; while she is out visiting nobody gets in | book, PS, after [Wiki: Fat Lady](https://harrypotter.fandom.com/wiki/Fat_Lady) |
| Portraits hide passages opened with a password | [Wiki: secret passages](https://harrypotter.fandom.com/wiki/Hogwarts_secret_passages) |
| She cannot see somebody under an Invisibility Cloak | [Wiki: Fat Lady](https://harrypotter.fandom.com/wiki/Fat_Lady) |
| 142 staircases, some that lead somewhere different on a Friday, some with a vanishing step | book, PS ch. 8 ([Lexicon](https://www.hp-lexicon.org/about/books/ps/ps8/)) |
| Staircases that swing from landing to landing, mostly with somebody on them | **film** ([Wiki: Grand Staircase](https://harrypotter.fandom.com/wiki/Grand_Staircase), [Cinesite](https://cinesite.com/harry-potter-at-20-cinesite-celebrates-two-decades-of-hogwarts-witchcraft-and-wizardry/)); the books have no such shaft |
| Sleepers complaining of a lit wand | film, Prisoner of Azkaban; from memory, no page found |
| The sitters, their lines, the recipes, the pivot block, a guard who never leaves | ours. In the book the Fat Lady does leave; here that would lock a player out |

## Portraits

- They are vanilla paintings of our eight variants, so the ones already hanging in worlds come alive. State is attached to the
  painting: `PortraitLife` (synced: awake, talking, away, guest, open) and `PortraitMind` (server only: five passers-by, password).
- Everything drawn is worked out from the game time. A visit is one record sent once (`PortraitVisit`), not a stream of positions.
- The server looks at a portrait every ten ticks and only with a player within 32 blocks.
- `PortraitRenderer` draws canvas, sitter and frame in layers, by whole pixels. A sheet (`textures/portrait`, 320 x 144) holds canvas,
  frame and back side by side, ten heads at y 64 and four bodies at y 96. The strips in `textures/painting` are only the item and
  the fallback and have to match.
- Password: sneak and use, then say it in chat. Saying it within six blocks opens the wall: as wide as the picture, three high, up to
  three deep (`PortraitHole`). Each block becomes a `portrait_hole` that remembers what it was and puts it back by itself, also after
  a restart. Blocks with a block entity and unbreakable ones stop it. The Alley, the Ministry and a prisoner's cell refuse.
- `PaintingMixin`: a portrait knocked down drops as itself. Vanilla has no event for that.

## Staircases

- `staircase_pivot` lies in the floor of the landing. `Flight.at` finds the stairs each time: from two blocks out, 3 to 14 steps, up or
  down, up to two lanes each side, with rails, carpets, lanterns and what the steps rest on. Nothing is stored about the building.
- It turns a quarter, or half way round, to where another landing of the right height is and the way is clear. Set off by use, by a
  redstone edge, often by somebody half way up, and rarely by itself.
- `TurningStaircase` is an entity that holds the blocks while they are out of the world. It is saved with them, finishes after a
  reload, and puts them down when killed. Blocks that no longer fit drop.
- Riding: the player's own client moves the player (`StaircaseRide`), as it does all walking; the server moves everything else and keeps
  players from counting as flying. The height underfoot comes from `Flight.surface`, not from collision boxes, because boxes cannot turn.
- The client takes its cue from the blocks vanishing and coming back, not from its clock. Going by the clock dropped players through.

## Traps

- A flight's far corner cuts about a third of a block into the landing it leaves. Landings five wide hide it.
- Walls of the location sets were missing from `#minecraft:walls`; two of them did not join. Fixed in `addShapeTags`.

## Tests

`MagicalHouseTests` (8 scenarios), `PortraitVisitTest`, `FlightTest`.
