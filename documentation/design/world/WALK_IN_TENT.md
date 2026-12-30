# Walk-in tent

> **Status:** Implemented 2026-12-30 (`tent/`, `client/tent/`, `block/trunk/Tent*`).

## Lore

| What | Source |
|---|---|
| Small and shabby outside; inside an old-fashioned three-room flat with kitchen, bathroom, bunks and mismatched chairs; smells of cats | book, GF7 ([Lexicon](https://www.hp-lexicon.org/thing/perkins-old-tent/), [Wiki](https://harrypotter.fandom.com/wiki/Perkins's_tent)) |
| Larger inside by an extension charm | official supplementary (Pottermore, after the Lexicon) |
| Cloth, patches, one room of thirteen by thirteen, colours, recipe | invented |

## How it works

- **Outside** (`TentShape`): 40 x 44 x 46 pixels, spread over 3 x 3 x 3 blocks. `tent_canvas` is the middle of the floor and holds the
  tent's id; `tent_part` fills the rest and holds only its offset. Breaking one takes down all, and one item with the id is left.
- **Inside** (`TentRoom`): room *n* is at x = -512 (n + 1) in `extension_realm`. Trunk pockets are on the positive side. A room fits into
  one chunk section, so it is on the screen as soon as that section is. It is furnished once and never touched again.
- **Threshold** (`TentPassage`): the same doorway in two places. Position, look and movement are carried over and turned by the angle
  between them. The server decides; nothing is clicked.
- **View** (`TentView`, `TentWindow`): the server sends blocks and light of the other side, and only when they changed. The client
  builds a mesh off the main thread, draws it into a picture of its own from the carried eye, and lays that into the entrance. All
  light goes in as block light, because the viewer's light map does not know the other side's sky.
- **Who is over there** (`TentCompany`, `TentGhosts`): every second tick the server tells where up to 24 players, creatures and
  dropped items stand; what they look like goes only when it is new. The client draws stand-ins that are in no level. A renderer that
  fails without one is left out from then on and logged. Chests, signs and beds are drawn by their own renderers.
- **The step itself** (`TentStep`): the last picture before the step stays up until the ground under the player is there. Outside, the
  view from within is drawn over the real country until that has come up, so the player walks on meanwhile.
- **Outside stays loaded** (`TentService.keepOutside`): seven by seven chunks around an occupied tent.

## Traps

- The picture on the screen has no opacity where the world was drawn, and the game's own GUI shader drops such pixels. Hence
  `core/tent_step`.
- Light is worked out some ticks after the room is built. A chunk nobody stands in is put away before that and stays dark for good, so
  `TentRoom.light` keeps it loaded. Until then the view gets an even lamplight.
- The game-test server has no `extension_realm`; `GameTestDimensions.open` adds it.
