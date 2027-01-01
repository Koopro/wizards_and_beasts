# Building Palettes

> **Status:** Reference · last changed 2027-01-01. The blocks, recipes and example houses below are implemented.

Three sets of blocks that belong together, each with a furnished example house. They fill gaps the architecture families
had: no half-timber, no clay tiles or thatch, no framed windows, no plain British brick, and no lining for a room.

| Palette | Walls | Roof | Windows | Inside and trim | Example house |
|---|---|---|---|---|---|
| Timber | lime, framed, studded, braced and cross-braced daub, granite rubble plinth | clay tiles, or thatch with its ridge | casement (diamond leads) | oak wainscot, oak corbel | `showcase/timber_house/a` |
| Scottish stone | harling, granite rubble, existing Hogsmeade dressings | existing slate | stone-framed | granite corbel | `showcase/stone_house/a` |
| London terrace | stock brick, stucco cornice, green shopfront | existing slate | sash, shop window | damask papers, tiled floor, shopfront corbel | `showcase/terrace_house/a` |

To see a house in a world with cheats: `/place template wizards_and_beasts:showcase/timber_house/a`. The houses are
samples for builders. World generation does not place them.

## Sources

Real buildings:

- Timber walls, close studding and panel framing: https://www.lookingatbuildings.org.uk/styles/medieval/walls-and-windows/timber-walls.html
- Plain tiles, thatch and ridges: https://midsuffolk.gov.uk/en/web/babergh/roof-coverings-on-historic-buildings

Film set: https://www.wbstudiotour.co.uk/whats-on/diagon-alley/

Minecraft mods, looked at for the range of pieces only, nothing copied: Macaw's Roofs
(https://www.curseforge.com/projects/352039) and Timber Frames
(https://www.curseforge.com/minecraft/mc-mods/timber-frames).

These were read as search results, not page by page.

## What is canon and what is not

- OFFICIAL SUPPLEMENTARY: Diagon Alley as a street of shopfronts, from the studio tour.
- INTERPRETATION: harling and crow-stepped gables for Hogsmeade. They are typical of old Scottish houses, and Hogsmeade is
  in Scotland, but no film source for them was found.
- ORIGINAL DESIGN: the three houses, the wallpapers, the floor pattern and every block combination.

## Rules for building with them

- A daub block carries its own beams on all four edges. Put the braces at the ends of a wall and a cross in the middle;
  a wall made only of crosses reads as a pattern, not as a frame.
- Studded daub goes under a jetty or under the eaves, as one band.
- Line a brick house inside. The wall is then two blocks thick, and the windows get deep reveals.
- Give a hearth an open flue up to the sky. Campfire smoke collides with blocks and fills a closed room.
- A corbel always carries something: a jetty, a sill or a cornice.

## Recipes

Every block of every architecture family has a recipe, gated by the `STRUCTURES` module. `BuildingBlockRecipeTest` checks
this, and that no two crafting recipes take the same inputs. That check found two old clashes, both fixed: Hogwarts
flagstone is now four stone slabs for two blocks, and the Sneakoscope takes a gold nugget on top so that it differs from the
Remembrall. Two more took a grid that vanilla already uses (the Ministry wall panel: deepslate bricks; the Three Broomsticks
planks: a crafting table) and are now eight around one. The test does not read vanilla's recipes; that was checked by script.

Furniture and table-top clutter are listed in `FurnitureRecipes`, mostly walnut with one telling ingredient. Coins, trophies,
Ministry property, caged animals, wand boxes, magic mirrors and Knockturn goods have no recipe on purpose; the same class
names them, and the test fails for any piece that is in neither list.

## Known gaps

- There are no shutters, and the shopfront comes in one colour.
- The windows are panes, so they sit in the middle of the wall and cannot be opened.
