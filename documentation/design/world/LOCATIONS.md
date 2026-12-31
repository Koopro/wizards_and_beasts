# Locations as gameplay hubs (2026-10-08)

> **Status:** Reference · last changed 2026-12-30. Describes the system as designed; where it disagrees with the code, the code wins.

A *location* is a place that gives a player something to do, not a structure. This document covers:

1. the audit of every wizarding place the mod has;
2. the framework (`J/location/`) that turns a place into a hub;
3. Gringotts, the first complete loop, built on that framework;
4. how each remaining place maps onto the framework.

`J/` = `src/main/java/at/koopro/wizardsandbeasts/`, `D/` = `src/main/resources/data/wizards_and_beasts/`.

---

## 1. Audit (verified against the code at `cd45b5bb` + working tree)

| Place | Identity in the world | NPCs / interaction | Services | Activities / progression / reason to return |
|---|---|---|---|---|
| **Gringotts** | Nothing generates. Goblin tellers spawn in dark caves. The `gringotts_` block palette is decorative; the map marks 120+ of it as a landmark. | Goblin teller: the vault screen (no papers since 2026-12-24) | Vault deposit/withdraw, coin exchange, Dragots | **None before this pass.** A default ward boxed Apparition out of the Overworld origin (P0-1). |
| **Ollivanders** | A villager job (wandmaker) on a craftable bench | Plain use: wand trial or wand care | Trial (first wand free), wand care | None: no standing, no stock that changes, no reason to return beyond a broken wand |
| **Ministry** | Nothing generates. The `ministry_` palette is decorative; standing among it is "inside the Ministry" (`MinistryArea`), which fines trespass | None. Aurors are a distance check, not entities | Licence endorsement (ink + fee) | The Trace, cases and the Wizengamot are real rule logic, but there is no place to visit. Module ships DISABLED. Azkaban sentences never tick. |
| **Azkaban** | Island, tower and old fortress drawn per world from a seed (§4e), one per world in deep ocean; module PREVIEW | Eight Dementors in the shaft from the start, more while a player is there | None | Chests only. Trespasser tag is effectively permanent, sentences never tick. |
| **Chamber of Secrets** | A 9×6×9 stone-brick placeholder at Y −40; module DISABLED | Basilisk wakes once per Chamber (`ChamberBasilisk`) | None | A one-time kill for a fang |
| **Hogsmeade / Diagon Alley / Hogwarts** | Decorative palettes only; map markers by block density | None (no vendor, no trades anywhere in the mod) | None | None. No seasonal events. |
| **Travel** | Floo is real and player-run; Portkeys are one-shot; Apparition is real | — | Floo registration fee | No public hearths, no fixed destinations |

**Hooks that already existed**, and which the framework reuses rather than replaces: structure-piece lookup
(`ChamberBasilisk.chamberAt`), landmark density (`MinistryArea.isInside`), host + reach (`GringottsCounter`),
Apparition ward boxes, and the career-track engine (`CareerTrack`, `CareerRules`, `ContractDefinition`): ranks,
experience rules with daily caps, a deterministic daily contract board.

---

## 2. The framework (`J/location/`)

```mermaid
flowchart LR
  subgraph data [datapack]
    LOC[locations/&lt;id&gt;.json]
    TS[treasure_sites/&lt;id&gt;.json]
  end
  HOOKS[existing activity hooks<br/>bestiary · bonds · curse_broken · treasure_returned] --> CP[CareerProgression.record]
  CP --> LP[LocationProgression.record]
  CP --> CAREER[career track]
  LOC --> LP
  HOST[host NPC sneak-use] --> LP
  LP --> STAND[(attachment<br/>location_standing)]
  LP --> SVC[LocationServices<br/>Java behaviour by id]
  SVC --> BILL[GringottsBilling]
  LP --> VIEW[LocationView] --> SCREEN[LocationScreen]
```

### A location file

```json
{
  "module": "gringotts",               // owning module; off = invisible and inert
  "papers": "restricted_magic",        // licence the host checks (optional; no shipped place asks for one)
  "skin": "goblin_ledger",             // board's GUI skin (optional)
  "presence": {                        // any form counts
    "hosts": ["wizards_and_beasts:goblin_teller"], "host_reach": 8.0,
    "host_profession": "…",            // villager hosts only
    "landmark": "wizards_and_beasts:landmark/gringotts",
    "structure": "…"                   // worldgen structure id
  },
  "standing": { "ranks": […], "xp_rules": […], "contracts": […] },   // a CareerTrack
  "services": [ { "service": "wizards_and_beasts:appraisal", "min_tier": "customer",
                  "fee_knuts": 58, "discount_per_tier": 0.1, "rate": 0, "rate_per_tier": 0 } ]
}
```

