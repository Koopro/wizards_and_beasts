# Canon gaps — 2026-11-19

> **Status:** Reference · last changed 2026-11-19. Research record. Check the cited sources before treating a claim as canon.

What the mod lacks against the books, the HP films and the Fantastic Beasts films. Five read-only
research passes (potions/herbology, places, objects, spells/duelling, creatures), merged and ranked.
Canon lines come from the books/films and fandom page names; harrypotter.fandom.com blocked automated
reads (HTTP 402), so URLs are references, not pages fetched this session. Mod state was read from `dev`.

Paths: code under `src/main/java/at/koopro/wizardsandbeasts/`, data under
`src/main/resources/data/wizards_and_beasts/`.

## The headline

Breadth is done; depth is hollow.

- **66 canon objects are bare `Item::new`** in `registry/CanonItemRegistry.java` — Howler, Daily Prophet,
  Goblet of Fire, Triwizard Cup, Wizard's Chess, Snitch, Quaffle, Bludger, Secrecy Sensor, Quick-Quotes
  Quill, all Skiving Snackbox sweets, Exploding Snap, Gobstones, Wizarding Wireless, D.A. Galleon, Essence
  of Dittany, Murtlap Essence, Blood-Replenishing Potion, Elixir of Life, Self-Stirring Cauldron… Empty
  trinket classes too: `RemembrallItem`, `ExtendableEarsItem`.
- **114 of 152 spells are `coming_soon` stubs** (id, colour, tier; `SpellCastGate` refuses them). 44 are live.
- **Brewing is a timer.** `BrewingRecipe.matches` counts items; `CauldronBlockEntity.stirCount` is saved
  but never incremented. Recipes use vanilla stand-ins (Wolfsbane has no wolfsbane; Polyjuice = gillyweed
  + rabbit hide).
- **Places are palettes.** Hogwarts, Hogsmeade, Ministry exist as block sets + map markers only
  (`MinistryArea.java`: "This mod generates no Ministry structure"). Azkaban was a 225-byte placeholder until 2026-12-23 and is a full structure since.
  Joke items, sweets, Butterbeer, Firewhisky exist but no shop sells them.

Already canon-faithful — leave alone: Dementor (frost, Kiss, flees Patronus), Thestral (seen after a
death), Phoenix (rebirth, tears, flame travel), Hippogriff bow, Bowtruckle lockpick, Mooncalf dance,
Basilisk gaze/reflection/rooster, Boggart + Riddikulus, Occamy size-shift, Mandrake (stages, scream,
earmuffs), cloaks (Hallow vs fading), Deluminator, Sneakoscope, Chocolate Frog (hops away, cards),
Portkey, Horcruxes, Elder Wand allegiance, Marauder's Map footprints, spell clash, Protego deflection,
corporeal Patronus. Every Fantastic Beasts book entry already has a creature.

## Ranked: quick wins (S — high value per hour)

