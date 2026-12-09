# Visual plan

> **Status:** Reference · last changed 2026-11-11. Describes the system as designed; where it disagrees with the code, the code wins.

Revision 2026-11-11. Replaces `archive/REDESIGN_PLAN.md` and `archive/IMPROVEMENT_BACKLOG.md`, which the owner
scrapped on 2026-11-11 with the instruction to analyse from scratch and start with visuals: better models,
textures and animations. Behaviour work is parked; what was open there is listed at the end so it is not lost.

## How the analysis was made

Every creature (106) was spawned in a real client and photographed front and side beside a villager for scale.
Grids: `C:/tmp/wb-cv/visual/front_1.png` to `front_3.png`; raw shots in
`C:/tmp/wb-lw-alpha/cv_combat/screenshots/all1/`. This is the game's own rendering, not texture sheets.
Not looked at this way yet: items, blocks, GUI, spell effects, wearables, structures (`ASSET_AUDIT.md` graded
items and blocks B+ from sheets). Creatures come first because they are where the gap is largest.

## What the creatures look like today

**Built to the approved standard (3):** Demiguise, Phoenix, and Basilisk v2 (uncommitted, verdict pending). They
have layered geometry (separate locks or feathers of uneven length), a shaped head, colour that ramps from root
to tip, and a silhouette that is not a set of boxes.

**Everything else (about 100)** is box primitives. Three recurring faults:

1. **Box anatomy.** Heads are one or two cubes; bodies are single slabs with square cross-sections; legs are
   straight posts. Horses, big cats, dragons and humanoids all read as the same kit of parts.
2. **Paint instead of form.** Fur, feathers and scales are a flat fill with ruled stripes or random speckle
   (all ten dragons, hippogriff, nundu, graphorn). Nothing breaks the outline.
3. **Wrong or missing identity.** The centaur is an unclothed player torso on a box horse; the manticore has a
   flat human face on a box; the quintaped has four legs; the horned serpent shows as a head; the sea serpent is
   a lump; the gnome, flobberworm, plimpy, puffskein and pygmy puff are single shapes.

| Tier | Meaning | Who |
|---|---|---|
| A | approved standard | demiguise, phoenix, (basilisk v2) |
| B | readable silhouette, box build | acromantula, griffin, troll, giant, thestral, niffler, bowtruckle, occamy, zouwu, erumpent, reem, swooping evil, thunderbird |
| C | recognisable only with the name | hippogriff, unicorn, centaur, the three winged horses, all ten dragons, chimaera, manticore, sphinx, nundu, wampus cat, kneazle, crup, jarvey, nogtail, graphorn, kelpie, werewolf, snallygaster, fwooper, diricawl, augurey, hippocampus, qilin, matagot, hodag, knarl, murtlap, fire crab, skrewt, malaclaw, salamander, ashwinder, cornish pixie, doxy, fairy, glumbumble, golden snidget, streeler, toad |
| D | placeholder shape | flobberworm (done), gnome, plimpy, puffskein, pygmy puff, porlock, lethifold, horklump (done), chizpurfle, clabbert, jobberknoll, billywig, lobalug, ramora, quintaped, imp, sea serpent, shrake, horned serpent, runespoor, maledictus, red cap, leprechaun, erkling, grindylow, kappa, merperson, pukwudgie, ghoul |
| not seen | hidden from the camera by their own camouflage | boggart, dugbog, hidebehind, moke, mooncalf, pogrebin, rougarou, tebo, yeti |

A correction to my own earlier note: beside a villager the nundu and graphorn are large. They only looked small
next to an iron golem from a far camera. The "sizes look wrong" item is withdrawn for those two.

## Order of work

One creature at a time, each a full rebuild: model, texture (all coats), every clip its code asks for, seen in
game beside the old one. Order is by what a player meets and remembers:

1. **Hippogriff** (spawns by default, rideable, the best-known beast; tier C). **Rebuilt 2026-11-11, approved by the owner
   ("i like the style, apply that movie-based style to the other ones"), committed 791ad450.** Same skeleton and all 16 clips; 131 cubes (was about 35): tiered eagle head
   with a brow shelf and hooked beak, hackles, breast and shoulder feathers, a mantle, wings of separate
   feathers, trousers and toes, rounded barrel, haunches, a four-lock tail; five coats repainted root to tip.
   Seen in game: front, side, back, in the air, walk, attack, graze (`C:/tmp/wb-cv/visual/hippo/`). Not seen:
   the four other coats, bow, rear, flight clips in motion, a rider on it. No eyelids yet.
2. **Unicorn: rebuilt 2026-11-11**, committed. 57 cubes (was 22): rounded trunk, breathing chest, tiered head on
   an arched neck, mane/forelock/tail as locks (`tools/plumage.py`), three-step horn, gold hooves; new `run`
   clip. Seen in game: front, side, back, night (horn glows), gallop, head toss. It renders light grey in
   daylight, as any white entity does.
   **Thestral: rebuilt 2026-11-11**, committed. 94 cubes: ribs, shoulder blades, vertebrae, hip points and joint
   knobs as geometry; a dragonish skull with a hooked muzzle; strands for mane and tail. Seen in game: front,
   side, back, air, night (eyes glow), walk. Known limit: the folded wing lies over the flank and hides the ribs.
