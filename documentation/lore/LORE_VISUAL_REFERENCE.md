# Lore visual reference

> **Status:** Reference · last changed 2026-12-16. Research record. Check the cited sources before treating a claim as canon.

Revision 2026-11-12. Creatures are researched in `documentation/lore/LORE_RESEARCH.md` (large fliers, how 40+
creatures fight) and `documentation/lore/LORE_COMPARISON.md`; the film is the reference for anything on screen
(owner, 2026-11-11), the books for the rest. This page adds the **44 castable spells**, which had no visual
reference until now.

Labels: **Canon (book)** = described in the novels, chapter given · **Film** = shown in the films ·
**Game** = from a licensed game, not book canon · **Interp.** = a reasonable visual interpretation where canon is
silent · **W&B** = an original Wizards & Beasts addition. Where I am not sure of a citation it says
*unverified*; nothing here should be quoted as canon without that label removed by a check.

## 1. What canon actually says about how spells look

The books describe very few spells visually. The reliable rules:

- Many duelling spells are a **jet of light**; the colour is named for a handful only: red for Stunners
  (GoF ch. 9, the jets at the World Cup; OotP ch. 35-36), scarlet for Expelliarmus (CoS ch. 11, duelling club;
  GoF ch. 34, against Voldemort's green), green for the Killing Curse (GoF ch. 1, ch. 32), silver for the
  Patronus (PoA ch. 12, ch. 21).
- Many charms have **no described light at all**: Alohomora, Accio, Diffindo, Engorgio, Reducio, Episkey,
  Reparo, Langlock, Obscuro, Imperio, Crucio. Their effect is the visual.
- Two jets can **meet in mid-air** (GoF ch. 18, Furnunculus vs Densaugeo; GoF ch. 34, Priori Incantatem's
  golden thread and cage). The mod's spell clash rests on this.
- The films add colour where the books are silent and are the owner's chosen reference for looks.

## 2. The 44 castable spells

| Spell | Canon / source | Mod today (castType, colour, vfx trail→impact) | Note |
|---|---|---|---|
| Stupefy | Canon: red jet (GoF 9, OotP 35) | projectile `#FF0000`, electric_arc→electric_arc | colour right |
| Expelliarmus | Canon: scarlet flash/jet (CoS 11, GoF 34) | projectile `#FF6600` orange, light_glow→arcane_mote | **colour off canon** (orange, should be scarlet) — owner decision, see SPELLCASTING_OVERHAUL |
| Avada Kedavra | Canon: blinding green flash, rushing sound (GoF 1, 32) | beam_lethal, DEATH `#3CFF6A`, laser | right |
| Crucio | Canon: no light described; pain (GoF 14) | beam_channel `#FF0044`, lightning shape | Interp. (crimson lightning) — readable, not canon |
| Imperio | Canon: no light (GoF 14) | targeted, Java | right to stay subtle |
| Protego | Canon: shield, not described visually (OotP 24; HBP); Film: translucent pale-blue barrier | self/Java, PROTECTION `#9CCBFF`, disc/dome | Film-consistent |
| Expecto Patronum | Canon: silver vapour or silver animal (PoA 12, 21) | cone/Java, silver-blue, corporeal ≥ 40 power | right; horse/fox/goat/bat models never seen |
| Lumos / Nox | Canon: light at wand tip / put out (CoS 15, PoA) | self, `#FFFF88` / `#222244` | right |
| Wingardium Leviosa | Canon: swish and flick, no light (PS 10) | beam_channel, beam **disabled** by default | right to draw nothing (pose carries it) |
| Accio | Canon: object flies to caster, no light (GoF 6, 20) | cone `#9A6BFF` arcane | W&B colour |
| Depulso | Canon: banishing charm, no light (named GoF 26 *unverified*) | cone `#0088FF` | W&B colour |
| Aguamenti | Canon: jet of water (HBP 26-27) | beam_channel `#33AAFF`, laser + vanilla splash | right |
| Incendio | Canon: lights a fire (GoF 4); Film: fire from the wand | cone `#FF4400`, fire_ember | right |
| Glacius | Game (Chamber of Secrets game; Hogwarts Legacy) | cone `#88DDFF`, ice_shard | Game, labelled |
| Frigora | W&B / game-derived *unverified* | self `#87FFFF`, ice_shard | — |
| Confringo | Canon: Blasting Curse, sidecar explodes (DH 4) | projectile `#FF5500`, fire_ember | Interp. fire burst |
| Bombarda | Film (PoA, Hermione) / Pottermore; not in the novels *unverified* | targeted `#FF8800`, arcane→fire_ember | Interp. |
| Expulso | Canon: blasts (DH 9) | projectile `#AD5A3A` muddy, fire_ember | **stand-in colour** |
| Diffindo | Canon: cuts, no light (GoF 20) | projectile `#D8DCE8` steel | Interp. (cold blade) |
| Engorgio / Reducio | Canon: grow/shrink, no light (GoF 14) | projectile `#4A8EAD` / `#45ADAA` | W&B |
| Flipendo | Game (PS/CoS games), knock-back jinx | projectile `#00CCFF` | Game, labelled |
| Furnunculus | Canon: a jet that can meet another (GoF 18), boils | projectile `#AD5C7F` | **stand-in colour** |
| Impedimenta | Canon: Impediment Jinx (GoF 31) — colour *unverified* | projectile `#AD4276` | **stand-in colour** |
| Petrificus Totalus | Canon: Full Body-Bind, no colour named (PS 16) | projectile `#AD735E` | **stand-in colour** |
| Tarantallegra | Canon: legs dance (CoS 11), no colour named | projectile `#AD5A48` | **stand-in colour** |
| Langlock | Canon: tongue to roof of mouth (HBP 19 *unverified*), no light | projectile `#AD3D37` | **stand-in colour** |
| Confundo | Canon: Confundus Charm (PoA, HBP), no light | projectile `#AD5E3F` | **stand-in colour** |
| Obscuro | Canon: blindfold (DH 15), no light | projectile `#AD6D54` | **stand-in colour** |
| Levicorpus / Liberacorpus | Canon: a flash, hoisted by the ankle (OotP 28; HBP 12 *unverified*) | targeted `#CC7FFF` / `#88CCFF` | right shape |
| Alohomora / Colloportus | Canon: unlocks / seals with a squelch (PS 9, OotP 35) | targeted, light / dark wisp | Interp. |
| Finite Incantatem | Canon (CoS 11, OotP 35) | targeted `#F1F23F` | W&B colour |
| Episkey | Canon: heals a broken nose (HBP 8), no light | self `#8FE3A0` HEALING | W&B colour |
| Reparo | Canon: mends (GoF 11 *unverified*) | self `#88FFCC` | W&B |
| Revelio | Film/Pottermore reveal charm | self `#FFFFAA` | W&B |
| Riddikulus | Canon: boggart turns funny, crack (PoA 7) | self `#FFCC66` | Interp. |
| Arresto Momentum | Canon (slowing, PoA 9; named on Pottermore) | self `#88AAFF` | Interp. |
| Capacious Extremis | Canon: Undetectable Extension Charm (DH) | self `#9A6BFF` | W&B |
| Claustra Reverto | W&B *unverified* | self `#BFDEFF` | — |
| Obscurus Surge / Grasp | Film (Fantastic Beasts): black roiling mass, ash, cracks | self / cone, Java, DARK | Film reference available |

### The "stand-in colour" group

Eight projectile charms carry colours of one muddy family (`#AD....`: Confundo, Expulso, Furnunculus,
Impedimenta, Langlock, Obscuro, Petrificus Totalus, Tarantallegra). They share saturation and value and differ
only in hue, which is the signature of the per-id stand-in hue `spell_sigils._stand_in` gives a spell with no
designed colour (`VISUAL_STYLE_GUIDE.md` §3). Canon names no colour for any of them, so a designed colour is an
interpretation either way; recorded here as the main colour finding, not changed without the owner.

### Designed colours (proposed and approved by the owner 2026-11-13, applied in the commit after af15d121)

| Spell | Now | Proposed | Why |
|---|---|---|---|
| Expelliarmus | `#FF6600` orange | `#E8262E` scarlet (`MagicColours.STUN`) | Canon: scarlet (CoS 11, GoF 34); the constant already names "stun / disarm" |
| Petrificus Totalus | `#AD735E` | `#8FA8D8` cold steel-blue | Interp.: the body turns rigid as stone, cold |
| Impedimenta | `#AD4276` | `#D9A441` honey amber | Interp.: movement as if through treacle |
| Tarantallegra | `#AD5A48` | `#FF5FC8` bright pink | Interp.: a playful jinx, the legs dance |
| Furnunculus | `#AD5C7F` | `#B5C42E` sickly yellow-green | Interp.: boils; near `MagicColours.POISON` but brighter to read in flight |
| Langlock | `#AD3D37` | `#E07A9A` tongue pink | Interp.: tongue glued to the roof of the mouth |
| Confundo | `#AD5E3F` | `#C49BFF` lilac | Interp.: a charm on the mind, lighter than `MAGIC` so it is not every charm |
| Obscuro | `#AD6D54` | `#5560D0` indigo | Interp.: a blindfold, darkness; not black, because the bolt is drawn additively and black would vanish |
| Expulso | `#AD5A3A` | `#FFA030` hot orange | Interp.: a blast; between Confringo `#FF5500` and Bombarda `#FF8800`, lighter so the three differ |

Stupefy stays pure red `#FF0000` (canon red, and the jet example). Seen in a test copy only
(`C:/tmp/wb-cv/vr2_colours_ba.png`). Applied to the spell JSON; the spell icons still carry the old tints (owner: "not yet" to regenerating them).

### Second round (2026-12-16)

Checked against the Harry Potter Wiki spell infoboxes (field "light", with their citations) and the books.

| Spell | Was | Now | Source |
|---|---|---|---|
| Rictusempra | `#AD5048` stand-in | `#DCE3EA` silver | **Canon** CoS 11: "A jet of silver light hit Malfoy in the stomach" |
| Rennervate | `#55A9AD` stand-in | `#E0322F` red | Wiki, citing HBP 26 (red light when Harry revives Dumbledore) |
| Lumos Maxima | `#56AD99` stand-in | `#FFF6D8` warm white | Wiki / film: white |
| Everte Statum | `#AD885C` stand-in | `#FF8A2A` orange | Film CoS, duelling club |
| Appare Vestigium | `#3EADA3` stand-in | `#E8C25A` gold | Film, Crimes of Grindelwald: a swirl of gold |
| Prior Incantato | `#4FA7AD` stand-in | `#F0C850` gold | Interp.: the golden echoes of GoF 34 |
| Vulnera Sanentur | `#40AD83` stand-in | `#8FE3A0` healing green | Canon: no light (HBP 24); the mod's healing colour |
| Homenum Revelio | `#59AD42` stand-in | `#E8ECF2` pale silver | Canon: no light (DH 9); Interp. |
| Sectumsempra | `#2E1A47` dark jet | `#C9CED8` thin pale stroke | Canon: "as though slashed by an invisible sword" (HBP 24); film: a small white flash |

Left alone: Furnunculus (owner's yellow-green; the wiki's "gold" is cited to GoF 18 but the text there names no
colour that I could confirm), Engorgio and Reducio (the wiki's colours come from the Wonderbook game only).

## 3. How this translates into Minecraft (rules taken into SPELLCASTING_OVERHAUL)

1. Named canon colours are kept exactly (red Stunner, scarlet Disarming, green Killing Curse, silver Patronus).
2. A spell canon gives no light gets its **effect** as the visual (the dancing legs, the bound body, the sealed
   door) and at most a short, thin jet; it does not get a loud colour of its own.
3. A spell from a game is labelled Game in data and docs and follows that game's colour only as a reference.
4. Blasting spells (Confringo, Expulso, Bombarda) share a fire-and-debris impact; how big it is follows power.

## Sources

- J.K. Rowling, *Harry Potter* novels (Bloomsbury), chapters as cited above.
- *Fantastic Beasts* and *Harry Potter* films (Warner Bros.) for film looks; no frames or assets used.
- Wizarding World / Pottermore spell entries for names not in the novels (marked).
- Licensed games for Glacius and Flipendo (marked Game).
