# Documentation

Design documents, references, audits and research for Wizards & Beasts. The [root README](../README.md)
covers installing, playing and building; this page is the map of everything else.

## Where to start

| You want to… | Read |
|---|---|
| Know what is unfinished in this build | [`KNOWN_ISSUES.md`](KNOWN_ISSUES.md) |
| See what changed | [`CHANGELOG.md`](CHANGELOG.md) |
| Understand where the mod stands as a whole | [`CURRENT_STATE.md`](CURRENT_STATE.md), then [`status/`](status) |
| Find open findings to work on | [`AUDIT_PUNCHLIST.md`](AUDIT_PUNCHLIST.md) |
| Get an overview of the repository | [`dev/PROJECT_MAP.md`](dev/PROJECT_MAP.md) |
| Run a server or use the admin tools | [`admin/README.md`](admin/README.md) |
| Write code | [`dev/DEVELOPER_REFERENCE.md`](dev/DEVELOPER_REFERENCE.md) and [`dev/SYSTEM_INTERACTION_MAP.md`](dev/SYSTEM_INTERACTION_MAP.md) |
| Make art | [`design/visual/MOJANG_STYLE.md`](design/visual/MOJANG_STYLE.md), [`design/visual/VISUAL_STYLE_GUIDE.md`](design/visual/VISUAL_STYLE_GUIDE.md), [`dev/ART_PIPELINE.md`](dev/ART_PIPELINE.md) |
| Check something against canon | [`lore/LORE_RESEARCH.md`](lore/LORE_RESEARCH.md) and [`lore/CANON_AUDIT.md`](lore/CANON_AUDIT.md) |
| Tag a release | [`release/ALPHA_RELEASE_GATE.md`](release/ALPHA_RELEASE_GATE.md) |

## Status line

Every document opens with a status line under its title:

| Status | Meaning |
|---|---|
| **Live** | Kept current as work lands. |
| **Reference** | Describes a system or a design. Where it disagrees with the code, the code wins; fix the document. |
| **Snapshot** | An audit at a point in time. Not updated afterwards; check the code before acting on a finding. |
| **Superseded** | Replaced by the document it names. Kept for provenance. |

The date on the line is the last commit that touched the file before the 2026-12-09 reorganisation, not a
review date.

## Adding or moving a document

- Put it in the folder that matches what it is, and add a row to the index below.
- Start it with a `# Title` and a status line.
- An audit goes in `audits/` named `YYYY-MM_TOPIC.md`.
- Link other documents with relative links. When a file moves, update its links and every
  `documentation/…` path named in code. `DocumentationLinksTest` fails the build on a broken
  link between documents and on a document path in code that does not exist.

### Why `documentation/` and not `docs/`

A `git filter-repo` pass on 2026-08-10 removed `tools/`, `docs/`, `tasks/`, `blockbench/` and every
root-level `.md` except `README.md` from the history, and `.gitignore` still ignores those paths:

```
/tools/
/blockbench/
/docs/
/tasks/
/*.md
!/README.md
```

Writing to an ignored path succeeds silently and `git status` stays clean, so a document written there is
simply missing in the next session. **Put documents here, never in `docs/` or at the repository root.**
The design notes and lore research that had accumulated in the local `docs/` folder were moved here on
2026-12-09. `tasks/` (todo lists and lessons) stays local on purpose.

## Index

### Live documents

Updated as work lands. Start here.

| File | Contents |
|---|---|
| [`AUDIT_PUNCHLIST.md`](AUDIT_PUNCHLIST.md) | Audit Punchlist |
| [`CHANGELOG.md`](CHANGELOG.md) | Changelog |
| [`CURRENT_STATE.md`](CURRENT_STATE.md) | Current state — design audit (Rev 2 · 2026-08-10) |
| [`KNOWN_ISSUES.md`](KNOWN_ISSUES.md) | Known Issues — 0.1.0-alpha.1 |

### Release — [`release/`](release)

What has to be true before a build is tagged, and the by-hand checks for it.

