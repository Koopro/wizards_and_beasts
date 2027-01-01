# Known Issues — 0.1.0-alpha.1

> **Status:** Live, updated as work lands · last changed 2026-12-25.

Player-facing limitations of the current build. Derived from
[`ModuleDefaults`](../src/main/java/at/koopro/wizardsandbeasts/module/ModuleDefaults.java)
and the shipped data, not from design intent.

CI names this file in its RC-gate failure notice
([`.github/workflows/ci.yml`](../.github/workflows/ci.yml)): when a gate fails, record the
reproducible failure here before retagging.

---

## 1. What the module states mean

| State | Meaning for a player |
|---|---|
| `ENABLED` | On, and presented as finished for the alpha. |
| `PREVIEW` | Reachable and playable, but **not finished** — content, art or balance is incomplete. |
| `DISABLED` | Off. Content stays registered; access is refused. An operator can turn it on with `/wandb admin module set`. |
| `COMING_SOON` | Off, and **out of an operator's reach**. Nothing ships in this state today. |

`ModuleManager` gates *access*, not *registration*. Blocks and items in an off module still
exist in the registry, which is why a `/give` can hand you something the module hides.
`ModuleContentIndex` **fails open**: content that carries no module tag stays accessible.

## 2. `PREVIEW` modules — reachable, unfinished

| Module | What is incomplete |
|---|---|
| `PROFICIENCY` | Per-spell proficiency accrues and scales casts. The stacking formula is now single-owned, clamped and test-locked (§4c, and the spell-power section of `DEVELOPER_REFERENCE.md`); the **numbers** in it are still unbalanced, which is why this stays `PREVIEW`. |
| `PLAYER_ABILITIES` | The ability framework (wheel, quick slots, Apparition/Legilimency/Animagus/Obscurial) works; the roster is small and several abilities have placeholder VFX. |
| `CREATURES` | 114 creatures are registered and all of them are finished (§4). 107 spawn naturally, each in its own biomes ([`WILD_SPAWNS.md`](design/creatures/WILD_SPAWNS.md)); how often each comes is measured but not yet judged in long play. Registration is never gated. |
| `BESTIARY` | **114 entries ship** under `data/wizards_and_beasts/bestiary/entries/`. `UNKNOWN` entries are absent from tab lists/search and cannot be opened by `openAt`; `ENCOUNTERED` reveals the page and its silhouette (§4b). A limited live-client check covered the index and entry states at GUI scales 3 and 4. Five showcase creatures have bespoke plates; the rest use live models or shared icons. |
| `PLAYER_ANIMATION` | The pose layer runs, but wave 1 ships one proving clip plus a command-driven flight pass. Poses may read wrong in edge cases (swimming, riding, elytra). |
| `OWLS` | The O.W.L. **examination** system — grades, subjects, professions, the examination desk. It works; the grade curve is unbalanced and the profession roster is thin. The **owl post** (§5d) is new and shares this module's gate. |
| `PLAYER_STATS` | Stats are real and read by casts and training, but the derived values and the HUD are provisional. |
| `SETTLEMENTS` | The former hamlet was retired in current `dev` (`fe6a45bb`); its old checklist is historical. The Wayfarer's Chart now targets the Leaky Cauldron/Diagon Alley, while Hogsmeade is separate worldgen. A dev-only natural-find capture verified a valid pub start and public Floo entry in Creative/Peaceful, not the Survival chart journey. The current manual checklist is [`DIAGON_ALLEY_PLAYTEST.md`](release/DIAGON_ALLEY_PLAYTEST.md), which has not yet been run by a player; the way from the ceremony to the first spell was walked in Survival without commands on 2026-12-30. In a world from before that day the pub's one chunk may lie on a biome border, where the game does not build it although the chart marks it; new worlds check the ground first. |
| `HERITAGE` | Default choices are Wizardkind, Half-Veela, Quarter-Veela and Half-Giant. The dossier includes further peoples for reference. Servers can change the choices. Conditions are separate (§5m). |
| `CHAMBER_OF_SECRETS` | The dungeon is playable in preview. An operator can disable generation. |
| `AZKABAN` | A complete island, tower and old fortress with chests and Dementors, one per world in deep ocean, on since 2026-12-23. Sentences are served there while the `MINISTRY` module is on (§5k). A world made before that keeps its saved state (off); once an operator turns the module on, the prison can appear there, but only in chunks not generated yet. A config file from before keeps `azkaban = "disabled"` for new worlds. |
| `MINISTRY` | Law enforcement (the Trace by evidence, cases, hearings, fines, licences, ranks, Aurors; §5k) and the underground building, on in new worlds since 2026-12-24. A world or config file from before keeps its state (off): `/wandb admin module set ministry preview`; the telephone box then appears only in chunks not generated yet, the Floo address works at once. |
| `APPARITION` | Apparition is available in preview. Its balance and travel restrictions are subject to change. |

**Diagon Alley upgrades.** Back up the save before updating. A layout version increase rebuilds the pocket,
including Creative edits inside the reset area. The current bounds are x −38 through 157, y 58 through 122
and z −38 through 120, inclusive. A container holding items pauses the rebuild. An operator can move its
contents using the coordinates in the server log and retry entry. Unopened loot tables are regenerated.
New builds leave chunks free to unload. Existing forced chunks stay in place because their owners are unknown.

## 3. `DISABLED` modules — off by default

| Module | Why |
|---|---|
| `DARK_ARTS` | Dark-arts gating layer. Off, so the content it would gate falls back to whatever other module owns it. |
| `KNIGHT_BUS` | The Knight Bus is built and covered by tests, and ships off by choice. `/wandb admin module set knight_bus preview` turns it on (needs `SETTLEMENTS`). A ride by two real players over a network has not been tried. |

Dark Arts and the Knight Bus ship off. Tests cover disabled structure generation, module-gated
recipes and creative tab filtering. The Chamber gate is tested with the module explicitly disabled.

No hand-authored advancement references disabled-module content, and that is now a test too.

## 4. Creatures

`Module.CREATURES` registers **114 creatures**: 102 driven by `data/wizards_and_beasts/creatures/*.json`
through the four generic locomotion classes, plus 12 with their own entity class.

### 4.1 The finished roster: all of them (since 2026-12-25)

[`creature/AlphaRoster.java`](../src/main/java/at/koopro/wizardsandbeasts/creature/AlphaRoster.java) is the single source of
truth every gate reads, and it now names every creature. A creature is listed only when it has a hand-built rig with its
clips, AI beyond wander-and-look, a loot table (or a stated reason it drops nothing), and a bestiary entry naming its
`entityType`. The files are checked by `AlphaRosterAssetTest`, so the list cannot drift from what actually ships.

The table below describes the creatures that were on it before; the paragraphs after it are the history of the list.

**Eight dragon breeds joined the roster.** They already had hand-built 23–32 cube rigs,
`DragonEntity`'s fire/venom kit and bestiary entries; the only one of the four tests they failed was
the loot table, so killing one was a no-op. They have one now.

**The Occamy joined it too**, on a 30-bone / 44-cube rig built by `tools/occamy_model.py`. It had
abilities, a loot table and a bestiary entry already; the rig was the one test it failed. It is now
also the only creature in the mod whose *hitbox* changes size during play — see 4.4.

| Creature | Rig | Behaviour | Drops |
|---|---|---|---|
| `niffler` | built | steals shiny items, pouch inventory, bonds to a player | gold nuggets, knuts |
| `bowtruckle` | hand-built | flees, tempted by sticks; **bonds, follows, breeds, gifts wandwood saplings** | sticks, sapling |
| `mooncalf` | built | dances under a full moon; **bonds, follows, breeds, gifts dung** | mooncalf dung |
| `thestral` | built | grazes, rideable, seen only by those who have seen death | thestral tail hair, bone |
| `phoenix` | built | fire-immune flyer | phoenix feather |
| `inferius` | built | a dead player's body; drags under water, shrinks from fire, obeys its maker, raises whom it kills | **nothing: a body carries nothing of its owner's** |
| `household_elf` | built | serves whoever offers a hand, cooks, tidies, protects its master, freed by clothes | **nothing: a being** |
| `peeves` | built | throws and mocks, cannot be killed, fears the Bloody Baron | **nothing: never alive** |
| `giant_squid` | built | lifts the drowning, eats bread, inks the water | ink sacs |
| `three_headed_dog` | built | guards a trapdoor, music puts it to sleep; **bonds** | leather |
| `ghoul` | built | fearful; groans on its ambient beat | ghoul slime, rotten flesh |
| `hippogriff` | built | enrage at low health, dive-bomb, rakes on melee; **bonds, follows, gifts feathers** | feathers, leather |
| `obscurus` | built | dread aura, ranged hex, enrage, smoke tint | **nothing — see 4.3** |
| `werewolf` | built | pack tactics, leap, frenzy, howls | leather, bone, loose Knuts |
| `basilisk` | built | lethal gaze with a windup, constrict, petrify, cockcrow weakness | basilisk fang, leather |
| `occamy` | hand-built | constrict, enrage, **choranaptyxis: resizes hitbox and model to fit the space** | occamy eggshell |
| `common_welsh_green` | built | fire breath, bite venom, enrage | dragon heartstring, leather |
| `hungarian_horntail` | built | fire breath, bite venom, enrage, charge | dragon heartstring, leather |
| `antipodean_opaleye` | built | dragon kit | dragon heartstring, leather |
| `chinese_fireball` | built | dragon kit | dragon heartstring, leather |
| `hebridean_black` | built | dragon kit | dragon heartstring, leather |
| `norwegian_ridgeback` | built | dragon kit | dragon heartstring, leather |
| `peruvian_vipertooth` | built | dragon kit | dragon heartstring, leather |
| `romanian_longhorn` | built | dragon kit | dragon heartstring, leather |
| `swedish_short_snout` | built | dragon kit | dragon heartstring, leather |
| `ukrainian_ironbelly` | built | dragon kit | dragon heartstring, leather |

### 4.2 Placeholder rigs — none remain

Until 2026-09-16, 82 creatures (80 definitions carrying `"_comment": "PLACEHOLDER box rig …"`, plus
the bespoke `hidebehind` and `runespoor`) were drawn as six to nine flat-shaded boxes from
`tools/creature_gen.py`. All 82 were rebuilt in five waves, each creature from its own
`tools/<id>_model.py`:

| Wave | Built on | Creatures |
|---|---|---|
| 1 | `tools/rigkit.py` | unicorn, centaur, kneazle, crup, nundu, griffin, manticore, demiguise, acromantula, troll, puffskein, pygmy_puff |
| 2 | `bodies.quadruped`, `tools/lizard.py` | erumpent, graphorn, chimaera, sphinx, qilin, reem, tebo, zouwu, wampus_cat, matagot, jarvey, knarl, moke, salamander, murtlap, nogtail, dugbog, hodag |
| 3 | `bodies.biped` | clabbert, erkling, gnome, imp, leprechaun, maledictus, porlock, pukwudgie, red_cap, rougarou, giant, yeti, hidebehind |
| 4 | `bodies.bird`, `wing_pair`, `tools/winged_horse.py`, `tools/insect.py` | abraxan, aethonan, granian, snallygaster, thunderbird, fwooper, golden_snidget, jobberknoll, diricawl, billywig, doxy, fairy, glumbumble, swooping_evil |
| 5 | `bodies.serpent`, `splay_leg`, `sphere`, `tools/fish.py`, `tools/crab.py` | grindylow, hippocampus, kappa, kelpie (+ `kelpie_disguise`), merperson, plimpy, ramora, shrake, ashwinder, horned_serpent, sea_serpent, runespoor, boggart, bundimun, lethifold, lobalug, pogrebin, toad, flobberworm, horklump, blast_ended_skrewt, chizpurfle, fire_crab, mackled_malaclaw, quintaped |