| # | Fix | Today | Canon / proposal | Type |
|---|---|---|---|---|
| Q1 | Inert potions | Dittany essence sold at apothecary (`locations/apothecary.json`), does nothing; Murtlap, Blood-Replenishing inert | Back each with a brew effect: Dittany heals wounds, Murtlap soothes, Blood-Replenishing regen. Drop duplicate `draught_of_peace` item | function |
| Q2 | Howler | inert | Write via owl post; opened → floats, mouth animates, shouts text 30 blocks, burns to ash; unopened 60 s → explodes | both |
| Q3 | Skiving Snackboxes | inert | Two-ended sweets: one end ill (nosebleed, fever, puking), other cures; excused from lesson | function |
| Q4 | Remembrall | "honestly decorative" | Turns red when something is pending (owed reward, unread post, brewing cauldron, open contract); right-click hint | both |
| Q5 | Expelliarmus | wand thrown along caster's look, away from caster (`ExpelliarmusDisarmHandler` `throwVec`) | Proficient+: wand arcs to caster, pickup lock (DH ch.36) | both |
| Q6 | Revelio vs disguise | never touches `disguise/` / Polyjuice | Ends Polyjuice/disguise in cone with face ripple (FB1 Graves → Grindelwald) | both |
| Q7 | Sectumsempra + Vulnera Sanentur | stubs; `SectumsempraBleedEffect` already exists | Invisible slash adds bleed; Vulnera Sanentur counters | function |
| Q8 | Lethifold | `LethifoldSmother` ignores Patronus | Only a Patronus repels it (reuse `PatronusDetection`) | function |
| Q9 | Homenum Revelio | stub | Pulse: count of people nearby incl. behind walls, no outline | function |
| Q10 | Lumos split | Lumos blinds + glows mobs in 5 blocks | Lumos = light only; blind/glow moves to Lumos Maxima / new Lumos Solem, which also frees Devil's Snare | function |
| Q11 | Arresto Momentum / Episkey | self-only | Targeted with self fallback; Arresto slows falling entities | function |
| Q12 | Swooping Evil venom | weakness + drain | Sting removes newest painful memory (`memory/MemoryService`) | function |
| Q13 | Film-creature quirks | absent | Kappa bow (spills water, weak), Zouwu toy, Qilin bows to the clean-standing, de-gnoming throw, Erumpent musk | both |
| Q14 | Marauder's Map oath | opens instantly | "I solemnly swear…" to open, ink spreads; "Mischief managed" wipes | both |
| Q15 | Brew looks | linear colour fade; Amortentia promises spiral steam never drawn | Per-brew steam style + colour steps in brew JSON; Pepperup ear steam | visual |
| Q16 | Stale Inferi mentions | `SilveredWeapons.java:21`, `ProtegoDarkThreats.java:48` reference Inferi that don't exist | Remove claims, or build Inferi (M2) | hygiene |

## Ranked: signature features (M)

| # | Feature | Today | Proposal | Type |
|---|---|---|---|---|
| M1 | Owls | post works, no bird (`owlpost/OwlPostService`) | Visual owl lands, drops parcel, flies off; pet owl later; Eeylops sells them | both |
| M2 | Stupefy + Rennervate | 4 dmg + Slowness 255, target upright | Knockback + lying-down/downed state; Rennervate counter | both |
| M3 | Petrificus Totalus | speed −100% only | Reuse basilisk `PetrifyRenderHandler`: rigid, topples flat | visual |
| M4 | Staff Diagon fronts + Weasleys' Wizard Wheezes | Menagerie, Eeylops, Potage's, Fortescue's, Gambol & Japes, QQS are scenery; WWW absent | Location JSONs: pets, owls, cauldrons, ice cream buffs, joke items — gives the inert items a market | function |
| M5 | Quidditch balls | inert; brooms exist | Snitch = erratic flier caught by broom fly-through; Bludger homes on fliers | both |
| M6 | Missing classroom potions | absent | Shrinking/Swelling (vanilla scale attribute, splash), Deflating, Cure for Boils, Wit-Sharpening, Strengthening, Calming, Euphoria, Dreamless Sleep, Burn-Healing Paste | both |
| M7 | Canon ingredients | vanilla stand-ins | ~8 plant blocks (asphodel, wormwood, aconite, valerian, fluxweed, knotgrass, hellebore, sopophorous bean) + bicorn horn, boomslang skin drops | both |
| M8 | Devil's Snare | plain decoration block, no collision | Roots and chokes, struggling worsens; light/fire frees | both |
| M9 | Dangerous plants + greenhouse | absent | Venomous Tentacula, Bubotuber, Fanged Geranium, Snargaluff need Dragon-Hide Gloves; plantable Dittany, underwater Gillyweed; greenhouse kit + repotting lesson | both |
| M10 | Weasley clock | absent | Hand per bound player: Home/Work/Travelling/Prison/Mortal Peril from existing location/travel/Azkaban/health | both |
| M11 | Daily Prophet | inert | Daily issue from server events (verdicts, sightings, matches), moving photo | both |
| M12 | Time-Turner | teleports back, world unchanged | Ghost "past you" walks recorded trail; being seen = paradox | both |
| M13 | Ghosts | absent; Peeves added 2026-12-22 (`peeves`) | See-through no-clip NPCs at academy/library spots, chill when walked through; Peeves variant | both |
| M14 | Inferi | added 2026-12-22 (`entity/inferius`); the lake that wakes when touched is still open | Rise from dark lake when water disturbed, drag under, flee fire | both |
| M15 | Dragon eggs | absent (planned BEAST_RENAISSANCE §4.10) | Egg per breed hatches only in fire; possession illegal → Ministry evidence | both |
| M16 | Duelling Club | no bow gesture, Serpensortia/Rictusempra/Everte Statum stubs | Formal duel: bow, 3-2-1, no incident; implement the four Lockhart/Snape spells | both |
| M17 | Prior Incantato / Appare Vestigium | stubs; Ministry evidence kinds already expect them | Smoky image of wand's last spell; gold ghost traces at incident scenes | both |
| M18 | Nonverbal / wandless | Langlock blocks all casting; `wandlessCastingLevel` unused | Mastered spells cast silently; Langlock/Silencio block voiced only; wandless Lumos/Accio | both |
| M19 | Morsmordre, Protego Diabolica, Bombarda that blasts | stubs / `breaksBlocks:false` | Sky skull + Dark incident; blue-fire loyalty ring; Bombarda breaks weak blocks (claims respected) | both |
| M20 | Patronus messenger | combat only | Mastered corporeal Patronus carries a typed message to an online player | both |
| M21 | Wolfsbane / Polyjuice timing | 3-min dose; 50-s brew | Daily-dose counter through full moon; fluxweed picked at full moon | function |
| M22 | Varied brew failure | always grey sludge | Per-recipe failure: boil-over splash, melted pewter, coloured smoke | both |
| M23 | Platform 9¾ + Express | absent | Barrier walk-through → train ride into Hogsmeade station | both |
| M24 | Leaky Cauldron inn, Knockturn shops | Tom is a hamlet-type keeper | Rent a room = spawn, drinks counter, rumour board; poison / cursed-artefact shops | function |
| M25 | Forbidden Forest | creatures exist, place doesn't | Biome/structure: Aragog hollow, centaur glades, thestral clearing | both |
| M26 | Smaller beings | house-elf creature added 2026-12-22 (`household_elf`), the rest absent | Chupacabra, Leucrotta (FB2), Hinkypunk; house-elf NPC role; acromantula egg sacs + flee basilisk; merpeople spears + stay in water | both |
| M27 | Objects, second tier | various | Goblet of Fire (name slips, ejects champion) + Cup as Portkey; Foe-Glass silhouettes; Resurrection Stone shades walk beside you; Extendable Ears relay; Omnioculars captions; Spectrespecs; Wizard Crackers | both |

