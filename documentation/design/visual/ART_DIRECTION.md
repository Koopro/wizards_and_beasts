# Art direction

> **Status:** Reference · last changed 2026-12-21. Describes the system as designed; where it disagrees with the code, the code wins.

Revision 2026-11-12. This is the one-page summary of the art direction the mod already has, reconciled with the
"Complete Visual Renaissance" brief. The binding rules stay where they are enforced:

| Source | What it governs |
|---|---|
| `documentation/design/visual/VISUAL_STYLE_GUIDE.md` | geometry classes, texel density, palette size, grain, lighting, eyes, silhouette, animation beats, scale, item/block families. Measurable parts enforced by `VisualStyleConformanceTest` |
| `spell/core/MagicColours.java` | the one list of semantic colours; spells, particles and beams read it |
| `documentation/design/visual/VISUAL_PLAN.md` | the creature standard ("film look") and the order of work |
| `documentation/design/visual/GUI_DESIGN_SYSTEM.md`, `client/gui/ui/WizardsPalette` | the parchment GUI kit |
| `documentation/design/DESIGN_DECISIONS.md` | owner approvals that override the brief |

## 1. The direction in one paragraph

Minecraft's sibling, not a realistic mod: box geometry at 1/16-block texel density, hard-edged pixel art, the world
lights the model. Iconic creatures follow **the films** (owner, 2026-11-11: "I want them to look like in the
movies"), built from few large whole-pixel boxes: the outline carries the film likeness, and feathers, locks and
scales are painted, not modelled (owner, 2026-12-21; this replaces the layered-box look of November). Interfaces are **objects of the wizarding world on
parchment and ink**, each artefact screen taking its own object's material. Magic carries meaning through colour:
one colour always means one thing.

## 2. Where the brief and the existing direction differ, and which wins

| Brief says | Mod does | Decision |
|---|---|---|
| UI in dark navy, parchment and gold | Parchment + ink + gilt (`GILT #C9973A`); dark night cards only over the world (wheels, Apparition) | **Parchment stays.** A dark theme was built and rejected on sight on 2026-10-21. Any shift needs one screen shown side by side first. |
| Radial spell wheel, spell HUD redesign | Diamond HUD + wheel exist | **Frozen by the owner** (10-21, 11-03). New spell icons go to a separate path. |
| Hogwarts Legacy as reference | The films are the reference for anything on screen in them; books for the rest | Films first (owner choice). Legacy informs VFX energy and readability only; nothing is copied. |
| Cube budgets "appropriate for Minecraft" | Style guide caps large beasts at 45 cubes; approved film rebuilds use 60–160 | **The caps win** (owner, 2026-12-21): 12–45 cubes, dragons 70–95. The 60–160 cube film rebuilds are converted family by family. |
| General magic blue/cyan/gold; Dark Arts crimson/black/purple; healing green/white/gold | `MagicColours`: MAGIC `#9A6BFF` violet, DARK_MAGIC `#5A1E6E`, DEATH `#3CFF6A`, HEALING `#8FE3A0`, PROTECTION `#9CCBFF`, STUN `#E8262E`, LIGHT `#FFE89A` | **`MagicColours` stays.** It follows the films (red Stupefy, green Avada Kedavra, silver-blue Protego/Patronus). The brief's palette is a starting point by its own words. |

## 3. Colour language (from `MagicColours`)

| Meaning | Hex | Film/book anchor |
|---|---|---|
| Magic (charms, transfiguration, movement) | `#9A6BFF` | — (mod choice, reads as "magic" against Minecraft greens) |
| Dark magic | `#5A1E6E` | Dark Mark smoke, curses |
| Killing Curse | `#3CFF6A` | "a jet of green light" (GoF) |
| Stun / disarm | `#E8262E` | red jets in the duels (OotP, DH) |
| Protection / Patronus | `#9CCBFF` | silver-blue Protego and Patronus (PoA, OotP) |
| Healing | `#8FE3A0` | — |
| Light | `#FFE89A` | Lumos |
| Fire · Ice · Water · Lightning | `#FF6A1E` · `#9ADCFF` · `#3A8CFF` · `#FFF07A` | elemental |
| Corruption | `#4E2440` | Obscurus |

Vanilla particles keep their vanilla meaning (`HAPPY_VILLAGER`, `PORTAL`, `WITCH`, `END_ROD`, `ENCHANT` are not
ours to borrow). The mod's own smoke, sparks and motes are mod sprites tinted by meaning.

## 4. Pixel and geometry rules (short form)

- 1 texel = 1/16 block everywhere; size by definition `scale`, never a renderer `scale()`.
- Blocks/items 16x16, effect icons 18x18, particles 8x8 with 3–7 px drawn, GUI art at shown size.
- Hard alpha on anything opaque; ≤ 48 colours per creature sheet; stepped ramps (≤ 4 bands), no smooth gradients.
- Emissive is earned: a lore light source, one state organ, or a body of fire/light. Eyes glow only where lore says.
- Silhouette test: nameable black, front and side, at 20 blocks and at night.

## 5. Motion

Few keys, clear poses: anticipation 0.1–0.25 s, attacks 0.4–0.9 s with one big pose change, idles 3–5 s with
`IdleProfile` actions, wing beats 0.6–1.3 s. Cast poses are played from the server's own cast moments
(`CastAnimationSync`), never predicted on the client.

## 6. Spell VFX direction (to be judged in the client, see `SPELLCASTING_OVERHAUL.md`)

- Each spell family has one shape language: jets/bolts (whole-pixel beam geometry, `BeamGeometry`), wards
  (translucent geometry with integrity alpha), light (glow + motes), dark (wisps, desaturated smoke).
- A spell is recognised by **colour + shape + sound**, not by particle count. Powerful spells are bigger and
  slower to dissipate, not denser.
- Impacts answer the surface where gameplay already touches it (fire scorches what burns, water quenches);
  nothing cosmetic contradicts the block rules.

## 7. Approval rule

One example, built and seen in game next to the old look, approved by the owner, then rollout. This holds even
under an autonomous brief (`DESIGN_DECISIONS.md` 2026-11-10). Creature looks in the approved film style are the
one standing exception (owner, 2026-11-11). The painted-fur look was approved on the Yeti (owner, 2026-12-21); each
following creature group is still shown before it goes in.