`rigkit.emit` refuses fractional cube sizes, animated bones the rig does not have, one-shot clips
nothing can trigger (only `attack/strike/bite/lunge`, `hit/flinch`, `groan/hiss/howl/call/song` and
`gaze` have callers), a declared sheet that differs from the skin, and any texel `uv_check` finds
unpainted; it writes the glowmask from the final skin or deletes a stale one. `tools/` is gitignored,
so the generators live on disk only; the first run of one over a skin another tool wrote needs
`--force`, after which it re-runs byte-identically.

Changes outside the art:

- **The Unicorn's hitbox is 1.4 x 1.6**, a vanilla horse's, up from the 0.95 x 1.25 bulk bucket a
  horse drawn at true proportion does not fit.
- **Two player forms were refitted to their new rigs:** `centaur_default` (`modelScale` 1.570 ->
  1.040) and `merpeople_water` (0.9 -> 0.997), both with aspect 1.0. `FormRigScaleTest` now covers
  the merfolk form too.
- **Stale glowmasks were the one shipped defect.** `GeoRendererHelper.applyGlowIfPresent` lights a
  creature whenever `<id>_glowmask.png` exists, sampled through the new UVs; wave 1 left six old
  masks in place. `GlowmaskParityTest` now requires every mask to match its skin.
- **The Kelpie no longer glows at all.** GeckoLib derives the emissive texture from the current one,
  so a glowing Kelpie in disguise looked for a `kelpie_disguise_glowmask.png` that never existed.
- **`RigMarkerConsistencyTest` is retired**, as its javadoc asked once the backlog was empty.
  `CreatureRigGuardTest` replaces it: no placeholder marker anywhere (`creature_gen.py` re-emits it),
  and every definition's rig, animation and skin exist and agree.

The roster was opened on 2026-12-25: spawning, eggs and rigs no longer disagree. See 4.1.

### 4.3 Named limitations

- **The Obscurus drops nothing.** It is a parasitic magical force that disperses rather than dying,
  and no item exists for it to leave. Deliberate, not an oversight — but it does mean killing one is
  materially unrewarded.
- **The Basilisk stand-in is fixed; the Werewolf's cannot be, and is now a design instead.** The
  Basilisk's emerald was standing in for a venom fang — `basilisk_fang` is a registered item and now
  drops, with leather still standing in for the hide. The Werewolf has no material at all: canon
  names none, and inventing one would mean a new item in the middle of an uncommitted item-model
  migration. So its drop is deliberately not a material — a werewolf is a cursed person, and it
  leaves torn robes, bones and the coins in their pocket. A canon werewolf material remains open.
- **Eleven creature materials were registered and unobtainable in survival.** Fixed by giving their
  creature a loot table: `acromantula_venom`, `demiguise_hair`, `murtlap_essence`, `occamy_eggshell`
  and `basilisk_fang`. Four more (`erumpent_horn`, `thunderbird_tail_feather`, `troll_whisker`,
  `wampus_cat_hair`) *were* reachable through their bestiary harvest rules but their creatures had
  no loot table at all, so killing one dropped nothing; they now drop a common part while the rare
  material stays behind its study gate. The last two, `veela_hair` and `white_river_monster_spine`,
  have no creature in the mod at all and are now in the `hidden_wizarding_cache` chest table.
- **Four of the eight wand cores had no source.** `veela_hair`, `troll_whisker`, `wampus_cat_hair`
  and `thunderbird_tail_feather` are each consumed by ten wand recipes and could not be obtained, so
  half the wand catalogue advertised a core nobody could hold. All eight are now reachable, and
  `CreatureMaterialObtainabilityTest` fails the build if one stops being.
- **The Hippogriff bows** (fixed): bow etiquette is implemented in `HippogriffEntity` (respect list saved).
- **The eight extra dragon breeds are on the roster now.** They were held back for a loot table and
  for the argument that "an alpha slice of twenty is not a slice". They have loot, and the count
  argument does not survive contact with what they are: one family sharing one implementation, not
  eight unrelated creatures.
- **Thirteen creatures ship bond profiles.** `niffler`, `bowtruckle`, `mooncalf`, `hippogriff`, `thestral`,
  `phoenix`, `unicorn`, `demiguise`, `griffin`, `graphorn`, `kneazle`, `owl` and `occamy` have
  `creature_bonds/*.json`; every other creature has no profile and does not bond. The earlier nine-profile count
  in this document was a snapshot from before the last four profiles were added.
  Adding one is a datapack file and no Java (see 4d), so this is a content gap rather than a
  technical one.
- **A bonded creature is not protected from anyone but its owner.** The betrayal penalty only reads
  the owner's blows, so another player can kill a companion without the bond noticing. There is no
  ownership check on damage at all; that is a multiplayer question this pass did not open.
- **No creature has a sound of its own.** All 103 creature sound events play vanilla samples, and 90 creatures
  have no voice at all (`BEAST_RENAISSANCE.md` §1.1; own audio is milestone BR-6).

### 4.4 Choranaptyxis — the one creature whose hitbox changes size

The Occamy grows or shrinks to fill the space it is in, and since this pass that is true of its
**box** as well as its picture.

**What it was.** `OccamyChoranaptyxis` wrote a render-only synced float that a bespoke
`ScaledBeastRenderer` applied to the rig's `root` bone. Its own javadoc said "the hitbox never
changes (registry-frozen)", which made a grown Occamy a large image around a small body: it blocked
nothing, reached no further, and fit everywhere it fit before. The trigger could barely fire either
— it needed an attack target *and* three air blocks straight above its head, so indoors, in a fight,
it never moved at all. Width was never measured, so it could neither squeeze through a gap nor be
boxed in.

**What it is.** One number, `Attributes.SCALE`, driven through `GenericBeastEntity.applySizeScale`:

- vanilla recomputes the bounding box from `getScale()` and calls `refreshDimensions()` itself when
  the attribute changes;
- GeckoLib's `GeoEntityRenderer.scaleModelForRender` already multiplies the model by the same value,
  so the renderer needs no support at all — `ScaledBeastRenderer`'s bone hack is deleted and the
  class is now `TintedBeastRenderer`, named for the one thing it still does;
- the modifier is `ADD_MULTIPLIED_BASE`, so it composes with the base scale `BondBreeding` writes
  for a juvenile rather than overwriting it.

It measures the space by probing candidate sizes against `Level.noCollision` and taking the largest
that is actually free, so it can never inflate into a wall. `applySizeScale` refreshes dimensions by hand:
vanilla's own refresh runs during the entity tick, so without it the creature carries the old box
for up to a tick after deciding it has a new one — found by `ChoranaptyxisTests`, which asserts the
box rather than the number. Shrinking runs 3x faster than growing:
being crushed is a need, swelling is a display. Range is `0.35`–`2.2` of a 1.7 x 1.9 body — 0.6 x
0.67 boxed in, through a one-block hole, and 3.7 x 4.2 roused in the open.

Open, and deliberately not done here:

- **`DragonRenderer` still carries the same defect.** It has its own render-state scale ticket doing
  model-only bone scaling for breed size, so a big breed's box is the same as a small one's. Ten
  creatures, the identical fix, and its own pass.
- **Growing back into tight geometry can still suffocate.** The probe stops the Occamy growing into
  a wall, but a player who builds a wall around a large one has boxed it in; it shrinks to its floor
  within four ticks and then suffocates like any other mob in a block. Vanilla has the same problem
  with elytra and does not guard it either.
- **Nothing tells the player the size is meaningful.** There is no cue that the creature in front of
  them is at its maximum, or that a corridor is what is keeping it small.

### 4.5 Placement facing — two bugs that looked like one

Reported together: the duelling dummy and the study lectern both faced a fixed direction however
they were put down. They had nothing in common except the symptom.

**The study lectern had no facing at all** (it was the spell teacher then; the block id is still
`spell_teacher`). It extended `Block`, its blockstate had a single `""`
variant, and its model is a lectern with a *tilted reading surface* — so every one placed had its
desk tilted north. It is a `HorizontalDirectionalBlock` now, `FACING` is
`getHorizontalDirection().getOpposite()` (the reader's side, matching vanilla's lectern and
`OccamyEggshellBlock`), and `rotate`/`mirror` come free from the superclass, so a structure block or
a rotated `/clone` turns one correctly.

Its model tilt was also the wrong sign. A positive X rotation raises the *north* edge, which points
the desk away from a reader standing on the `FACING` side; vanilla's own lectern desk uses `-22.5`.
Invisible for as long as the block had no facing and all of them pointed one way.

**The dummy's placement code was correct and could not work.** `DuellingDummyItem` had always
computed `placerFacing.getOpposite().toYRot()` and handed it to `Entity.snapTo` — which writes
`yRot` and `xRot` only. A `LivingEntity` is *drawn* from `yBodyRot`, and the tracking that brings
`yBodyRot` toward `yRot` lives in `LivingEntity.aiStep`'s goal handling, which never runs on a mob
that registers no goals. So the dummy's `yRot` was right and its rendered body was south, always.
`DuellingDummyEntity.setFacing` now carries the angle into `yBodyRot`, `yHeadRot` and both
previous-tick values (without the latter the first frame renders a spin from south), and
`readAdditionalSaveData` re-applies it from `yRot`, because `yBodyRot` is not saved and a reload put
every dummy back to south.

`PlacementFacingTests` drives the real use path from a player looking along each of the four
cardinals and asserts the **rendered** rotation. An assertion on `yRot` would have passed against
the bug — which is the whole reason the bug survived to be reported.

### 4.5a The spell teacher was a shop

Learning a spell used to mean walking to a lectern, opening a catalogue of every spell you were
eligible for, and paying 58 Knuts. That is a generic RPG trainer, and it quietly undercut four
systems the mod already had: skill-web keystones that grant spells as earned progression,
proficiency as the mastery curve, and the heritage / profession / mastery-tier gates — all of which
were reduced to shelf labels on a price list.

**What was removed.** `SpellTeacherScreen`, `ClientSpellTeacherState`, both teacher payloads,
`ModNetworkTeacher`, `SpellLearningService.buildOffers`, `SpellOffer`, `tuitionFor`,
`StatEffects.tuitionCost` / `tuitionMultiplier`, and the config keys `spellTeacherRequirePayment`
and `spellTeacherLearnCostKnuts`.

**What was not.** `SpellLearningEligibility` is untouched and still owns every gate;
`SpellLearningService.tryLearnSpell` still writes and syncs. Only the trigger and the price changed.

**What replaced it.** A `spell_source` data component on an item, shipped on two of them:
`standard_book_of_spells` — the first canon stub promoted out of `CanonItemRegistry` — which survives
being read, and `torn_spell_page`, which is spent by a successful read and only by a successful one.
Reading either is a 60-tick channel that runs eligibility twice, once to open and once to teach.
Sources are found: `SpellbookLootModifier` rolls one spell from a per-modifier pool into village
houses, stronghold libraries, woodland mansions and (as pages) ruins and mineshafts, and
`hidden_wizarding_cache` carries a guaranteed book. The block survives as
the **Study Lectern** — same id, same model, new job: a wizard who knows a spell can spend an ink
bottle to write a blank book into a copy, which is how a spell spreads on a server after the first
copy is found.

**KNOWLEDGE moved with it.** Its only consequence was the tuition discount, which had nothing left
to discount. It is now a study-rate multiplier (1.00 → 1.50 at KNOWLEDGE 100) read by
`SpellProficiencyTracker`. The floor is 1.0, never below: a stat nobody trains directly must not
penalise the player who has not ground out the four systems it derives from.

**Still open.** The coin sink this removed has not been replaced — see §5f.

## 4g. Creature ecology — added 2026-10-06

`CREATURE_ECOLOGY.md` §9 lists what the layer does not do yet: the Dementor declares an ecology but runs no goal;
`burrowing`/`climbing` are descriptive; five stimuli are not raised; ecology state is not saved (home and hunger reset
on reload). 78 of 103 creatures still have no natural habitat and 89 no own sounds (`CREATURE_QUALITY_MATRIX.md`).
Sample Niffler and Hungarian Horntail field-note lines were checked in-client on 2026-12-14 at GUI scales 3 and 4; the full creature roster has not had a content/layout pass.

