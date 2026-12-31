# Audio kit (systems audit A2, 2026-11-25)

> **Status:** Reference · last changed 2026-11-25. Describes the system as designed; where it disagrees with the code, the code wins.

38 sound events made from numbers by `tools/sound_kit.py` (local tool, on `sound_synth.py`'s building blocks):
48 kHz mono Ogg Vorbis, 1-3 s, three variants each, peak about -6 dBFS (mean -16 to -33 dB, under the mod's
earlier own sounds and under vanilla ambience). Licence-free by construction: nothing is sampled. These are
synthesised placeholders that aim at a film sound; each row names the sound they aim at, so a later recorded or
designed sound can replace a file without touching an id.

Fifteen events existed and borrowed vanilla sounds; they now play the kit. Twenty-three are new and wired where
named.

| Event id | File (`sounds/…_1..3.ogg`) | Plays when | Film / book reference |
|---|---|---|---|
| spell_cast_combat | spell/cast_combat | any COMBAT spell without its own sound (`Spell.resolveCastSoundForPlayback`) | duelling jets in OotP/DH: a sharp tear of air and a hiss of light |
| spell_cast_defense | spell/cast_defense | any DEFENSE spell without its own sound | Protego in HBP/DH: a soft whoomph of displaced air, a glassy shimmer |
| spell_impact_avada | spell/impact_avada | Killing Curse lands (existing event) | DH pt 2: a rushing roar like a gale through a tunnel, then a dead stop |
| spell_impact_expelliarmus | spell/impact_expelliarmus | Disarming Charm lands (existing) | CoS Duelling Club: a whip-crack, the wand cartwheeling away |
| wand_equip | wand/draw | wand drawn (existing) | a wand slid from a sleeve or holster, a faint tip glint |
| wand_swing | wand/swish | wand swung (existing) | PS Charms: the "swish and flick" |
| wand_unequip | wand/sheathe | wand put away (existing) | a soft slide and a tap of wood |
| apparition_windup | apparition/windup | before Apparating (existing) | HBP ch.4: "forced through a very tight rubber tube" |
| apparition_crack_muffled | apparition/crack_muffled | a crack heard through walls (existing) | the Apparition pop, top end cut away |
| apparition_splinch | apparition/splinch | splinching (existing) | DH ch.14, Ron splinched: the crack, a wet tear, a gasp |
| brew_bubble | brew/bubble | cauldron in its BREWING phase, about once per clip (client) | PS/HBP potions dungeon: cauldrons blubbing over low flames |
| brew_bottle | brew/bottle | a brew bottled (good or ruined) | HBP Slughorn's class: ladle into phial, glass on glass, cork |
| brew_boil_over | brew/boil_over | a recipe's BOIL_OVER failure (`BrewMishap`) | PS ch.8: Neville's cauldron melts, the potion hisses across the floor |
| vault_coin | gringotts/coin | every Gringotts charge or credit (`GringottsBilling.settle`) | PS vault 687, DH Lestrange vault: Galleons spilling and chinking |
| owl_post_arrive | owl/post_arrive | a parcel sent and a parcel delivered (`OwlPostService`) | PS breakfast post, Hedwig: wingbeats coming in, a soft hoot |
| sorting_hat_speech | house/sorting_hat | the Hat considers (Sorting offer) | PS Great Hall: the Hat's slow, rasping, rumbling murmur (a bed, no words) |
| howler_shout | howler/shout | an opened Howler shouts (`HowlerItem`) | CoS ch.6: "a hundred times louder than usual", the letter flapping |
| house_cup_feast | house/cup_feast | the House Cup is won (`HouseCup`) | PS ending: banners turn, a brass call, the Hall erupts |
| horcrux_shatter | artefact/horcrux_shatter | a Horcrux destroyed (existing) | DH pt 1, the locket: an inhuman scream, then the shell cracks |
| deluminator_absorb | artefact/deluminator_absorb | lights taken (existing) | PS opening, Privet Drive: the click, each lamp's light snatched in |
| deluminator_restore | artefact/deluminator_restore | lights given back (existing) | same, reversed |
| entity.niffler.ambient | creature/niffler_ambient | Niffler idle (existing) | Fantastic Beasts: busy snuffling and chitter |
| entity.niffler.hurt | creature/niffler_hurt | Niffler hurt (existing) | Newt upending it for its loot: a squeal |
| entity.baby_niffler.ambient | creature/niffler_baby | baby Niffler idle (existing) | Crimes of Grindelwald: tiny higher chirrups |
| entity.owl.ambient / .hurt | creature/owl_* | owl creature (`creatures/owl.json` behaviour.sounds) | Hedwig/Errol: breathy "hoo-hoo"; Hedwig's screech |
| entity.hippogriff.ambient / .hurt | creature/hippogriff_* | hippogriff | PoA, Buckbeak: an eagle's cry over a horse's snort; the rearing shriek |
| entity.gnome.ambient / .hurt | creature/gnome_* | garden gnome | CoS ch.3, de-gnoming the Burrow: gibbering squeaks; the flung gnome's yelp |
| entity.kappa.ambient / .hurt | creature/kappa_* | kappa | Fantastic Beasts (book): a wet, throaty croak; the spilled head-water shriek |
| entity.zouwu.ambient / .hurt | creature/zouwu_* | zouwu | Crimes of Grindelwald: a huge cat's rumbling purr-growl; the circus-escape roar |
| entity.qilin.ambient / .hurt | creature/qilin_* | qilin | Secrets of Dumbledore: the newborn's soft bleat and scale shimmer; its frightened cry |
| entity.ghost.ambient / .hurt | creature/ghost_* | ghost | Hogwarts ghosts in the Great Hall: a hollow airy moan; a startled falling sigh |

Not in the kit, already self-made before it: Floo (ignite, whoosh, travel, arrival, land, sputter), Apparition
crack (wizard, elf), Dementor, Phoenix, Protego family, spell cast charm/dark/generic, fizzle, clash, Patronus,
Diagon archway, ambient beds. Still vanilla (49 events): brooms, butterbeer, Sneakoscope, blood pact, werewolf,
Bowtruckle, Kelpie, merpeople, pixie, griffin, augurey, skrewt, mirror, resurrection stone, floo_sealed.

Regenerate: `python tools/sound_kit.py --out <worktree>/src/main/resources/assets/wizards_and_beasts/sounds`.

## Brooms (post-canon L1, 2026-11-25, `feat/audio-brooms`)

All fourteen broom events came off vanilla (ender dragon wings, elytra, firecharge, fireworks, explosions, wood,
honeycomb). Same kit rules: 3 variants, peak about -6 dBFS; each event keeps the volume its vanilla entry had.
Wind is re-fired every 5 ticks by `BroomFlightFx` as an overlapping one-shot pitched 0.7-1.2 by speed, so each wind
clip is one soft gust that blends with its neighbours.

| Event id | File (`sounds/broom/…_1..3.ogg`) | Plays when | Film / book reference |
|---|---|---|---|
| broom_wind_slow / _mid / _fast | broom/wind_* | flying, per broom's idleLoopSound | PS ch.9 first flying lesson, Quidditch: air tearing past the ears, brighter with speed |
| broom_boost_school / _standard / _racing / _firebolt / _heavy | broom/boost_* | boost fires, per broom's boostSound | PoA ch.13, the Firebolt "streaked": a leap forward, rising rush; the racers add a snap |
| broom_crash_minor / broom_crash / broom_crash_severe | broom/crash* | `BroomImpacts` by impact size | PS ch.9 Neville's fall; PoA ch.9 the Nimbus in the Whomping Willow: thud, crack, twigs scattering |
| broom_mount | broom/mount | mounting | PS ch.9 Madam Hooch, "kick off from the ground, hard": robes, a creak, the lift |
| broom_dismount | broom/dismount | dismounting | feet down, handle lowered |
| broom_polish_apply | broom/polish_apply | Broom Polish used | PoA ch.1 Broomstick Servicing Kit, Fleetwood's High-Finish Handle Polish: three strokes of cloth, a glint |

## The wandmaker's bench (2026-11-26, bench remake P6)

Ten more events from `tools/sound_kit.py` (`bench/*`), same format. Beat sounds play only for the player at the
bench (client); outcomes play for everyone near it (server).

| Event id | File (`sounds/…_1..3.ogg`) | Plays when | Film / book reference |
|---|---|---|---|
| bench_knock | bench/knock | each beat of turning and sealing; an act begins or ends | the treadle of the lathe (Gregorovitch's workshop, DH ch.14) |
| bench_cut | bench/cut | each press while turning | a chisel biting the spinning blank; "wood shavings" (DH ch.14) |
| bench_bore | bench/bore | while the brace is held | a brace cranked into hard wood |
| bench_pulse | bench/pulse | each pulse while marrying (pitch follows the core's tempo) | the core's temperament (Ollivander's core notes) |
| bench_take | bench/take | a press that catches a pulse; a marrying done | a core settling into its channel |
| bench_brush | bench/brush | each press while sealing | a varnish brush along the wand |
| bench_crack | bench/crack | the blank cracks | wood splitting along its grain |
| bench_core_lost | bench/core_lost | the core does not take | a hiss, the magic going out |
| bench_sparks | bench/sparks | a clean wand's first sparks | PS ch.5: "a stream of red and gold sparks ... like a firework" |
| bench_fizzle | bench/fizzle | a flawed wand's first sparks | a thin sputter and a puff of smoke |

## Spell voices (2026-12-16)

Fourteen events from `tools/spell_sfx.py` (local tool, own building blocks, same rules: numbers only, 48 kHz mono,
three variants, peak about -6 dBFS). They replace the vanilla events 46 spell JSONs named (Stupefy played the
Wither's shot, ten spells the Blaze's). Rule taken from the film sound editors of the first films: nothing electronic
or futuristic, an element spell sounds like its element. A spell names its cast voice in `sound.id` and its hit voice
in `vfx.impactSound`; `SpellVoiceDataTest` checks every id against this file and keeps castable spells off vanilla
(Aguamenti's bucket splash is the one allowed exception until a water voice exists).

| Event id | File (`sounds/spell/…_1..3.ogg`) | Spells | Reference |
|---|---|---|---|
| spell_cast_jet | cast_jet | Stupefy, Impedimenta, Petrificus, Everte Statum, Flipendo, Depulso, Obscuro, Confundo, Langlock | duelling jets: a tear of air, a snap, sparks |
| spell_cast_disarm | cast_disarm | Expelliarmus | CoS 11, the duelling club: a whip-crack ahead of the jet |
| spell_cast_blast | cast_blast | Confringo, Expulso, Bombarda, Incendio, Fiendfyre | a fiery whump leaving the wand |
| spell_cast_cut | cast_cut | Diffindo, Sectumsempra | a thin blade through air, a cold ring |
| spell_cast_jinx | cast_jinx | Tarantallegra, Rictusempra, Furnunculus, Levicorpus, Liberacorpus, Engorgio, Reducio | a light whoosh, a wobbling note |
| spell_cast_chime | cast_chime | Alohomora, Colloportus, Reparo, Finite, Accio, Revelio, Episkey, Rennervate … | a wand tap and a small glass bell |
| spell_cast_frost | cast_frost | Glacius, Frigora | frost cracking, glassy tinkle |
| spell_cast_lumos | cast_lumos | Lumos, Lumos Maxima, Nox (low) | a soft bloom, no bang |
| spell_whip_crack | whip_crack | Riddikulus | PoA 7: "a noise like a whip-crack" |
| spell_impact_jet / _blast / _cut | impact_* | hits, by the spell's `vfx.impactSound` (bodies and blocks; blocks at 0.7) | a thump and sparks / boom and debris / a slice |
| spell_hit_confirm | hit_confirm | sent to the caster alone when their bolt, cone or targeted spell strikes a living thing (`SpellHitAudio`) | a soft tock and a small chime, like a bow's ding |
| spell_flyby | flyby | client only: a bolt whose path this tick passes within 2.5 blocks of you (not yours) (`SpellFlybySound`) | a passing whizz |

Java spells moved off vanilla in the same pass: Avada Kedavra and Imperio cast with `spell_cast_dark`, Protego with
`spell_cast_defense`, Fiendfyre with `spell_cast_blast` (its loosing uses `spell_impact_blast`). Still vanilla: the
Obscurus pair and the Fiendfyre roar and burn loop.

## Tent (2026-12-30)

Six events, `tent.pitch`, `tent.strike`, `tent.step_through`, `tent.canvas_flap`, `tent.rain_on_canvas` (4 s, sent every 3.5 s) and
`tent.tone` (12 s, seamless), three takes each. Same rules: 48 kHz mono, synthesised, nothing sampled.