| File | Contents |
|---|---|
| [`release/ALPHA_RELEASE_GATE.md`](release/ALPHA_RELEASE_GATE.md) | Alpha Release Gate — 0.1.0-alpha.2 |
| [`release/ALPHA_SMOKE.md`](release/ALPHA_SMOKE.md) | Alpha Smoke Checks — 0.1.0-alpha.1 |
| [`release/DIAGON_ALLEY_PLAYTEST.md`](release/DIAGON_ALLEY_PLAYTEST.md) | Diagon Alley Survival playtest — not yet run by hand |
| [`release/HAMLET_PLAYTEST.md`](release/HAMLET_PLAYTEST.md) | Historical playtest checklist for the retired hamlet |

### Administration — [`admin/`](admin)

The in-game Control Center and the `/wandb admin` commands, one page per section. [`admin/README.md`](admin/README.md) is the map.

| File | Contents |
|---|---|
| [`admin/BREWING.md`](admin/BREWING.md) | Brewing and potion administration |
| [`admin/CREATURES.md`](admin/CREATURES.md) | Creature Lab and Entity Viewer |
| [`admin/FRAMEWORK.md`](admin/FRAMEWORK.md) | Administration framework and Control Center |
| [`admin/HERITAGE.md`](admin/HERITAGE.md) | Heritage and player-rules administration |
| [`admin/MAGIC.md`](admin/MAGIC.md) | Magic and spell administration |
| [`admin/MODULES.md`](admin/MODULES.md) | Module management |
| [`admin/PERFORMANCE_DEBUG.md`](admin/PERFORMANCE_DEBUG.md) | Performance and Debug administration |
| [`admin/PLAYERS.md`](admin/PLAYERS.md) | Player administration |
| [`admin/PROFILES.md`](admin/PROFILES.md) | Configuration profiles, snapshots and history |
| [`admin/README.md`](admin/README.md) | Admin UI — the Control Center as the primary management tool |
| [`admin/VISUALS.md`](admin/VISUALS.md) | Visuals administration and the beam editor |
| [`admin/WANDS_BROOMS.md`](admin/WANDS_BROOMS.md) | Wand and broom administration |
| [`admin/WORLD_ECONOMY.md`](admin/WORLD_ECONOMY.md) | Travel, Ministry, Economy and World administration |

### Developer reference — [`dev/`](dev)

How the code is built: architecture, schemas, pipelines and contracts between systems.

| File | Contents |
|---|---|
| [`dev/ART_PIPELINE.md`](dev/ART_PIPELINE.md) | Art and Datagen Pipeline |
| [`dev/AUDIO_KIT.md`](dev/AUDIO_KIT.md) | Audio kit (systems audit A2, 2026-11-25) |
| [`dev/CREATURE_AI_SCHEDULING.md`](dev/CREATURE_AI_SCHEDULING.md) | Creature AI scheduling |
| [`dev/DEVELOPER_REFERENCE.md`](dev/DEVELOPER_REFERENCE.md) | Developer Reference |
| [`dev/EQUIPMENT_ARCHITECTURE.md`](dev/EQUIPMENT_ARCHITECTURE.md) | Equipment Architecture (Curios) |
| [`dev/FLIGHT_POSE_CONSTANTS.md`](dev/FLIGHT_POSE_CONSTANTS.md) | Flight pose constants |
| [`dev/GUI_COMPONENTS.md`](dev/GUI_COMPONENTS.md) | GUI components — usage guide |
| [`dev/HAMLET_ARCHITECTURE.md`](dev/HAMLET_ARCHITECTURE.md) | Hamlet architecture |
| [`dev/MIGRATION_DELTAS.md`](dev/MIGRATION_DELTAS.md) | Spell Migration Deltas (Step 4 — the 15 non-beam fully-data spells) |
| [`dev/MOB_EFFECT_ICONS.md`](dev/MOB_EFFECT_ICONS.md) | Mob effect icons |
| [`dev/PLAYER_POSE_LAYER_SCHEMA.md`](dev/PLAYER_POSE_LAYER_SCHEMA.md) | Player pose layer schema |
| [`dev/MOD_COMPATIBILITY.md`](dev/MOD_COMPATIBILITY.md) | Other mods: what was tested, what the mod does to get along, what does not work |
| [`dev/PROJECT_MAP.md`](dev/PROJECT_MAP.md) | Whole-project folder and architecture map |
| [`dev/RENDERING_ARCHITECTURE.md`](dev/RENDERING_ARCHITECTURE.md) | Rendering architecture |
| [`dev/SPELL_EFFECT_COMPONENTS.md`](dev/SPELL_EFFECT_COMPONENTS.md) | Spell Effect Components (Step 2 — vocabulary) |
| [`dev/SYSTEM_INTERACTION_MAP.md`](dev/SYSTEM_INTERACTION_MAP.md) | System Interaction Map |
| [`dev/TRANSFORMED_PLAYER_CONTRACT.md`](dev/TRANSFORMED_PLAYER_CONTRACT.md) | The Transformed Player Contract |
| [`dev/WAND_CAST_POSE_SCHEMA.md`](dev/WAND_CAST_POSE_SCHEMA.md) | Wand cast pose schema |
| [`dev/player_animation/PLAYER_ANIMATION.md`](dev/player_animation/PLAYER_ANIMATION.md) | Player Animation |

