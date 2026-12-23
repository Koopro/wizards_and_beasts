# Developer Reference

> **Status:** Reference · last changed 2026-11-27. Describes the system as designed; where it disagrees with the code, the code wins.

> **Source snapshot:** 2026-07-13  
> **Authority rule:** this document is based on `src/main/java`, `src/main/resources`, and `src/generated/resources`. If an older design document disagrees, implementation wins. Counts are a snapshot and should be regenerated after content work.  
> **Supersedes** `ARCHITECTURE.md` (snapshot 2026-05-19) wherever they disagree — see §19. `ARCHITECTURE.md` is retained only as a historical package-tree reference.

## 1. Project overview

| Property | Current value |
|---|---|
| Mod | **Wizards & Beasts** (`wizards_and_beasts`) |
| Release | `0.1.0-alpha.1` |
| Minecraft | `1.21.11` |
| NeoForge | `21.11.42` |
| Java | 21 |
| Rendering dependency | GeckoLib `5.4.5` |
| License | All Rights Reserved |

Wizards & Beasts is a Wizarding World-inspired NeoForge RPG layer for Minecraft. Its intended experience is not “a few spells added to survival”; it combines a custom magic combat loop, character progression, magical transport, creatures, lore, storage, economy, and world content.

The current alpha’s principal gameplay pillars are:

1. **Wands and spellcasting** — customisable/bonded wands, a four-slot loadout, cooldowns, requirements, beam channels, skill scaling, and both Java- and JSON-defined spells.
2. **Character RPG progression** — heritage, professions, statistics, skills, vocations, spell proficiency, Animagus and Obscurial forms/abilities.
3. **Wizarding-world interaction** — brooms, Floo, Apparition, Marauder’s Map, Gringotts vaults, brewing, magical plants/woods, trunks/pocket spaces, artefacts, and lore systems.
4. **Creatures and discovery** — a data-configured creature roster, bestiary discovery, specialist entities, spawning, loot, and creature abilities.

### Design philosophy inferred from the code

- Prefer **server authority** for game-changing operations. Client input is sent to the server; the server validates, mutates state, and synchronises a narrow result back.
- Prefer **data-driven content** where variants are numerous or balance/lore iteration is likely: spells, brews, creature tuning, skills, vocations, pocket templates, and wand definitions.
- Keep **client-only UI/rendering under `client/**`**. Common/server packages do not depend on client classes.
- Use NeoForge **attachments** for persistent entity/player state and **data components** for per-`ItemStack` state.
- Keep the feature-rooted package layout. Do not introduce a generic `common/` package merely to group unrelated code; this is an explicit refactor decision in `FULL_AUDIT_REPORT.md` Appendix.

The project is a substantial alpha: production systems exist, but balancing, some art, server soak testing, and selected “built but inert” content remain unfinished. Backward-compatibility migration code is present for the old `WizardsAndBeastsMod:*` namespace and legacy attachment IDs.

## 2. Project statistics

| Measure | Snapshot | Method / caveat |
|---|---:|---|
| Production Java files | 930 | `src/main/java` |
| Test Java files | 32 | `src/test/java` |
| Production Java lines | ~67,473 | Includes comments and blank lines |
| Generated asset files | 1,064 | `src/generated/resources/assets` |
| Generated datapack files | 845 | `src/generated/resources/data` |
| Hand-authored datapack files | 489 | `src/main/resources/data` |
| Total datapack files | 1,334 | Generated + hand-authored |
| Entity types | 104 | 86 manifest creatures + 18 fixed/special entity types |
| Creature definitions | 86 | `data/wizards_and_beasts/creatures` |
| Bestiary entries | 107 | `data/wizards_and_beasts/bestiary/entries` |
| JSON spells | 27 | `data/wizards_and_beasts/spells` |
| Java spells | 6 | Bespoke `spell.impl` classes: `AvadaKedavra`, `ExpectoPatronum`, `Imperio`, `ObscurusGrasp`, `ObscurusSurge`, `Protego`. `riddikulus`, `capacious_extremis` and `claustra_reverto` are **JSON**, not Java |
| Total bundled spells | 33 | Java + JSON; addons may add more |
| Skill nodes | 161 | `data/wizards_and_beasts/skill_nodes` |
| Vocations | 5 | `data/wizards_and_beasts/vocations` |
| Custom mob effects | 24 | `effect.ModEffects` |
| Custom attributes | 3 | `registry.ModAttributes` |
| Block entities | 4 | Bench, pocket configurator, Floo grate, trunk |
| Menu types | 5 | Bench, Ollivander trial, configurator, Niffler pouch, Hermione’s bag |
| Items / blocks | ~201 item models / ~203 blockstates | Useful **resource-derived lower bounds**, not registry totals; item and block registrations are distributed across helper registries and variants |
| Network surface | 22 feature registrars; 100+ payload-related classes | `network.ModNetwork` fans out by feature; do not infer packet count from a single class |

## 3. Package structure

The root package is `at.koopro.wizardsandbeasts`. The following is the complete package-directory map, compacted by feature; an asterisk means the directory is primarily client-only.

```text
wizardsandbeasts
├── ability (data)                         player abilities and ability state
├── apparition (command)                   apparition rules and commands
├── azkaban (attachment, command, data, structure)
├── bestiary (command, data)               discovery and entry definitions
├── block (deluminator, floo, location, trunk)
├── bloodpact (command)
├── brew (def)                             brews, recipes, reload codecs
├── broom (command)
├── client *
│   ├── ability (state), apparition (state), bestiary (gui, niffler), broom, cloak,
│   ├── currency (gui, state), debug, deluminator, entity, event, floo (gui),
│   ├── form (hud, model, state), gui (character/{tab,widget}, config, util),
│   ├── handbook, heritage (gui, hud, state), hud (stats), item, legilimency (state),
│   ├── map, model, network, owl (screen), particle, skill (gui, state),
│   ├── spell (gui, hud, input, network, render, state, ui), stats,
│   ├── trinket (gui), trunk (gui), ui, wand (gui)
├── command (debug)                        `/wandb` modules and other roots
├── creature (ability, command)            generic creature definition/runtime model
├── currency (command, vault)
├── datagen                                tags, recipes, models, loot, language
├── deluminator
├── diary
├── effect                                 custom `MobEffect` implementations
├── entity
│   ├── azkaban (goal), beast, broom, creature (ai), form, goblin,
│   ├── niffler (ai, command), spell
├── event
│   ├── ability, apparition, bestiary (niffler), bloodpact, brew, broom, cloak,
│   ├── floo, form, heritage, item, memory, skill, spell, stats, trunk, wand
├── floo (command, hearth)
├── form
├── handbook
├── heritage (command, data, obscurial, profession)
├── item
│   ├── bestiary, bloodpact, brew, broom, cloak, consumable, currency, darkartefact,
│   ├── deluminator, floo, hallow, lore, map, projectile, spell (gamp), trinket,
│   ├── trunk, wand
├── legilimency
├── map
├── memory
├── mirror
├── mixin (client)
├── module (command, condition)            feature gates/conditions
├── network
│   ├── ability, apparition, azkaban, bestiary (niffler), bloodpact, broom,
│   ├── character, currency, debug, floo, form, handbook, heritage, legilimency,
│   ├── map, owl, skill, spell, stats, trinket, trunk, wand
├── owl (command, data)
├── particle
├── registry                               NeoForge registries and grouped item/block registrars
├── skill (command, data, vocation)
├── spell
│   ├── beam, cast, command, core, data, debug, def, effect, expelliarmus, gamp,
│   ├── imperio, impl, learning, lib, patronus, petrify, proficiency, protego, study
├── stats
├── sync                                   lifecycle re-synchronisation
├── trunk (command, gui, template)
├── util                                   shared codec/math/NBT/colour helpers
├── wand
│   ├── allegiance, bench, cast, command, corruption, customization, elder,
│   ├── gui, integrity, ollivander, recipe, registry, resonance, stat
└── world (tree)                           configured/placed features and custom trees
```

### Navigation rules

| Need | Start here |
|---|---|
| Bootstrapping / lifecycle | `WizardsAndBeastsMod`, `WizardsAndBeastsClient`, `event/**`, `sync/**` |
| Register vanilla/NeoForge content | `registry/**` |
| Player-facing feature | Its feature root (`spell/**`, `wand/**`, `floo/**`, etc.) plus matching `network/**`, `client/**`, and `event/**` packages |
| Persistent player state | `registry.ModAttachments` and the owning feature’s `*Data` type |
| Stack-specific state | `registry.ModDataComponents` or `wand.WandComponents` |
| Data JSON | `src/main/resources/data/wizards_and_beasts/**` |
| Generated content | `datagen/**` and `src/generated/resources/**` |

## 4. Registry system

`WizardsAndBeastsMod` is the central bootstrap. It attaches each `DeferredRegister` to the mod event bus, registers entity attributes and payloads, and attaches reload listeners. Use this same pattern: declare a static `DeferredRegister`, expose `DeferredHolder`/`DeferredItem` fields, and attach the register once in the mod constructor. This matches the NeoForge 1.21.11 recommended registration model.