## 4b. Bestiary

**Redesigned 2026-10-07 as the Magical Naturalist's Field Journal** (`BESTIARY_FIELD_JOURNAL.md`). The tier rule below
is unchanged; what changed is how a page shows it. Five showcase creatures have bespoke plates; the rest fall back to
their live model or shared icon. `UNKNOWN` entries are hidden from tab lists and search, and `openAt`/entry navigation
cannot open them; the first silhouette appears at `ENCOUNTERED`. Niffler and Hippogriff now have signatures.
Still open: bespoke plates for the rest of the roster, keyboard page scrolling, and a full-roster content/layout review.
The 2026-12-14 live-client smoke check covered the index, unknown/encountered entry paths and sample pages at scales 3 and 4.

**A page fills the way a naturalist's notebook does — never by killing.** Reworked 2026-09-17. The rule is
[`bestiary/EncounterRule.java`](../src/main/java/at/koopro/wizardsandbeasts/bestiary/EncounterRule.java)
(`EncounterRuleTest`):

| Tier | Earned by | Page shows |
|---|---|---|
| `UNKNOWN` | — | no entry, page or silhouette |
| `ENCOUNTERED` | seeing it within 12 blocks (it must be visible to you), being attacked by it, or killing it | silhouette, grade, classification, short lore, habitat, size |
| `OBSERVED` | 30 s of calm watching within 16 blocks, in sight, not having hurt it in the last minute | behaviour, diet, threats |
| `STUDIED` | the profile's study act — feeding, handling, picking up what it shed, earning trust — or 5 min of watching for a creature that asks for nothing more | full lore, magic, weaknesses, how to approach it, materials and how each is had, its place among wizards |
| `KNOWN` | witnessing its signature behaviour or winning its trust — or 20 min of watching for a creature with none | the signature line |

Killing is only ever an encounter. `encounterTrigger` no longer decides depth; only `MANUAL` still means
"nothing automatic touches this page". The Magizoology skill's category bonuses now speed up watching.

Tiers were renamed from `UNDISCOVERED → SIGHTED → ENCOUNTERED → STUDIED → MASTERED` with the same indices.
Saves are written by index (`tier_levels`); old name-keyed saves load with every page at the same depth. A
datapack may still write `UNDISCOVERED`, `SIGHTED` or `MASTERED`; an old `ENCOUNTERED` now means the new tier 1.

**Every entry has a profile** — Ministry division (Beast, Beast by choice, Being, Spirit, Unclassified),
diet, behaviour, interaction rules, materials, relationship with wizarding society, study acts, signature — and
says how much of it is canon (`CreatureProfileDataTest` checks every materials claim against the loot table,
creature definition, bond profile or harvest rule that makes it true).

Known limitations:

- **Most entries use live-model or shared-icon plates rather than bespoke art.** Five showcase creatures
  have hand-painted plates; the remaining roster still needs its own illustration work.
- **Profiles for obscure creatures are thin.** Where canon says little (Rougarou, Hodag) the page says so
  (`basis: gameplay`) rather than inventing; several diets read "Unrecorded".
- **A signature exists for five creatures** (Bowtruckle, Demiguise, Mooncalf, Phoenix, Unicorn). Every other
  page is completed by long watching, which is slow on purpose.
- **Pages are not scrollable by keyboard**, only by mouse wheel over the detail pane.
- **Ministry classification renders as repeated `X` in every language**, which is how canon writes it;
  category, size and tier labels are translated.
- Entries whose creature has no `entityType` can never be reached at all. `toad` was in that state
  and is fixed; nothing else ships without one.

## 4f. Creatures as wildlife — reworked 2026-09-17

Seven creatures were given the behaviour their lore describes; the shared pieces are datapack abilities
(`creature/ability`) and pure rules (`creature/wildlife/WildlifeRules`, `WildlifeRulesTest`), so other
creatures can use them from JSON.

| Creature | Now |
|---|---|
| **Demiguise** | Invisible while any player within 16 blocks looks straight at it (`watched_invisibility`); sidesteps anyone walking straight at it (`foresight`), so only an unpredictable approach reaches it; reached, it gives a tuft of hair (`groomable`) and its page is complete; sheds a tuft about once a day where it rests; rare, alone, in jungle and dark forest. Killing it yields nothing. |
| **Unicorn** | Keeps away from anyone within 12 blocks who is not quiet (sneaking), empty-handed and already familiar with unicorns (`OBSERVED`); flees unicorn slayers and badly corrupted wizards from 24 (`wary`). The right person can comb loose a hair once a day (`groomable`), which completes its page. Sheds hair where it grazes. Killing one yields nothing, stains the killer (15 dark corruption, per ruling C-6) and marks them — no unicorn lets them near again (`slayer_curse`). Rarer, in old birch and dark forest; now on the alpha roster. |
| **Phoenix** | Is reborn instead of dying: a killing blow sets it alight and it rises as a chick that grows back over five minutes; only the void or a command ends it. Loyalty is the bond system (`creature_bonds/phoenix.json`): killing something that just hurt a phoenix earns its notice, calm company deepens it, one blow breaks it. At 60 it weeps healing tears over its badly hurt person, at 80 it gives feathers, at 90 it follows. Sheds a feather about once a day. Avoids whoever last hurt it. |
| **Mooncalf** | A wild mooncalf is burrowed — unseen and still — except under a full moon, when the herd walks to its centre and dances; watching the dance completes its page. At dawn each dancer leaves dung. It scatters from anyone who comes at it upright. A kept (bonded) mooncalf lives above ground. Killing one yields nothing. |
| **Bowtruckle** | Settles on the nearest tree (wandwood first) and stays within 10 blocks of it. Breaking that tree's logs or leaves sets every bowtruckle living there on the culprit for 30 s: a scratch and a moment's blindness. Its bonded wandmaker is spared. |
| **Niffler** | Goes for gold before stones and coin, and those before anything else shiny, nearest first among equals. Spawns in badlands (in dark places, as it always would have — it had a placement and no biome). A niffler loaded from disk no longer brings a new litter with it every time its chunk loads. |
| **Werewolf** | The creature is only out on a full-moon night; when the moon sets it leaves (no drops). Its bite — or a transformed werewolf player's — passes on lycanthropy to a human (Wizardkind) player: they become a Bitten werewolf, keeping POWER, inventory, skills and training; their first change waits for the next full moon (`werewolfBiteInfects`, on by default). |

Still left:

- **Other creatures keep their old AI** (wander, avoid or attack by temperament). The abilities above are
  available to them from JSON; none has been applied beyond these seven.
- **The mooncalf dance leaves no crop patterns**, and the herd gathers only among mooncalves that are loaded
  together.
- **A demiguise is found by glimpses**: it can be observed only while nobody is looking straight at it, which
  makes its `OBSERVED` tier slow; catching it or finding its hair skips ahead.
- **Harvest rules are still kill-gated** for troll whisker, erumpent horn, thunderbird tail feather, wampus cat
  hair and prime heartstring (rare, tier-gated, not guaranteed). Golden snidget feather and thestral tail hair
  still drop on a kill, although canon protects the snidget; both are flagged here rather than changed.
- **Werewolf curse has no cure**, as in canon. `/wandb player heritage condition clear <player>` is an operator's eraser, not a remedy the world offers.
- **No animation for rebirth, grooming, the bowtruckle's attack or the demiguise's sidestep** beyond particles
  and sound; the rigs have no such clips.

## 4c. Skill web and spell power

`SKILL_TREES` ships `ENABLED`; `PROFICIENCY` stays `PREVIEW` until the curve is balanced.

**Refund is not admin-only and is not a stub.** `/wandb skill respec` carries no permission gate and
no cheat requirement: it clears every allocated node and refunds `pointCost × level` for each, strips
the ability grants those nodes sourced, and re-syncs. `/wandb skill reset <player> [node]` is the
admin form. A player cannot soft-lock themselves out of the web. The skill screen's footer now
advertises the respec command once any point has been spent, since the only real gap was that
nothing ever told a player it existed.

**The filler purge landed 2026-09-09.** The web went from **168 nodes, 100 of them carrying a
`skill.wizards_and_beasts.filler.minor_*` display key, to 107 nodes with 30 pathways.** What was
wrong was not the node count on its own: 41 of those 100 paid a raw attribute, so the cheapest thing
a player could do with a point was buy the fourteenth +0.5 max health. The design sheet
[`SKILL_WEB.md`](design/magic/SKILL_WEB.md) carries the chain-by-chain account; the parts that matter here:

- **No small node may grant an attribute**, enforced by
  `SkillNodeJsonTest.noSmallNodeGrantsARawAttribute`. Pathways pay in their region's own currency —
  harvest luck, beast resistance, misfires, curse damage — because an attribute is the only effect
  type with no theme attached and therefore the only one that can be pasted onto a connector without
  anybody deciding what that connector is for.
- **Every `<spell>_unlock` node teaches its spell**, enforced by
  `SkillNodeJsonTest.everyUnlockNodeTeachesItsSpell`. The three DARK_ARTS nodes that shaved a
  cooldown while wearing an Unforgivable's name now teach it; knowing a spell and being allowed to
  cast it are separate data, so `AvadaKedavra`'s PROFICIENT-on-both-Imperio-and-Crucio requirement
  still holds and `Module.DARK_ARTS` still ships disabled.
- **`legilimency` was renamed `occlumency`** and grants the defence half of the mind-magic pair. The
  old node granted Dark Arts damage and had nothing to do with Legilimency, which every wizard
  already holds through `PlayerStatusAbilityGrantSource`.
- **Existing saves are refunded at login**, not stranded: `PlayerSkillData.CURRENT_VERSION` is 4.
  A saved allocation names deleted node ids, and `respec` can only refund what `SkillTrees.byId`
  still resolves, so without the bump those points would be neither spent nor recoverable.

Known limitations:

- **Node tooltips derive their effect lines from the `effects` data, not from the `description`
  prose.** That is the fix, not the limitation — the limitation is that one declarable effect type,
  `ability_refinement`, reaches no consumer: `AbilityModifiers` aggregates it correctly and no
  ability implementation reads the result, so a node using it would cost points and change nothing
  and render no line for it. `SkillNodeJsonTest` fails the build if a shipped node declares it, and
  none do. Wiring a consumer means choosing which ability an axis means something for, and inventing
  that mapping to close a checkbox is the same mistake as mapping wand `spell_modifiers` onto
  `SpellCategory`. (`learn_spell` was wired 2026-08-22 and `grant_ability` 2026-09-09; both ship.)
- **The tooltip shows what the *next* level buys on a partly-allocated node**, and the total on a
  maxed one. It does not show both at once.
- **`passive_attribute` only wires three attribute ids** (`max_health`, `movement_speed`, `armor`).
  Any other is inert; a test now enforces that none ship. 14 nodes use it, all notables where
  toughness is the fantasy — it was 55 before the purge.
- **Spell power is `PREVIEW`-grade tuning, not balance.** The formula and its bounds are locked by
  `SpellPowerTest` and documented in [`DEVELOPER_REFERENCE.md`](dev/DEVELOPER_REFERENCE.md); the numbers
  in it are provisional. Proficiency at zero still lands a freshly-learned spell at 0.65×, which is a
  tuning decision inherited from `ProficiencyScaler` and not yet revisited.
- **The spell detail panel's power readout excludes the situational channel** — wand corruption,
  allegiance, dark corruption, vocation, Niffler happiness and player stats are resolved server-side
  at cast time and the client cannot know them. The panel says so on its last line, and under-reports
  rather than over-reports.
- **Two proficiency systems still coexist in the data.** The `Proficiency` enum tier (NOVICE /
  PROFICIENT / MASTERED at 0 / 50 / 200 successful hits) still drives display, gating and sound
  pitch; the float `spellProficiencies` curve (+0.002 per hit, so 500 hits to 1.0) is the only one
  that touches damage now. The two disagree about what "mastered" means, and unifying them is
  outstanding.