### Design — [`design/`](design)

Why the game works the way it does. [`DESIGN_DECISIONS.md`](design/DESIGN_DECISIONS.md) holds the major decisions with their reasons, newest first.

| File | Contents |
|---|---|
| [`design/DESIGN_DECISIONS.md`](design/DESIGN_DECISIONS.md) | Design decisions |

### Design — magic — [`design/magic/`](design/magic)

| File | Contents |
|---|---|
| [`design/magic/SKILL_WEB.md`](design/magic/SKILL_WEB.md) | Skill Web — Design Sheet |
| [`design/magic/SPELLS.md`](design/magic/SPELLS.md) | Spells |
| [`design/magic/SPELL_CORPUS_ROSTER.md`](design/magic/SPELL_CORPUS_ROSTER.md) | Spell Corpus Roster — Full Canon Registration |
| [`design/magic/SPELL_TRACING_DESIGN.md`](design/magic/SPELL_TRACING_DESIGN.md) | Spell tracing — design |
| [`design/magic/DUELLING.md`](design/magic/DUELLING.md) | Duels: shields, stuns, how duelling wizards decide, sources and measurements |
| [`design/magic/WAND_MODEL.md`](design/magic/WAND_MODEL.md) | The modular wand |

### Design — character and progression — [`design/character/`](design/character)

| File | Contents |
|---|---|
| [`design/character/CHARACTER_SHEET.md`](design/character/CHARACTER_SHEET.md) | Character Sheet — the progression hub |
| [`design/character/COMPANIONS.md`](design/character/COMPANIONS.md) | Companions — bonding grown into a life with a creature |
| [`design/character/DISGUISE_SYSTEM.md`](design/character/DISGUISE_SYSTEM.md) | Disguise system |
| [`design/character/EDUCATION.md`](design/character/EDUCATION.md) | Education — O.W.L.s, N.E.W.T.s and the road to a profession |
| [`design/character/HERITAGE_REMAKE_CORE_DESIGN.md`](design/character/HERITAGE_REMAKE_CORE_DESIGN.md) | Heritage remake — core design of forms and transformation; look sheets in [`heritage-look/`](design/character/heritage-look) |
| [`design/character/PROFESSIONS.md`](design/character/PROFESSIONS.md) | Professions — career tracks, contracts and mastery |
| [`design/character/PROGRESSION_MAP.md`](design/character/PROGRESSION_MAP.md) | Progression Map |
| [`design/character/WEREWOLF_LOSS_OF_CONTROL.md`](design/character/WEREWOLF_LOSS_OF_CONTROL.md) | Forced Lycanthropy & Loss of Control |

### Design — creatures — [`design/creatures/`](design/creatures)

