# The Bestiary as a Magical Naturalist's Field Journal

> **Status:** Reference · last changed 2026-12-14. Describes the system as designed; where it disagrees with the code, the code wins.

Written 2026-10-07 from the code. Companions: `BESTIARY_ILLUSTRATION_SPEC.md` (plates), `CREATURE_ECOLOGY.md` (field
notes), `KNOWN_ISSUES.md` §4b (the tier rule, unchanged).

## 1. What stayed

Discovery is still the server's: `EncounterRule` decides a player's depth on each page (UNKNOWN → ENCOUNTERED →
OBSERVED → STUDIED → KNOWN) by sighting, calm watching, hands-on study and signatures — never by killing. The
client only draws what it is told.

## 2. Progressive reveal

`JournalLayout` (datapack: `data/<ns>/bestiary_journal/layout.json`, synced) lists every section, the page it sits on
(plate or notes), the depth it opens at, and an optional earlier *partial* depth. `JournalReveal` — pure, the single
gate — turns layout + depth into LOCKED / PARTIAL / OPEN per section.

| Section | Page | Partial | Opens |
|---|---|---|---|
| Ministry classification · Size | plate | — | Encountered |
| Habitat | plate | Encountered: *where you first met it* | Observed |
| Temperament · Danger | plate | — | Observed |
| Research · My history | plate | — | Encountered |
| Behaviour (seen with my own eyes) | notes | — | Encountered — the field notes |
| Behaviour (from the books) · Diet | notes | — | Observed |
| Feeding and trust | notes | Observed: *whether it takes food from a hand* | Studied |
| Magic · Weaknesses · Harvesting · Materials · Wizarding-world knowledge | notes | — | Studied |
| Signature behaviour | notes | Studied: *something remains unseen* | Known |

Rules that keep it honest:
- An undiscovered creature has **no page and no silhouette**, and cannot be searched for by name.
- Every discovered page shows the **same headings**; a locked one is a struck pencil line plus how to earn it, so a
  locked "Harvesting" says nothing about whether the creature yields anything. An open section with nothing to say
  reads "None recorded."
- The whole entry is synced (its texts are lang keys every client ships), so the gate is the screen's — a modified
  client could read the book, as with vanilla advancements. What it cannot do is raise its own depth, write notes or
  history, or claim a reward: all of that is server-side.

## 3. What a page draws on

| Source | Where it comes from | Synced as |
|---|---|---|
| Entry (lore, habitat, size, magic, weaknesses, threats, profile, signature) | `bestiary/entries/*.json` | `SyncBestiaryEntriesPayload.entries` |
| Optional `journal` block (art overrides, signature caption) | the entry | same |
| Temperament, ecology, what it eats from a hand, gift, harvest rules | derived on the server from creature definitions, `creature_ecology`, `creature_bonds`, `bestiary/harvest` (`JournalFacts`) | `SyncBestiaryEntriesPayload.facts` |
| Layout | `bestiary_journal/layout.json` | `SyncBestiaryEntriesPayload.layout` |
| Depth, field notes, watching time, harvest lockouts, **history** | `PlayerBestiaryData` (saved) | `BestiaryDataSyncPayload` (the whole record, via its save codec) |

`EntryHistory` (per player, per creature): first-met day, biome and dimension; the day each depth came; the study acts
performed (feed, handle, harvest = took what it shed, bond = first trust milestone); research completion.

## 4. The screen

`client/bestiary/gui/BestiaryScreen` (redrawn 2026-12-11) is a green oilcloth field journal (`book.png`, 360 × 224,
kraft pages) with eight coloured tabs (`BestiaryGroup`: Dragons, Wings and Feathers, Hoof and Claw, Small Creatures,
Water Dwellers, Serpents and Spiders, Beings and Spirits, Other Creatures; each `BestiaryCategory` maps to one).