## 4d. Creature bonding

**Thirteen creatures form a relationship with a player, and the layer they use is datapack-driven.**
The original extraction described in this section first shipped for four users; that count is historical.
The current profiles are `niffler`, `bowtruckle`, `mooncalf`, `hippogriff`, `thestral`, `phoenix`,
`unicorn`, `demiguise`, `griffin`, `graphorn`, `kneazle`, `owl` and `occamy`.

Bond progress is visible for companions in the Menagerie and the character-sheet Beasts tab: both show a numeric
level and a progress bar. The former claim that no screen displayed bond level was stale; the UI does not yet have
a dedicated regression test.

### How a species opts in

A creature bonds **if and only if** `data/wizards_and_beasts/creature_bonds/<id>.json` exists. There
is no `bondable` flag in Java. For the ninety-six data-driven creatures that means adding the
relationship layer costs one datapack file and no code at all: `GenericBeastEntity` implements the
interface for all of them, and a creature with no profile pays nothing but a null check.

Bespoke entity classes (`BowtruckleEntity`, `MooncalfEntity`, …) each supply three things — a
`BondState` field, a synched bond accessor, and calls from `tick`/`mobInteract`/`hurtServer`/save —
and inherit the rest as interface defaults.

| File | What it is |
|---|---|
| `BondProfile` | the species' numbers: feeds, thresholds, milestones, gift, breeding |
| `BondFeed` | one item it accepts, what it is worth, how long it is full afterwards |
| `BondGift` | what a bonded creature hands over while alive, and how often |
| `BondBreeding` | how it raises young |
| `BondState` | per-creature storage: owner, level, timers, juvenile growth |
| `BondableBeast` | the behaviour, as interface defaults |
| `FollowBondedOwnerGoal` | follows the owner past `followThreshold` |

### What bonding is *for*

Every creature material used to be reachable exactly one way — kill the creature — which made a
relationship strictly worse than no relationship. Two mechanics invert that:

- **Gifts.** A bonded creature produces its material on a cooldown, indefinitely. A Bowtruckle hands
  over wandwood saplings, a Mooncalf its dung, a Hippogriff feathers, a Phoenix its feathers (§4f).
- **Breeding.** Two bonded Mooncalves or Bowtruckles, fed the breeding item, produce a juvenile that
  inherits part of its parents' bond and grows to full size on a timer.

Juveniles are the **same** `EntityType` shrunk through `Attributes.SCALE` rather than a registered
baby variant — an `EntityType` is frozen registry data, so a real baby species would be a
registration, a renderer, a spawn egg and a save-compat story each. `SCALE` drives the hitbox too,
so a calf is genuinely small rather than looking it.

### The Niffler migration

The Niffler's numbers moved into `creature_bonds/niffler.json` **unchanged** — diamond 20 / gold
ingot 15 / nugget 5 on 120/60/30-second cooldowns, milestones at 20/50/80/100, follow from 50,
bestiary `KNOWN` (then `MASTERED`) at 80 — and the NBT keys are byte-identical, so existing worlds keep their
Nifflers' owners and bonds. `BondProfileDataTest` asserts each of those numbers against the file, so
the migration cannot drift. Its pouch, pocket-carry, theft and peek are untouched.

Two things did change, both fixes:

- **`getBondLevel()` now reads the synched value.** It returned a server-only field, which is 0 on
  every client, so `NifflerPocketLayer`'s `>= 100` gate could never open. The value had been synced
  since the entity was written and nothing was reading it.
- **Crossing a milestone now says so**, through a toast. The four milestones previously fired an
  event and told the player nothing.

### Known limitations

- **`MagizoologyXPEvent` still has no listener.** Bond milestones post it, as they always did, and
  nothing consumes it — the XP is a hook, not a system.
- **A juvenile is a scaled adult in every other respect.** It has adult health and adult AI, and its
  only juvenile behaviours are being small and not producing gifts.
- **Breeding has no pathing toward a partner.** Both parents must already be within
  `partnerRange`; they will not walk to each other the way vanilla animals do.

## 5n. Wizarding education — skill webs reworked 2026-09-17

The five branches the brief named (Spell Mastery, Dark Arts, Wandlore, Magizoology, Herbology) plus Alchemy
were rewritten so a node buys something nameable. What that means, and what is still missing:

- **84 nodes, down from 107, and none of them filler.** The 34 `*_path_N` connectors are gone — "Bench
  Discipline" ×7, "Wandwork" ×6, "Greenhouse Rotation" ×7, "Field Handling" ×5, "Dark Practice" ×4 all printed
  the same sentence as their siblings. Deleting node ids means `PlayerSkillData.CURRENT_VERSION` is now 5, so
  **every existing character's points are refunded at their next login** and the webs must be re-spent.
- **Ten new effect stats, each with a live consumer**: wandlight reach (`LumosFieldEffect`), ward integrity and
  lifetime (`Protego`), wand allegiance grip (`WandAllegianceService.onDefeat`), creature trust
  (`WildlifeWorld`), gentle harvest (`BestiaryHarvestLootModifier`), curse control and Trace discretion
  (`SkillSystemAPI.applySkillModifiers`, `CastSurvey`). A `dark_study` effect accrues dark corruption at
  allocation, which purity-sensitive creatures and the character sheet already read.
- **Defence lives inside Spell Mastery** as a line (Protego → holding the charm → shield control → Finite
  Incantatem → the Patronus), per the ruling. There is no sixth branch.
- **Dark Arts buys knowledge, control and consequence, never damage.** Curse control lowers a Dark cast's
  misfire and nothing else's; discretion narrows how far a cast is noticed, clamped at 60% so a crowd at your
  elbow always sees; every curriculum node accrues corruption that no respec gives back.
- **Canon is separated from invention on every node.** A node declares `provenance` — a citation, or
  `modAdvancement` — the tooltip prints it, and `SkillNodeProvenanceTest` fails a node that claims an
  attestation its taught spell does not have.
- **The tooltip answers the five questions**: what it is, what it means (lore), what it does (effects), what it
  needs (prerequisites) and what it opens (leads-to), plus the worked example and the provenance line.
  Unlocking gives a toast naming the effect, one quiet chime and twelve motes.
- **Known gaps.** Breeding has no mechanical hook, so Magizoology stops at handling, harvesting and habitats.
  Wand *making* is still Ollivander's shop rather than a skill line, and there is no wand-repair node because
  the mod has no broken-wand state to mend. `wand_appraisal` and `wandlore_figures` now **gate** wand tooltip
  detail that used to be free on Shift — intentional, and the one change here a returning player will notice
  as a loss. Alchemy still pays partly in utility cooldown percentages, because the brewing pillar exposes
  only `potion_potency` as a knob.

## 5m. Heritage as identity — reworked 2026-09-17

Heritage answers "who is this character", not "which race did you pick". The rework, and what is still missing:

- **No heritage grants a bonus for being itself.** Wizardkind is the baseline and carries nothing; the only
  attribute modifiers left describe bodies canon describes as physically different — a giant's size and hide, a
  centaur's frame, the small stature of goblins and house-elves. Everything else a heritage means is a **named
  trait** with a sentence, sorted into Traits / Magical affinities / Special characteristics
  (`HeritageTraits`), and that is what the selection screen and the character sheet print. The old stat block
  (POWER band, Health ±, Speed %, Armour ±) is gone from both.
- **Blood status buys nothing.** Pure-blood, half-blood, Muggle-born and wizard-raised all roll POWER on one
  band (20–85, `PowerBandTable`); blood purity is a prejudice in canon and is now culture and standing here.
  The **Squib** keeps the one real difference: 0–10, no growth, no wand, no casting.
- **Lycanthropy and the Obscurus are conditions** (`MagicalCondition`, `ConditionOrigin`), carried on top of a
  heritage and a lineage rather than replacing them. A bitten wizard keeps their family, their POWER roll and
  their training; the condition adds traits, decides the body, and — for the Obscurus — seals wandwork.
  Existing saves migrate on load: a Werewolf or Obscurial record becomes Wizardkind (half-blood, because the
  real lineage was never recorded) plus the condition (`PlayerHeritageDataMigrator`, data version 2).
- **A character may begin with a condition.** The selection screen offers "No condition" plus every origin the
  chosen lineage could carry. The randomiser never rolls one, and an Obscurus is refused to a Squib.
- **Known gaps (updated 2026-10-14).** The seven gated peoples remain unselectable. All carry live mechanics
  (`HERITAGE_IDENTITY_STATUS.md`): the house-elf is the complete reference (service bond, summons, freedom by a
  garment, wandless elf magic, practice towards professions); goblins pay a smaller Gringotts commission; Veela
  allure, merpeople water breathing and giant hide resistance are wired; centaurs read the stars from the wheel.
  Still description-only: `goblin_craft`, `forest_law`, `mermish`. The VEELA, GIANT, CENTAUR and MERPEOPLE skill
  webs have no nodes.
- **A condition is not broadcast.** Other clients see the form a condition puts a player in, never the
  condition itself — Lupin kept his from a castle full of people for a year. Heritage appearance entries may be
  keyed by condition, and those resolve server-side only.
- **Heritage professions pay identity stats since 2026-10-06** — one `GameplayStat` per trade, read where the
  web's own bonus is read (`ProfessionNode`). The shared formula (combat cooldown, and +max health for
  Wizardkind) is gone; old modifiers are stripped at the next login.
- **Professions dropped the six condition nodes** (werewolf Tracker/Pack Master/Alpha, obscurial
  Channeler/Conduit/Harbinger): a curse is not a career. Anyone who had one keeps the points, not the node.

## 5. Spellcasting

- **33 spells ship** — 27 datapack JSON under `data/wizards_and_beasts/spells/` plus 6
  bespoke Java in `spell/impl/` (`avada_kedavra`, `expecto_patronum`, `imperio`,
  `obscurus_grasp`, `obscurus_surge`, `protego`). The canon roster in
  [`SPELL_CORPUS_ROSTER.md`](design/magic/SPELL_CORPUS_ROSTER.md) lists 154; the remaining 121 are unwritten.
- **The loadout is four slots.** Arrow keys pick a slot, `G` opens the full assignment menu.
  A wizard who knows thirty spells still casts from four.
- **The spell wheel arms the active slot, it does not bypass it.** Hold `X`, sweep to a spell,
  release: that spell is assigned into whichever of the four slots is currently active. This is
  a fast way to change what the slot in your hand contains, not a fifth slot — releasing in the
  dead centre cancels and keeps what you had. It shows only spells you have learned that your
  heritage may equip; the server re-checks on arrival and wins any disagreement. Obscurial
  abilities are absent on purpose: they ride the ability wheel (`V`), not the spell loadout.
- **Reject feedback is one short line, not voice or animation.** A refused cast plays the denied
  sound and shows the reason for ~3 seconds — on the spell HUD when it is visible, on the action
  bar when it is not, never both. There is no failed-cast animation.
- **Two refusals still speak for themselves and are not on the HUD.** An unmet spell requirement
  and a Gamp's Law violation compose their own text from live state, so they go to the action bar
  with a specific sentence instead of a generic HUD line. That is deliberate: "Requires Stupefy at
  Adept" beats "requirement not met".
- **Cooldown display is client-predicted.** The sweep interpolates against the span the client
  observed when the cooldown started; a server stall can make it hold rather than spring back.
  The server is authoritative — a sweep that looks finished can still refuse.
- **Per-spell VFX is authored per spell.** Cast sound is data-driven (`sound` block) and so is the
  particle look (`vfx` block: `trail`, `impact`, `trailDensity`, `impactCount`). All 27 shipped spells
  declare one. Before this, `ModParticles.typeFor` picked a particle from the spell's *family*, so
  every spell in a family drew the same shape and differed only in hue — Stupefy and Expelliarmus were
  the same red bolt twice. An absent block still falls back to the family look, so a datapack spell
  that authors nothing is unchanged. See §8 of [`SPELLS.md`](design/magic/SPELLS.md) for the plug points.
