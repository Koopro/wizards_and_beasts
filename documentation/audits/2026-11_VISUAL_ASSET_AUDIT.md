# Asset audit

> **Status:** Snapshot · last changed 2026-11-12. Records what was true when it was written; check the code before acting on it.

Revision 2026-11-12, `dev` @ 8625e065 (+ uncommitted Basilisk v2 work that is not part of this audit).
This page is the inventory and the grade per category **today**. Detailed per-asset audits already exist and are
not copied here:

| Detail | Where |
|---|---|
| Every creature, tier A–D, before/after sheets | `documentation/design/visual/VISUAL_PLAN.md`, `C:/tmp/wb-cv/visual/` |
| VR-0 audit: architecture, defects D1–D13, rubric, screenshots | `documentation/design/visual/renaissance/README.md`, `documentation/design/visual/renaissance/` |
| Items and blocks graded from sheets | `documentation/audits/2026-11_ASSET_AUDIT.md`, `documentation/audits/2026-09_ITEM_ASSET_AUDIT.md` |
| Creature quality matrix (sound, clips, abilities) | `documentation/status/CREATURE_QUALITY_MATRIX.md` |
| GUI, 73 screens captured 2026-11-12 | `documentation/audits/2026-10_GUI_AUDIT.md`, memory of the ui1 capture |

Grades: Poor / Average / Good / Excellent. "Seen" = judged in a real client; "code" = read only.

## 1. Inventory (counted 2026-11-12)

| Kind | Count | Path |
|---|---:|---|
| Creature definitions (data) | 96 (+11 Java entities) | `data/.../creatures/` |
| GeckoLib entity models | 126 | `geckolib/models/entity/` |
| GeckoLib animation files | 173 | `geckolib/animations/` |
| Entity textures | 207 | `textures/entity/` |
| Armour/wearable models · textures | 20 · 48 | `geckolib/models/armor/`, `textures/armor/` |
| GeckoLib item models · block models | 32 · 9 | `geckolib/models/item|block/` |
| JSON item models · item textures | 170 · 505 | `models/item/`, `textures/item/` |
| Block textures (6 animated) | 207 | `textures/block/` |
| GUI textures (incl. 8 material skins, 16 animated panels) | 539 | `textures/gui/` |
| Particle types · particle sprites | 15 · 33 | `particles/`, `textures/particle/` |
| Post effects | 2 (legilimency, petrified) | `post_effect/` |
| Spells (data) | 152 | `data/.../spells/` |
| Brews | 15 | `data/.../brews/` |
| Sound events · audio files | 103 · **0** | `sounds.json` (all remapped to vanilla) |
| Shaders | 0 custom | — |

## 2. Grade by category

| Category | Visual | Lore | Consistency | Technical | Integration | Seen | Priority |
|---|---|---|---|---|---|---|---|
| Creatures, tier A/film rebuilds (≈ 80 species) | Good–Excellent | Accurate | Consistent | Good | Complete | yes, all | Low (done) |
| Creatures, tier B (13: acromantula, griffin, troll, giant, niffler, bowtruckle, occamy, zouwu, erumpent, reem, swooping evil, thunderbird, (thestral done)) | Average | Partial–Accurate | Acceptable | Good | Complete | yes | Medium |
| Creatures hidden by camouflage (9: boggart, dugbog, hidebehind, moke, mooncalf, pogrebin, rougarou, tebo, yeti) | unknown | — | — | — | — | **no** | Medium |
| Dragons (10) | Good | Accurate (film where shown) | Consistent | Good | Complete | yes | Low |
| Wands (one rig, wood modules) | Good | Accurate | Consistent | Good (D1, D13 fixed) | Complete | yes | Low |
| Robes and wearables (13 outfits, second-skin cut) | Good | Accurate | Consistent | Good | Complete | yes 11-12 | Low |
| Brooms (rig variants per slot, 2D icons kept) | Good | Accurate | Consistent | Good | Complete | yes: take-off, cruise, bank, boost, landing, trails (2026-11-13) | Low |
| Potions (15 brews, 8 signature sprites wired 11-12) | Good | Accurate | Consistent | Good | Complete | slots yes | Low |
| Blocks (location families, vanilla+ donors) | Good | Accurate | Consistent (gilt drift fixed fb916b89) | Good | Complete | sheets + hamlet | Low |
| Items (505 sprites, one engine) | Good | Accurate | Consistent | Good | Complete | sheets + inventory | Low |
| GUI (44 screens, parchment kit) | Good | n/a | Consistent | Good | Complete | yes, 73 shots | Low (HUD frozen) |
| Spell VFX: beams, projectiles, impacts | beams Average, **bolts Poor**, impacts Poor | see LORE_VISUAL_REFERENCE | bolts all one shape | 3 defects fixed (SPELLCASTING_OVERHAUL §3) | Complete | **yes, 44 spells, 2026-11-12** | Critical → High |
| Protego disc, Patronus (corporeal); clash, breach | Good (disc, Patronus) | Film-consistent | Consistent | Good | Complete | disc + Patronus yes; clash/breach **no** | High |
| Cast poses (third + first person) | Average–Good | Accurate (Leviosa swish/flick) | Consistent | Good | Complete | yes (VR-1b) | Low |
| Apparition, Floo; Portkey | Good (after the tint fix) | Accurate | Consistent | Good | Complete | all three yes (2026-11-13) | Low |
| Particles (16 types) | Good | — | Consistent: the 49 reserved-vanilla calls replaced by `MagicMotes` (bd2fa900), enforced by test | Good | Complete | spell ones yes; the 35 minor systems not each captured | Low |
| Ambient world magic | Poor (little exists outside locations) | — | — | — | Missing | — | Medium |
| Audio | **Poor**: 0 own files | — | — | event layer Good | stand-ins | heard | High (owner: self-made only) |

## 3. Placeholders and defects found in this pass

| # | Finding | Evidence | Status |
|---|---|---|---|
| A1 | Three gilded block textures are not in the shared gilt ramp; `VisualStyleConformanceTest.gildedBlocksShareOneGold` fails on `dev` since fd46a020 (11-05, "vanilla+" donors, owner-approved sheet). Approved look and family rule disagree. | baseline `./gradlew test`: 3148 run, 1 failed | **Fixed** by a parallel session in fb916b89 ("gilded blocks draw in the shared gilt again"); suite green after |
| A2 | 0 audio files: every one of 103 events is a vanilla sound | `sounds/` empty | Known; owner wants self-made audio |
| A3 | No spell had ever been seen cast in a client | VR-0 §4.3; no harness | **Done**: `SpellShowcaseCapture`, all 44 seen (`SPELLCASTING_OVERHAUL.md`) |
| A4 | Patronus horse/fox/goat/bat models (D4) compiled only, never seen | VISUAL_PLAN §9 | follows from A3 |
| A5 | Style guide geometry table caps large beasts at 45 cubes; approved film rebuilds use 60–160 | `VISUAL_STYLE_GUIDE.md` §1 | doc out of date |
| A6 | Basilisk v2 uncommitted, verdict pending | working tree | owner |

Placeholder textures by name: three, all deliberate fallbacks drawn only when a real asset is absent —
`textures/entity/form/placeholder.png` (`FormModelRenderer`, `PatronusRenderer`), `spell_icon/placeholder.png` and
`wand_hud/spells/placeholder.png` (`WandHudSprites`). The `bestiary_placeholders.py` tool generates journal
silhouettes for undiscovered creatures by design. Whether any spell actually falls back to the placeholder icon is
checked in the spell pass.