- **Index:** the left page is front matter (title, a search line, the three latest records, the tally and how many
  pages are studied to the end); the right page lists discovered entries in the open tab or search results, eight
  rows a page, each with its M.O.M. grade in red X and four field marks (one per depth beyond Unknown).
- **Entry:** the left page carries the plate. The creature is the **real model**, drawn live through a
  picture-in-picture renderer (`FigureRenderer`, `FigureRenderState`, `BestiaryFigure`): an `ENCOUNTERED` creature is
  solid black ink until the reader has **observed** it, in colour after; an `UNKNOWN` creature has no page or figure.
  Drag turns it, the wheel zooms. Once
  **studied** its animations can be stepped through (and its own movement is the default); once **known** its coats
  (`CreatureVariants`) can be switched. A Ministry stamp gives the grade with the canon wording of the five
  classifications (*Fantastic Beasts and Where to Find Them*) as tooltip. The plate sections follow, the notes are
  on the right page (`JournalPageWriter`, the classification block is skipped since the stamp carries it), with the
  field marks at the foot.
- Arrows step only among discovered creatures or pages; right-click or Backspace goes back; typing on the index
  searches discovered entries only.
- `BestiaryScreen.openAt(id)` opens a page only from `ENCOUNTERED` onward (the Handbook's cross-references use it);
  an `UNKNOWN` target leaves the screen at the index. `openGroup(group)` opens a tab.
- Textures come from `tools/bestiary_textures.py` (hand-set, no noise).

## 5. Research and its reward

`ResearchProgress` (pure) — a checklist the page prints:
1. Met it, watched it, studied it, knew it (the four depths);
2. Every hands-on act its profile names (feed, handle, take what it sheds, earn its trust);
3. At least half of the behaviours its ecology lets a player watch (`driven` capabilities, from field notes).

Completion is granted once (`ResearchRewards`) and lands in systems that already exist — no points:

| Reward | System | Effect |
|---|---|---|
| It knows you | `WildlifeRules.letsNear` | a wary creature lets you near without creeping up empty-handed; a slayer or darkened soul is still refused |
| Harvest | `BestiaryHarvestLootModifier` / `HarvestGate` | its rare material comes back in half the time |
| O.W.L. | `OWLGradeRules` Care of Magical Creatures | +1 per completed study |
| Career | `CareerWork` | a Magizoologist is paid for the day |

Existing ties are kept: KNOWN still pays one skill point (`SkillEvents`); the Magizoology web's category bonuses still
speed watching and its gentle-harvest line still raises harvest chance; ecology behaviour seen still writes field notes.

## 6. Tests

| Test | Pins |
|---|---|
| `JournalRevealTest` | nothing opens before its depth; same headings on every page; reveal is progressive; partial stages; unknown = no page |
| `ResearchAndFactsTest` | completion rule; descriptive ecology does not count; researched handling vs purity; temperament derivation |
| `JournalSyncTest` | player record and the book (entries + layout + facts) survive their real stream codecs; old saves load |
| `JournalDataTest` | shipped layout = default; broken layouts refused; art overrides and captions resolve; showcase plates complete, 96 × 96 RGBA |
| `BestiaryGroupTest` | every category has a tab; every tab has creatures, a spine creature and a title |
| `BestiaryFigureTest` | `UNKNOWN` has no silhouette; an `ENCOUNTERED` figure is inked until Observed |
| `BestiaryNavigationTest` | only discovered entries are visible/openable; previous/next skips unknown entries |
| `JournalTests` (game) | history by depth with first meeting; study act recorded **and sent to the client**; research completes once and its handling, O.W.L. and harvest rewards land |

Mutation-checked: removing the history write, the act write, the completion mark, the handling reward or the harvest
halving each fails its scenario.

## 7. Not done

- Plates for the other ~98 creatures (the fallback chain covers them).
- Pages scroll by wheel only; the old screen's unused textures (`textures/gui/bestiary/screen.png` etc.) are left in
  place for `gui_chrome.py`.