- **Particle counts are capped in the codec**, not trusted: 48 per impact burst, 6 per trail tick.
  Trails are client-side; impact bursts go through `sendParticles` and cost the server too.
- **A wand hold belongs to the spell it was pressed for.** Switching the active spell mid-hold ends
  the hold; with the button still down the wand simply starts a fresh one for the new spell, so a
  Protego, Bombarda or Flipendo charge restarts rather than carrying over. A release that races the
  switch casts nothing.
- **A beam stops the moment its release would be refused.** Silenced (Langlock, Finite's interrupt),
  drunk, barred from wands, or on the global cooldown: the channel ends instead of running on. The
  random refusals — mental misfire, Obscurial fizzles — are still rolled once, at release.
- Beam styles are still family-generic — only trail and impact are per-spell.
- Spell sounds are the mod's own (2026-12-16, `documentation/dev/AUDIO_KIT.md` "Spell voices"): every castable
  spell but Aguamenti casts with a self-made voice, hits sound by kind, the caster hears a hit confirmation and a
  bolt passing close whizzes. Still vanilla: Aguamenti's splash and the Obscurus pair.

## 5b. Broom flight

- **The rider's client flies the broom; the server keeps the consequences.** This is vanilla's own
  contract for a ridden vehicle (`Player.isClientAuthoritative()` is true, and the server's position
  and rotation are overwritten from the client every tick), and the mod now follows it instead of
  simulating the flight on both sides at once. The old arrangement did not make the server
  authoritative — its result was snapped away regardless — it only gave it a second, wrong opinion
  built from input that arrives on change or every ten ticks, and that opinion still charged
  durability, dealt crash damage and played crash sounds for walls the rider never touched. Impacts
  now travel as a report from the side that actually saw them, checked and rate-limited on arrival.
- **Boost is counted once, on the server.** Its two counters are synched entity data, so both sides
  counting their own copy meant the server's stale count was broadcast over the client's prediction
  and a firing boost visibly stuttered.
- **Other players' brooms are interpolated, not re-simulated.** Onlookers used to run the full flight
  model against input they did not have.

- **A ridden broom holds its altitude; a let-go broom settles.** (Changed 2026-09-11.) The earlier
  build sank a ridden broom under `weakGravity` whenever neither vertical key was held, and racing
  brooms sank in level flight at speed; both read as the broom being broken. `weakGravity` now only
  moves a broom nobody is riding, which drifts down gently instead of dropping.
- **Landing gently is free.** Coming down at a walking descent, not still travelling forward at
  speed, costs no durability and deals no damage. Anything harder is scored as an impact, and so is
  any wall. `broomGentleLanding=false` restores the older behaviour where every touchdown counted.
- **Crash severity is measured per broom.** It used to divide by one fixed number that described no
  broom in the game, which meant the starter broom could not register an impact at any speed into
  any wall, and the Firebolt Supreme took fatal damage at 64% of its own top speed. Both are fixed;
  expect crashes to feel *different* from previous builds in both directions.
- **Water and lava end the flight.** A broom that meets either sets the rider down at the nearest
  clear footing and returns itself as an item. The rider is not protected from the fluid — this is a
  refusal to keep flying, not a rescue.
- **Dismount looks for somewhere to stand** — downward first, then outward, up only as a last
  resort — and the rider keeps none of the broom's momentum. Boxed in on every side, it still falls
  back to the broom's own position.
- **Alpha-limited:** speed is tuned by feel, not by a Quidditch pitch. `broomSpeedMultiplier` scales
  every broom at once and preserves their ranking. The flight FX (`broomWindVolume`,
  `broomFovEffect`, `broomSpeedParticles`) are all independently switchable, and **`broomFovEffect=0`
  is the supported setting for motion sickness** — a field of view that moves on its own is the
  commonest cause of it.

## 5b-2. Apparition

- **A charge nobody releases no longer splinches you.** Holding past the hard cap used to resolve as
  `CATASTROPHIC` -- the harshest rung in the ability, awarded for doing nothing. It now collapses: no
  arrival, no wound, and the sputter cooldown plus the exhaustion for the effort spent. Splinching is
  what a botched *jump* does, and a jump has to have been attempted to be botched.
- **Destination Apparition is press-to-commit.** Picking a point in the selector starts a seventy-tick
  anchored charge at a moment when you are holding nothing, because you were clicking in a GUI. The
  input driver now adopts that charge from the server's own phase broadcast and commits it on the next
  press of the ability key -- watch the destination ring, press when it closes. Before this it could
  not be released or withdrawn at all, so picking a destination and then changing your mind was a
  guaranteed catastrophic splinch about seven seconds later.

## 5c. Floo Network

- **Every refusal now names its cause.** Two used to fail in complete silence — no lit registered
  fireplace in reach, and a destination whose dimension the server no longer loads. Pressing Travel
  and having nothing happen at all was the single most confusing thing about the system.
- **Powder is charged last.** Every other check passes before a pinch is spent, so a refused hop
  never costs powder, and "You have no Floo Powder" means powder is the only thing missing.
- **Arrival is a toast, not chat.** Success and misfire both land as a toast plus, on a stumble, one
  action-bar line. Nothing about ordinary travel writes to chat any more.
- **Renaming a fireplace retires its old address.** It previously did not: the block accepted the
  new name while the network kept the old row pointing at the same block, so the hearth answered to
  both names and appeared twice in every destination list. One block now holds exactly one address.
- **Breaking a registered fireplace removes it from the network.** Destroying your own destination
  loses it; there is no grace period.
- **A Floo address is not a chunk loader.** Nothing is pre-loaded and no ticket is held; the
  teleport loads the destination chunk on arrival the way vanilla does and the ordinary chunk
  lifecycle releases it. A network of a hundred hearths is a hundred addresses, not a hundred forced
  chunks.
- **Misfires are designed.** Roughly one hop in ten lands somewhere else, weighted toward dark
  addresses. An *occasional* wrong destination is the feature; a guaranteed one is a bug.
- **Alpha-limited:** the Floo *command* output (`/wandb ... floo register`, `unregister`) is still
  hardcoded English. Those are operator tools rather than player-facing play, so they were left for
  a later localisation pass.

## 5d. Owl post — new, PREVIEW

**`Module.OWLS` was never owl post.** It is the O.W.L. examination system; no owl entity, no
delivery and no bird existed anywhere in the mod. The row in §2 used to claim otherwise.

The delivery loop now exists: `/wandb player post send <player>` hands the stack in your main hand to
an owl, and it arrives two minutes later. `/wandb player post status` reports what is in the air.
Parcels are stored in `OwlPostData` (a `SavedData` on the overworld) with an **absolute** arrival
tick, so a flight survives a restart rather than pausing while the server is off.

Every failure state says something specific, and nothing is ever silently destroyed:

| Situation | What happens |
|---|---|
| module off | refused at send; the stack never leaves your hand |
| empty hand | refused at send |
| addressed to yourself | refused at send |
| recipient offline on arrival | the owl circles and retries; the parcel is not lost |
| recipient's pack full | the owl turns around and flies it back, taking the same two minutes |
| sender's pack also full on return | dropped at the sender's feet, and they are told why |

Limitations, all deliberate for the alpha:

- **There is no owl.** This is a scheduled hand-off, not an entity with a flight path. Nothing flies
  across the world and nothing can be intercepted. An owl entity, a rookery block and an owl-post item
  can all sit on top of this service later without changing it.
- **Command-only.** No item or block entry point yet.
- **Same-server only.** The recipient is a player on this server, resolved at delivery. Cross-dimension
  is fine because the queue lives on the overworld and addresses a player, not a position.
- **No cancellation.** Once an owl has your parcel you wait for it to land or come back.
- Flight time is a constant, not a distance: sending across the world and sending across the room
  both take two minutes.

## 5e. Wands

- **Wands are now tinted by their wood** (`WandAppearance`), which is what makes two of them
  distinguishable in an inventory at all — every wand in the mod rendered the same sprite before, so
  ten woods and three cores shared one look and the only way to tell two apart was to hover both.
  The Elder Wand keeps its own art and is never tinted.
- A datapack wood with no hand-picked colour gets a deterministic one derived from its id, held
  inside a warm timber band so it still reads as wood.
- **The first bond is announced once** — one toast at the moment a wand goes from unbound to bound,
  naming its wood, its core and how readily it took to its owner. Everything after that stays passive,
  as it was.
- Still missing: the tint is the only visual difference. There is one wand mesh, so core, length and
  flexibility are legible in the tooltip and nowhere else.
- The bond toast keys on the unbound-to-bound transition, so it fires once per wand per owner. A wand
  transferred by defeat re-announces for its new owner, which is intended.

### 5e.1 What a wand does is now readable — resolved 2026-09-08

`CURRENT_STATE.md` Critical #1 ("the wand's identity is 40% wired and 0% visible") is closed. Both
halves of it:

- **All 10 woods and all 10 cores carry an authored `cast_modifiers` block.** The last hardcoded
  switch in the wand — `WandStatsResolver`'s ten-case `WandCore` fallback table — is deleted, so wood
  and core now resolve by exactly the same datapack path. A datapack can retune or override any of
  the twenty, including downwards, which the fallback made impossible: it read a neutral result as
  "nobody authored this yet" and answered from the enum instead.
- **The tooltip states the resolved contribution.** Damage, cooldown, range, misfire chance and any
  non-zero category bonus, in the tooltip's existing green/dark-red vocabulary. Hovering a card at
  Ollivander's gives the same summary before the choice is spent.

Three things worth knowing about the numbers:

- They are the wand's **contribution**, not an outcome. A tooltip has no spell, no proficiency and no
  caster stats in scope, and the cast pipeline applies further modifiers on top. Reading `+20% damage`
  as "this wand deals 20% more damage than the one in your other hand" is right; reading it as a
  final figure is not.
- A row that rounds to zero is **omitted**, not printed as `+0%`. A wand with no rows is a wand whose
  four components cancel, not a bug.
- Ollivander's summary is computed at the **trial length**, 11". The gifted wand's length is rolled
  on acceptance, so the range and cooldown rows can move a few points either way once it is yours.
  The card says so.

Deliberately still unwired: `spell_modifiers` on a wood definition stays authored and unread. Its
keys are magical schools (`healing`, `divination`, `charms`) and `SpellCategory` has only `combat`,
`utility`, `defense` and `dark_arts`. Mapping one onto the other is an unmade balance decision, and
the same ruling is why unicorn's Healing, veela's Charms and thunderbird's Transfiguration bonuses
are absent from the authored tables rather than mapped onto a category that means something else.

### 5e.2 Wand allegiance — reworked 2026-09-17

A wand's relationship with a wizard is now a state on the stack — unfamiliar, reluctant, accepting, loyal,
mastered — worked out from its master, its bond and its history, never rolled. What changed and what is left:

- **Another wizard's wand serves, badly** (0.70× power, 1.25× cooldown), and says so on the tooltip.
  Hawthorn is the exception: it backfires in a stranger's hand. A wand with no master at all still refuses.
- **Allegiance moves by defeat, not by possession.** Disarming, stunning (Stupefy) or killing the master
  counts; picking a wand up, finding it on a corpse or a world death does not. The base is two defeats;
  ash, blackthorn, unicorn hair and phoenix feather each add one, dragon heartstring takes one away. The master's next successful cast
  clears a challenger's progress.
- **The Elder Wand is won, never made.** Crafting or holding it grants nothing. Any defeat of its master
  transfers it at once, wherever the wand is. Unmastered it is weaker than an ordinary wand; mastered it is
  1.35× — extraordinary, not the highest damage in the mod by construction.
- **Wands break.** Heavy explosion damage while held wears integrity; at 10% a wand backfires on every cast.
  Only Reparo cast *with the Elder Wand* mends a wand; any other Reparo refuses.
- Still left: `BONDED_WAND` and `DISARM_LOG` stay registered so saved worlds load, but nothing in play writes
  them (the debug module still can). The legacy `wand_allegiance_legacy` record only feeds the
  compatibility score. Neglect is applied lazily, on the master's next cast, so an idle wand's tooltip can
  overstate its bond. Bond shifts show a toast, sound and particles — there is no wand animation.
  Thestral's death-witness rule and troll whisker's temperament rest on low-confidence secondary sources and
  are marked as gameplay in their `_lore` blocks.

## 5f. Currency

Rates are canon and correct: **29 Knuts = 1 Sickle, 17 Sickles = 1 Galleon, 493 Knuts = 1 Galleon**
(`CurrencyHelper`). Every coin's tooltip now states the whole scale, not just its own step — the three
coins previously had no tooltip at all, so a new player had no way to learn that the money is not
decimal. Balance is on the character sheet's Carried Coin panel and in the Gringotts screen at any
goblin teller.

- **Sinks — addressed 2026-10-07 (`ECONOMY.md`).** The spell teacher used to be the sink (58 Knuts per lesson)
  until it was removed on 2026-09-10 (§4.5a). Two services now replace it, neither of them knowledge:
  **Ollivander's wand care** (a worn or damaged wand restored for up to 2 Galleons by wear; a snapped one is beyond
  him) and the **Ministry's endorsement fee** (2 / 4 / 6 Galleons for licence ranks 1–3, taken only once every other
  requirement is met). Both are free with Gringotts closed. Everything else that bills a vault — replacement wand,
  respec, Floo registration, fines, Dragots — now goes through one all-or-nothing door (`GringottsBilling`), and
  `/wandb admin economy ledger` shows sources against sinks per world.
