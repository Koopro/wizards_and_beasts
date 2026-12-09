# Wardrobe 2.0 — implementation report

> **Status:** Reference · last changed 2026-11-15. Describes the system as designed; where it disagrees with the code, the code wins.

2026-11-15. Built on `feat/wardrobe-2`; **merged into dev (fast-forward to 4542112f) on the owner's word**, not pushed.
Tools repo: all generators committed (gen_diagon_nbt.py and gen_npc_skins.py together with the Diagon session's edits,
a29fa99, on the owner's word).

## What a player gets

| Phase | Commit | Pieces |
|---|---|---|
| W0 cosmetic layer | c8fd9df5 | Every Curios slot has a cosmetic twin: wear one piece for its looks over another for its stats |
| W1 winter uniform | 314767d8 | School robe open over a knit house jumper; four houses, ranks 0-3 |
| fixes | cbd75d1a, a9049f53, f49b5d4c | Skirt halves straight, hip skirt 2 px and plumb in a crouch (all robes); every sleeve ends above the hand; house liveries named Gryffindor / Slytherin / Ravenclaw / Hufflepuff |
| W2 academic | 087b71bc, 377d9c68 | Summer uniform, dress robes (5 colours), Quidditch robes worn (old dead item) |
| W3 working | ab834ba6, 022ecae8 | Shopkeeper, magizoologist field coat, potioneer's coat, St Mungo's lime healer; dragon-hide and shield gloves worn |
| W4 dark | c11c5aa4 | Hooded ritual robe; blighted colourway (ash, violet veins, ragged hem) on three robes |
| fits | e48872d1 | Trousers or skirt per outfit (sneak + use); summer, shopkeeper, dress robes as a gown; checked on slim arms |
| W5-W7 | ab5fc3a2 | Waistcoat and shirt, knitted jumper (festive), cloak/coat/robe colours; Wizengamot robe, Founder's robe; ring, four badges, fur mantle, hood, bobble hat; shield hat and cloak worn; headless hat wearable |
| W8 shop | 32b0d6f9 | Madam Malkin's sells clothes in Diagon Alley; Madam Malkin keeps it (LAYOUT 11) |
| W9 multiplayer | 0130d9e5 | Two clients on a dedicated server see each other's cosmetics, fit, livery, hood, badge |
| open items | 4542112f | Sleeve on the first-person arm; Headless Hat hides the head; 4x4 badges with readable letters, larger ring |

Every piece is craftable (wool, string, leather, dyes; houses by two dyes; blighted by soul sand) or bought at Malkin's;
issued uniforms stay career rewards. No monetisation of any kind.

## How it is built

- **Cut x livery x rank x fit.** A cut is a model (`tools/wardrobe_model.py`), a livery a baked sheet (data registry
  `wizards_and_beasts:livery`), rank and fit are fields of the `outfit` stack component. Absent fields read as the old
  defaults, so no save migrates.
- **Cosmetics** are Curios' own cosmetic slots; the renderer already drew `forEachRendered`. Skin overlay layers follow
  the drawn piece.
- **Outfits with legs** (`dressesLegs`) draw their own trousers/skirt and shoes via per-slot curio passes; armour legs
  and feet under them are hidden, not removed.
- **Cloth**: snug skirt with a hip band (`clothHip`, `clothHipFront`) and a half per leg; the hip band counter-rotates
  the body's pitch.
- **Hooded cuts**: `RitualRobeItem` + `HoodedRobeCutRenderer`, any future hooded cut reuses them.

## Validation

- Unit suite green after every phase (last run 2026-11-15, exit 0).
- In game, hidden-desktop client, every phase: front, quarter, back, walk, sprint/sneak, seated, broom, elytra, swim
  where relevant; armour values logged per outfit (cosmetics add nothing).
- Slim (Alex) arms: fits sheet, sleeves and bare hands sit right.
- Multiplayer: dedicated server + two clients (`WB_DUEL_SERVER`, `WB_DUEL_WARDROBE`).
- Diagon walk: Madam Malkin behind her counter with her skin.

## Open

Nothing from this brief. Known small things: the ring is still small at play distance (a hand-sized piece); the
first-person sleeve shows only with an empty hand, where vanilla draws the arm at all.