| File | Contents |
|---|---|
| [`design/creatures/BEAST_RENAISSANCE.md`](design/creatures/BEAST_RENAISSANCE.md) | Beast Renaissance — creature audit and plan |
| [`design/creatures/BESTIARY_FIELD_JOURNAL.md`](design/creatures/BESTIARY_FIELD_JOURNAL.md) | The Bestiary as a Magical Naturalist's Field Journal |
| [`design/creatures/BESTIARY_ILLUSTRATION_SPEC.md`](design/creatures/BESTIARY_ILLUSTRATION_SPEC.md) | Bestiary Illustration Specification |
| [`design/creatures/CREATURES.md`](design/creatures/CREATURES.md) | Creatures |
| [`design/creatures/CREATURE_ECOLOGY.md`](design/creatures/CREATURE_ECOLOGY.md) | Creature Ecology — the data-driven behaviour framework |
| [`design/creatures/ENTITY_DESIGN_BIBLE.md`](design/creatures/ENTITY_DESIGN_BIBLE.md) | Entity Design Bible |
| [`design/creatures/WILD_SPAWNS.md`](design/creatures/WILD_SPAWNS.md) | Creatures in the Wild — biomes, rarity and rules of natural spawning |

### Design — world, economy and law — [`design/world/`](design/world)

| File | Contents |
|---|---|
| [`design/world/BUILDING_PALETTES.md`](design/world/BUILDING_PALETTES.md) | Half-timber, Scottish stone and London terrace: blocks, sources, building rules and example houses |
| [`design/world/CHAMBER_OF_SECRETS.md`](design/world/CHAMBER_OF_SECRETS.md) | Chamber of Secrets — audit and vertical-slice design (2026-10-29) |
| [`design/world/ECONOMY.md`](design/world/ECONOMY.md) | The wizarding economy |
| [`design/world/LANDSCAPES.md`](design/world/LANDSCAPES.md) | The mod's own terrain: sea cliffs, rock islands, highlands, gorges, ancient forest, mountain cauldrons and underground lakes in a world type of their own (prototype) |
| [`design/world/LIVING_WORLD.md`](design/world/LIVING_WORLD.md) | The Living Wizarding World, Phase 1: audit and blueprint (2026-11-01) |
| [`design/world/LOCATIONS.md`](design/world/LOCATIONS.md) | Locations as gameplay hubs (2026-10-08) |
| [`design/world/MINISTRY_LAW.md`](design/world/MINISTRY_LAW.md) | Ministry law as gameplay |
| [`design/world/STREET_LIFE.md`](design/world/STREET_LIFE.md) | Street life: opening hours, customers and the loose Niffler |
| [`design/world/TRAVEL.md`](design/world/TRAVEL.md) | Travel as progression |
| [`design/world/MAGICAL_HOUSE.md`](design/world/MAGICAL_HOUSE.md) | Living portraits, password doors, staircases that turn: lore, parts, traps |
| [`design/world/WALK_IN_TENT.md`](design/world/WALK_IN_TENT.md) | The canvas tent: room, threshold, view through the entrance, lore |

### Design — visual direction — [`design/visual/`](design/visual)

| File | Contents |
|---|---|
| [`design/visual/ART_DIRECTION.md`](design/visual/ART_DIRECTION.md) | Art direction |
| [`design/visual/GUI_DESIGN_SYSTEM.md`](design/visual/GUI_DESIGN_SYSTEM.md) | GUI design system |
| [`design/visual/MOJANG_STYLE.md`](design/visual/MOJANG_STYLE.md) | Mojang style — the standard for every model and item |
| [`design/visual/VISUAL_PLAN.md`](design/visual/VISUAL_PLAN.md) | Visual plan |
| [`design/visual/VISUAL_ROADMAP.md`](design/visual/VISUAL_ROADMAP.md) | Visual roadmap |
| [`design/visual/VISUAL_STYLE_GUIDE.md`](design/visual/VISUAL_STYLE_GUIDE.md) | Visual style guide |

### Design — Visual Renaissance — [`design/visual/renaissance/`](design/visual/renaissance)

The visual overhaul from 2026-11, with its before/after sheets.