- **Fixed on the way (2026-10-07):** a refused payment used to "withdraw what it could, then deposit the partial
  back as Knuts" — the vault kept its value but a short customer's Galleons and Sickles became Knuts. Negative
  withdrawals could mint coins; deposits had no ceiling; charges and wages did not resync the client's balance.
- **Earned income exists since 2026-10-06.** An O.W.L. career pays a daily wage into the vault the first time
  in an in-game day its holder does the career's work (`career/CareerWork`, `PROGRESSION_MAP.md` §9).
- **Built 2026-10-08** (`ECONOMY.md`): traders that buy materials, ingredients, brews and crafted wands at prices
  moved by supply and demand; restricted-ingredient sales and purchases under licence; Ministry contracts and the
  Portkey Office; creature treatment; broom servicing; finder's fees; certification fees; a fence (Ministry module)
  for restricted, contraband and stolen goods with detection through the Ministry's own offences.
- **Partial-insert item loss — fixed 2026-10-13.** The 15 hand-overs still written `if (!add) drop` now go through
  `util/InventoryHandover.giveOrDrop` (or add, then drop what is left); `PartialInsertPatternTest` refuses the pattern.
  `WandAdminService` keeps its refusal: it hands over one wand, which fits whole or not at all.
- **Built 2026-10-13:** wand commissions at Ollivanders; a broom shop (broommaker at a broom rack) with broom
  servicing; Dragots taken at the till by `dragot/accepts` keepers (`ECONOMY.md` §4a–4b).
- **Still open:** appraisal of found wands beyond Ollivanders' evaluation; vanilla villager trades take no Dragots
  (only location boards do); fines reach only the vault, so pocket coins cannot be fined.
- **No exchange path with emeralds.** Wizarding coins and villager trade are separate economies with
  no conversion between them, deliberately for now; there is no Gringotts exchange desk yet.
- Coins are not accepted by any vanilla mechanic, so a player who only ever trades with villagers can
  ignore the currency entirely.

## 5g. Pocket dimensions

New pockets are not barren — `PocketShellGenerator` lays an archetype-specific floor and
`PocketSanctuaryFurnisher` furnishes the sanctuary — and there are **four independent ways out**:

1. the hatch or door in the shell;
2. the **Claustra Reverto** charm;
3. `/wandb world pocket exit`, which is ungated for exactly this reason;
4. a **void-fall safety net** below y=50 that fires even when the case is locked from outside.

The fail-safe was always there; nothing told the player about it, so a griefed hatch felt like being
trapped forever. Entering a pocket now names all four.

Limitations:

- **Creature escape is unmodelled.** Beasts inside a pocket do not path out, get released, or react to
  the case being opened; `ExtensionCharmService.releaseToWorld` exists and nothing calls it from AI.
- Pocket interiors are procedural shells, not authored rooms. `pocket_templates` ships three.
- **The canvas tent's view** shows players, creatures, dropped items and chests on the other side, but no name tags, paintings, boats
  or particles, no open chest lids, and players in another form (Animagus, werewolf) as themselves. The country outside goes into
  haze about 28 blocks from the tent, and its sky has no clouds. With a shader pack (seen with Iris and Complementary Reimagined) the view keeps the game's
  plain light, so it looks flatter than the world around the tent.
- A guest who is awake in a tent does not keep the night from passing when everybody outside sleeps, just as with players in the
  Nether.
- A tent furnished before the bunk room and the bathroom were added keeps its single room.
- In a flat whose doors stand open, the side rooms can come up a moment after the sitting room when one steps in.
- The exit hint is a chat line on entry; it is not repeated, so a player who misses it has to find it
  again in this file.

## 5g-2. Together with other mods

See [`dev/MOD_COMPATIBILITY.md`](dev/MOD_COMPATIBILITY.md) for what was tested.

- **Terralith replaces the world type Wizarding Landscapes.** It brings its own overworld whatever type was chosen; the landscapes are
  missing without a word. Adding it to an existing world of this type gives hard borders at new chunks.
- Terralith's four skyland biomes carry no common tag and stay without creatures of this mod.
- Frame rates with Sodium, Iris or a shader pack were not measured on real hardware.

## 5h. Floo Network

`FLOO_NETWORK` ships `ENABLED`. The travel half was already solid — every refusal carries a
translation key and powder is consumed last, after every other check, so a refused hop never costs
one. What was missing was the half that creates something to travel *to*.

**Naming was admin-only.** `/wandb world floo register` sits under `/wandb world`, which requires
ADMIN, so a survival player could craft a Floo Fireplace, place it and light it — and never give it
an address. Every hearth they built was unreachable and the destination list stayed empty forever.
A **name tag on a cold hearth** now registers it: a vanilla item, no new registry entry, no art, and
the tag is consumed so an address costs something.

Limitations:

- **Addresses are first-come, first-served and global.** Any player who can reach a cold hearth can
  claim any unused name, and there is no ownership, no protection and no way to take a name back
  except to break the fireplace. Fine for single-player and for a friendly server; not a permissions
  model.
- **Registration is public by default** when done with a name tag. The private/public distinction
  exists in the data (`FlooRegistryEntry.isPublic`) and only the command can set it.
- **A Floo address is not a chunk loader**, on purpose. The destination chunk loads on arrival the way
  vanilla teleports do; a network of a hundred hearths must not become a hundred forced chunks.
- **Misfires are a 10% chance** and weighted toward "dark" addresses by keyword, which is canon but
  means a player can be moved somewhere they did not choose. The arrival toast says so.
- **Cross-dimension travel is allowed** and the destination list labels anything outside the
  overworld. A destination whose dimension no longer loads is refused with a reason rather than
  silently, because the address outlives the dimension in saved data.
- Destination previewing ("peek before you step") is not implemented and is not in the data model.

## 5i. Brewing and potions

**14 brews and 12 recipes ship.** The cauldron ladder is pewter -> brass -> copper, and the tier a
recipe asks for is what gates it.

A brew's behaviour is a list of **components** (`brew/effect/BrewEffect`), dispatched by a `type`
discriminator, with an optional `phase` of `on_drink` (the default) or `on_brew_complete`. A brew
that declares no `components` has its legacy `effects` list wrapped in an `apply_effects` component
at load, so the two original brews — Wiggenweld and Mandrake Restoration Draught — are still
authored the old way and still work. That is deliberate and tested: an effect list *is* the right
description of most potions.

There are three ways to author a potion, in increasing order of cost, and the cheapest one that
fits is the right one:

| What the potion does | How to author it | Example |
|---|---|---|
| Vanilla effects | `apply_effects` | Pepperup |
| Something that needs a rule of its own | a modded effect + one event handler | Wolfsbane, Draught of Living Death, Amortentia |
| Something that needs state of its own | a component type handing off to a system | Felix Felicis, Polyjuice, Veritaserum |

### 5i.1 What the signature potions actually do

- **Veritaserum** — you cannot hold a false face for three minutes. Any Polyjuice disguise ends,
  another cannot be started, invisibility is stripped and re-stripped, you are outlined, and your
  Occlumency reads as zero so Legilimency goes straight through. It touches **nothing** you type,
  and reveals no location, inventory or vault: it opens an ability the interrogator already had
  rather than leaking anything by itself. A dose can be slipped into a drink, which is why that
  boundary is where it is.
- **Draught of Living Death** — hostiles stop targeting you, because you read as a body. You are
  also blind, rooted and unable to mine for the duration; being overlooked is the compensation for
  being helpless, not a stealth tool. It is a *harmful* effect, so milk and any healing draught with
  an empty `cure` list will end it.
- **Amortentia** — you cannot bring yourself to strike another player. Mobs are unaffected, so a
  dose is a social disaster rather than a death sentence in a cave.
- **Felix Felicis** — a real run of luck (near-death saves, extra ore, chest re-rolls) with an
  internal cooldown and a punishing second bottle. Not Luck II.
- **Polyjuice** — a real disguise, keyed to the hair in *that* bottle.
- **Wolfsbane** — the werewolf keeps their mind, never their shape.

**Known alpha limitation — Amortentia has no object of affection.** In canon you are besotted with
a particular person; here the effect is indiscriminate, because a brewed bottle does not record who
made it. Narrowing it needs the cauldron to stamp its brewer onto the output stack, which is not
built. The effect is deliberately broad rather than faking a target by picking the nearest player.

### 5i.2 Herbology now has a consumer

Nine of the twelve recipes used to be built entirely from vanilla items while the mod's own flora —
mandrake, mallowsweet, devil's snare, gillyweed, dittany — was consumed by no brew at all. Ten of
twelve now use at least one mod ingredient, and `ShippedBrewDataTest` holds that at a floor of half.
Pepperup (the pewter tutorial potion) and Silver Solution (metallurgy, not herbology) are vanilla on
purpose.

Two related fixes worth knowing about:

- **`minecraft:crops` did not contain `wizards_and_beasts:mandrake_crop`.** `MandrakeCropBlock`
  extends `CropBlock`, but that tag is *data*, not a superclass check — so Herbology's Harvest
  Bounty, Bountiful Harvest and the Herbologist vocation's `crop_yield` all silently did nothing
  when you harvested the mod's only crop. Fixed by
  `data/minecraft/tags/block/crops.json`.
- **`essence_of_dittany` is unobtainable** — a registered canon item with no loot table, no recipe
  and no other source. It is one of the 87 behaviourless canon stubs. Skele-Gro asks for `dittany`
  (which drops from holly and rowan leaves) instead. `ShippedBrewDataTest` now fails any recipe that
  names an unobtainable mod ingredient, because the symptom is a cauldron that simply never matches.

### 5i.3 Still missing

- **`BrewDefinition` has no failure component.** `failureChance` and the catalyst window are recipe
  properties; a brew cannot describe what its own botched version does beyond the shared
  `ruined_potion`.
- **`on_brew_complete` has no shipped user.** The phase works and is tested, but no brew uses it.
- **Component `apply()` bodies are unit-tested only for parsing.** Executing one needs a level and a
  living entity, so heal amounts, cure behaviour and the new handlers are compile-checked and
  reasoned about rather than run — see §8.

## 5k. Ministry and magical law — reworked 2026-09-17

The Trace used to be `spell cast = detected`: Avada Kedavra, Crucio and Imperio filed an offence the instant
they were cast, anywhere, by anyone, and every other spell was invisible to the law. It is now a chain of
evidence (`ministry.trace`):