| Registry/content | Owner and helpers | Notes |
|---|---|---|
| Items | `ModItems`; `WandItemRegistry`, `BroomItemRegistry`, `ConsumableItemRegistry`, `CurrencyItemRegistry`, `DarkArtefactItemRegistry`, `LoreItemRegistry`, `MiscItemRegistry`, `TrinketItemRegistry` | `ModItems.register(...)` is the common wrapper; grouped registrars prevent one giant item class. |
| Blocks | `ModBlocks`, `WizardingWorldBlockRegistry`, location registries, `WoodSet`, `DeluminatorBlockRegistry` | Uses `DeferredRegister.Blocks`; wood-set helper registers matching block items. |
| Block entities | `ModBlockEntities` | Four types: wandmakers bench, pocket configurator, Floo grate, trunks. |
| Entity types | `ModEntities`, `EntityHelper`, `ModCreatures` | Fixed special entities plus a 86-entry creature manifest. `EntityAttributeBindings` queues attributes before the registration event. |
| Sounds / particles | `ModSounds`, `ModParticles` | Register via their own deferred registries; client providers are registered in `client.particle.ModParticleProviders`. |
| Menus / creative tabs | `ModMenuTypes`, `ModCreativeTabs` | Menu constructors use `IMenuTypeExtension.create(...fromNetwork)`. Client screens are bound in `WizardsAndBeastsClient`. |
| Attachments | `ModAttachments`, `WandAttachments` | Persistent entity/player data; attachments that must survive player death declare `copyOnDeath()`. |
| Data components | `ModDataComponents`, `WandComponents` | Per-stack persistent/network-synchronised state. The split is by domain, not by NeoForge registry. |
| Attributes / effects | `ModAttributes`, `effect.ModEffects` | Three synced attributes and 24 custom effects. |
| Structures / placements | `AzkabanStructures` | Registers structure, piece and placement types. |
| Features | `ModFeatures` | Custom tree `Feature<?>` registrations; configured/placed definitions are resource-driven. |
| Villager content | `ModVillager` | POIs and professions. |
| Pairing | `wand.making.WandmakingRules`, `WandmakingSpec`, `WoodMaking`, `CoreMaking` | Every wood pairs with every core by rule (difficulty, length, affinity and the core's marrying `pulse` from the `making` blocks of `wand_woods` / `wand_cores`); no recipe files since 2026-11-26. |
| Making at the bench | `wand.making.BenchCraft` (pure), `wand.bench.BenchMaking`, `client.wand.BenchBeatClient` | A wand is made act by act: turn, bore, marry, seal, then first sparks. Each act is a timing beat the server seeds and the client plays (`BenchBeatStartPayload` / `BenchBeatResultPayload`); the server rebuilds the beat, scores the ticks the use key was pressed or held on, and rolls the act's risk (blank cracks, core does not take). Odds = Wandlore vocation, Wandmaker career, Wandlore nodes, the act's tool on the bench, wood/core hardness and affinity. The mean score sets the wand's integrity. The bench tier (enhancer blocks) is gone since 2026-11-26; refine asks for tools instead. |
| Floo hearths | `floo.hearth.HearthPattern` / `HearthPatterns` (data `floo_hearth/*.json`), `block.floo.FlooGrateBlock` / `FlooGrateBlockEntity`, `floo.FlooHearths`, `client.floo.FlooGrateRenderer`, `client.handbook.ConstructionGuide` | A hearth is a player build around a grate: a style file lists its layers (G grate, . open, tag or block per symbol, an example palette). The grate rechecks its build once a second, holds the network side (address, registered, sealed) and the fire (none / warm / floo: one pinch = 30 s green for one traveller). The same files drive the handbook's `construction` pages (synced by `SyncHearthPatternsPayload`) and the templates (`tools/floo_hearths.py`, `HearthStamp`). Arrival = the hearthstone in front of the opening. |
| Bench block and screens | `wand.bench.WandmakersBenchBlock` (BenchPart SOLO/MAIN/SIDE), `BenchTool`, `BenchRole`, `client.wand.gui.BenchChrome`, `WandmakersBenchScreen` / `WandRefineScreen` / `WandRestyleScreen` | Two blocks wide like a bed; a solo bench (old saves, templates) grows its side half when there is room. Five tools are laid on it and drawn by the rig. The three screens are the bench top seen from above (`tools/bench_screen.py`); leather tags switch make / mend / restyle (`SwitchBenchRolePayload`). The rig plays one clip per act from a synced `acting` state; sounds are `bench_*` (`tools/sound_kit.py`). |
| Spells | `spell.core.Spells` | An in-memory, hybrid registry: Java static registrations, addon event registrations, and reloadable JSON registrations. It is not a vanilla `Registry`. |
| Skills / vocations | `skill.SkillTrees`, `skill.SkillNodeLoader`, `skill.vocation.VocationLoader` | Runtime collections rebuilt from datapacks; skills are not a vanilla registry. |
| Wand modules | `wand.customization.WandModuleRegistry`, `WandModuleLoader` | Programmatic bootstrap plus reloadable definition path. |
| Creature definitions | `CreatureDefinitionLoader` / runtime definition store | Entity IDs must first exist in `ModCreatures.MANIFEST`; JSON supplies runtime tuning. |

### Registration lifecycle

```text
mod constructor
  → attach deferred registries to mod event bus
  → invoke grouped item/creature registration helpers
  → register payload handler listener and entity attribute listener
  → common setup: post RegisterSpellsEvent, initialise Java spells, post RegisterBrewsEvent
  → server resource reload: rebuild JSON-driven feature stores
```

Do not call `DeferredHolder#get()` during static initialisation unless the API explicitly permits it. `ModBlocks` deliberately uses holder references when registering matching block items to avoid init-order problems.

## 5. Gameplay systems

| System | Purpose and main classes | Data / persistence / client / extension |
|---|---|---|
| Wand | `WandItem`, `WandCast*`, `WandComponents`, `WandAttachments`, allegiance/corruption/integrity/resonance packages | Stack components hold wood, core, flexibility, master, bond, bond history, integrity, corruption and config — a wand's allegiance lives on the stack, never on a player; only the Elder Wand's master is also held in `ElderWandSavedData`, which wins over the stack. `WandAllegianceRules` (pure) decides states, power, transfers and backfires; `WandAllegianceService` applies them. Wood/core `temperament` blocks tune the rules per datapack. Extensible through datapack woods, cores and `WandModule`. |
| Spells | `spell.core.Spell`, `Spells`, `SpellProperties`, `SpellExecutor`, `spell.cast.*`, `SpellProjectileEntity` | Player loadout/known spells/cooldowns/cast counts live in `PlayerSpellData`. JSON spells reload; Java spells cover bespoke behaviour. C2S cast packets are validated before execution; HUD reads synced state. |
| Skills | `SkillNodeLoader`, `SkillSystemAPI`, `PlayerSkillData`, `SkillEffectCache` | 161 JSON nodes form tree branches. They grant spell learning, damage/cooldown modifiers and abilities. Skill data is attached/synchronised. |
| Heritage/profession | `heritage.*`, `PlayerHeritageData`, `PlayerProfessionData` | Selection, type-specific rules and profession state; synced to client UI. The attachment registry preserves the legacy `type_data` ID for saves. |
| Vocation | `skill.vocation.*`, `VocationLoader`, `PlayerVocationData` | Five JSON vocation definitions; separate committed slots from skills. |
| Forms | `form.*`, `TransitionManager`, `FormMannequinEntity` | Animagus/Obscurial transformations are server state with client render/hand/name-tag suppression and transition overlays. |
| Obscurial | `heritage.obscurial.*`, `ObscurusSurge`, `ObscurusGrasp` | Dark-form-only abilities are deliberately separate from spell slots. Client HUD and dedicated ability packets support them. |
| Nutrition / blood | `heritage.nutrition.*` (`NutritionPolicy`, `NutritionPolicyResolver`, `NutritionEnforcer`), `heritage.vampire.*`, `VAMPIRE_BLOOD` attachment | A heritage variant resolves to a nutrition policy; `blood_hunger` means BLOOD. The vanilla food level is *driven* from the blood pool rather than hidden, so vanilla's sprint, regeneration and starvation rules keep working off one number. Empty-hand entity interaction feeds; food nutrition is snapshotted and restored. `BloodDataSyncS2CPayload` carries the policy and the server-decided thirst band; `BloodBarRenderer` is `Gui.renderFood`'s loop with different sprites, replacing the cancelled `food_level` layer. Icons are generated by `tools/hud_blood_icons.py` into `textures/gui/sprites/hud/` and resolved as `wizards_and_beasts:hud/blood_*` off the vanilla `minecraft:gui` atlas — its `directory` source walks every namespace, so no atlas file of ours is needed. |
| Brooms | `BroomItem`, `BroomEntity`, `BroomClientInputHandler`, `BroomInputPacket` | Client sends directional input; server simulates acceleration, boost, collision, crash damage and rider state. GeckoLib render/animation is client-only. |
| Creatures | `ModCreatures`, `CreatureDefinitionLoader`, `Generic*BeastEntity`, `DragonEntity` | Java manifest supplies registry-time ID, locomotion and hitbox. JSON supplies runtime stats/traits. Dragons select the shared dragon implementation; special beasts retain bespoke classes. |
| Bestiary | `BestiaryEntryLoader`, `PlayerBestiaryData`, `BestiaryDiscoveryHandler`, `EncounterRule`, `CreatureProfile` | 107 JSON entries, each with a `profile` (classification, diet, behaviour, interactions, materials, society, study acts, signature, canon basis). Tiers `UNKNOWN → ENCOUNTERED → OBSERVED → STUDIED → KNOWN` are earned by sighting, calm watching (`observation` ticks on the attachment), study acts and signature behaviour — never by killing. Species code reports through `BestiaryDiscoveryHandler.encountered/studied/witnessedSignature`. |
| Wildlife behaviour | `creature/wildlife` (`WildlifeRules` pure, `WildlifeWorld`, `CreatureSign`, `LycanthropyInfection`), abilities `shed`, `wary`, `watched_invisibility`, `foresight`, `groomable`, `moon_bound`, `lycanthropic_bite`, `slayer_curse` | Materials come from living creatures: `CreatureSign` marks shed items by species (pickup = study); `groomable` gives on trust. Bespoke: `PhoenixEntity` rebirth + bond loyalty, `MooncalfEntity` burrow/gather/dance, `BowtruckleEntity` home tree + defence. |
| Brewing | `brew.*`, `BrewReloadListener`, `BrewingRecipeReloadListener`, `CauldronBrewing`, `CauldronBlockEntity`, `BrewItem` | Brews and recipes are JSON. Brewing is a real block entity with tiers, heat ticks, a failure chance and a timed catalyst window. What a brew *does* is a list of `BrewEffect` components — see §6.1. |
| Plants / woods | `ModBlocks`, `ModFeatures`, `world.tree.*` | Four magical wood sets and plants such as Mandrake, Mallowsweet and Devil’s Snare; resources define feature placement. |
| Floo | `floo.*`, `FlooFireplaceBlock(Entity)`, `FlooVisitedDestinations` attachment | Fireplace/block entity, discovered destinations and transit UI/packets. |
| Apparition | `apparition.*`, `event.apparition.*`, client controller | Server applies the rule/teleportation result; client renders appropriate effects. |
| Ministry law | `ministry.law.*` (`TraceService`, `MagicalOffence`, fines), `ministry.trace.*` (`TraceRules`, `CaseRules`, `Wizengamot` pure; `MinistryTrace` service; `CastSurvey`) | `TraceService.report` stays the one seam that files an offence. A successful cast calls `MinistryTrace.onSuccessfulCast`, which surveys witnesses and stores an `Incident` plus delayed `PendingReport`s in `MinistryCaseData` (overworld `SavedData`: incidents, reports, per-UUID `Dossier`, wand residue). `MinistryTraceEvents` runs `process(server, now)` once a second; everything is absolute overworld game time, so death, logout, dimension change and restart change nothing. Spell law is datapack `spell_law/`; Muggles are the `muggles` entity tag. Age and wand confiscation live on `PlayerMinistryRecord`. |
| Currency / vault | `currency.*`, `PlayerVaultData`, Goblin Teller, `GringottsScreen` | Server-side balances, conversion helpers, vault packets and client cache. Leprechaun gold has expiry behaviour. |
| Storage | `trunk.*`, `TrunkBlock(Entity)`, pocket templates; `HermionesBagMenu`; Niffler pouch | Item components and block entities track packed pockets/locks. Pocket templates reload from JSON. |
| Memory / Legilimency | `memory.*`, `legilimency.*`, `PlayerMemoryData` | Persistent memories and client vision effects, with dedicated events and packets. |
| Blood pacts | `bloodpact.*`, `BloodPactRecord`, `ACTIVE_BLOOD_PACTS` attachment | Persistent pact records, command layer, enforcement events and packets. |
| Dark artefacts / Hallows | `item.darkartefact.*`, `item.hallow.*`, relevant components/events | Per-item components model ownership, usage, possession and state. Many items are feature-gated while alpha hardening continues. |
| Map / handbook / owl | `map.*`, `handbook.*`, `owl.*` | Map streams nearby living-entity markers; handbook and OWL data have dedicated loaders/sync/UI. |
| Azkaban | `azkaban.structure.*`, attachment/data/command, Dementor classes | One-per-world placement, templates/pieces and trespass tracking. |

## 6. Datapack architecture

The mod uses two patterns. **Custom dynamic registries** are registered in `WandDatapackRegistries`; **reload-listener stores** are rebuilt at server resource reload in `WizardsAndBeastsMod`.

> **The three dynamic registries sit one directory deeper than everything else here.** A dynamic
> registry's content directory is `data/<pack namespace>/<registry key namespace>/<registry key path>`,
> and these registry keys are namespaced to the mod — so the mod's own woods live at
> `data/wizards_and_beasts/wizards_and_beasts/wand_woods/`, with the modid appearing twice. The
> reload-listener stores below take the plain `data/wizards_and_beasts/<thing>/` path. Filing a wood or
> core one level up is silent: nothing loads it, and a wand with no definition contributes nothing to a
> cast rather than failing, so the only symptom is a wand that feels like every other wand.

| Type | Path beneath `src/main/resources/data` | Codec / loader / store | Example |
|---|---|---|---|
| Wand woods | `wizards_and_beasts/wizards_and_beasts/wand_woods/*.json` | `WandWoodDefinition.CODEC`; dynamic registry | `wand_woods/rowan.json` |
| Wand cores | `wizards_and_beasts/wizards_and_beasts/wand_cores/*.json` | `WandCoreDefinition.CODEC`; dynamic registry | `wand_cores/phoenix_feather.json` |
| Spells | `wizards_and_beasts/spells/*.json` | `SpellDefinition.CODEC` → `SpellReloadListener` → `Spells.registerJson` | `spells/accio.json` |
| Brews | `wizards_and_beasts/brews/*.json` | `BrewDefinition.CODEC` → `BrewReloadListener` | `brews/wiggenweld_potion.json` (legacy list), `brews/veritaserum.json` (components) |
| Brewing recipes | `wizards_and_beasts/brewing_recipes/*.json` | `BrewingRecipeDefinition.CODEC` → `BrewingRecipeReloadListener` | `brewing_recipes/wiggenweld_potion.json` |
| Creature definitions | `wizards_and_beasts/creatures/*.json` | `CreatureDefinition.CODEC` → `CreatureDefinitionLoader` | `creatures/abraxan.json` |
| Bestiary entries | `wizards_and_beasts/bestiary/entries/*.json` | `BestiaryEntryLoader` | `bestiary/entries/abraxan.json` |
| Skill nodes | `wizards_and_beasts/skill_nodes/<tree>/*.json` | skill node codec → `SkillNodeLoader` | `skill_nodes/spell_mastery/basic_casting.json` |
| Vocations | `wizards_and_beasts/vocations/*.json` | vocation codec → `VocationLoader` | `vocations/duelist.json` |
| Pocket templates | `wizards_and_beasts/pocket_templates/*.json` | template codec → `PocketTemplateLoader` | inspect `pocket_templates/*` |
| Broom definitions | expected reload path owned by `BroomDefinitionLoader` | loader is registered even though no bundled `brooms` JSON directory is present in this snapshot | addon/datapack extension point |
| Handbook parts | `wizards_and_beasts/handbook/categories/*.json` | `HandbookCategory.FILE_CODEC` → `HandbookBook.CategoryLoader` | `handbook/categories/wands.json` |
| Handbook entries | `wizards_and_beasts/handbook/entries/<part>/*.json` | `HandbookEntry.FILE_CODEC` → `HandbookBook.EntryLoader` (guarded by `HandbookContentTest`) | `handbook/entries/wands/resonance.json` |
| Wand modules | loader owned by `WandModuleLoader` | reload listener + programmatic bootstrap | inspect matching resource path before authoring |
| Map discovery rules | `wizards_and_beasts/map_discovery/*.json` | `MapDiscoveryRule.CODEC` (sealed + dispatch) → `MapDiscoveryRuleLoader` → `MapDiscoveryRules` | `map_discovery/hogwarts.json` |

The Marauder's Map is the one system that splits across both reload cycles, deliberately. *What
exists* is a datapack question (`data/.../map_discovery/`, server); *what it looks like* is a
resource-pack question (`assets/.../map_biome_style/` and `assets/.../map_marker_style/`, client,
registered in `WizardsAndBeastsClient.registerMapStyleListeners`). The wire carries a biome id and a
marker type id and never a colour, an icon or a size, so a texture pack can restyle the whole map
without a datapack and without the server agreeing.

### 6.1 What a brew does: `BrewEffect` components

A brew's behaviour is a list of **components** under `components`, each dispatched on a `type`
discriminator, with an optional `phase` of `on_drink` (default) or `on_brew_complete`. Same shape as
`SpellEffectComponent`: a sealed interface, a `Type` enum pairing each discriminator with a
`MapCodec`, and a top-level `CODEC` built by `dispatch`.

A brew that declares **no** `components` has its legacy `effects` list wrapped into an
`apply_effects` component by `BrewDefinition.toBrew`. So migration is opt-in per file and nothing
authored before components existed behaves differently — an effect list *is* the right description
of most potions, and un-migrated brews are not second-class.

**Choosing how to author a potion.** Take the cheapest of these that fits:

1. **Vanilla effects** → `apply_effects`. Most potions.
2. **A rule of its own** → register a `MobEffect` in `ModEffects` and read it from one event handler
   (`SignatureBrewHandler` is where the brew ones live). Wolfsbane, the Draught of Living Death and
   Amortentia are all this. Prefer it over a component type: `/effect`, splash bottles, milk and a
   `heal_and_cure` with an empty `cure` list then all work on it for free.
3. **State of its own** → a component type handing off to a service that owns the state. Felix
   Felicis, Polyjuice and Veritaserum. Keep the component thin: it should author only what a
   datapack gets to decide (how long, how strong), never reimplement any of the system's rules, or
   it becomes a second place for them to disagree.

Adding a type means editing `BrewEffect` (the `permits` clause, the `Type` enum, the record) and
nothing else. `BrewEffectComponentTest` asserts the discriminator list stays exhaustive, so a new
type that nobody wired up fails the build rather than silently never parsing.

**Two silent failure modes, both now tested by `ShippedBrewDataTest`.** An `apply_effects` id that
resolves to nothing is logged and *skipped*, so a typo removes part of a potion without failing the
reload; and a recipe naming an item with no source is a recipe the cauldron can never match, with no
error at all.

All codecs should validate their own schema and loaders should log/reject bad definitions without leaving a partial registry. Spells are special: `clearJsonSpells()` runs before reload so a `/reload` is idempotent; Java/addon registrations are retained.

### Bestiary `mmRating`: dragons are uniformly XXXXX

All ten dragon breeds carry `mmRating: 5` by ruling (2026-07-25). Scamander's *Fantastic Beasts* has a single "Dragon" entry graded XXXXX with the breeds described inside it; he assigns no per-breed grades, and `BestiaryScreen` renders `mmRating` as X glyphs, so a lower per-breed value would be a false in-fiction statement. Do not re-introduce a 3/4/5 spread here — the difficulty gradient is canon-supported at the level of *temperament*, not classification, and belongs in a future `threatTier` field.

`mmRating` is also optional: absence means the creature holds no Ministry classification at all, which is correct for ordinary animals with magical uses (`toad`, and the owl/cat/rat still to come). It is not a synonym for `1` — `X` is a real grade held by real magical beasts.

## 7. Networking

`network.ModNetwork` owns protocol registration (`event.registrar("1")`) and delegates to 22 feature-specific `ModNetwork*` classes. Keep payloads inside the owning feature’s network package; only shared codecs belong in `network.PacketCodecUtils`.

### Conventions

- Names encode direction: `*C2SPacket`/`*C2SPayload` for client requests; `*S2CPacket`/`*S2CPayload` for server results/sync.
- Define a bounded `StreamCodec` and payload `Type`; do not trust arbitrary client strings, collection sizes, slots, or target IDs.
- Register C2S handlers server-side and schedule work onto the correct thread. Validate held items, permissions, range, ownership, cooldowns, requirements and current state **again** on the server.
- Client handlers update a client state holder or open/render UI; they must not become the source of game truth.
- Use targeted sync/deltas after a mutation, and lifecycle sync on login, respawn and dimension change. Feature lifecycle handlers are part of that contract.

### Representative flows

```text
Spell: client select/assign/cast request → server validates wand + data + requirement + cooldown
       → server executes spell and persists data → S2C delta updates HUD/cache.
Broom: client input sample → BroomInput C2S → server BroomEntity physics → normal entity tracking/render state.
Vault: player opens Goblin UI → server state/transaction → Vault sync S2C → client cache/screen.
Form: client request → server transition/state → form/transition sync S2C → client overlay/model modifiers.
```

## 8. Player and entity data

NeoForge attachments are the canonical persistent-state mechanism. `ModAttachments.registerData(...)` adapts older `save()/load()` data classes to `IAttachmentSerializer`; most player attachments use `copyOnDeath()`.

Important player attachments include `SPELL_DATA`, `VAULT_DATA`, `HERITAGE_DATA`, `SKILL_DATA`, `VOCATION_DATA`, `SKILL_BONUS_DATA`, `BESTIARY_DATA`, `PLAYER_ABILITY_DATA`, `OWL_DATA`, `PROFESSION_DATA`, `PLAYER_STATS`, `MEMORIES`, Floo destinations, blood pacts, dark-arts state, Patronus data, mental state and several combat/control states. `WandAttachments` adds bonded-wand and resonance data.

Data components are for a particular stack, not a player. `WandComponents` provides wand wood/core/flexibility/master/allegiance/bond history/corruption/integrity/casts/length/configuration. `ModDataComponents` owns cross-feature stack state (brew ID, creation tick, pocket IDs/locks, artefact/Horcrux state, bag inventory, pact references, etc.). Use a `Codec` for persistence and a `StreamCodec` only when clients need the value.

Avoid direct NBT in new item features. Attachment NBT remains appropriate only behind an attachment serializer or existing migration boundary.

## 9. Rendering and UI

`WizardsAndBeastsClient` is the client bootstrap. It registers renderers, model layers, particles, key bindings, GUI overlays and menu screens. The client package contains both presentation and **read-only client caches** populated by S2C packets.

- **HUD/overlays:** spell diamond, Obscurus, effect full-screen overlays, Crucio, transition, Floo and stat HUD; debug overlays are config-gated.
- **Screens:** character sheet and skill UI, spell menus, vault, map, heritage, handbook, Floo, wandmaker bench, Ollivander trial, pocket configuration, Niffler pouch and Hermione’s bag.
- **Entities:** GeckoLib renderers/models cover brooms, Goblin Teller, Niffler and appropriate creatures; standard/custom renderers cover projectiles, Patronus, shields and forms.
- **World effects:** `WandBeamRenderer`, glow and Protego renderers, Apparition and Legilimency render hooks, particles and client event handlers.
- **Mixins:** limited to `mixin/**`; keep side-specific mixins in `mixin/client/**`.

No shader subsystem was identified in this source snapshot. New rendering code belongs under `client/**`, registered from `ClientSetup` or `WizardsAndBeastsClient`, and must not leak into dedicated-server classloading paths.

## 10. World generation

- `ModFeatures` registers custom tree features; `world.tree.{Elder,Yew,Holly,Rowan}TreeFeature` implements generation.
- JSON configured and placed features live under `data/wizards_and_beasts/worldgen/{configured_feature,placed_feature}`; NeoForge biome modifiers install trees, plants and selected spawns.
- `AzkabanStructures` registers the Azkaban structure, its one piece (`AzkabanPiece`, drawn by `structure.blueprint`) and `OnePerWorldPlacement`. Structure and structure-set JSON live under `worldgen/structure*`.
- `ModDimensions` exists as a registry location, but this snapshot does not establish a completed custom-dimension gameplay pipeline. Do not claim a new dimension without source evidence.

For new worldgen, add the runtime feature/structure registration first, then the configured/placed/biome modifier JSON and datagen where applicable. Test with `runData` and an actual generated world.

### The Marauder's Map

Four streams reach an open map, kept separate because their shapes are opposite:

| Stream | Payload | Cadence | Owner |
|---|---|---|---|
| Moving dots | `MapSyncS2CPayload` | every 5–12 ticks, scaled by viewer count | `MaraudersMapTracker` |
| Charted terrain | `MapRegionS2CPayload` | ≤3 regions/tick while any are pending | `MapAtlasStreamer` |
| Close view | `MapSheetsS2CPayload` | ≤12 sheets/tick around the place being read (`MapLookC2SPayload`) | `MapAtlasStreamer` |
| Markers | `MapMarkersS2CPayload` | on change only | `MapAtlasStreamer` |

Coordinate spaces, all in `MapGeometry`: **1 tile = 1 chunk = 16 blocks**, **1 region = 32×32 tiles
= 512 blocks**. Regions are the unit of storage, of transfer and of the client cache. Everything is
shift arithmetic — `/` and `%` round toward zero, which folds the four tiles at the origin into one
and mirrors the negative half of the world.

Storage is `SavedData` keyed by a `MapId` on the stack, not an item component: an `ItemStack`'s
components re-send on every inventory change, so a well-explored atlas would ship whenever the
holder picked up a cobblestone. Regions store `short` palette indices into `MapAtlas`'s biome
palette rather than a datapack ordinal, so a pack change cannot repaint a saved world.

**Two drawings, one map.** The country view reads one tile a chunk from `MapRegion`. The close view reads a `MapSheet`
per chunk (`map/chart/`, plain Java): 16x16 cells from above, ground height per 4x4, up to three floor plans
(`MapStorey`: upper, ground, below, counted from the ground where the holder is) and the names off the signs.
`MapSurfaceSurveyor` draws the first from the heightmap; `MapRoomSurveyor` draws the second by spreading over the floor
from the holder's feet and stopping at doors, so a room is only ever drawn by somebody who is in it. Sheets are kept
packed (`MapSheetBook`), at most 16384 a dimension.

On the client `client/map/ink/` turns either into 128 px pages of ink (`DetailPainter`, `CountryPainter`, no Minecraft
in them, so they can be rendered and tested alone), `MapPages` keeps them as textures and repaints three a frame, and
`MaraudersMapScreen` lays names, dots, footprints and marks over them.

Three invariants worth not breaking:

1. **The surveyor never loads a chunk.** It reads `getChunkNow` only. A map that could force chunks
   would chart a continent from a chair and generate terrain on the server thread to do it.
2. **Nothing is drawn that the holder could not see.** A tile is a biome and a relief band, the view from above stops at
   the first ground or roof, and rooms need somebody in them. Ore and buried bases never reach the client. Structures are gated separately:
   `MapDiscoveryRule.Reveal.AUTO` marks anything topping out at or above sea level from above and
   requires everything else to be entered.
3. **The Chamber of Secrets is not on it.** Structures in the tag `off_the_marauders_map` are neither drawn nor named,
   and whoever is inside one disappears from the map (`MapSecrets`).

## 11. AI and entities

| Entity family | Implementation | Behaviour / rendering / spawning |
|---|---|---|
| Generic roster | `GenericGroundBeastEntity`, `GenericFlyingBeastEntity`, `GenericAquaticBeastEntity`, `GenericSessileBeastEntity` | Chosen from manifest locomotion. JSON supplies runtime traits/attributes; spawn placement is handled by `BeastSpawnHandler`. |
| Dragons | `DragonEntity` | Ten manifest IDs use shared fire/venom behaviour, with tuning from the nested `dragon` definition block. |
| Niffler | `NifflerEntity`, `BabyNifflerEntity`, `entity.niffler.ai.*` | Custom goals, carried-Niffler/happiness attachments, pouch interaction, GeckoLib renderer and dedicated packets. |
| Goblin Teller | `GoblinTellerEntity` | Interaction opens the vault flow; GeckoLib renderer. |
| Broom | `BroomEntity` | Not an AI mob: server receives rider input and applies flight/collision physics. |
| Spell entities | `SpellProjectileEntity`, `ProtegoShieldEntity`, `PatronusEntity`, `BeastHexProjectile`, `WizardingThrownEntity` | Server-combat entities with specialised renderers/effects. |
| Forms | `FormMannequinEntity` and form render state | Provides visual/form transition support; player form rules remain in `form/**`. |
| Dementor / Azkaban | `DementorEntity`, `entity.azkaban.goal.*` | Azkaban-specific hostile/goal layer and soul-drain effects. |

The generic creature model deliberately trades per-creature Java classes for data-defined variants. A new creature normally requires both a `ModCreatures.MANIFEST` entry (ID, locomotion, hitbox) and a matching creature JSON. This is a dual-source contract and must stay aligned.

## 12. Coding conventions

- **Names:** lowercase snake_case for registry/data IDs; UpperCamelCase classes; package names follow feature ownership. Prefer explicit names such as `SpellDataSyncS2CPacket` over vague `SyncPacket`.
- **Immutability:** records and `Codec`/`StreamCodec` are used heavily for definitions and packet values. Prefer immutable definition objects and explicit builders where construction is non-trivial.
- **Registration:** use `DeferredRegister`/holders for NeoForge registries. Keep the registration declaration near the owning feature registry.
- **Events:** event subscribers are feature-scoped under `event/**`; static handlers normally use `@EventBusSubscriber`. Mod-bus lifecycle registration belongs in bootstrap classes.
- **Client separation:** client code belongs in `client/**`; packet client handling is outside shared payload records where possible. Never import client-only distribution APIs into common item/entity code.
- **Validation:** packet/server command paths fail closed. Validate on the server; return a player-facing reason where meaningful; use `SpellRejectCodes`/telemetry patterns as the spell reference.
- **Logging:** `LogUtils.getLogger()` is used by core loading paths. Log bad resource definitions with enough ID/context to fix the JSON; avoid log spam in tick loops.
- **Utilities:** use existing `util` helpers (colour, math, NBT, namespace migration) and `PacketCodecUtils` before creating a duplicate helper.
- **No dependency injection framework:** construction is static registry/event wiring plus explicit service/manager calls. Preserve this style unless a cross-project architectural decision changes it.

## 13. Data generation

`datagen.ModDataGenerators` registers the client data providers. The providers are:

- `ModModelProvider` — block states and item/block models.
- `ModLanguageProvider` — generated language keys.
- `ModBlockTagsProvider` and `ModItemTagsProvider` — tag output.
- `ModLootTableProvider`, `ModBlockLootTableProvider`, `ModEntityLootTableProvider` — loot tables.
- `ModRecipeProvider` — recipes and recipe advancements.

Run `./gradlew runData` after changing a provider. Generated files are committed under `src/generated/resources`; do not hand-edit a generated file as the durable source. `processResources` merges generated and main resources, and explicitly merges `en_us.json` key-by-key with hand-authored values taking precedence.

## 14. Build system

`build.gradle` uses `java-library`, `maven-publish`, `idea`, and `net.neoforged.moddev` `2.0.140`. Java toolchains are pinned to 21. The sole declared runtime library is GeckoLib. Test dependencies are JUnit Jupiter 5.11.4.

Key tasks:

| Task | Purpose |
|---|---|
| `./gradlew test` | JUnit/unit and codec/regression tests |
| `./gradlew runData` | Generate committed resources |
| `./gradlew runGameTestServer` | Headless NeoForge server; runs the registered game tests and exits. As of 2026-09-17 that is 84 scenarios; the wand cast/release path is covered by `gametest/WandCastLifecycleTests`, `WandCastRaceTests` and `AfterDeathInputTests`, so a green run proves both that the server boots and that those scenarios pass. Everything outside the cast path still has no in-world coverage — see `KNOWN_ISSUES.md` §8. **1.21.11 has no `@GameTest` annotation**: tests are entries in the `TEST_INSTANCE` registry, added via NeoForge's `RegisterGameTestsEvent` on the mod bus. |
| `./gradlew build` | Compile, process resources and package JAR |
| `./gradlew runClient` / `runServer` | Development client/server |

CI's intended gate is test → datagen → GameTest server → build. Current alpha notes flag that `runServer` can fail during local NeoForge bootstrap on some environments; retain the boot-smoke-test run before treating ordinary server launch as verified. Actual GameTest coverage (structure placement, block-entity interaction) is a known gap — not yet implemented.

## 15. Important classes

The following high-leverage classes are the primary map for contributors (full names are intentionally given for code search):

| Class | Responsibility | System |
|---|---|---|
| `at.koopro.wizardsandbeasts.WizardsAndBeastsMod` | Common bootstrap, registrations, reload listeners | Core |
| `at.koopro.wizardsandbeasts.WizardsAndBeastsClient` | Client bootstrap | Client |
| `at.koopro.wizardsandbeasts.registry.ModItems` | Item deferred register | Registry |
| `at.koopro.wizardsandbeasts.registry.ModBlocks` | Block deferred register and composition | Registry |
| `at.koopro.wizardsandbeasts.registry.ModEntities` | Fixed entity types | Entity |
| `at.koopro.wizardsandbeasts.registry.ModCreatures` | Creature manifest/entity/egg registration | Creature |
| `at.koopro.wizardsandbeasts.registry.ModAttachments` | Persistent attachments | Data |
| `at.koopro.wizardsandbeasts.registry.ModDataComponents` | Cross-feature item components | Data |
| `at.koopro.wizardsandbeasts.wand.WandComponents` | Wand stack components | Wand |
| `at.koopro.wizardsandbeasts.wand.WandAttachments` | Wand player attachments | Wand |
| `at.koopro.wizardsandbeasts.registry.ModBlockEntities` | Block entities | Registry |
| `at.koopro.wizardsandbeasts.registry.ModMenuTypes` | Menu types | UI |
| `at.koopro.wizardsandbeasts.registry.ModAttributes` | Custom attributes | Stats |
| `at.koopro.wizardsandbeasts.effect.ModEffects` | Custom effects | Combat |
| `at.koopro.wizardsandbeasts.network.ModNetwork` | Payload registration root | Networking |
| `at.koopro.wizardsandbeasts.network.PacketCodecUtils` | Shared packet codecs | Networking |
| `at.koopro.wizardsandbeasts.spell.core.Spells` | Hybrid spell registry | Spells |
| `at.koopro.wizardsandbeasts.spell.core.Spell` | Spell abstraction | Spells |
| `at.koopro.wizardsandbeasts.spell.def.SpellReloadListener` | JSON spell reload | Spells |
| `at.koopro.wizardsandbeasts.spell.cast.SpellCastService` | Cast orchestration | Spells |
| `at.koopro.wizardsandbeasts.spell.cast.SpellExecutor` | Generic execution dispatch | Spells |
| `at.koopro.wizardsandbeasts.spell.beam.WandBeamChannelLogic` | Channelled beam server logic | Spells |
| `at.koopro.wizardsandbeasts.spell.data.PlayerSpellData` | Loadout/known/cooldown state | Spells |
| `at.koopro.wizardsandbeasts.spell.learning.SpellLearningService` | Learning eligibility + the one write | Spells |
| `at.koopro.wizardsandbeasts.spell.learning.SpellSource` | `spell_source` component read/write, registry-free naming | Spells |
| `at.koopro.wizardsandbeasts.item.spell.SpellSourceItem` | Reading a book teaches its spell | Spells |
| `at.koopro.wizardsandbeasts.spell.study.SpellScriptoriumBlock` | Study Lectern — scribes a known spell into a blank book (id: `spell_teacher`) | Spells |
| `at.koopro.wizardsandbeasts.loot.SpellbookLootModifier` | Rolls a written book into world loot | Spells |
| `at.koopro.wizardsandbeasts.spell.proficiency.SpellProficiencyTracker` | Cast mastery | Spells |
| `at.koopro.wizardsandbeasts.item.wand.WandItem` | Wand interaction/casting item | Wand |
| `at.koopro.wizardsandbeasts.wand.customization.WandModuleLoader` | Module reload | Wand |
| `at.koopro.wizardsandbeasts.wand.customization.WandModuleRegistry` | Module store/bootstrap | Wand |
| `at.koopro.wizardsandbeasts.wand.registry.WandDatapackRegistries` | Dynamic wand data registries | Wand |
| `at.koopro.wizardsandbeasts.wand.allegiance.AllegianceSystem` | Wand ownership/allegiance | Wand |
| `at.koopro.wizardsandbeasts.wand.bench.WandmakersBenchBlockEntity` | Bench state | Wand |
| `at.koopro.wizardsandbeasts.wand.making.WandmakingRules` | Wood x core pairing rule | Wand |
| `at.koopro.wizardsandbeasts.skill.SkillNodeLoader` | JSON skill rebuilding | Skills |
| `at.koopro.wizardsandbeasts.skill.SkillSystemAPI` | Gameplay skill queries | Skills |
| `at.koopro.wizardsandbeasts.skill.data.PlayerSkillData` | Player skill state | Skills |
| `at.koopro.wizardsandbeasts.skill.vocation.VocationLoader` | Vocation reload | Skills |
| `at.koopro.wizardsandbeasts.heritage.data.PlayerHeritageData` | Heritage persistence | Heritage |
| `at.koopro.wizardsandbeasts.heritage.obscurial.ObscurialTierRules` | Obscurial rules | Heritage |
| `at.koopro.wizardsandbeasts.form.TransitionManager` | Form transitions | Forms |
| `at.koopro.wizardsandbeasts.ability.AnimagusAbilityService` | Animagus service | Forms |
| `at.koopro.wizardsandbeasts.broom.BroomEntity` | Flight physics | Brooms |
| `at.koopro.wizardsandbeasts.client.broom.BroomClientInputHandler` | Client flight input | Brooms |
| `at.koopro.wizardsandbeasts.bestiary.BestiaryEntryLoader` | Bestiary reload | Bestiary |
| `at.koopro.wizardsandbeasts.bestiary.data.PlayerBestiaryData` | Discovery state | Bestiary |
| `at.koopro.wizardsandbeasts.creature.CreatureDefinitionLoader` | Creature JSON reload | Creatures |
| `at.koopro.wizardsandbeasts.creature.CreatureDefinition` | Creature schema | Creatures |
| `at.koopro.wizardsandbeasts.entity.creature.GenericGroundBeastEntity` | Ground generic creature | Creatures |
| `at.koopro.wizardsandbeasts.entity.creature.GenericFlyingBeastEntity` | Flying generic creature | Creatures |
| `at.koopro.wizardsandbeasts.entity.creature.GenericAquaticBeastEntity` | Aquatic generic creature | Creatures |
| `at.koopro.wizardsandbeasts.entity.creature.DragonEntity` | Dragon specialisation | Creatures |
| `at.koopro.wizardsandbeasts.entity.niffler.NifflerEntity` | Niffler behaviour | Entity |
| `at.koopro.wizardsandbeasts.entity.goblin.GoblinTellerEntity` | Vault NPC | Economy |
| `at.koopro.wizardsandbeasts.brew.Brews` | Brew store | Brewing |
| `at.koopro.wizardsandbeasts.brew.def.BrewReloadListener` | Brew reload | Brewing |
| `at.koopro.wizardsandbeasts.brew.CauldronBrewing` | Cauldron interaction | Brewing |
| `at.koopro.wizardsandbeasts.currency.vault.PlayerVaultData` | Vault balances | Economy |
| `at.koopro.wizardsandbeasts.currency.vault.CurrencyHelper` | Currency conversion | Economy |
| `at.koopro.wizardsandbeasts.floo.FlooNetworkManager` | Floo destinations | Travel |
| `at.koopro.wizardsandbeasts.apparition.ApparitionServerLogic` | Authoritative Apparition mechanics | Travel |
| `at.koopro.wizardsandbeasts.map.MapGeometry` | Block/tile/region coordinate math (pure, tested) | Map |
| `at.koopro.wizardsandbeasts.map.MapAtlas` | One map's charted world: biome palette, regions, markers | Map |
| `at.koopro.wizardsandbeasts.map.MapRegion` | 32x32-tile square + its run-length codec | Map |
| `at.koopro.wizardsandbeasts.map.MaraudersMapAtlasStore` | `SavedData` holding every atlas, keyed by `MapId` | Map |
| `at.koopro.wizardsandbeasts.map.MapSurveyor` | Chunk survey + structure/landmark discovery | Map |
| `at.koopro.wizardsandbeasts.map.MapSessions` | Open-map lifecycle (one owner for three streams) | Map |
| `at.koopro.wizardsandbeasts.map.MapAtlasStreamer` | Ships regions/markers to open maps | Map |
| `at.koopro.wizardsandbeasts.map.MapMarkerService` | The one authorization gate for waypoint edits | Map |
| `at.koopro.wizardsandbeasts.map.MaraudersMapTracker` | Live entity sweep (the moving dots) | Map |
| `at.koopro.wizardsandbeasts.map.chart.MapSheet` | One chunk close up: from above, three floors, names (pure, tested) | Map |
| `at.koopro.wizardsandbeasts.map.MapRoomSurveyor` | Draws the room the holder is in | Map |
| `at.koopro.wizardsandbeasts.map.MapSurfaceSurveyor` | Draws trees, water, paths and roofs from above | Map |
| `at.koopro.wizardsandbeasts.client.map.MapView` | World to page, five fixed distances (pure, tested) | Map |
| `at.koopro.wizardsandbeasts.client.map.ink.DetailPainter` | Inks the close view (pure, tested) | Map |
| `at.koopro.wizardsandbeasts.client.map.ink.CountryPainter` | Inks the country view (pure) | Map |
| `at.koopro.wizardsandbeasts.trunk.template.PocketTemplateLoader` | Pocket template reload | Storage |
| `at.koopro.wizardsandbeasts.trunk.TrunkBlockEntity` | Trunk/pocket state | Storage |
| `at.koopro.wizardsandbeasts.block.floo.FlooFireplaceBlockEntity` | Floo block state | Travel |
| `at.koopro.wizardsandbeasts.memory.PlayerMemoryData` | Memory persistence | Memory |
| `at.koopro.wizardsandbeasts.bloodpact.BloodPactRecord` | Pact schema | Blood pacts |
| `at.koopro.wizardsandbeasts.azkaban.structure.AzkabanStructures` | Structure registration | Worldgen |
| `at.koopro.wizardsandbeasts.azkaban.structure.AzkabanStructure` | Structure generation | Worldgen |
| `at.koopro.wizardsandbeasts.registry.ModFeatures` | Feature registration | Worldgen |
| `at.koopro.wizardsandbeasts.world.ModConfiguredFeatures` | Feature keys | Worldgen |
| `at.koopro.wizardsandbeasts.client.ClientSetup` | Renderer/layer setup | Client |
| `at.koopro.wizardsandbeasts.client.spell.SpellClientInputHandler` | Spell input | Client |
| `at.koopro.wizardsandbeasts.client.spell.hud.SpellDiamondOverlay` | Spell HUD | Client |
| `at.koopro.wizardsandbeasts.client.wand.WandBeamRenderer` | Wand beam visuals | Client |
| `at.koopro.wizardsandbeasts.client.form.TransitionEffectRenderer` | Form overlays | Client |
| `at.koopro.wizardsandbeasts.client.particle.ModParticleProviders` | Particle factories | Client |
| `at.koopro.wizardsandbeasts.datagen.ModDataGenerators` | Datagen registration | Datagen |
| `at.koopro.wizardsandbeasts.datagen.ModModelProvider` | Models/blockstates | Datagen |
| `at.koopro.wizardsandbeasts.datagen.ModRecipeProvider` | Recipes | Datagen |
| `at.koopro.wizardsandbeasts.module.ModuleManager` | Feature gating | Modules |
| `at.koopro.wizardsandbeasts.util.NamespaceMigration` | Legacy ID migration | Compatibility |
| `at.koopro.wizardsandbeasts.command.WandbCommands` | `/wandb` command root | Commands |

## 16. Extension guide

### Add a spell

1. Decide whether it is data-expressible. Prefer `data/.../spells/<id>.json` plus `SpellDefinition`/effect components. Create Java only for genuinely bespoke state, targeting, entities or timing.
2. For Java, subclass/implement the `Spell` contract in `spell.impl` (or a feature subpackage), register through `Spells.register(...)`, and build `SpellProperties`/requirements.
3. Route through existing cast types/`SpellExecutor` before adding a new dispatcher branch.
4. Add skill unlock/proficiency data as appropriate, assets/lang, tests for codecs/rules, and a packet only if no existing cast/sync flow covers it.
   - **Nothing sells spells.** If the spell should be findable, add its id to a `spellbook_*` loot-modifier pool (`data/.../loot_modifiers/`); `SpellbookLootPoolTest` checks the id resolves and is neither a Dark Art nor an Obscurial ability. Otherwise it is reached through a skill node's `learn_spell` effect, or scribed by a player who already knows it.
   - Gates go in `SpellLearningEligibility` and nowhere else. Every learning path asks it.
5. Test normal cast, rejection, cooldown, dedicated-server safety, reload (JSON), death/respawn sync and multiplayer latency.

### Add a creature

1. Add `ModCreatures.Spec(id, locomotion, width, height)`; use `DRAGON_IDS` only for dragon behaviour.
2. Add `data/.../creatures/<id>.json` validated by `CreatureDefinition.CODEC`.
3. Add bestiary entry, loot, model/texture/animation, lang, spawn egg assets and biome modifier/spawn placement if intended.
4. Use a bespoke entity class only when generic locomotion/traits cannot express behaviour; then register it in `ModEntities` and bind attributes/rendering/spawns.

### Add a block or item

1. Register through `ModBlocks`/the relevant block helper or `ModItems`/the relevant grouped item registry.
2. Register a block item with the holder rather than prematurely calling `.get()`.
3. Add datagen hooks for model, blockstate, loot, tags, recipe and language; run `runData` and commit output.
4. Add block entity/menu/client screen only when the block genuinely owns state or interaction UI.

### Add a skill, structure, packet, screen, wand module, or datapack type

- **Skill:** author a `skill_nodes/<tree>/<id>.json`; use the existing effect vocabulary, prerequisite IDs and layout fields. Extend codecs/effects only when the existing model cannot represent the behaviour.
- **Structure:** register type/piece/placement in `AzkabanStructures`-style code, then supply `worldgen/structure`, structure-set/template resources, placement and biome integration.
- **Packet:** place a bounded payload in the owning `network/<feature>` package, register it in that feature’s `ModNetwork*`, validate at the authoritative side, and add a codec-boundary test.
- **Screen:** register `MenuType`, create a server menu with network constructor, bind the screen in `WizardsAndBeastsClient`, and sync only the data it needs.
- **Wand module:** add data/definition using `WandModuleLoader`/registry conventions; ensure its evaluation is server-safe and tooltips/client UI read synced data only.
- **New reloadable type:** define an immutable definition plus codec, add a reload listener/store, register it from the common bootstrap, clear/rebuild atomically, log failures with IDs, document folder/schema and test malformed input.

## 17. Roadmap and status

### Complete or materially implemented

Wands, spellcasting, skills, heritage/profession selection, forms, brooms, vaults, generic creatures/bestiary, tree/plants/worldgen, brewing MVP, Floo, storage/trunks, core artefacts, client HUD/screens and datagen are present.

### Active / in progress

- Skill-tree chart UI/assets are currently uncommitted workspace work.
- Alpha hardening: multiplayer spell/channel behaviour, lifecycle sync, balance, debug polish and high-player-count map/beam tuning.
- Asset coverage and localisation continue alongside systems.

### Planned or explicitly incomplete

- House-specific progression/mechanics are intentionally not part of this alpha.
- Pre-beta large-server soak, further UI/admin-flow polish and more content are noted in §21.9.
- Some module-gated dark-arts/artefact content is present but intentionally disabled or not fully wired.

## 18. Known issues and technical constraints

> Player-facing limitations live in [`KNOWN_ISSUES.md`](../KNOWN_ISSUES.md), derived from `ModuleDefaults`. This section is the *engineering* list: constraints a contributor has to work around, not things a player will notice.

- The wand release is one token per server-observed hold (`WandCastSessions` + `CastReleaseGate`); rapid, duplicated, late and cross-player releases are covered by `WandCastRaceTests`. What no test covers is a real network — see `KNOWN_ISSUES.md` §8. Interrupted beam channels still cost no cooldown (§8c.2).
- `runServer` can fail in some local environments during NeoForge bootstrap; this is not the same as a confirmed code failure, but must be reproduced/resolved before release confidence.
- Balance values are intentionally provisional.
- Debug logs/visuals and a small number of TODOs remain; source scan currently finds nine `TODO`/`FIXME` markers, including an unresolved Floo fireplace asset.
- The mod has legacy namespace and attachment compatibility paths. Do not remove them without a migration/version policy and save tests.
- Creature registry facts are duplicated between Java manifest and JSON definitions; mismatches are a release risk.
- Generated resources are committed. A stale datagen run can produce source/resource drift even when Java compiles.

## 19. Architecture review

### Documentation drift

`ARCHITECTURE.md` identifies itself as partial and is demonstrably stale in places: it describes a 27-spell composition and an older NeoForge version, while current source has 32 bundled spells and `gradle.properties` specifies NeoForge `21.11.42`. Preserve it as historical context, but update it from this reference/source before relying on it for implementation decisions.

### High-value refactor opportunities

1. **Unify content validation:** validate `ModCreatures.MANIFEST` against creature JSON, bestiary entries, assets and spawn/loot declarations in one test/datagen validation pass.
2. **Clarify component ownership:** `ModDataComponents` and `WandComponents` both own deferred data-component registers. The domain split is reasonable, but document it and avoid third component registries.
3. **Reduce implicit class-loading registration:** `ModBlocks` calls location-registry `init()` methods in a static block. It works, but explicit constructor-time registration is easier to audit and less fragile around init order.
4. **Codify feature readiness:** `ModuleManager` gating, TODO tracker, alpha status and audit documents should feed one maintained feature-status matrix so “registered”, “craftable”, “enabled”, and “production-ready” cannot be confused.
5. **Keep client caches bounded:** client static state holders are appropriate caches but need lifecycle clears and should never be treated as authoritative. The existing refactor log already calls this out.
6. **Add integration tests for reload and multiplayer:** codec/unit tests are strong; add GameTests or dedicated-server harness coverage for `/reload`, reconnect, dimension change, active channels and repeated UI transactions.

## 20. Final technical summary

Wizards & Beasts is a feature-rooted NeoForge 1.21.11 RPG mod. `WizardsAndBeastsMod` wires standard NeoForge registries, attachments, components, packets, entity attributes and reload listeners; feature packages then own their server logic, data models, events, packets and client presentation. The authoritative gameplay path is server-side, while clients provide input, cached synchronised state and rendering.

For a contributor, the governing pattern is: **put code in the owning feature package; use NeoForge deferred registries for game objects; use attachments for persistent player/entity state; use data components for per-stack state; make variant-heavy content reloadable JSON; validate every client request server-side; keep client classes out of shared logic; generate standard resources through datagen; and test both codecs and lifecycle/multiplayer behaviour.**

Before implementing a feature, inspect its nearest existing analogue, update its data/assets/tests/sync path as a single change, run `test` and `runData`, then use `runGameTestServer` or a real multiplayer smoke test where the feature crosses the client/server boundary.

## 21. Alpha Release Gates & Smoke Checks

> The by-hand scenario list moved to [`ALPHA_SMOKE.md`](../release/ALPHA_SMOKE.md), which states what each step should show and what the automated gate covers instead. This section keeps the gate order and the release policy.

> Merged from `ALPHA_STATUS.md` (2026-07-18). Detailed bug tracking with file:line references lives in `FULL_AUDIT_REPORT.md` (stable `AUD-*` IDs) and `ALPHA_IMPROVEMENT_AUDIT.md` (broader design/gameplay findings). Open audit-tracked items include: Dark Arts gating gap on Avada/learning (`AUD-F-001/002`), Protego recast self-shatter (`AUD-E-001`), wand-tip cache (`AUD-C-001/002`).

### 21.1 Known Issues (0.1.0-alpha.1)
- Rapid and duplicated wand releases resolve to at most one cast per hold (verified in game tests on mock connections, not over a real network). An interrupted beam channel costs no cooldown — `KNOWN_ISSUES.md` §8c.2.
- Obscurial ability input (`N`/`M`) is dark-form only by design; players expecting spell-slot behavior may need onboarding guidance.
- Balance values are provisional and may change quickly across alpha builds.
- Some debugging-focused visuals and logs may still be present while alpha hardening continues.
- Legacy-world namespace migration is complete; canonical IDs are `wizards_and_beasts:*`, while `WizardsAndBeastsMod:*` remains legacy-compatibility input during migration paths.
- `runServer` can fail on some local environments with `FatalStartupException: Couldn't find Minecraft server thread` during NeoForge launch bootstrap; `compileJava/test` and `runGameTestServer` remain the current CI-style verification path while this startup issue is investigated. Note: `runGameTestServer` runs four in-world cast-lifecycle scenarios as of 2026-09-03; every other system still has no in-world coverage (see `KNOWN_ISSUES.md` §8).
- `time_turner` intentionally uses a simplified gameplay-safe world-time advance mechanic and is not a full canonical time-travel simulation.
- House assets now have flavor parity coverage, but house-specific mechanics/progression are still intentionally not implemented in this alpha.
- Datapack spells (`episkey`, `frigora`, `levicorpus`) now keep JSON definitions for tuning, while bespoke Java handlers provide lore-focused runtime behavior.
- Regional/non-canonical currency handling (for example `dragot`) remains a gameplay extension and is intentionally separated from canonical UK coin conversion logic.

### 21.2 Test Environment
- Minecraft: `1.21.11`
- NeoForge: `21.11.42`
- Java: `21`
- Mod jar: build artifact from CI or local `build/libs`

### 21.3 Installation
**Client (singleplayer or multiplayer):** Install Java 21 → Install NeoForge for Minecraft 1.21.11 → Place jar in `mods` → Launch and verify mod list.

**Dedicated Server:** Install Java 21 → Create NeoForge server for 1.21.11 → Place jar in server `mods` → Start and confirm no startup errors.

### 21.4 Recommended Alpha Scenarios
1. Fresh world wizarding progression start.
2. Spell slot assign/select/cast loop for all four slots.
3. Channel spell hold and release behavior under normal latency and poor latency.
4. Save/reload and reconnect after active spell usage.
5. Dedicated server session with at least two clients.

### 21.5 Bug Report Format
Include: alpha version, environment, MC/NeoForge/Java versions, reproduction steps, expected/actual result, `latest.log` and crash report. For Obscurial issues also include: active form, ability key used, HUD cooldown/readiness state, approx. latency.

### 21.6 Save Safety
- Alpha builds may contain compatibility-breaking changes.
- Back up worlds before upgrading between alpha versions.

### 21.7 Systems Checklist (multi-feature smoke pass)
- **Heritage (type) + professions:** On first join without a chosen type, the selector opens. After choosing, `/wandb type info` shows current type and profession state. `/wandb type list` lists all types. Profession commands under `/wandb type profession ...` (`list`, `info`, `unlock`, `select`, `points`). Changing another player's type requires operator (`type set` / `type reset`).
- **Vault (Gringotts):** Talk to Goblin Teller NPC to open vault UI (deposit/withdraw/sync). Verify balances update and no disconnects under multiplayer lag.
- **Skills:** Earn skill points from XP level-ups, choosing heritage, and spell proficiency milestones (`SkillEvents`). Spend with `/wandb skill unlock <skillId>` (survival). `/wandb skill points` shows balance. `/wandb skill info` and `/wandb skill list` are reference commands. Giving points, force-unlocking, or resets require operator permission.
- **Spells:** Learn via unlocked skills (`LearnSpell` effects) or `/wandb spell learn <spellId>`. Cast with wand and slot HUD. `/wandb spell reset` and `/wandb spell learnall` restricted to operators.
- **Obscurial abilities (dark form only):** Separate from spell slots; `SpellLearningEligibility` refuses them outright, so no spell source can teach one and no loot pool may list one, and they never appear in slot assignment. Enter dark form, then `N` = `Obscurus Surge`, `M` = `Obscurus Grasp`. Verify cooldown/readiness in Obscurus HUD panel and action-bar feedback for lockout/cooldown/invalid-form.
- **Forms and size (admin-heavy):** `/wandb wizform list` informational for anyone. Applying forms/size to players is operator-only (`wizform set|reset`, `/wandb wizsize` subtree).
- **Morph debug tools:** Under `/wandb debug wizmorph ...` (operators only).

### 21.8 Release Candidate Gate (alpha.2+)
For every release candidate, run all checks before tagging:
- `./gradlew test` must pass (packet codec bounds + sync regression tests included).
- `./gradlew runData` must pass (generated resources up to date for this commit).
- Fresh server boot (`./gradlew runGameTestServer`) must start cleanly with no startup errors.
- Two-client dedicated smoke pass: Client A and B join same server → validate heritage selection, spell select/assign/cast, skill unlock, form sync → validate reconnect after dimension change and death/respawn → validate lifecycle re-sync after login, respawn, dimension change.
- Record any failures under Known Issues with reproduction steps.
- RC policy: if any gate fails, do not tag/release until Known Issues updated with environment + reproduction + logs.

### 21.9 Pre-Beta Confidence Gate
Before pre-beta signoff, run this full gate twice on fresh server boots:
- `./gradlew test` passes.
- `./gradlew runData` passes and generated resources updated.
- Fresh server boot (`./gradlew runGameTestServer`) starts cleanly.
- Two-client dedicated smoke: heritage/type select, spell assign/select/cast, skill unlock, form transitions; Floo grate destination bind + travel with Floo Powder; timed brewing completion with valid heat and pause behavior with missing heat.
- 30-minute dedicated soak: sustained Marauder's Map use, beam channeling, form transitions; no server tick collapse, no stuck transitions, no runaway sync spam.

### 21.10 Lore Accuracy Smoke (major-pass addendum)
Add this short pass before release tagging:
- **Currency economy:** Verify denomination crafting both directions: `29 Knut -> 1 Sickle`, `17 Sickle -> 1 Galleon`, reverse conversions preserve totals.
- **Niffler behavior:** Verify dropped `Knut/Sickle/Galleon` prioritized over non-canonical currency. Verify Niffler steals single highest-value canonical coin first when multiple denominations exist.
- **Spells datapack tuning:** Verify `Levicorpus`, `Frigora`, `Episkey` load from datapack definitions and cast with updated sounds/effect windows.
- **Localization source-of-truth:** Run `./gradlew runData` and verify generated `en_us.json` contains both names and `.desc` lore tooltip entries.
- **House flavor parity:** Verify all four houses expose portrait flavor entries (`portrait_gryffindor_common`, `portrait_slytherin_common`, `portrait_ravenclaw_common`, `portrait_hufflepuff_common`) with localized title/author text.
- **World placement lore pass:** Verify custom tree features still generate in intended biome families after `minecraft:biome` guardrail addition. Verify wizarding plant patches generate naturally: `mandrake_patch` in forest-family biomes, `mallowsweet_patch` in meadow/plains/flower-forest biomes, `devils_snare_patch` in dark/swamp-family biomes.

### 21.11 Coming Soon (post-0.1.0-alpha.1)
- Typed full/delta sync rollout for additional systems.
- Automated gameplay integration scenarios (cast/select/channel/cooldown).
- Beam renderer performance profile presets for low-end clients.
- Improved HUD/menu feedback when the server rejects a cast or assignment.

## Geo space vs Java model space (verified 2026-08-12)

Needed by every keyframe clip authored against `player.geo.json`. Verified from implementation
bytecode and asserted by `PlayerGeoRigParityTest`, not recalled.

**Positions.** Geo space has its origin at the feet with Y up. Java model space has its origin at the
neck with Y down. So `y_model = 24 - y_geo`; X and Z pass through unchanged. Geo pivots and cube
origins are absolute; `addBox` coordinates are relative to the owning part's pivot.

**Rotations.** The map above is the reflection `diag(1, -1, 1)`. Conjugating a rotation by it gives
`R_x(-t)`, `R_y(t)`, `R_z(-t)` — **X and Z negate, Y is unchanged**. Y survives because a reflection
in the plane perpendicular to an axis commutes with rotation about that axis.

**Do not confuse this with vanilla's `scale(-1, -1, 1)`** in `LivingEntityRenderer.submit`. That is a
180 degree rotation about Z, not a reflection, and it negates X and Y while leaving Z alone. Mixing
the two up is what put the flight pose's head counter-rotation in backwards.

**Transform order is identical on both sides.** GeckoLib's
`RenderUtil.translateAndRotateMatrixForBone` is translate-to-pivot, Z, Y, X, translate-away;
`ModelPart.translateAndRotate` is translate, Z, Y, X. Both divide pivots by 16.
`BakedModelFactory.Builtin.constructBone` applies no negation of its own — GeoBone pivots and
rotations are the raw JSON values.

**`CubeDeformation` is not in the cube bounds.** `ModelPart.Cube.minX/maxX` are the un-grown bounds;
the deformation is applied to vertex positions only. An overlay child's bounds therefore equal its
base part's, with inflate carried separately — same as the geo file states it.

## Spell power: how a cast's damage and cooldown are composed (2026-08-20)

One owner: [`spell/cast/SpellPower.java`](../../src/main/java/at/koopro/wizardsandbeasts/spell/cast/SpellPower.java),
pure and unit-tested by `SpellPowerTest`. `ModifierStack.finalDamage()` / `finalCooldown()` are the
only call sites that compose; nothing else multiplies channels together by hand.

### The formula

```
damage   = baseDamage   × softCap( situational × proficiency × skill )
cooldown = baseCooldown × clamp  ( situational × proficiency × skill )
```

Three named channels:

| Channel | Owner | Contents |
|---|---|---|
| `situational` | `ModifierStack.multiplyDamage/multiplyCooldown` | wand stats and corruption, allegiance, dark corruption, vocation, Niffler happiness, player stats |
| `proficiency` | `ProficiencyScaler` via `ModifierStack.setProficiency` | how well this caster knows this spell. Gated on `Module.PROFICIENCY`; `1.0` when off |
| `skill` | `SkillSystemAPI.applySkillModifiers` | skill-web category multiplier **×** the node's per-spell bonus |

`setProficiency` and `setSkill` **assign**; only `situational` accumulates. That is what makes a
double application impossible to express rather than merely unlikely.

### The soft cap

```
softCap(x) = x                                             if x ≤ knee
           = max − (max − knee) · exp( −(x − knee) / (max − knee) )   otherwise
```

Continuous at the knee with slope 1, monotonic, asymptotic to `max`. Below the knee a multiplier is
worth exactly what it says; above it each further point buys less. Chosen over a hard clamp because
a clamp makes every source past the ceiling worth literally nothing, which reads to a player as a
bug. In float the exponential underflows somewhere past `raw ≈ 100` and the value saturates exactly
on `max` — allowed, and asserted as `≤ max` rather than `< max`.

Cooldown is clamped, not soft-capped: its hazard is the floor (a spell with no cooldown at all), and
a floor is a floor.

### Bounds

Config keys, pushed into `SpellPower.applyBounds` on config load — the class never reads `Config`,
so a unit test that only wants arithmetic does not drag the `ModConfigSpec` build into its JVM
(doing so killed the test JVM with an initializer error before the dependency was inverted).

| Key | Default | Meaning |
|---|---|---|
| `spellPowerSoftCapKnee` | 1.5 | where compression starts |
| `spellPowerMaxMultiplier` | 3.0 | asymptotic damage ceiling |
| `spellPowerMinMultiplier` | 0.25 | hard damage floor |
| `spellCooldownMinMultiplier` | 0.25 | anti-spam cooldown floor |
| `spellCooldownMaxMultiplier` | 2.0 | cooldown ceiling |
| `showSpellPowerInTooltip` | true | spell detail panel shows the effective multiplier |

### What this replaced

- **Proficiency was applied twice.** `SkillSystemAPI.applyDamageModifiers` multiplied in the
  `Proficiency` enum tier (1.0 / 1.10 / 1.20, from `successfulHits`) while the cast site multiplied
  in `ProficiencyScaler`'s float curve (0.65 – 1.50, from `spellProficiencies`). Both counters are
  incremented by the same call, `SpellProficiencyTracker.recordSuccessfulHit`. The enum channel also
  ignored `Module.PROFICIENCY`, so disabling the module still granted 1.2× at mastery.
- **The clamp guarded the wrong quantity.** `ModifierStack` clamped its accumulator to [0.25, 3.0]
  and the caller then multiplied by up to 1.5 → an effective 4.5×.
- **Projectiles ignored the pipeline entirely.** `SpellProjectileEntity` called
  `Spell.getDamageForCaster` on impact, which knows only proficiency, the skill web and the wand, so
  every projectile spell silently discarded wand corruption, allegiance, dark corruption, vocation,
  Niffler happiness and player stats. The composed multiplier is now handed to the projectile at
  spawn and saved with it.
- **17 skill nodes did nothing.** Every `<spell>_unlock` node declares a `spell_damage_bonus` or
  `spell_cooldown_reduction`; `SkillEffectCache` computed them and the accessors had no callers,
  because cast time read `PlayerSkillBonusData`, which carries per-*category* maps only.

### Tooltip parity

`client/spell/ui/SpellPowerTooltip` calls the same `SpellPower.damage` with the same synced inputs,
so the number in the spell detail panel is the number the server casts with. It reports only the
proficiency and skill channels and says so on its last line: the situational channel is resolved
server-side at cast time and the client cannot know it. The per-spell half of the skill web is also
absent from the client (only category maps are synced), so the panel under-reports rather than
over-reports.

## Skill webs: adding a node that means something (2026-09-17)

A node is a JSON file under `data/wizards_and_beasts/skill_nodes/<tree>/<id>.json`. The fields that matter for
the education rework:

| Field | What it is |
|---|---|
| `provenance` | `{"citation": "..."}` for attested content, `{"modAdvancement": true}` for the mod's own. **Required** — `SkillNodeProvenanceTest` fails a node without one, and fails a citation that disagrees with the taught spell's `canonTier`. |
| `lore` | lang key, one sentence of in-world voice. Every node ships one. |
| `practice` | lang key, the worked example: what the player actually does with it. |
| `effects` | `SkillEffect` list. `gameplay_bonus` + a `GameplayStat` is the right tool for anything continuous; `dark_study` accrues corruption at allocation. |
| `nodeEffects` | `SkillNodeEffect` list, for `unlock_spell_early` (lowers a prerequisite spell's practised-cast gate) and `bestiary_xp_multiplier`. |

Rules the tests enforce:

- **Every effect type must reach a real system** (`SkillEffectSummary.isImplemented`). Shipping an inert effect
  is how the old webs ended up advertising benefits nothing applied.
- **Every `GameplayStat` needs a lang key and a consumer.** Add the stat, wire the consumer at the call site,
  then write the node — in that order, or the tooltip promises something the game does not do.
- **Counts are not percentages.** `GameplayStat.isCount()` decides which line the tooltip uses; a "+1 light
  ahead" stat printed as "+100%" is a lie the player can catch.
- **Layout is polar.** Each wizard tree owns a 60° sector (`SPOKE_ORDER` in `SkillNodeJsonTest`, index 0
  centred at −90°, y-down); a node outside its wedge reads as an edge into the neighbouring discipline. Nodes
  inside `HUB_RADIUS` (112) are exempt, which is where a tree's trunk joins Polaris.
- **Deleting a node id needs a `PlayerSkillData.CURRENT_VERSION` bump.** The bump fires `applyWebMigration()`
  at login, which clears every allocation and sets unspent = earned. Without it, points sit on ids that no
  longer resolve and are silently worth nothing.

## Heritage, lineage and conditions (2026-09-17)

Three layers, and keeping them apart is the whole design:

| Layer | Type | What it is | Numbers it may carry |
|---|---|---|---|
| Heritage | `Heritage` | the people a character belongs to | only where canon is physical (giant size/hide, centaur frame, small goblins and elves) |
| Lineage | `HeritageVariant` | the family, culture or circumstance inside that people | none, except the half-giant's smaller body |
| Condition | `MagicalCondition` + `ConditionOrigin` | something that happened to them: lycanthropy, an Obscurus | none |

Rules that follow from it:

- **Ask the character, not the enum.** `PlayerHeritageData.hasTrait(id)` is the union of the lineage's tags and
  the condition's, and `canUseWand()` / `canCast()` are the two capability questions. A check written as
  `getSelectedHeritage() == Heritage.X` cannot see a condition and will silently stop holding.
- **POWER lives in `PowerBandTable`**, which now has exactly two bands: everyone with magic, and the Squib.
- **`HeritageAPI.commit`** is the one routine that takes a heritage on (roll, lock, body, attributes, sync).
  **`afflict`** adds a condition without re-rolling or re-locking anything; **`cure`** removes it; **`clear`**
  takes the whole heritage back off.
- **Forms**: `HeritageFormBridge.getDefaultFormId(heritage, variant, condition, state)` — a condition decides
  the body when there is one, because a condition is what changes the body.
- **Traits are displayed from `HeritageTraits`**, which maps a trait id to a name key, a description key and a
  heading (`TRAIT` / `AFFINITY` / `CHARACTERISTIC`). Declaring a tag on a lineage without adding it here makes
  it invisible to players; `HeritageTraitCatalogTest` fails both ways round, including on a missing lang key.
- **A condition is never broadcast.** `HeritageDataSyncS2CPayload` carries it to its own player only; other
  clients learn the form, never the condition. A `heritage_appearance` entry may name a `condition` instead of
  a `heritage`, and those resolve through `HeritageAppearanceRegistry.resolveCondition` server-side.
- **Save format**: `PlayerHeritageData` version 2 keys `Condition` and `ConditionOrigin`; the migrator turns a
  pre-2 werewolf/obscurial heritage into Wizardkind + condition. Adding a condition or changing an id means a
  `CURRENT_VERSION` bump and a migrator arm.

## Magical standing (2026-08-25)

Three bipolar axes describing where a wizard sits in magical society. The rule that keeps it from
being four disconnected bars: **an axis is stored only if nothing already stores it.**

| Axis | Poles | Source |
|---|---|---|
| `TRADITION` | Reformist ↔ Traditionalist | stored on `MAGICAL_STANDING` |
| `ALIGNMENT` | Dark ↔ Light | `light` (stored) − `DARK_CORRUPTION` (pre-existing attachment) |
| `MINISTRY` | Wanted ↔ Trusted | rank credit − notoriety, both from `PlayerMinistryRecord` |

So the new attachment holds exactly two floats. The corruption meter keeps all four of its existing
writers and simply becomes the dark pole; Ministry standing is a view over the criminal record, which
means a pardon or a fine paid moves it with no standing code running at all.

- `StandingBands` — pure arithmetic (clamp, band, compose). Never reads `Config`; thresholds are
  parameters. Percent thresholds are computed in **double**: in float, `100f * (60 / 100.0f)` is
  `60.000004`, and a wizard sitting exactly on the documented 60% threshold banded one step low.
- `StandingService` — the one mutation seam. Refuses writes to a derived axis rather than silently
  routing them, because both derived axes have their own owner (`DarkCorruptionService`, `TraceService`).
- `StandingBand` — five steps. Everything downstream reacts to a *band*, never a raw float, so a
  fractional drift cannot spam a toast or flicker a lock.

### Datapack

`data/<ns>/magical_deeds/<id>.json` — an event → standing rule. Triggers are a closed set of seams
that already existed: `spell_cast`, `offence`, `bestiary_tier`.

```json
{ "trigger": "spell_cast", "match": "expecto_patronum",
  "effects": { "alignment": 3.0 }, "cooldownSeconds": 300 }
```

Refused at load, not at fire time: an empty `effects`, a zero/NaN delta, a write to `ministry`, a
negative `alignment` delta (that is corruption and belongs to `DarkCorruptionService` so vocation
scaling still applies), a `minTier` on a non-bestiary trigger.

`data/<ns>/standing_gates/<id>.json` — closes a tree or a node against a band window. **The mod ships
none.** The mechanism is live and tested; authoring one changes what existing players can reach, which
is a content decision. Read from `SkillSystemAPI.evaluateUnlock`, reason code `standing_unmet`.

```json
{ "tree": "dark_arts", "requirements": [ { "axis": "alignment", "maxBand": "neutral" } ] }
```


## Bestiary tier-gated harvest (2026-08-26)

Discovery tiers used to be read by two things — `KnowledgeFormula` (a stat) and `OWLGradeCalculator`
(an exam grade). Mastering a creature bought a number. A tier now decides whether the rarest part of a
beast comes off it.

### Why a side table, not a field on `BestiaryEntry`

`BestiaryEntry` has **exactly sixteen** codec fields, which is `RecordCodecBuilder.group`'s ceiling. A
seventeenth does not compile. A creature also yields several materials at different tiers, so the
natural shape is a keyed list rather than a field anyway.

### Declaring an advanced harvest

`data/<ns>/bestiary/harvest/<id>.json`:

```json
{
  "entry": "wizards_and_beasts:erumpent",
  "item": "wizards_and_beasts:erumpent_horn",
  "minTier": "MASTERED",
  "chance": 0.5,
  "minCount": 1,
  "maxCount": 1,
  "cooldownSeconds": 600
}
```

`entry` names the **bestiary entry**, not the entity type — the tier is held per entry, and the entry
is what a player studies. `HarvestTable` resolves entry → `entityType` at index time and warns about
(then drops) a rule whose entry does not exist or has no `entityType`.

Refused at load: `minTier: UNDISCOVERED` (gates nothing — that belongs in the creature's loot table),
`chance: 0` (can never drop), a chance outside 0–1, an unknown item, an unknown tier.

### How it applies

`BestiaryHarvestLootModifier` is a global loot modifier that **only ever appends**. It never inspects,
filters or removes what the loot table already rolled, so base drops are unchanged by construction
rather than by care. Order of checks: tier → cooldown → chance roll, in that order, so a farm cannot
burn rolls against a lockout it cannot pass.

Two gates that are easy to get wrong:

- It is listed **before** `module_gated` in `global_loot_modifiers.json`. That modifier strips stacks
  whose module is off and can only strip what already exists — running after it would smuggle a
  MAGIZOOLOGY item onto a server with the module disabled.
- It requires `Module.BESTIARY` **and** `Module.MAGIZOOLOGY`. With BESTIARY off nothing can advance a
  tier, so a tier gate would make these materials permanently unobtainable rather than merely rare.

No killer means no harvest: a beast that burned to death or was killed by another mob was studied by
nobody, which is also what stops a mob-crusher farm producing rare materials with no player involved.

### Anti-farm lockout

`cooldownSeconds` is per player **and** per bestiary entry, stored as `lastHarvests` on the existing
`BESTIARY_DATA` attachment — persisted, not in memory, because a lockout you can clear by relogging is
not a lockout. It tolerates game time running backwards (a dimension change does exactly that), which a
naive `now - last >= cooldown` would turn into a permanent ban. A failed chance roll does not start it.

Lockouts are never synced to clients: nothing on a client decides loot.
