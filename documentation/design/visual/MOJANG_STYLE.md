# Mojang style — the standard for every model and item

> **Status:** Reference · last changed 2026-12-21. Describes the system as designed; where it disagrees with the code, the code wins.

Owner, 2026-11-25: Quidditch balls "modeled and designed like Mojang would do it … basically for all items or in
general models". This page is the rulebook. The verdict came on 2026-12-21: film-look creatures are converted to it group by
group, each shown to the owner first. Creature fur, feathers and dragon numbers are in `VISUAL_STYLE_GUIDE.md`.

Sources: Mojang's own assets in the 1.21.11 client jar (snowball, slime ball, heart of the sea, ender pearl, wind
charge, bee, allay, dragon egg model) and the [Blockbench Minecraft Style Guide](https://www.blockbench.net/wiki/guides/minecraft-style-guide).

## Models

| Rule | In practice |
|---|---|
| One texel per model pixel | box UV, whole-number cube sizes; never scale a texture on a face |
| No mixels | no sub-pixel parts, no `inflate` beyond a hair (vanilla allows slightly inflated overlays only) |
| Round things are one element | "a spherical or cylindrical object would be translated into a single element" (Blockbench) — a ball is a cube; detail goes in the texture |
| Few elements | the model gives the silhouette, the texture gives the detail |
| Planes for thin parts | wings, fins, leaves: one 0-thick element, shape cut out with transparent texels (bee, allay). `rigkit.cube(..., plane=True)` |
| Rotations only when justified | no rotated neighbours faking a curve; 22.5° steps on block models |
| No gaps | every pose and every sampled clip frame is checked for slits between parts before a picture is shown |
| Recognisable before to-scale | a Snitch is a 2 px cube, not a 4 cm sub-pixel speck |
| Entity faces | top and front brighter than bottom and back (`item_geo.FACE_TONE`) |

## Textures

| Rule | In practice |
|---|---|
| 16 × 16 per block / item | entity sheets power-of-two (16, 32, 64) |
| Restricted, hand-picked ramp | 5–6 tones: outline, dark, shade, mid, light, highlight; hue-shifted, not value-only |
| Light from the top left | highlight cluster up-left, shadow down-right |
| Item outline | one pixel, a darker tone of the same hue, never black |
| Structure has a reason | fur hangs, feathers overlap, slate splits flat: a pattern follows the real material's direction |
| No noise | no random speckle or dither; checkered dither only where deliberate |
| No banding, pillow or pancake shading | shade by form, not by distance from the edge |

## Items

- Flat 16 × 16 sprite everywhere, including in hand, as vanilla holds a snowball or slime ball. Datagen:
  `ModModelProvider.FLAT_IN_HAND`. A GeckoLib model, if any, is for display entities and the item's own entity.
- Round item sprites: a 10–12 px disc. `tools/mojang_sprites.py` shades a sphere per pixel and quantises it to the
  ramp, then places seams and details by hand.

## Tools

- `tools/item_geo.py`: `FACE_TONE`, `ramp()`, `vanilla_faces()`, `plane_paint()`
- `tools/mojang_sprites.py`: vanilla-style item sprites
- `tools/rigkit.py`: `plane=True`