| Piece | Class | Notes |
|---|---|---|
| Definition + loader | `LocationDefinition`, `Locations` | Refuses a file that fails `validate()` or names an unregistered service |
| Presence | `LocationPresence` | host (admitted by the NPC, alive, in reach, right villager trade) · landmark density · structure piece |
| Standing | `PlayerLocationStanding` (attachment `location_standing`, copy on death) | One career `TrackRecord` per place: reputation = xp, tier = rank, board = contracts |
| Engine | `LocationProgression` | Reuses `CareerRules` for reputation caps, contract progress, board, tier-ups. Adds module gate, presence, services, view |
| Services | `LocationService`, `LocationServices`, `ServiceOffer` | Code by id; data sets tier, fee, discount, rate. Fees go through `GringottsBilling` (`MoneyFlow.LOCATION_SERVICE`); without Gringotts a service is free |
| Activity stream | `CareerProgression.record` → `LocationProgression.record` | One call per hook feeds the career **and** every place whose standing reads that activity type |
| UI | `LocationView`, `LocationScreen`, `LocationViewS2CPayload`, `LocationActionC2SPayload` | Server-built view; the client sends intents only (rate-limited); board refreshes in place |
| Hosts | `LocationHostEvents` | Sneak-use on any host opens its board; a plain use keeps the host's old behaviour |

Lang keys are derived from ids: `location.<ns>.<place>.name`, `.tier.<id>`, `.contract.<id>` (+ `.brief`),
`location.<ns>.service.<service>`.

**Adding a place** = one JSON file + lang lines. **Adding a service** = one `LocationService` class registered
in `LocationServices`. **Adding an activity** = one `ActivityType` value + one `CareerProgression.record` call at
the hook — careers and places both see it.

---

## 3. Gringotts — the complete loop

```
teller (sneak-use, or "Bank business" on the vault screen)
  └ board: take an expedition ──► Gringotts chart (vanilla map, X on the nearest site)
      └ tomb chest (desert pyramid · jungle temple · ocean ruins · mansion · ancient city)
          └ cursed artefact (Jinx · Flagrante · Sealing · Withering, 1–4 layers, unread)
              ├ carried: the curse's hazard every 5 s (slow / burn / weak / wither)
              ├ Revelio in hand → read curse + worth   |  or pay the goblins to appraise
              ├ counter-spell in hand → one layer per cast; wrong counter flares
              │    (Finite Incantatem · Glacius · Alohomora · Reparo)
              │    last layer → curse_broken  (+standing, Curse-Breaker career xp)
              └ or pay the goblins to break it (fee or 40 % of worth, less per tier)
  └ surrender clean artefacts → finder's fee 50 % (+6 %/tier) → treasure_returned per site
      → contract completes → coin + standing → tier up
```

| Tier | Standing | Also needs | Unlocks |
|---|---|---|---|
| Customer | 0 | — | desert expeditions, curse practice, bullion; appraisal, curse-breaking, surrender |
| Account Holder | 150 | — | jungle + sunken expeditions; **high-security vault** (27 slots, kept through death, 10 Sickles/week) |
| Trusted Client | 450 | 3 contracts | mansion expeditions, Flagrante specialist, emerald commission |
| Curse-Breaker Associate | 1000 | 3 distinct sites returned, 6 curses broken | **high-value**: the ancient-city hoard (5 Galleons), the Director's diamonds |
| Friend of the Goblins | 2000 | 12 contracts, 15 curses | top rates; 10 Galleons on promotion |

**Reasons to return:** a new board every in-game day (seeded per player), artefacts to bring home, the vault rent,
better rates per tier, the Dragot rate that moves per visit.

**Economy.** New flows: `TREASURE_FINDERS_FEE` and `LOCATION_CONTRACT` (sources), `LOCATION_SERVICE` and
`VAULT_RENT` (sinks). A desert expedition pays ≈ 290 (contract) + ≈ 290 (fee on a 580-Knut artefact) — about one
Curse-Breaker day's wage, for a trip. Delivery contracts turn gold, emeralds and diamonds into coin.

**Gating.** Everything is `Module.GRINGOTTS`: off, the location is inert, no artefact rolls, no hazards tick.
Without the Ministry module the papers check passes, as at the vault.

**Also fixed:** P0-1 — the default `gringotts_vaults` Apparition ward at the Overworld origin is retired, and the
copy each world saved is dropped on load only if it is the exact old box (`RetiredGringottsWardTest`).

### The Curse-Breaker career

`career_tracks/curse_breaker.json` turns the flat Curse-Breaker career into a track fed by the same two activities:
Apprentice → Curse-Breaker → Senior → Master (wage ×1.3/1.7/2.2), with survey contracts that also hand over charts.

---

## 4. Ollivanders — second location, proof the framework is generic

No new engine code: a data file, one service class.

- Host: any villager with the `wandmaker` profession (`host_profession`). Sneak-use opens the board; a plain visit
  keeps the trial and wand care.
- Standing: Patron → Regular → Trusted Supplier → Wandmaker's Friend, earned only through supply contracts
  (unicorn hair, holly, yew, elder wood, a phoenix feather). That is the creature-material outlet the
  Wizard-Life audit asked for (P1-2).
- Service `wand_evaluation`: make, condition, casts, and the wand's history of allegiance — whether it was won,
  and whether someone has been beating its master (which the tooltip never says).

---

## 4b. Traders, the Ministry and the fence (2026-10-08)

The economy pass (`ECONOMY.md`) added a `market` block (and an optional `risk` block) to the location file, three
places and five services, with no change to the engine beyond the market section of the board:

| Place | Host | Module | Notes |
|---|---|---|---|
| `apothecary` | villager `apothecary` (job site: any wizarding cauldron) | gringotts | market (23 bought, 8 sold), creature treatment, supply contracts |
| `ministry` | villager `ministry_clerk` (job site: examination desk) | ministry | Ministry notices, Portkey Office |
| `knockturn_dealer` | wandering trader; Mr Borgin (`settlement_npc`, role `borgin`) | ministry | `risk`: every deal may reach the Ministry; smuggling contracts; memory charm, forged papers |
| `ollivanders` | wandmaker | wands | gained a market and wand commissions (broom servicing moved to `broom_shop`) |
| `broom_shop` | broommaker (broom rack) | broom_flight | sells brooms and supplies, broom servicing (2026-10-13) |

A new activity, `goods_traded` (subject: the location), lets a place's standing grow with trade. Contract rewards and
service fees at a place with a `risk` are booked as illicit flows.

## 4c. Hamlets (2026-11-01)

A generated hamlet's people host the same locations: a `settlement_npc` playing a role keeps a place through
`presence.host_role` (`RoleHost`), beside the villager host, which is unchanged. New places: `hamlet` (the Keeper's board)
and `reading_room` (lessons). A role is `npc_roles/<id>.json`: who they are, what they say, and how they stock a shop.

Stock is kept apart from price. `MarketBook` stays one global pressure per good. A settlement counter adds shelves
(`settlement/shop`, stored in `SettlementData`), seeded per site. A villager host has no shelves and trades as before.

See `LIVING_WORLD_AUDIT.md`.

## 4d. Diagon Alley (2026-11-14, replaces new hamlets)

One per world. Only the Leaky Cauldron stands in the overworld (`structure_set/leaky_cauldron`, `one_per_world`); its
hearth is the public Floo stop "Diagon Alley" and its back door (`leaky_cauldron_door`) leads into the pocket dimension
`wizards_and_beasts:diagon_alley`, where the yard, the wand-opened wall, the bending street, Knockturn Alley and
Gringotts are built once from `structure/diagon_alley/{alley,backdrop}` (`DiagonAlley.LAYOUT`; a bump clears the old
layout and its staff and rebuilds). Nothing of it exists outside the pocket; in it nobody but a creative player breaks
or places a block, and nobody but a spectator leaves the alley's box or rises over its roofs (`DiagonHull`).

Rebuilt in December 2026 (layout 12): fourteen shops, each drawn by hand with its own width, height, roof and window
(`tools/diagon_shops.py`, put together by `tools/gen_diagon_nbt.py`), all of them open to walk into. North side: Ollivanders,
Slug & Jiggers, Flourish and Blotts, Quality Quidditch, Madam Malkin's, Eeylops, the Daily Prophet. South side: Twilfitt
and Tatting's, Fortescue's, Potage's, the Magical Menagerie, Knockturn Alley's mouth, Weasleys' Wizard Wheezes (two
floors), Obscurus Books, Gambol and Japes. The look follows the films (bow windows of small panes, storeys leaning out,
a street that bends, Gringotts' crooked round portico; the Weasleys' front from Half-Blood Prince); which shop stands
next to which is this mod's own.

Working counters: Ollivanders (`wandmaker`), Slug & Jiggers (`apothecary`, with its cellar and the Undercroft), Flourish
and Blotts (`bookseller`), Madam Malkin's (`robemaker`), Gambol and Japes (`jokeshop`), six goblin tellers in Gringotts'
hall, and Borgin and Burkes at the end of Knockturn Alley (`borgin`). Tom keeps the pub (`keeper`). `DiagonAlleyTemplateTest` checks posts, signs and that every keeper can be walked to.

The other nine shops have a role and a location each since 2026-12-23, and their posts since layout 13. Gambol and Japes
has two posts as well:

| Shop | Role | Location | Sells, and does |
|---|---|---|---|
| Florean Fortescue's | `fortescue` | `florean_fortescues` | ice cream; History of Magic lessons (PoA ch. 4: he helped with the essay on witch burnings) |
| Quality Quidditch Supplies | `quidditch_supplies` | `quality_quidditch` | brooms at `broom_shop`'s prices, balls, robes; broom servicing. No time trial: the pocket has a ceiling |
| Eeylops Owl Emporium | `owl_emporium` | `eeylops` | owls in a `pet_cage`; courier parcels |
| Potage's | `cauldron_shop` | `potages` | every lawful cauldron (PS ch. 5) |
| Magical Menagerie | `menagerie` | `magical_menagerie` | cats, Kneazles, toads, Puffskeins in a `pet_basket`; treatment and lessons |
| The Daily Prophet | `prophet_office` | `daily_prophet_office` | the paper and writing things; courier parcels |
| Twilfitt and Tatting's | `twilfitt` | `twilfitt_and_tattings` | evening wear in finished liveries (HBP ch. 6) |
| Obscurus Books | `obscurus` | `obscurus_books` | reference books; none teaches a spell |
| Weasleys' Wizard Wheezes | `weasleys` | `weasleys_wizard_wheezes` | the twins' products (HBP ch. 6); two posts, one for each |

A sold good can carry a `pet` (`{"entity", "coat"}`, for the two carriers) or a `livery` (for a wearable); both are written
onto the stack. A carrier is not opened in the alley: nobody lives in the pocket, and an animal let out there would stay
behind. Canon names: Fortescue, Cuffe, Worme, the Weasleys; Madam Potage is named by the wiki, not by a book; the owl keeper, the
Quidditch assistant and the dressmaker have no name in the sources and get none.