| File | Contents |
|---|---|
| [`design/visual/renaissance/CREATURE_INVENTORY.md`](design/visual/renaissance/CREATURE_INVENTORY.md) | Creature inventory (VR-0, 2026-11-04) |
| [`design/visual/renaissance/CREATURE_OVERHAUL.md`](design/visual/renaissance/CREATURE_OVERHAUL.md) | Creature overhaul |
| [`design/visual/renaissance/IMPLEMENTATION_LOG.md`](design/visual/renaissance/IMPLEMENTATION_LOG.md) | Implementation log |
| [`design/visual/renaissance/KNOWN_LIMITATIONS.md`](design/visual/renaissance/KNOWN_LIMITATIONS.md) | Known limitations and blockers |
| [`design/visual/renaissance/PERFORMANCE_REPORT.md`](design/visual/renaissance/PERFORMANCE_REPORT.md) | Performance report |
| [`design/visual/renaissance/README.md`](design/visual/renaissance/README.md) | Visual Renaissance — VR-0 audit (2026-11-04) |
| [`design/visual/renaissance/SPELLCASTING_OVERHAUL.md`](design/visual/renaissance/SPELLCASTING_OVERHAUL.md) | Spellcasting overhaul |
| [`design/visual/renaissance/SPELL_VFX_RENAISSANCE.md`](design/visual/renaissance/SPELL_VFX_RENAISSANCE.md) | Spell VFX renaissance |

### Design — wardrobe — [`design/visual/wardrobe/`](design/visual/wardrobe)

| File | Contents |
|---|---|
| [`design/visual/wardrobe/README.md`](design/visual/wardrobe/README.md) | Wardrobe Renaissance — robes, uniforms and faction clothing |
| [`design/visual/wardrobe/WARDROBE_2.md`](design/visual/wardrobe/WARDROBE_2.md) | Wardrobe 2.0 — implementation report |

### Status trackers — [`status/`](status)

Per-feature state of creatures, heritages and artefacts. `CREATURE_QUALITY_MATRIX_DATA.md` is generated by `tools/creature_quality_matrix.py`; re-run it rather than editing by hand.

| File | Contents |
|---|---|
| [`status/CREATURE_IDENTITY_STATUS.md`](status/CREATURE_IDENTITY_STATUS.md) | Creature Identity Status |
| [`status/CREATURE_QUALITY_MATRIX.md`](status/CREATURE_QUALITY_MATRIX.md) | Creature Quality Matrix |
| [`status/CREATURE_QUALITY_MATRIX_DATA.md`](status/CREATURE_QUALITY_MATRIX_DATA.md) | Creature quality matrix — measured evidence |
| [`status/HERITAGE_IDENTITY_STATUS.md`](status/HERITAGE_IDENTITY_STATUS.md) | Heritage Identity Status |
| [`status/MAGICAL_ARTEFACT_STATUS.md`](status/MAGICAL_ARTEFACT_STATUS.md) | Magical Artefact Status |

### Lore research — [`lore/`](lore)

Wizarding World research with sources, and where the mod departs from it.

| File | Contents |
|---|---|
| [`lore/BREWING_CANON.md`](lore/BREWING_CANON.md) | Brewing Canon Reference (Harry Potter) — for the potion-brewing remake |
| [`lore/CANON_ANIMAGUS.md`](lore/CANON_ANIMAGUS.md) | Canon reference: Animagi — for the heritage remake |
| [`lore/CANON_AUDIT.md`](lore/CANON_AUDIT.md) | Canon Audit |
| [`lore/CANON_GAPS_2026_11.md`](lore/CANON_GAPS_2026_11.md) | Canon gaps — 2026-11-19 |
| [`lore/CANON_PEOPLES.md`](lore/CANON_PEOPLES.md) | Canon Peoples — research base for the heritage remake |
| [`lore/HOGSMEADE_REFERENCE.md`](lore/HOGSMEADE_REFERENCE.md) | Hogsmeade — reference brief (film first) |
| [`lore/LOOK_PREVIEW_REFERENCE.md`](lore/LOOK_PREVIEW_REFERENCE.md) | Look previews — reference brief (film first) |
| [`lore/LORE_COMPARISON.md`](lore/LORE_COMPARISON.md) | Lore comparison |
| [`lore/LORE_RESEARCH.md`](lore/LORE_RESEARCH.md) | Lore research |
| [`lore/LORE_VISUAL_REFERENCE.md`](lore/LORE_VISUAL_REFERENCE.md) | Lore visual reference |
| [`lore/SPELL_CANON_AUDIT.md`](lore/SPELL_CANON_AUDIT.md) | Spell canon audit — Phase 0, read-only |
| [`lore/STORYTELLING_PLACES.md`](lore/STORYTELLING_PLACES.md) | Storytelling places — what is canon, how they work, sources |

