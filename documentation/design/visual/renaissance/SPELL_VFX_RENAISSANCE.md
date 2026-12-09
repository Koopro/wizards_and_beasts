# Spell VFX renaissance

> **Status:** Reference · last changed 2026-11-15. Describes the system as designed; where it disagrees with the code, the code wins.

Revision 2026-11-15. Branch `feat/spell-vfx` (worktree `C:/tmp/wb-vfx`): ddeff63e, 2fd21105, b47ae48b, 16e7d720.
Owner: four category examples approved ("Jup"), then "go with the rest and make it film accurate".
Catalog with before/after for every spell: an online page outside the repo (not kept here).
Film/canon references per spell: `LORE_VISUAL_REFERENCE.md` §2.

## 1. How it works

```
server: something happened ──► SpellCueS2CPayload (spell id, stage, pos, normal, scale, colour, entity)
                                  one small packet per event, 48-block reach (lines: + their length)
client: SpellVfxDirector ──► VfxKit pieces ──► VfxQuads (world quads) / VfxEmitters (timed) / particles
                                                    everything spends from VfxBudget
```

| Stage | Sent from | Spells |
|---|---|---|
| `HIT_ENTITY` / `HIT_BLOCK` | `SpellProjectileEntity` (incl. explosive block hits), `AvadaBlast` handler | all 15 bolts, Killing Curse |
| `LINE` (pos = wand, normal = offset to end) | `SpellParticles.spawnBeam` (cone + targeted handlers, Obscurus Grasp) | Accio … Bombarda |
| `CHANNEL` | Crucio (every 10 hold ticks), Aguamenti, Leviosa, Lumos (player tick, once a second) | held spells |
| `RAISE` / `BREAK` | `ProtegoFeedback.raise` / `breach` | Protego |
| release (no packet) | `SpellCastAnimationS2C` → `SpellVfxClient.releaseFlash` → `SpellVfxDirector.release` | every non-beam cast |

Components (`client/vfx`):
- `VfxQuads`: flat textured quads (shockwave, thin ring, glow disc, scorch, rune circle, corruption, frost, slash,
  crack); GLOW = full-bright lifted 30% to white, LIT = world light. Own render type `VfxRenderTypes` (TEXT pipeline,
  no depth write, no cull). Cap 24/64/128 by quality × vanilla Particles share (1 / ½ / ¼).
- `VfxEmitters`: timed client emitters (residue, spirals, wand smoke, tip glow); cap 8/24/48.
- `VfxKit`: shockwave, thinRing, mark, runeCircle, glowDisc, residue, spiral, wandSmoke, darkRise, scatter, line,
  pull, gust, converge, orbit, sink, rise, mist, pulses, closing, slowRing, tipGlow, atTip.
- `VfxMoteParticle` (`vfx_mote`): keeps the spawner's velocity, four-frame twinkle animated by age, full-bright.
- Textures: local `tools/vfx_textures.py` (tools repo fa75bc1, 8e0321b).

## 2. Every spell