A role's `outfit` lists up to five wearables with a livery and rank, drawn over a plain skin from
`tools/gen_keeper_faces.py`; the older roles' clothes are part of `tools/gen_npc_skins.py`'s skins.

### 4e. Azkaban, drawn from a seed (2026-12-23)

`azkaban/structure/blueprint` draws the whole place in plain Java, without Minecraft; `AzkabanPiece` copies it chunk by
chunk. Local coordinates hang on the sea (surface block y = -9, shaft floor y = 6).

| Part | Class | What |
|---|---|---|
| Island | `Island` | bare rock down to the sea bed, a ledge before the long wall |
| Way in | `Landing` | pier, half-block steps between the graves, gate with a half-raised portcullis, desk where wands are weighed |
| Tower | `Tower` | hollow three-cornered wedge, 11 galleries of 8 blocks, 6 room slots each; one flight per level, never above the last |
| Below | `OldFortress` | Ekrizdis' fortress: ten chambers in a rolled maze, the ritual chamber furthest from the stair |
| Way out | `SeaPassage` | behind a rusted grating in one chamber: stairs to a flooded cave that opens on the sea (escapes, `MINISTRY_LAW.md`) |

Rooms rolled: cells, a broken-open cell, guardroom, interrogation, high security (more often from level 7 up), mortuary.
`AzkabanBlueprintTest` walks every seed it draws from the pier to all levels and chambers and checks that nothing floats.

It stands in deep ocean that is not frozen (`tags/worldgen/biome/azkaban_site`): icebergs buried the pier in a test world.
It keeps ten chunks from any ocean monument (`exclusion_zone`), because one flooded it in another.
The warden (`azkaban_warden`) stands behind the gate desk, placed by `AzkabanPiece` without a post and therefore unhurtable;
Dementors feel nobody who cannot be harmed (`DementorAura.canFeedOn`);
he watches for prisoners on the run and walks between desk and gate (`WardenWatch`, original design).
No monsters spawn inside its box; its guards are the Dementors and that one warden. `WB_AZKABAN_WALK=walk|reload|off` photographs it.

Lore: the three-cornered tower is the fifth film's (OFFICIAL SUPPLEMENTARY). Ekrizdis, his sailors and the Dementors found
in his fortress are Pottermore's; the graveyard outside the wall is Goblet of Fire's; the wand desk and the portcullises
are Hogwarts Mystery's (all as cited on harrypotter.fandom.com/wiki/Azkaban). The chambers and room plans are ORIGINAL DESIGN.

**Its prisoners** (2026-12-24, `azkaban/inmate`). `Inmates` draws them from the site's seed: a third of the cells on the lower levels, new
and old by turns, and one Death Eater in a cell from `HIGH_LEVEL` up. `InmatePeople` shows them as visitors (`StreetPeople`, one per cell)
while a player is in reach, so they are never saved and every island has them. A cell somebody is put into shuts its door. `freeCell` gives
a player an empty cell before an inhabited one, and an inmate leaves a cell the player needs. Bars and doors are answered by a click on
them (`InmatePeople.behind`), because a hand does not reach through.

| Who | What |
|---|---|
| New Prisoner | one of five stories, by cell and week; a petition for the Head of Magical Law Enforcement, one a week. Handed in there, it is true for one in three: a Galleon, standing, and an empty cell for the rest of the week. Else three Sickles |
| Old Prisoner | one true thing a day for a chocolate bar or Chocolate Frog, read from this world's site: hinge pin, sailors' passage, sealed gate, rooms with a chest. Whispered for nothing to a prisoner within 12 blocks, once a sentence |
| Mad Death Eater | grabs within a block and a half of her bars: half a heart, never the last, and slowness, at most every ten seconds and not while you talk. Asked about her friends she gives away one posted, untaken case, once each |

`InmateRecord` (player attachment `inmates`) keeps the petition, the day of the last truth and the cases named; the petition is no item.
`InmateTests` (GameTests, `inmates_*`), `InmatesTest`; `WB_AZKABAN_WALK=people` photographs them.

### 4f. The Ministry, drawn once (2026-12-24, layout 4 since 2026-12-30)

`ministry/building/blueprint/MinistryBlueprint` draws ten levels in plain Java (102 x 128 x 82 blocks); `MinistryBuilding` copies
them into the void dimension `wizards_and_beasts:ministry_of_magic` when a server starts without them. Bump
`MinistryBuilding.LAYOUT` when the drawing changes. A world that already has a Ministry keeps the one it has, with whatever was
built or stored in it, until an operator runs `/wandb ministry building rebuild confirm` with nobody inside; that clears the
pocket, draws the current layout and replaces the staff.

| Level | What stands there | Desks that do something |
|---|---|---|
| 1 | the Minister, the secretary, the Senior Undersecretary | courier parcels, `ministry_access` papers |
| 2 | Auror Headquarters, Improper Use of Magic, head of department | notices, Defence lessons; Animagus register, `restricted_magic` |
| 3 | Obliviators, the Muggle-Worthy Excuse Committee | |
| 4 | Beast Division, Werewolf Registry, the disposal room | notices, `dangerous_creatures` |
| 5 | council table, trading standards | History lessons; notices, `restricted_substances` |
| 6 | Floo, brooms, Portkeys, Apparition | the weekly Portkey; the Apparition test |
| 7 | Games and Sports, Ludicrous Patents | |
| 8 | Atrium: the fountain court with its two pools, four glazed office towers, twelve fires, gates, wand desk, café, lifts | café |
| 9 | the black door, the round room, prophecies, time, the veil | |
| 10 | Courtroom Ten, holding cells; on foot from level nine | a summons (`MINISTRY_LAW.md`) |