### Audits — [`audits/`](audits)

Dated snapshots. Each one records what was true when it was written, so it is never edited to match later code. The file name starts with the month it was written.

| File | Contents |
|---|---|
| [`audits/2026-06_PIPELINE_AUDIT.md`](audits/2026-06_PIPELINE_AUDIT.md) | Cast Pipeline Audit — Step 1 (Foundation Verification) |
| [`audits/2026-07_ALPHA_IMPROVEMENT_AUDIT.md`](audits/2026-07_ALPHA_IMPROVEMENT_AUDIT.md) | Architecture & Alpha Improvement Audit |
| [`audits/2026-07_FULL_AUDIT_REPORT.md`](audits/2026-07_FULL_AUDIT_REPORT.md) | Full audit report |
| [`audits/2026-07_WANDMAKER_AUDIT.md`](audits/2026-07_WANDMAKER_AUDIT.md) | Wandmaker Table Audit — Phase 0 (read-only) |
| [`audits/2026-08_DEAD_END_AUDIT.md`](audits/2026-08_DEAD_END_AUDIT.md) | Dead-end audit — Phase 0 (read-only) |
| [`audits/2026-08_DEFECT_REGISTER.md`](audits/2026-08_DEFECT_REGISTER.md) | Defect register — read-only defect sweep |
| [`audits/2026-08_GROUND_TRUTH.md`](audits/2026-08_GROUND_TRUTH.md) | Ground truth |
| [`audits/2026-08_GUI_THEME_AUDIT.md`](audits/2026-08_GUI_THEME_AUDIT.md) | GUI theme audit — Phase 0, GUI Theme Pass |
| [`audits/2026-08_PAL_SPIKE_REPORT.md`](audits/2026-08_PAL_SPIKE_REPORT.md) | Player Animation Library — Adoption Spike Report |
| [`audits/2026-08_SPELL_DEFECT_DIAGNOSIS.md`](audits/2026-08_SPELL_DEFECT_DIAGNOSIS.md) | Spell Defect Diagnosis — Patronus rotation & Imperio control |
| [`audits/2026-08_TOOLTIP_AUDIT.md`](audits/2026-08_TOOLTIP_AUDIT.md) | Tooltip audit — wand tooltip presentation, Phase 0 (read-only) |
| [`audits/2026-08_WAND_REWIRE_AUDIT.md`](audits/2026-08_WAND_REWIRE_AUDIT.md) | Wand rewire audit |
| [`audits/2026-08_WAND_SYSTEM_AUDIT.md`](audits/2026-08_WAND_SYSTEM_AUDIT.md) | Wand System Audit — tooltip + core migration scoping |
| [`audits/2026-08_WORKTREE_TRIAGE_AUDIT.md`](audits/2026-08_WORKTREE_TRIAGE_AUDIT.md) | Worktree triage audit |
| [`audits/2026-09_ENTITY_ART_AUDIT.md`](audits/2026-09_ENTITY_ART_AUDIT.md) | Entity Art Audit — 2026-09-25 |
| [`audits/2026-09_ENTITY_AUDIT.md`](audits/2026-09_ENTITY_AUDIT.md) | Wizards & Beasts Entity Bible — Audit |
| [`audits/2026-09_GUI_AUDIT.md`](audits/2026-09_GUI_AUDIT.md) | GUI audit — Phase 0, GUI Visual Identity Pass |
| [`audits/2026-09_ITEM_ASSET_AUDIT.md`](audits/2026-09_ITEM_ASSET_AUDIT.md) | Item Asset Audit — 2026-09-25 |
| [`audits/2026-09_MULTIPLAYER_AUDIT.md`](audits/2026-09_MULTIPLAYER_AUDIT.md) | Multiplayer / Server-Authority Audit |
| [`audits/2026-09_PERFORMANCE_AUDIT.md`](audits/2026-09_PERFORMANCE_AUDIT.md) | Performance Audit |
| [`audits/2026-09_VISUAL_CONSISTENCY_AUDIT.md`](audits/2026-09_VISUAL_CONSISTENCY_AUDIT.md) | Visual Consistency Audit — 2026-09-27 |
| [`audits/2026-09_VISUAL_STYLE_REPORT.md`](audits/2026-09_VISUAL_STYLE_REPORT.md) | Visual Style Report |
| [`audits/2026-10_GUI_AUDIT.md`](audits/2026-10_GUI_AUDIT.md) | GUI audit — 2026-10-07 |
| [`audits/2026-10_ITEM_SYSTEM_AUDIT.md`](audits/2026-10_ITEM_SYSTEM_AUDIT.md) | Item & system audit — 2026-10-21 |
| [`audits/2026-10_WIZARD_LIFE_AUDIT.md`](audits/2026-10_WIZARD_LIFE_AUDIT.md) | Wizard-Life RPG Audit — dev @ cd45b5bb (2026-10-08) |
| [`audits/2026-11_ASSET_AUDIT.md`](audits/2026-11_ASSET_AUDIT.md) | Asset audit |
| [`audits/2026-11_GUI_AUDIT.md`](audits/2026-11_GUI_AUDIT.md) | GUI audit — 2026-11-18 (UI Renaissance P1) |
| [`audits/2026-11_ICON_FAMILIES_RESULT.md`](audits/2026-11_ICON_FAMILIES_RESULT.md) | Icon Families Result — 2026-11-03 |
| [`audits/2026-11_PROJECT_AUDIT.md`](audits/2026-11_PROJECT_AUDIT.md) | Project audit |
| [`audits/2026-11_VISUAL_ASSET_AUDIT.md`](audits/2026-11_VISUAL_ASSET_AUDIT.md) | Asset audit |
| [`audits/2026-12_MOD_REVIEW.md`](audits/2026-12_MOD_REVIEW.md) | Engineering review of the whole mod (2026-12-15) |
| [`audits/2026-12_POLYJUICE_INVESTIGATION.md`](audits/2026-12_POLYJUICE_INVESTIGATION.md) | Polyjuice appearance & colour inheritance — investigation (2026-12-05) |
| [`audits/2026-12_RECENT_WORK_SUMMARY.md`](audits/2026-12_RECENT_WORK_SUMMARY.md) | Recent wand, broom, and code-quality work summary (2026-12-12) |