3. **Centaur: rebuilt 2026-11-11**, committed. 68 cubes: dark bay horse in the round; a warrior's torso, face,
   beard and hair in locks; baldric, quiver, bracers, a recurve bow; new `run` and `stretch` clips; idle profile
   no longer grazes. Seen in game: front, side, back, bow drawn, gallop, rear.
4. **Dragons: first pass 2026-11-11**, committed, all ten through the shared generator: back ridge, plated
   belly/throat/tail, claws, fangs, nasal ridge; graded hide with quiet scales in place of speckle. Seen in
   game front and side for all ten. **Still owed per breed:** a tiered head, wing fingers as geometry, and a
   neck that is not three boxes. The owner called the Centaur only "ok": its face and hair cap are the weak part.
   **Second pass, same day, after the owner said "I want them to look like in the movies":** the Horntail built
   to Goblet of Fire (dark hide, double row of bone spikes, cheek/brow/chin spikes, spike-cluster tail, scalloped
   leather wings); all ten got a wedge head, neck ridges and wing finger struts. Film breeds still owed their own
   pass: Norwegian Ridgeback (Norbert), and the
   three other First Task dragons seen briefly (Swedish Short-Snout, Chinese Fireball, Common Welsh Green). The
   Opaleye, Hebridean Black, Longhorn and Vipertooth never appear on screen: there is no film look to copy, so
   they follow the books and the owner's reference sheet.
   **Horntail filled** after the owner said "too much empty space": studs on shoulders, flanks, haunches, thighs
   and neck, scales in scalloped rows over the whole hide. **Ironbelly built to Deathly Hallows**: pale, ribs,
   shoulder blades and hip points through the hide, scars, ragged wings, crown horns, milky eyes. Both seen in
   offline renders only since these passes. Rule from the owner: no large bare surface on a film-look creature.
   **Welsh Green, Fireball, Short-Snout, Ridgeback**: film colours and full scales, committed; offline renders
   only. Their heads, necks and wings are still the shared build; only Horntail and Ironbelly have breed-specific
   film geometry. Opaleye, Hebridean Black, Longhorn, Vipertooth: untouched since the first pass (no film).
   **All dragon work since the first in-game capture needs one in-game look.**
5. Acromantula, Niffler, Bowtruckle (tier B, default spawns: refinement, not rebuild). **Done 11-12** (6e9b760b): Niffler
   film look (velvet tiers, flat bill, eyes as geometry, clawed hands), Acromantula (egg abdomen, hair as geometry,
   eight eyes), Bowtruckle (leaf blades, eyes, longer claws; true size kept). Seen in game front/side/back
   (`tierb_before_after.png`); offline only: clips.