- **A cast becomes an incident only if someone will hear of it.** The Trace notices magic around an
  underage wizard; Muggles who saw something are reported to the Obliviators; a Ministry official who watched
  reports the caster by name. An adult's magic nobody saw is known to nobody.
- **Word travels, and knows only part of the story.** The Trace cannot tell a child's magic from an adult's
  standing beside them. A Muggle sighting names a place, not a person; only a serious breach earns an inquiry,
  and the inquiry names the caster only if two or more Muggles saw.
- **Responses climb a ladder:** noted, warning letter, investigation, summons, Auror Office. A child's first
  offence is a warning and the second a hearing (*Chamber of Secrets*); an Unforgivable goes straight to the
  Aurors. A case only ever climbs.
- **Aurors look where the wizard was last reported.** They find someone only if that wizard is online, alive,
  in the same dimension and within 96 blocks of the report. Moving away works until the next report.
- **The Wizengamot rules on stated facts** and the letter lists its reasons: dismissed (e.g. underage magic in a
  life-threatening situation, as in *Order of the Phoenix*), warning, fine, wand confiscation, or an Azkaban
  referral. A hearing examines the wand and can find the last three dark acts nobody reported.
- **Age** is on the Ministry record. Everyone is of age unless an operator sets an age
  (`/wandb ministry age set`) or `ministryNewCharacterAge` starts new characters younger; a year takes
  `ministryDaysPerYear` in-game days, and the Trace lifts at seventeen.
- **Muggles** are the `wizards_and_beasts:muggles` entity tag: villagers (except wandmakers) and wandering
  traders. **Hogwarts** is the same block-density rule the Ministry premises use, over Hogwarts stone.
- **What the law thinks of each spell** is datapack data in `spell_law/`: legal class, visibility, offence.
  Unauthored spells default by category; the three Unforgivables keep a floor in code.

Still left:

- **No Auror entity.** Player Aurors and posted cases exist since 2026-10-15, but an arrest still convenes the hearing at
  once. A referral is served in Azkaban since 2026-12-23 (`design/world/MINISTRY_LAW.md`, "Sentences"); with the Azkaban
  module off or no Azkaban in the world it files the offence, holds the wand for a week and suspends four licences.
- **Azkaban, sentences:** an Azkaban generated before the sailors' passage was added has no second way out. There are no
  human guards and no visits to other players, and their help is not forbidden or noticed.
- **Azkaban's inmates:** a petition is kept with the player and shown nowhere but at the desk it is for. The inmates cannot be broken out.
- ~~**Players are never informants.**~~ Since 2026-10-15 a player the server recorded as an eyewitness may testify
  (`/wandb ministry testify`); their word is capped and never names anyone on its own
  ([MINISTRY_LAW.md](design/world/MINISTRY_LAW.md)).
- **Casework is chat.** The Auror board, the dossier and the plea are commands with clickable buttons; there is no
  screen yet. An Auror is credited for a closed case only if online when it closes.
- **Dangerous creatures count only at a cast.** A creature rated XXXX or above in a Muggle's view makes the
  cast an extreme breach; a creature seen without any magic being cast is not an incident.
- **Harm to a Muggle is not an incident of its own.** A hex that hits a villager is judged by what the
  villagers saw, not by the hit.
- **Goblin tellers are the only `ministry_officials`.** They are Gringotts staff, not Ministry employees, but
  the tag already meant "who a forged licence is reported to"; a server that disagrees can empty the tag.
- **Hogwarts and the Ministry are found by block palette**, so a house built of Hogwarts stone is Hogwarts.
- **The Unforgivables are called by id in the game tests.** A test player cannot cast them through the wand
  (Dark Arts module, a target and a dark alignment are needed), so those scenarios call the Trace's cast hook
  directly with the spell id, which is everything the Trace reads.

## 6. Structures and worldgen

- Azkaban places nothing while its module is off, and never reaches chunks that already exist (§2).
- `pocket_templates` ship, but the pocket dimension's template roster is thin.

## 7. Art and assets

- Character sheet backgrounds and tab icons are drawn procedurally; the PNG assets named in
  `client/gui/character/CharacterSheetTextures.java` do not exist yet.
- ~~`floo_fireplace.png` is missing~~ — it is not. The texture, its lit variant, the side and top faces, the blockstate and both models all ship and agree; the `TODO` in `ModBlocks` that this line was derived from was stale and has been removed.
- Dementor voice lines reuse vanilla sounds.
- The Character Sheet's own art (background, tab icon, panels) **does exist** — the `TODO: create`
  comments that said otherwise were stale and are gone. The screen now probes for it on open and
  falls back to the shared themed panel if a resource pack removes it, so no required panel can
  show the missing-texture checkerboard.
- Tabs on the Character Sheet fed by a `PREVIEW` module carry an amber corner mark, read live from
  `ModuleManager` — so half-finished numbers are labelled as half-finished rather than wrong.

## 8. Testing gaps