**The fountain court** (level 8) follows the film of *Order of the Phoenix*: bottle-green glaze, oxblood window frames, bowed office
fronts behind deep arches, gilded grilles before the fires. From the book it keeps all five golden figures, the water from both
wands, the arrow, the point of the goblin's hat and the elf's ears (ch. 7), and the peacock ceiling with its moving symbols, here
only as the crown of the dome. Two pools instead of one, so that the way from the telephone box to the lifts stays open, are this
mod's own design. The figures and grilles are `ministry_relief`, one model cut into cells; `CourtReliefs`, the models and their
block states are generated together by the local `tools/ministry/reliefs.cjs`. Hidden barriers make the figures solid.
Sources: [film still HP5-TL2-0050](https://www.harrypotter.com/features/the-pros-and-cons-of-being-minister-for-magic),
[studio tour set](https://www.harrypotter.com/news/warner-bros-studio-tour-tokyo-reveals-ministry-of-magic-set),
[Atrium](https://www.hp-lexicon.org/place/great-britain-united-kingdom/england/london/ministry-of-magic-headquarters/m-o-m-level-eight/atrium/)
and [Fountain](https://www.hp-lexicon.org/thing/fountain-of-magical-brethren/) in the Lexicon.

**The department wings** (levels 1 to 7) lie south of the old corridor: three rooms a level, 21 in all, from the cabinet council to
the trophy store. `DepartmentWings` joins them from templates (`structure/ministry/departments`) by their jigsaw ports, in one of
two plans a level (a cross, or a gallery) chosen by the world's seed; everything is checked against its reserved space before the
first block is placed. High halls only start behind the short floors above them. The rooms are scenery, with a sign at each door;
their uses are this mod's own design, the departments are canon. The offices with people and services are unchanged.
The wall maps are paintings (`ministry_map_*`), hung by `DepartmentWings.hangMaps`; their coastlines come from Natural Earth (public domain).

`locations/ministry.json` lists the roles under `presence.host_roles`, each with the parts of the board it deals in (`market`,
`contracts`), and a service or a good names its `desks`. A host without a role, the villager clerk, deals in everything.

The way in is `structure_set/telephone_box` (`one_per_world`, 20 to 60 chunks out) or the Floo address "Ministry of Magic". The
way out is the box in the Atrium, any of its fires, or a fall through a wall, which ends in the Atrium. Nobody but a creative
player changes a block. With the module off the telephone still works, the fire is closed; whoever is inside can leave.

**The ride.** `BoxDepartureScreen` closes the door over the world (0.5 s), only then the number goes to the server (or, going up,
`MinistryDepartures` lets go of the rider); `MinistryDescentScreen` is the ride itself (at least 1.3 s, longer while the level is not
ready) and fades over 0.7 s, earth before door. A rider cannot be hurt for 60 ticks after the journey, except by what bypasses
invulnerability.

**The veil** (`ministry/building/veil`). Every block of the arch's opening is a `death_veil`; the one with `main=true` has the block
entity, whose renderer draws the whole cloth (one mesh, both faces) and fourteen wisps of mist. `DeathVeil.pass` runs on the server.
Damage type `beyond_the_veil` bypasses armour, totem and the Elixir of Life; creative players, spectators and the staff are left alone.

| | |
|---|---|
| CANON, *Order of the Phoenix* ch. 34 and 35 | a sunken stone pit with a dais; an ancient, cracked, pointed arch without a wall; a tattered black curtain that sways in still air; Harry and Luna hear murmuring, the others do not; Sirius falls through, the veil flutters as in a high wind and falls back, and nothing comes out on the other side |
| Film | thin mist in the arch instead of cloth; here it drifts about the cloth |
| INTERPRETATION | who hears it: whoever has seen death (the thestrals' `witnessed_death`). A player's things stay before the arch |
| ORIGINAL DESIGN | the arch's measurements, the fallen stone, creatures and thrown things vanish |

There is no world behind it: nobody in the books goes there and comes back. Sources (checked 2026-12-24):
harrypotter.com/fact-file/objects/the-veil, harrypotter.com/features/10-things-we-love-about-order-of-the-phoenix,
harry-potter-compendium.fandom.com/wiki/Death_Chamber, harrypotter.fandom.com/wiki/Veil and /wiki/Death_Chamber.

`MinistryBlueprintTest` walks from the telephone box to every post and to the dock. `WB_MINISTRY_WALK=1` photographs it.

Lore (harrypotter.fandom.com, checked 2026-12-23): the levels and their departments, the box and its number, the fountain's five
figures, the lifts that end at nine and the steps to the courtrooms are Order of the Phoenix's chapters 7 and 8 (CANON), the
rooms of the Department of Mysteries chapters 34 and 35 (CANON). The black and gilt tiles follow the films (OFFICIAL
SUPPLEMENTARY). Which office stands beside which, the furniture, a wizard at the lift and who sells which licence
are ORIGINAL DESIGN.

### 4g. The Snatchers' camp (2026-12-24)

`snatcher/camp`. One structure, `snatcher_camp`: 35 by 35 blocks in the woods (`has_structure/snatcher_camp`), about every 44
chunks and at least 20 apart, never within 12 chunks of Hogsmeade. It needs the modules CREATURES and WANDS_AND_SPELLS. Ground with
more than five blocks between its highest and lowest sample, or with water on it, is refused. `CampBlueprint` draws it from a seed
without the game; `SnatcherCampPiece` builds it after the trees, takes down the trunks in the clearing with the leaves only they
held, and fills in below. A plain `StructurePiece`, not a jigsaw: NeoForge's `Beardifier` does not widen its box for pieces with
their own adjustment.

People come once, with the chunk: the chief, five guards (always a tracker or a heavy, a pack leader in every second camp), two
poachers, the two traders, a beast in each pen (`poached_beasts`). Each keeps a post (`DuellingWizardEntity.joinCamp`): six
blocks of strolling, forty of pursuit. `SnatcherCampData` keeps, per level, where the camps are and who is a prisoner.

**Being carried off** (`SnatcherCaptives`, rules in `CaptureRules`). A Snatcher walks up to whoever is down; three seconds within five
blocks, or a blow that would kill, and the player is taken. Everything is checked first: a whole cage with room in it, the same
dimension, Survival or Adventure, nobody in Azkaban's custody. Otherwise it is an ordinary defeat. The wands go into the chest one by
one, each leaving the pocket only once it has a slot, and both are saved together. Poachers kill like anybody else.

| | |
|---|---|
| CANON, *Deathly Hallows* ch. 19 and 23 | gangs who round up Muggle-borns and blood traitors for gold; they take people alive, take their wands, ask for names and look them up in a list; Scabior; Fenrir Greyback runs with them without being a Death Eater |
| CANON, *Philosopher's Stone* ch. 14 and 16 | dragon breeding outlawed by the Warlocks' Convention of 1709; an egg changes hands with a hooded stranger who asks questions |
| Film | the red armband, the camp in the forest |
| ORIGINAL DESIGN | the cage and its loose bars, the chest, the pens, both traders and their prices, the escape's distances and times |

Prices of `poacher_smuggler` and `poacher_patron` lie between the Menagerie's and Knockturn Alley's; `MarketDataTest` holds every
pair of traders against each other, so nothing bought at one sells for more at another.

Sources: harrypotter.fandom.com/wiki/Snatchers, /wiki/Scabior, /wiki/Fenrir_Greyback.
`SnatcherCampTests` (GameTests, `camp_*`), `CampBlueprintTest` and `SnatcherCampRulesTest`; `WB_CAMP_WALK=1` finds four camps in a
fresh world, holds each against its drawing and photographs the first.

### 4h. Knockturn Alley's people (2026-12-24)

`knockturn`. One location, `knockturn_alley`, one standing, eleven traders. `presence.host_roles` says which parts of the board each
has; goods and services name their `desks`, so one file holds what would otherwise be eleven.

**Shifts** (`KnockturnShifts`, rules without the game). A shift lasts from first light to nightfall or the reverse, by the Overworld's day
clock, and is drawn from the world's seed and its own number: five traders on five of six places, two or three passers-by. Nothing
about it is saved. `StreetPeople` compares who stands there with who should, once a second while somebody is in the pocket, and
changes only places nobody is within 24 blocks of. The people are `SettlementNpcEntity.visitor`s and never saved, so no reload, restart
or `/time set` can double one. The places are code: the alley's template and its layout number are unchanged, and
`DiagonAlleyTemplateTest` walks past the traders to every keeper's door.

**One of a kind.** The stranger's ware and the dealer's wand are drawn from the same seed; `ShiftSales` keeps in which shift each was
last sold, for all players together. The stranger's odds are the `carry` values in `npc_roles/knockturn_stranger.json`. A find bought
over the counter is still sealed and worth half its price, so it cannot be turned into money.

**The duel** (`WagerDuels`). For its length the trader is a `WagerWarlockEntity`: only his opponent can hurt him, his spells stop at three
health, and he yields at one. The customer loses at four, on leaving the lane for two seconds, on leaving the server, or by using an
Unforgivable. After three minutes it is a draw. The stake lies on the player (`KnockturnRecord.stake`) until it is settled.

**The rune** (`InkWard`) is asked wherever a hostile spell has found its victim, after the Shield Charm. Days count the server's running
time, as on every board.

| | |
|---|---|
| CANON | shrunken heads, poisonous candles, human fingernails and an old witch with a tray (*Chamber of Secrets* ch. 4); Flesh-Eating Slug Repellent (same); warlocks, a hag ordering raw liver (*Prisoner of Azkaban* ch. 4); blood-flavoured lollipops under "Unusual Tastes" (ch. 10); the hooded stranger with the dragon's egg (*Philosopher's Stone* ch. 16); a wand that did not choose its owner serves worse (*Deathly Hallows* ch. 24) |
| INTERPRETATION | a hunter who takes bounties on banshees; vampires by night only |
| ORIGINAL DESIGN | the shifts, all prices, the rune, the fortune, the wager and its terms, the passers-by |

`KnockturnTests` (GameTests, `knockturn_*`), `KnockturnShiftsTest`, `KnockturnDataTest`; `WB_DIAGON_WALK=knockturn` walks the lane by day and by
night, opens boards and duels the warlock.

### 4i. People in the streets (2026-12-24)

`settlement/street`, shared with Knockturn Alley: `Shifts` is the clock and the dice, `StreetPeople` puts a shift into the world and takes
it out again unseen, `ShiftSales` and `OneWare` are for somebody with one thing to sell. On top of it, for Diagon Alley and Hogsmeade:

- `Street` has the places and walks in template coordinates and how many people come. Everybody who does something stands at a place;
  everybody else strolls over the walks. `StreetPlacesTest` holds both to the templates.
- `StreetShifts` draws a shift: half people with something about them, half passers-by, nobody twice. Who may come where and when is the
  role's own `streets` field, so a new passer-by is one file and a line in `locations/street.json`.
- `StreetPlan` is one street as it lies in the world, turned as its piece was. It reads the ground each time.
- `Streets` looks once a second at streets with a player within 64 blocks and clears them beyond 96. A Hogsmeade makes itself known when the
  chunk with its start is loaded (`ChunkEvent.Load`); nothing searches. Whoever is in Diagon Alley is not in Hogsmeade in the same shift.

One location, `street`, on the Settlements module. Money changes hands only with Gringotts on.

| Who | What |
|---|---|
| First-Year | one of parchment, ink, quill a shift; gives half its price and one point of Public standing |
| Reporter | one question a day. Modest: +0.5 Public. Grand: +1.5 or -1.5, drawn when it is printed, with the next shift |
| Amulet Seller | `street_amulet`, 145 Knuts, no effect; 58 Knuts and one point of Ministry conduct at `ministry_trading_standards`, one a day |
| Grandmother | one knitted piece a shift, dearer than Madam Malkin's |
| Busker | 5 Knuts, a tune of eight to twelve seconds, one at a time |
| Shopping Witch | `MarketGossip`: a price at least a tenth above the usual one, or what a shop pays extra for today |

The street gives a player at most three points of Public standing a day (`StreetRecord`).

`npc_roles` fields: `scale` (0.5 to 1.2, the `scale` attribute), `holds` (`main`, `off`: an item with an optional `livery`), `streets`
(`diagon_alley`, `hogsmeade` to `day`, `night` or `always`).

`StreetTests` (GameTests, `street_*`), `StreetDataTest`, `StreetPlacesTest`; `WB_DIAGON_WALK=street` walks both streets.

### 4j. Travellers (2026-12-24)

`settlement/road`: people met in the open country of the Overworld, as a wandering trader is. They are visitors (`StreetPeople`): never
saved, and nobody comes or goes near a player.

- `Road` cuts the Overworld into squares of 512 blocks and says from the world's seed who crosses one in a shift: about every other
  square has somebody. The hermit keeps to forest, taiga, hills, mountains and swamp; nobody walks on the sea.
- `Travellers` looks once a second. With a player in a square whose traveller is due, it tries at most twelve spots a second, 40 to 80
  blocks from the player, on loaded ground only: natural, dry, level, open to the sky (the hermit may stand under trees), no structure,
  no village, no block entity in the chunk. They stroll over 16 by 16 blocks inside their square. At most three are in a world at once.
- Struck by a player they Disapparate, and their square is empty until the next shift (`TravellerData`). Nothing else hurts them.
- The innkeeper of the Leaky Cauldron answers "Who is on the road?" for his own square and its eight neighbours, by the same dice.

One location, `travellers`, on the Settlements module.

| Who | What |
|---|---|
| Travelling Healer | wounds, poison, withering and splinching for 2 Sickles, nothing at three hearts or less; remedies a tenth above the shops |
| Magizoologist | pays once for each species studied (half the Ministry's fee for the sighting); treats creatures; names one you have no page on and a biome it spawns in |
| Curse-Breaker | the bank's own service at 5 Sickles or half the value (Gringotts: 3, or two fifths); one chart a shift for a Galleon, to a site nobody has emptied |
| Pedlar | six wares a shift out of 34, a tenth above the cheapest shop; three odd finds no shop has; buys nine ingredients below shop price |
| Man in a Stolen Cloak | see below |
| Hermit | for bread, candles, wool or logs, a page on a spell that is on no school year's book list, that works, is not dark and that you may learn; it still has to be traced. One a week |

`TravellerRecord` (player attachment `traveller`) keeps the species copied, the hermit's day and the day of the last escaped man; `TravellerData`
keeps the shift's sales.

**The man in a stolen cloak** (`azkaban_escapee`, `Escapee`; needs `AZKABAN` and `MINISTRY`). One in twelve of those due in wild country is he
instead; everybody else is where they are without him. He backs off to seven blocks, stays for food in either hand, and comes to
somebody who has not moved for two seconds. One of two things, and then none for seven days:

- *Help*: food and a cloak or coat (`escapee_cloak`), or food and 5 Sickles (`escapee_coins`). He takes what is held out first, never what is
  worn or enchanted. A chart as the curse-breaker's, or 15 Sickles. Seen by an Auror, a Hit Wizard, a goblin teller or one of the Ministry's own
  people (32 blocks, line of sight) it is `HANDLING_STOLEN_GOODS`: the mildest offence on the books that is true of it.
- *Hand in*: Stupefy, Petrificus Totalus or Expelliarmus holds him for three seconds, then he is fetched. 2 to 3 Galleons as `MINISTRY_BOUNTY`, and
  one point of conduct. Struck, he runs, and it pays nothing.

`TravellerTests` (GameTests, `traveller_*`), `TravellerDataTest`; `WB_DIAGON_WALK=road` waits for each of the five where they really
come out.

### 4k. The Knight Bus (2026-12-24)

`travel/knightbus`. The bus is an entity that is only there while somebody needs it; the board is a location like any other, kept by the
conductor on its platform (`locations/knight_bus.json`). It has its own module, `KNIGHT_BUS`, which ships **disabled** and needs `SETTLEMENTS`:
`/wandb admin module set knight_bus preview` turns it on. Switched off, a standing bus takes nobody more and leaves; whoever has a seat still
arrives.

- `KnightBusKey` says when the key goes down and up; `KnightBus.hail` counts two seconds on the server while everybody sees the gesture
  (`PlayerGesture.HAIL`), then looks for a place with `BusGround`: dry, level within a block, under the sky, the platform to the caller.
- `KnightBusEntity` comes from 24 blocks off, stands for a minute, and goes. Whoever is in its way is pushed aside. Never saved, nor is
  the conductor.
- A seat costs nothing until the bus leaves, two seconds after the first rider sat down. Then everybody on board pays (`BusFare`), sees
  the ride (`KnightBusScreen`, shaken as much as the player's own Distortion Effects setting says), and with the bang is back at the kerb,
  unseen and unhurt, until the chunks of the other end are there: at least four seconds, at most thirty. Then a place to stand is sought within
  40 blocks of the stop, on natural ground and never on a roof.
- Cut off on the way, a rider is where they got on, with their money. The same when the stop cannot be reached.
- `BusPass` (player attachment `bus_pass`) keeps the places somebody has been to, looked at every two seconds, and the last ride.
- It does not come for: no wand in the main hand, a roof, another dimension, a fight in the last ten seconds, a captive of the Snatchers, a
  prisoner, a fugitive still by Azkaban, somebody mounted or with an animal on a lead. Each says why. Pets that sit stay where they are.

The item `knight_bus` is a souvenir as before and does nothing.

`KnightBusTests` (GameTests, `knight_bus_*`), `KnightBusDataTest`; `WB_DIAGON_WALK=bus` hails one, looks at it and rides it.

## 5. Roadmap for the remaining places

Each row is what the place needs **in the framework's terms**. Blockers come first; the module stays where it is.

| Place | Presence | Hosts / services | Activities to add (one hook each) | Blockers first |
|---|---|---|---|---|
| **Ministry** | the building (§4f) | Paying a fine at a desk; visiting hours for the holding cells | `LICENCE_ENDORSED`, `CASE_CLOSED`, `FINE_PAID`; Auror contracts count `CASE_CLOSED` | — |
| **Azkaban** | `structure: azkaban_fortress` | Warden's office: visit a prisoner, deliver evidence, post bail | `PRISONER_VISITED`, `ESCAPE_REPORTED`; Auror investigation contracts | Visits and bail; the gate desk, its warden and served sentences exist (§4e, `MINISTRY_LAW.md`) |
| **Chamber of Secrets** | `structure: chamber_of_secrets` | — (a dungeon, not a shop) | `CHAMBER_ENTERED`, `CHAMBER_PUZZLE_SOLVED`, `BASILISK_SLAIN`; Curse-Breaker / Magizoologist contracts | Real NBT with a hidden entrance, Parseltongue / clue puzzle blocks, hazards; per-Chamber repeat rule already exists (`ChamberBasilisk` slain record) |
| **Diagon Alley / Hogsmeade** | `landmark/diagon_alley`, `landmark/hogsmeade` | Shop services (sell sweets, potion ingredients, robes) with stock that rotates daily; seasonal stock by in-game date | `PURCHASE`, `SEASONAL_EVENT`; relationships = standing per shop file | A shopkeeper host entity or villager profession; a stock/price data type |
| **Hogwarts** | `landmark/hogwarts` | O.W.L. hall (sit/resit — wraps `OWLExaminationHandler`), library | `OWL_SAT` | — |
| **Travel** | Floo hearths as landmarks | Public hearths seeded at hubs; Portkey office service at the Ministry | `FLOO_TRAVEL` | Reserved Floo names |

Generated *hubs* (a hamlet with a teller, a wandmaker and a public hearth) are the remaining piece of
WIZARD_LIFE_AUDIT phase 4. The framework does not need them — a player-built hall of Gringotts marble with a teller
in it already *is* Gringotts — but they would make a default world have one.

---

## Tests

- JUnit: `LocationDataTest` (every location validates, services registered, lang complete, filter subjects are
  real sites/curses, deliveries are real items, every tier reachable), `TreasureRulesTest` (curse arithmetic,
  counters are castable spells, service prices, site data joins), `RetiredGringottsWardTest`.
- GameTests (`LocationTests`): opens at a real teller; presence required; the full expedition loop (read, wrong
  counter, break, surrender, contract, standing); goblin curse-breaking price; vault tier gate, rent and persistence;
  carried hazards; Ollivanders host is the wandmaker only.