6. Tier D, by family, so one technique (a blob, a bird, a fish) is solved once and reused.
   **Started 2026-11-12:** Puffskein and Pygmy Puff (fur as tufts all round, larger eyes; one generator builds
   both) and the Gnome (lumps, brow, nose, belly as geometry). Committed; offline renders only, not yet seen in
   game. All ten dragons were seen in game whole-body on 11-12 and needed no fix. Plimpy (a fish: eyes, lips,
   fins, fan tail) and Red Cap (brow, nose, beard locks, belt, nailed club) committed 11-12, offline only.
   Leprechaun, Imp, Pukwudgie, Porlock, Erkling committed 11-12 (faces, hair locks, kit as geometry).
   **All ten of this batch seen in game 11-12**, before and after (`C:/tmp/wb-cv/visual/tierd_before_after.png`);
   one fault found and fixed (the Porlock's nose covered its eyes; the fix is seen offline only).
   **Bows (owner, 11-12):** centaur and pukwudgie hold the real Minecraft bow (`BeastHeldItemLayer`, bone
   `held_item`); modelled bows removed. Seen in game at rest and drawn. The bow does not show its pulled
   frames: GeckoLib's layer resolves the item with no owner, so it is always the undrawn bow.
   **Water folk (11-12):** merperson (hair ropes, real trident via new ability `held_item`), grindylow (long
   fingers), kappa (shell plates). Seen in game.
   **Quintaped, Flobberworm, Horklump (11-12):** committed 164ff10e, f4d7b079, aea5b719; seen in game front,
   side, back (`C:/tmp/wb-cv/visual/tierd2_before_after.png`). The quintaped had five legs all along but read as
   a box spider with a leg across its face: now a low shaggy body with a hair skirt, five hairy club-footed legs
   (front pair wide), a near-human toothed face [design]. Not seen in game: attack, flinch, groan clips (the
   showcase action strip only drives activity loops). Grounding fix: `bodies.ground(rig, as_drawn=True)`.
   **Tier D finished 11-12 (second half):** lethifold bc87c34b, clabbert 89c11057, chizpurfle df26de43,
   jobberknoll 8ecd7284, billywig 8db5e879, lobalug 2de35185, ramora, shrake, maledictus, ghoul (last four in the
   commits after 2de35185). All seen in game front/side/back/night (`C:/tmp/wb-cv/visual/tierd3..5_before_after.png`).
   Corrections against the book made on the way: the Billywig's sting is at the bottom of its body, the Ramora's
   disc sits on top of its head (remora), the Lethifold is cloth not boards. Ghoul moved onto `rigkit` (was the
   last bespoke generator in tier D). Not seen in game: one-shot clips (attack, strike, groan, call, flinch).
   **No tier D creature is left.** Next by the order of work: tier C (horses, big cats, dragons owed per-breed
   heads/necks/wings), then tier B refinement, then the creatures hidden by their own camouflage.
   **Serpents (11-12):** sea serpent, horned serpent, runespoor: belly plates, back ridges, scale rows via
   shared helpers in `tools/plumage.py` (`body_scutes`, `scale_rows`, `plate_rows`). Seen in game.

7. **Tier C started 11-12:** winged horses (Abraxan, Aethonan, Granian) rebuilt on the Unicorn's approved horse via
   the shared `tools/winged_horse.py` (feathered wings on `wing_pair`'s bones, so the flight framework's clips still
   drive them); big cats (Nundu, Wampus cat, Kneazle, Matagot, Manticore, Sphinx) on the new shared `tools/feline.py`
   (cat in the round, `face="human"` for Manticore/Sphinx, `head_k` for small cats). All nine seen in game
   (`C:/tmp/wb-cv/visual/tierc1_before_after.png`). Not seen in game: flight in motion, one-shot clips.
   Chimaera, Hippocampus, Qilin rebuilt on the horse body (seen in game, `tierc2_before_after.png`).
   Fwooper, Diricawl, Golden Snidget on the shared `tools/birds.py` (seen in game, `birds_before_after.png`).
   **One run, 11-12 evening:** Crup, Jarvey, Nogtail, Knarl, Murtlap, Hodag, Graphorn on `feline.py` (new options:
   snout, ear style, trunk length, leg length, hump); Fire Crab rebuilt as the tortoise canon describes (it was a
   crab); Doxy given its second pair of legs, hair and wing cases; Kelpie and its guise moved onto the horse body.
   All seen in game (`tierc3_before_after.png`, `kelpie_before_after.png`; the Kelpie's true form offline only).
   **Reviewed and kept as they are:** Salamander, Ashwinder, Toad, Glumbumble, Fairy, Mackled Malaclaw, Skrewt,
   Snallygaster (they read as themselves). **Left on purpose:** Werewolf (its rig is the transformed player's form,
   bound by `PlayerFormRig` and form tests), Augurey, Streeler and Cornish Pixie (bespoke entities with their own
   renderers, rebuilt in September), dragons (all ten seen in game 11-12, no fix needed; per-breed film geometry
   beyond Horntail and Ironbelly not done).

8. **Dragons, per breed (11-12, owner request):** Welsh Green (double back plates, brow spikes), Fireball (whisker
   barbels, gold fringe down the neck), Short-Snout (silver back bands), Ridgeback (shoulder and haunch quills),
   Opaleye (jaw fans), Hebridean Black (studs for its rough scales), Longhorn and Vipertooth (brow spikes, the
   Vipertooth's long fangs); all eight in the full scaled hide. Seen in game (`dragons_breeds_ingame.png`).
9. **Items, blocks, armour (11-12):** surveyed in game with the item, form and equipment showcases. Fixed: a dropped
   wand of a bowed wood sank through the floor (VR-0 D13, ground pose); the horse, fox, goat and bat Patronus drew as
   a stag (D4; seen in game 11-12 via the entity showcase's `form=` hold, 494d9560); the hawk Animagus repainted as a hawk (seen).
   Found fine: robes, capes and scarves already have house variants (D11 closed); ridden brooms already differ in
   shaft and bristle geometry; stripped log tops are vanilla's own recoloured; Honeydukes walls are plaster by
   design. Open for the owner: the 8 unused potion sprites (wire or delete), held-broom 3D models that share one
   shape.

Reference for iconic creatures is the film look, as chosen for Demiguise, Phoenix and Basilisk.

## The standard a rebuild must meet

From the two approved rebuilds and the two rejected ones (`tasks/lessons.md`):

- Primary form first: a head built in tiers to its real shape, a body with a rounded cross-section, legs with
  joints. No ornament until the rest pose reads.
- Surface in geometry: separate feather or hair cubes of uneven length, some angled off the body.
- Colour ramps root to tip; markings the animal really has. No ruled stripes, no speckle noise.
- Every clip the entity's code triggers exists, plus the life pass bones (head, lids, ears where it has them).
- Shown in game, old beside new, before it is called done.

## Parked behaviour work (was in the old backlog)

Merfolk spear; fire crab rear flame; centaur warning shot; erkling lure; combat profiles for fliers and bespoke
creatures; a fight watched against a real player; `FlightFrameworkTests` still built at ground level (the likely
cause of the GameTest flake); reachability (78 species have no spawn route) and voices (90 silent) both wait on
owner decisions recorded in `documentation/design/creatures/BEAST_RENAISSANCE.md` §8.