- `runGameTestServer` runs **121 in-world scenarios** as of 2026-09-17. The heritage rework added six (three for conditions in [`HeritageCommitTests`](../src/main/java/at/koopro/wizardsandbeasts/gametest/HeritageCommitTests.java), three for gated-heritage mechanics in [`HeritageIdentityTests`](../src/main/java/at/koopro/wizardsandbeasts/gametest/HeritageIdentityTests.java)); the education rework added three in [`EducationWebTests`](../src/main/java/at/koopro/wizardsandbeasts/gametest/EducationWebTests.java) (wandlight reach, dark study's corruption, and the allegiance grip — that last one written because a mutation pass found the wiring untested). The wand cast/release path is
  covered in [`WandCastLifecycleTests`](../src/main/java/at/koopro/wizardsandbeasts/gametest/WandCastLifecycleTests.java)
  (death, respawn, dimension change, logout/reconnect, hotbar swap, dropped wand),
  [`WandCastRaceTests`](../src/main/java/at/koopro/wizardsandbeasts/gametest/WandCastRaceTests.java)
  (duplicates, stragglers, releases split across ticks, re-sent use packets, spell switches, Avada's
  server-driven release, two players) and
  [`AfterDeathInputTests`](../src/main/java/at/koopro/wizardsandbeasts/gametest/AfterDeathInputTests.java).
  Note that 1.21.11 has no `@GameTest` annotation — tests are registry entries added through NeoForge's
  `RegisterGameTestsEvent`; earlier notes in this repository describing an annotation-based system were
  written against an older Minecraft version.
- **No test runs over a real network.** "Two clients" are two mock connections on one server:
  packets are driven in wire order by hand and clientbound traffic is read from the embedded channel.
  That proves the server's decisions and what it sends each player, not netty, compression or a real
  client's prediction. Latency is modelled as the only thing it can do on one ordered connection —
  spreading a client's packets over more server ticks.
- Everything else in the mod still has **no in-world coverage**: no block entity, structure, GUI,
  brewing, Floo or creature behaviour is exercised by a game test.
- The vertical slice is verified by hand — see [`ALPHA_SMOKE.md`](release/ALPHA_SMOKE.md).
- Pure logic is covered by JUnit under `src/test/java`; that is the preferred home for anything
  that does not need a live world.

## 8a. Open defects found in the 2026-09-03 alpha-hardening audit

Three defects found by that audit are **not fixed**. They are recorded here rather than in a
worklog because each is reproducible and each has a player-visible consequence.

### 8a.1 The common config file rewrites itself once a second, forever — not reproducible since 2026-09-10

**Re-verified 2026-10-06.** The loop is a single-process FileWatcher self-loop (one correction about every 1.1 s in
one DEDICATED_SERVER process); the run logs show it in every run on 2026-09-10 from 04:00 to 05:12 and in **none of
206 boots since** — only six one-shot corrections at mod load, each on a day new keys were added. The diagnosis below
is **wrong**: in NeoForge 21.11.42 `ListValueSpec`'s size range (`NON_EMPTY`) is read only by the client
`ConfigurationScreen`, never by correction, so `defineList` with an empty default is stable (proven by reverting it:
no test fails). The 09-10 key cannot be recovered — the surviving INFO logs do not name it. No code in the tree writes
the config outside an admin action (`ConfigSpecBinding`) or the client config screen. Guards now:
`ConfigSpecStabilityTest` (the whole spec is a fixed point of its own correction, in memory and through a TOML
round-trip) and the game test `config_is_not_rewritten_while_the_server_runs` (100 server ticks, file untouched).
The text below is the original finding.

**Reproduce:** `./gradlew runGameTestServer`, then
`grep -c "is not correct. Correcting" <log>` — 9 to 11 occurrences in a ~20-second run, all from
`FileWatcher-1-thread-1`, every one naming `werewolfEquipmentWhitelist`.

**What happens:** `run/config/wizards_and_beasts-common.toml` oscillates between two different
contents — one of **66** top-level keys (19280 bytes) and one of **44** (13473 bytes) — flipping
about once a second for as long as the process lives. Each flip logs a WARN and rotates a
`-N.toml.bak`, so the five backup slots are consumed within seconds and further rotations fail
with `FileAlreadyExistsException`. The werewolf tunables are in the 22 keys that come and go, so
**they may not persist across a restart**.

**Partly addressed:** `werewolfEquipmentWhitelist` and `adminUuids` both used
`ModConfigSpec.Builder.defineList`, which pins the spec to `ListValueSpec.NON_EMPTY`; an empty
default therefore failed its own size check on every load. Both now use `defineListAllowEmpty`,
which removed the correction that used to fire during mod loading. `adminUuids` was the worse of
the two — its own comment tells an operator to *clear the list* to fall back to operator
permission, and plain `defineList` made that instruction impossible to follow.

**It can also crash mod loading.** On 2026-09-03 a `runGameTestServer` run failed during mod loading
with `WritingException: Failed to atomically write (REPLACE_ATOMIC) the config` /
`NoSuchFileException: wizards_and_beasts-common.new.tmp.toml` — the rewrite loop lost its own temp file
mid-write. Deleting `run/config/wizards_and_beasts-common*.toml*` and re-running cleared it. So this is
not only log noise: it intermittently takes the server down at startup.

**Still open:** the `FileWatcher` correction loop survives that fix, and the logged reason is the
`value == null` branch of `ListValueSpec.correct` — the key is absent when the watcher re-reads,
even though it is present in the file the correction just wrote. Something writes a 22-key-shorter
variant of the file; that writer has not been identified. **Root cause unknown.**

### 8a.4 A game-test player cannot be killed — resolved

**Re-verified 2026-10-06.** The cause was the mock player, not a handler: `placeNewPlayer` hands out the
game-test server's creative abilities (`invulnerable=true`) whatever `gameMode()` says, and
`WizardTestSupport.placeMockPlayer` now calls `setGameMode(mode)`. `kill()` works (`dead_caster_cannot_release`
covers the death-driven session abort). Tracing every `LivingIncomingDamageEvent`/`LivingDeathEvent` handler that
cancels found two that did absorb unblockable damage — **Felix Felicis** turned aside `/kill` and the void, and the
**Elixir of Life** spared a `/kill` or a fall out of the world (spending the day's draught for half a heart). Both now
ignore `BYPASSES_INVULNERABILITY`, like the Shield Charm (`elixir_does_not_save_from_kill`,
`felix_does_not_save_from_kill`). Felix's near-death save was also **dead**: a fresh dose stores `Long.MIN_VALUE` as
"never saved" and `now - MIN_VALUE` overflowed, so the limiter always read "just saved" (`FelixFortune.saveReady`,
`FelixFortuneTest`). The text below is the original finding.

Both `Entity.kill(ServerLevel)` and `hurt(damageSources().genericKill(), Float.MAX_VALUE)` leave a
`ServerPlayer` created inside a game test at **full health**, with `isRemoved() == false`. Clearing
`invulnerableTime` first made no difference. On one earlier variant the player's health did reach zero
and it was back to `20.0` one tick later.

Something in the mod's `LivingIncomingDamageEvent` chain — nineteen handlers subscribe to it — or in the
mock player's own setup is absorbing the blow. It has not been traced.

**Consequence for coverage:** `lifeless_caster_cannot_release` empties the caster's health directly
instead, which does exercise `CastReleaseGate.CASTER_NOT_ALIVE` through the real release path. The
death-driven `WandCastSessions.abort` in `WizardsAndBeastsCommands.onLivingDeath` is therefore **not
covered by any automated test**, and neither is anything else that depends on a player dying.

### 8a.2 Five of the twelve O.W.L. subjects can only ever grade Troll — resolved 2026-10-06

**Resolved** (`PROGRESSION_MAP.md` §9). Grades now come from live evidence through `education/exam/OWLGradeRules`: History
of Magic reads lore tomes (which now drop in library, temple and cartographer chests), and Arithmancy,
Divination, Astronomy and Muggle Studies are **not examined** — never graded, never required by a career —
until play exists that could feed them. The text below is the original finding.


`OWLGradeCalculator` reads seven counters that **nothing in the mod ever increments**:
`combatSpellCasts` (on `PlayerSpellData`), and `metamorphFormsUsed`, `arithmancyInteractions`,
`runicInteractions`, `divinationEvents`, `astronomyEvents`, `muggleItems` (on `PlayerSkillData`).
`getLoreItemsRead()` is backed by `loreEntriesRead`, whose only mutator `recordLoreEntry` has zero
call sites. All are saved to and loaded from NBT, so they look wired.

Four subjects have a live second input and are unaffected in practice — Charms, Defence Against
the Dark Arts, Transfiguration and Ancient Runes all reach `O` through skill-tree nodes or the
Animagus stage. Potions (`potionBrewPoints`, awarded by `CauldronBlockEntity`) and Herbology
(`plantsHarvested`, from `MandrakeCropBlock`) are fully live.

**Permanently `T`:** Arithmancy, Divination, History of Magic, Astronomy, Muggle Studies. Each
reads a dead counter as its *only* input. Not fixed here because the mod has no arithmancy,
divination, astronomy or muggle-studies content to hang an increment on — wiring them would mean
inventing those systems, not connecting existing ones. History of Magic is the closest to
reachable: since 2026-12-11 the Handbook records a server-side "entry read" (`HandbookProgress.markRead`), but
the Handbook is Ministry procedure, not history, so it deliberately does not feed `markLoreEntryRead`.

### 8a.3 Four selectable Animagus forms have no datapack definition — resolved 2026-10-06

**Resolved.** `stag`, `hawk`, `hare` and `beetle` definitions ship, with hitboxes equal to their size profiles and
attribute deltas the size system does not own. A definition now declares only art that exists: `model`, `texture`
and `animations` are optional, and `animation_map` roles are required only with an animation file. The stag names its
real rig; the hawk and the beetle their own skins; cat, dog and hare render on vanilla models and declare none. The
fake `geckolib/*/entity/form/*` paths are gone. Player-visible consequence: the innate-form draw (only defined
forms) made every new Animagus a cat or a dog; all six are now drawn. Stored forms are unchanged. Hawk and hare are
`canon_tier: mod` (a new value), not a false citation. `AnimagusFormDataParityTest` joins selectable ids, data and
assets. Falcon and rat remain loaded and unreachable (the boot warning says so) — not player-visible. The text below
is the original finding.

The server says so itself on every boot:

```
[Animagus] 4 selectable form(s) have no datapack definition and will get no capabilities,
attributes or senses: [animagus_stag, animagus_hawk, animagus_hare, animagus_beetle]
[Animagus] 2 loaded definition(s) are not selectable by any player and are unreachable in game:
[animagus_falcon, animagus_rat]
```

`AnimagusForms.IDS` offers six forms; `data/wizards_and_beasts/animagus_forms/` holds four
definitions, and only `cat` and `dog` appear in both. A player who picks Stag — the iconic one —
gets a form with no capabilities, no attribute changes and no senses. `AnimagusAbilityService`
*does* have active-ability and passive-effect cases for all four missing forms, and
`FormModelRenderer` has render cases, so the gap is the data row alone.

Related: every `animagus_forms` definition names a GeckoLib model, texture and animation file
under `geckolib/{models,animations}/entity/form/`, and **none of those directories contains a
single file**; the only form texture that ships is `animagus_stag.png`, for the form that has no
definition. Forms render through `FormModelRenderer` on vanilla models, so nothing is visibly
broken today, but those three fields describe assets that do not exist.

## 8b. Open gaps left by the 2026-09-16 Protego redesign

### 8b.1 Beam spells do not consult a Shield Charm — resolved 2026-09-16

**Fixed.** Both beam damage sites now attribute to their caster —
`damageSources().indirectMagic(caster, caster)` in place of a bare `magic()` — so a Shield Charm sees
them like any other attack, and the kill is credited to the wizard holding the wand. A warded player
no longer takes a Cruciatus beam in full at any tier, and Horribilis pays its Dark discount for one:
`ProtegoDarkThreats` reads the attacker's live channel (`WandBeamChannelLogic.activeChannelSpellId`),
because beam damage carries no spell of its own. Cruciatus *pain* still rides an effect component and
is still not blocked — a ward never stopped that. Avada Kedavra's beam is untouched and still
unblockable. Covered by `protego_absorbs_a_crucio_beam`, `protego_aguamenti_jet_names_its_caster` and
`protego_never_stops_the_killing_curse`, each checked against a mutation that restores the old
attribution.

The original report follows.

The ward answers damage that carries an attacker or a source position. Beam damage in
`WandBeamSpellHandlers` is dealt as `damageSources().magic()` with neither — Crucio's escalating ramp
damage and Aguamenti's jet against fire-immune creatures both land on a warded player as if no shield
were up. (Crucio's actual pain effect was never blocked by Protego either; it rides an effect
component, not damage.) The fix is attribution at the source — `indirectMagic(caster, caster)` — which
also changes kill credit and death messages, so it was left for its own pass rather than folded into
this one. Avada Kedavra's beam is deliberately unaffected: nothing stops the Killing Curse.

### 8b.2 The shield's visuals have not been seen in a client

Tier colour, the integrity fade, the charge vignette, the wand's charge tint, the planted ring and the
dome sitting on the ground are reasoned from
the geometry and the render pipeline, not observed: the redesign was built and verified headlessly
(`compileJava`, 1780 unit tests, 29 game tests). The dome is still the geo's box, now scaled to the
radius it actually protects; a round hemisphere is art work nobody has done yet.

### 8b.3 Vanilla projectiles are absorbed at the body, not turned at the wall — resolved 2026-09-16

**Fixed.** The swept interception runs over every `Projectile`, not only spell bolts, so arrows,
fireballs and thrown things are turned at the ward's surface and billed there
(`ProtegoRules.projectileImpactCost`, floored lower than a spell's — a snowball is not a curse). The
bounce is a real server-side velocity change, which the entity tracker syncs, so every client sees it.
Covered by `protego_turns_an_arrow_at_the_wall`.

The original report follows.

Spell bolts are deflected where they cross the ward. Arrows, fireballs and thrown items pass through it
visually and are paid for out of integrity when they reach whoever is inside. Correct in effect, wrong
in appearance.

## 8c. Open findings from the 2026-09-17 casting audit

The audit hardened the wand release and hold lifecycle (see `CHANGELOG.md`). These it found and left
alone, because each is a design decision or lies outside the release pipeline.

### 8c.1 `/wandb magic spell learn` and `forget` need no permission — resolved 2026-10-06
Both are admin-gated (`SpellLearningTests`: a non-admin is refused, an admin is taught).
Neither node, nor the `/wandb` root, has a `requires`. Any player can teach themselves any spell,
Unforgivables included, which clears the release's "spell not known" gate. `learn_all`, `reset` and
`cast` are admin-gated. `SpellLearningTests` calls `learn` "operator level", so the gap looks
unintended — a one-line `.requires(WizardsAndBeastsCommandPermissions.ADMIN)` each.

### 8c.2 An interrupted channel costs nothing — resolved 2026-10-06
**Resolved.** A channel that *acted* (its beam counted as practice: a kill, a held victim, a lift, water placed)
owes its spell's cooldown however it ends. Interrupted (slot swap, dropped wand, death, dimension change, logout,
spell switch): charged at `endChannel`. Released: settled when the release resolves — a cast stamps the cooldown
itself, a refusal or misfire charges it, and a release that never arrives is charged at the next hold or at logout.
The charge is the spell's base cooldown and never shortens one already running (`leviosa_dropped_wand_ends_the_channel`).
A channel that never acted still costs nothing.
A beam spell's cooldown is stamped only by an accepted release. A channel ended any other way — slot
swap, dropped wand, stun, spell switch, death — or a release refused by a random roll (mental misfire,
Obscurial fizzle) applied its effects for free. The worst case is Avada Kedavra: the kill happens in the
channel, and if the server-driven release then rolls a misfire the 1200-tick cooldown is never set.
Stamping the cooldown when a channel that has *acted* ends is the obvious fix; it is a balance call.

### 8c.3 Imperio on mobs does nothing after the first tick — resolved 2026-10-06
**Resolved.** `ImperioServerLogic` is registered: a puppet carries out its command and its control counts down.
Control ends with either party's death (a victim no longer wakes up bound), either party's change of dimension, and
the caster's logout; a mob loaded under control no live caster holds is freed on join
(`imperio_mob_obeys_after_the_first_tick`, `imperio_mob_control_runs_out`, `imperio_stale_saved_control_is_cleared`,
`after_death_imperio_command_refused`).
`ImperioServerLogic.onServerTick` carries `@SubscribeEvent` but its class is never registered, so
commands to a controlled mob are never carried out and a mob's control state never counts down (it is
saved with the mob). A controlled *player* keeps the control state through death — the attachment is
`copyOnDeath`. Nothing clears a caster's bookkeeping on the caster's death or dimension change.

### 8c.4 Smaller ones
- ~~**Expecto Patronum's fizzle still costs a cast.**~~ **Resolved 2026-10-06:** a charm that never forms (no happy enough memory) is refused before execution through `Spell.castRefusal` — no cooldown, cast, global cooldown or wand corruption, like a misfire; a faint Patronus that does form is a cast and is charged (`patronus_without_a_memory_costs_nothing`). The heritage refusal no longer exists. Original: Its own comments say a weak memory or a heritage
  refusal should cost nothing, but `executeCast` returns normally, so `SpellCastService` stamps the
  cooldown and cast count anyway.
- ~~**No lifecycle hook ends an Apparition charge.**~~ **Stale:** `ApparitionChargeLifecycle` (2026-09-29) aborts on death, respawn and dimension change; logout clears the scoped state. Found instead: an accepted side-along partner was matched by bounding box only, so one in another dimension at the same coordinates, or on the death screen, was taken along — now same level and alive (`side_along_partner_must_be_alive_and_here`). Original: Logout, the abort packet and — for tiers that abort on
  damage — being hurt clear it; death by a source that skips that, a respawn under the same id, or a
  dimension change do not. Not reproduced in-world.
- ~~**Beam proficiency is farmable by re-pressing.**~~ **Resolved 2026-10-06:** practice spacing is kept on the world clock per player and spell across holds (`leviosa_repress_does_not_farm_practice`). Original: The first hit of every new beam session records
  immediately; the 20-tick spacing only applies within one hold.
- **An Imperius-bound release leaves its token pending.** With a victim bound, letting go opens the
  command menu and the client sends no release, so the hold's single release stays available until the
  next hold, death, respawn, dimension change or logout. Still one cast per hold at most.
- **A wand swapped for another wand mid-hold keeps the hold** (vanilla's same-item rule); the release
  then casts with the wand in hand.

## 9. Reporting a new issue

Include: the module states in effect (`/wandb admin module list`), whether the world was
freshly created or migrated, and the exact reject code if a cast was refused
(`/wandb debug spell rejects summary`).