### History — [`history/`](history)

Superseded plans and logs, kept for provenance.

| File | Contents |
|---|---|
| [`history/ARCHITECTURE.md`](history/ARCHITECTURE.md) | Architecture Reference |
| [`history/ASSET_STATUS.md`](history/ASSET_STATUS.md) | Asset Status |
| [`history/CHANGELOG_AUTONOMOUS.md`](history/CHANGELOG_AUTONOMOUS.md) | Changelog of autonomous work |
| [`history/DESIGN_NOTES.md`](history/DESIGN_NOTES.md) | Design Notes |
| [`history/IMPROVEMENT_BACKLOG.md`](history/IMPROVEMENT_BACKLOG.md) | Improvement backlog |
| [`history/REDESIGN_PLAN.md`](history/REDESIGN_PLAN.md) | Redesign plan |
| [`history/WORKLOG.md`](history/WORKLOG.md) | Worklog |

### History — task prompts — [`history/agent-prompts/`](history/agent-prompts)

Prompts that drove earlier work sessions; all carried out.

| File | Contents |
|---|---|
| [`history/agent-prompts/HERITAGE_FORMS.md`](history/agent-prompts/HERITAGE_FORMS.md) | Agent prompt — Heritage Forms & Manifestation |
| [`history/agent-prompts/KNOWLEDGE_STAT.md`](history/agent-prompts/KNOWLEDGE_STAT.md) | Agent prompt — PlayerStat.KNOWLEDGE after Spellteacher removal |
| [`history/agent-prompts/RETIRE_SPELL_TEACHER.md`](history/agent-prompts/RETIRE_SPELL_TEACHER.md) | Agent prompt — Retire spell/teacher package |
| [`history/agent-prompts/SPELL_LEARNING.md`](history/agent-prompts/SPELL_LEARNING.md) | Agent prompt — Spell Learning Loop (Replace Spellteacher Vendor) |
| [`history/agent-prompts/SPELL_SOURCES.md`](history/agent-prompts/SPELL_SOURCES.md) | Agent prompt — Spell Sources (Books, Notes, Pages) |