## Ranked: big builds (L)

| # | Build | Notes |
|---|---|---|
| L1 | **Hogsmeade village** | Honeydukes (sweets + cellar tunnel), Three Broomsticks (Butterbeer, rumour board), Hog's Head, Zonko's, Shrieking Shack (werewolf). Takes the retired hamlet's role; gives the inert sweets/jokes a home |
| L2 | **Brewing steps** | Optional `steps[]`: add, stir N cw/ccw (sneak reverses), off heat, wait; colour cue per step. Unlocks Half-Blood Prince annotated book (silver-dagger bean) |
| L3 | **Sorting Hat + houses** | No house system exists. Dialogue on first wear, reads heritage/vocation, "not Slytherin" plea; house drives scarves, banners, points |
| L4 | **Ministry as a place** | Pocket dimension via red phone box (62442); film-scale Atrium + Fountain as Floo hub; lift levels host existing licence/Portkey/Apparition/hearing/Auror services |
| L5 | **Gringotts depths** | Cart ride to per-player vault room; Thief's Downfall strips Polyjuice; chained Ironbelly + Clankers heist |
| L6 | **Hogwarts (phased)** | Pocket castle: Great Hall for O.W.L.s/feasts, classrooms for existing lessons; then common rooms (needs L3), Room of Requirement |
| L7 | **Azkaban for real** | Film-scale tower, Dementor patrol spawner, sentences that tick, warden, escape dungeon |
| L8 | **Pensieve replay** | Record ~10 s of positions at memory time (reuse Time-Turner trail); replay as grey ghosts |
| L9 | Moving portraits, Wizard's Chess, Fiendfyre, Priori Incantatem brother-wand dome, Chamber at film scale, Newt's case film habitats, Quidditch pitch | each L |

## Open decisions already waiting on the owner

CANON_AUDIT §2 (Leviosa/Accio lifting mobs, Levicorpus fall damage); Expelliarmus orange vs scarlet
(LORE_VISUAL_REFERENCE); LORE_COMPARISON leftovers (centaur warning shot, troll club levitation,
wampus gaze, nogtail white dog, thestral drawn to blood).