| Spell | Kind | Source | Look |
|---|---|---|---|
| Confringo | offence | canon blast | shockwave on struck face + ground, second ring, scorch 13 s, embers + ash |
| Expulso | offence | canon blast | Confringo look + a wider shockwave; vanilla explosion kept |
| Bombarda | offence | film PoA | ember line, blast, 4.6-block ground shockwave, scorch |
| Stupefy | offence | canon/film red jet | red disc facing the caster, ring, sparks |
| Expelliarmus | offence | canon scarlet | scarlet disc, ring, light sparks, motes thrown on |
| Flipendo | offence | game | disc, ring, motes blown with the blow |
| Diffindo | offence | canon, no light | cold slash crescent; cut mark on a struck block |
| Incendio | offence | film | ember line + embers driven forward, scorch + residue at the end |
| Glacius | offence | game | ice line, frost blooms at three points along the ground, ice burst |
| Depulso | offence | canon, no light | two air discs along the cast, gust of motes |
| Furnunculus | offence | canon GoF 18 | blisters bursting on the body for 16 ticks, sickly mist |
| Impedimenta | offence | canon | slow amber ring (34 ticks), motes sinking |
| Petrificus Totalus | offence | film PS | bands closing at three heights, motes drawn in |
| Tarantallegra | offence | film CoS | six pink rings bouncing at the feet, motes rising |
| Langlock | offence | canon | puff + closing ring at the mouth |
| Confundo | offence | canon | lilac motes orbiting the head, 2 s |
| Obscuro | offence | canon DH 15 | indigo smoke circling the eyes |
| Engorgio / Reducio | offence | canon | three rings swelling / closing |
| Protego | defence | film | rune circle at the footprint on raise; breach: rings out, runes stutter and turn back |
| Expecto Patronum | defence | film PoA lake | silver wave 12 blocks, second ring, silver mist at the wand |
| Episkey | defence | canon, no light | green disc + ring, triple helix of motes up the body |
| Riddikulus | defence | film PoA | confetti of five colours from the wand, gold ring |
| Accio | utility | film GoF | no line; motes stream back to the wand, ring closing at the far end |
| Wingardium Leviosa | utility | canon, no light | motes rising off the lifted thing, faint disc below |
| Aguamenti | utility | canon/film HBP | splash ring, wet mark, droplets thrown up |
| Lumos / Nox | utility | canon | tip flare + lit tip held by cue / light drawn into the tip |
| Reparo | utility | film HBP | motes converging ahead of the wand, rings closing |
| Revelio | utility | W&B | pale wave sweeping 28 blocks over the ground |
| Frigora | utility | W&B | frost bloom, cold shockwave, ice rising |
| Arresto Momentum | utility | film PoA | three slow rings at the feet, motes hanging |
| Capacious Extremis | utility | canon DH | violet rings closing into the wand |
| Claustra Reverto | utility | W&B | small rune circle + ring |
| Alohomora / Colloportus | utility | film / canon | gold glint at the lock / dark ring closing on the door face |
| Finite Incantatem | utility | film CoS | light line, two pulses at the target |
| Levicorpus / Liberacorpus | utility | canon | ring at the feet, motes up / ring, motes down |
| Crucio | dark | interp. | purple-black smoke at the victim and off the wand, creep spreading while held |
| Avada Kedavra | dark | canon/film | green disc + ring + motes; no mark |
| Imperio | dark | film, near-invisible | a faint pale wisp off the wand |
| Obscurus Surge | dark | film FB | black smoke, cracked ground over an ember glow, ash falling |
| Obscurus Grasp | dark | film FB | black smoke along the cast, cracked ground at the end |

2026-11-17 (owner: "white core for the beams", 2bd9e3f7): bolt jets and the Killing Curse are white-hot at the core with the spell colour in the shells; shells now drawn before the core (unsorted translucent type). Crucio was already white-cored; Aguamenti stays water-blue.

Not touched: spell HUD and wheel (frozen), Patronus animal, clash, Protego disc.

## 3. Performance and multiplayer

- Single-particle `sendParticles` loops removed everywhere (`ParticlePacketLoopTest` guards it): lines, rings and
  shells are one `SpellVfxShapeS2CPayload` or one cue. Before: 65-300 packets per cone cast per observer, Patronus
  aura 160/s, Protego planting ring 64/s, dome ambient 16/s per dome.
- Leviosa sparks every 4 ticks (was every tick, each re-arming every onlooker's camera shake); held channels no
  longer shake. Impact bursts clamp to 48 (was 256). Apparition motes/ring per tick, not per frame.
- Client: `vfxQuality` LOW/MEDIUM/HIGH (default MEDIUM = designed look), distance LOD (full ≤16, quarter at 32),
  per-tick particle ceiling, quad/emitter caps, vanilla Particles option thins quads too.
- `BeamGeometry` no longer allocates per segment.

## 4. Validation

- `SpellShowcaseCapture` on a frozen build, hidden desktop, 1280×720, daylight, all 44 spells + `fx:breach` +
  `fx:obscurus`: after `C:/tmp/wb-lw-alpha/vfx_after/screenshots/spell_showcase/`, before (same build,
  `WB_VFX_LEGACY=1`) `C:/tmp/wb-lw-alpha/vfx_before/...`. LOW + Particles MINIMAL: `C:/tmp/wb-lw-alpha/vfx_low/`.
- Payload codecs round-trip (`SpellVfxPayloadCodecTest`); dedicated server boots clean on the build.
- Two-client duel on a dedicated server (2026-11-17, `C:/tmp/wb-lw-alpha/vfx_duel_{srv,a,b}`): Stupefy vs
  Expelliarmus lock seen from both clients, white cores, no server errors.
- 3188 unit tests green.

## 5. Open

- Ribbon trails behind bolts not built (the jets already carry length); screen-space distortion and moving lights
  need a post chain / Mixin and were not attempted.
- Showcase dummy cannot die, so the Killing Curse's kill flash is only seen through the code path, not a shot.
