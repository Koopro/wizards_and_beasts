# Project Map

> **Status:** Reference · checked 2026-12-21.

A starting point for navigating Wizards & Beasts. This is a guide to the repository, not an exhaustive class or asset catalog; the implementation is the source of truth.

## At a glance

Wizards & Beasts is a Java 21 NeoForge mod for Minecraft 1.21.11 (`gradle.properties`). Its gameplay is organized around feature packages, with data-driven definitions and assets alongside Java behavior. The two mod entry points are `WizardsAndBeastsMod` for common/server setup and `WizardsAndBeastsClient` for client-only setup.

## Start here

| If you want to… | Start with… |
|---|---|
| Understand the mod or build/run it | [`README.md`](../../README.md) |
| Find the current state or known gaps | [`CURRENT_STATE.md`](../CURRENT_STATE.md) and [`KNOWN_ISSUES.md`](../KNOWN_ISSUES.md) |
| Learn the architecture and developer workflow | [`DEVELOPER_REFERENCE.md`](DEVELOPER_REFERENCE.md) and [`SYSTEM_INTERACTION_MAP.md`](SYSTEM_INTERACTION_MAP.md) |
| Browse design, lore, release, or admin material | [`documentation/README.md`](../README.md) |
| Find where a gameplay feature lives | Follow the package guide below, then check the matching data and tests |

## Repository landmarks

| Path | What belongs there |
|---|---|
| `settings.gradle`, `build.gradle`, `gradle.properties`, `gradle/`, `gradlew.bat` | Gradle project, dependencies, Minecraft/NeoForge versions, and wrapper. |
| `src/main/java/at/koopro/wizardsandbeasts/` | Mod implementation, organized mainly by gameplay feature. |
| `src/main/resources/` | Hand-authored mod metadata, assets, and datapack content. |
| `src/generated/resources/` | Generated resources that are committed with the project. |
| `src/test/java/` | JUnit tests, generally grouped by the feature they cover. |
| `documentation/` | Shared project documentation; [`README.md`](../README.md) indexes it. |
| `.github/` | CI workflow, contribution guidance, and issue templates. |
| `build/` (when present) | Gradle outputs and temporary build data; ignored. |
| `run/`, `runs/` | Local Minecraft development instances and worlds; ignored. `runs/client2` is the second client used for multiplayer testing. |
| `config/`, `defaultconfigs/`, `mods/`, `logs/`, `bin/` | Local game configuration, runtime output, logs, or IDE/compiler output; ignored, not source folders. |
| `docs/`, `tasks/`, `tools/` | Local-only material excluded by `.gitignore`. Put shared documentation in `documentation/`; do not assume files in these folders are published. |

The root `run/` and `runs/` paths are part of the development workflow: Gradle launches the main client/server there and explicitly puts the second client in `runs/client2`. Treat runtime and generated folders as working data, not places to reorganize project sources.

## Java code map

`WizardsAndBeastsMod` wires common registrations, lifecycle setup, network registration, and datapack registries. `WizardsAndBeastsClient` wires client-only renderers, screens, input, and visual handlers. Most behavior then lives in a domain package rather than a single central module.

| Area | Representative packages | Purpose |
|---|---|---|
| Gameplay features | `ability`, `apparition`, `artefact`, `bestiary`, `brew`, `broom`, `career`, `consumable`, `creature`, `education`, `floo`, `heritage`, `owlpost`, `skill`, `spell`, `travel`, `wand`, `world` | Feature rules, state, services, and content-specific behavior. Many features have subpackages for data, commands, entities, or client support. |
| Shared game systems | `block`, `effect`, `entity`, `item`, `loot`, `particle`, `registry` | Minecraft content types, registrations, and reusable game objects. |
| Cross-cutting behavior | `event`, `network`, `sync`, `module`, `command`, `datagen`, `gametest`, `util`, `integration` | Event hooks, client/server messages, feature gating, development support, and integrations such as JEI. |
| Client presentation | `client`, `visual`, `pose` | Screens, rendering, input, animation/presentation state, and other client-specific code. Keep client-only code under `client/`; common/server code must not depend on it, except payload registration in `network/`, the JEI plugin, and `registry/ModEntities` for the client-only `BeamEntity` type. |

Small features go inside the family they belong to instead of getting their own root: food, drink and remedies in `consumable`, a single potion's rules in `brew/<potion>`, a magical device in `artefact/<device>`, one creature's rules in `creature/<creature>`, exams in `education/exam`.

These are examples, not a complete list of package roots. Follow the existing feature-rooted layout; the project README specifically advises against adding a generic `common/` package.

### Following one feature

1. Start in `src/main/java/at/koopro/wizardsandbeasts/<feature>/` for its rules and services.
2. Look for related handlers or presentation in `event/<feature>/`, `network/<feature>/`, `client/<feature>/`, or shared `entity/`, `item/`, and `block/` packages.
3. Check `src/main/resources/data/wizards_and_beasts/` for data-driven definitions and `src/main/resources/assets/wizards_and_beasts/` for models, textures, language, and sounds.
4. Search the matching feature package under `src/test/java/`; in-world scenarios are registered from the `gametest/` package and run with `runGameTestServer`.

Not every feature uses every layer: Java registries, data files, and tests are added where the feature needs them.

## Resources and data

| Path | Contents |
|---|---|
| `src/main/resources/assets/wizards_and_beasts/` | Client assets: blockstates, models, textures, language, sounds, particles, and GeckoLib definitions. |
| `src/main/resources/data/wizards_and_beasts/` | Gameplay datapacks and definitions such as spells, brews, creatures, skills, vocations, and world content. |
| `src/main/resources/data/wizards_and_beasts/neoforge/` | NeoForge-specific data maps under this mod's namespace. |
| `src/main/resources/META-INF/` and `src/main/resources/wizards_and_beasts.mixins.json` | Mod metadata and mixin configuration. |
| `src/generated/resources/` | Datagen output. It is intentionally committed; see the `runData` warning in the root README before generating it. |

When a feature has both Java and JSON definitions, check both sides: identifiers in data files must match registered content, and some values are resolved only when datapacks load.

## Tests and verification

- `src/test/java/` contains the JUnit suite, including feature rules, codecs, data parity, and asset/link checks. Run it with `gradlew test`.
- `src/main/java/at/koopro/wizardsandbeasts/gametest/` contains in-world GameTest scenarios registered by the mod entry point. Run them with `gradlew runGameTestServer`.
- The CI workflow also runs `runData` and `build`. The root README explains the generated-resource hazard and the full CI gate.

## Documentation map

`documentation/README.md` is the index for shared docs. It groups developer references, design, lore, admin, release guidance, status pages, and dated audits. The root `README.md` is the player/build entry point. `docs/` is ignored local-only content; do not put project documentation there.