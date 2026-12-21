# Wizards & Beasts engineering review

> **Status:** Snapshot · 2026-12-15.

15 December 2026 · dev at `840434a9` plus local edits · Minecraft 1.21.11 · NeoForge 21.11.42 · Java 21

## Follow-up on 15 December

The findings below describe the **original baseline**. The gameplay patch is already in the working files.
See the [client captures](../../screenshots/audit-2026-12-15/index.html) and the [upgrade notes](../KNOWN_ISSUES.md).

- Fixed Creative parcel overflow and stationary Lumos. New GameTests check partial deliveries and repeated light updates.
- Guarded Diagon Alley construction, upgrades and entry. The pub grate mirrors the Floo registry, including a sealed entry or an address conflict. New builds use normal player tickets. Existing forced chunks are preserved because the game does not record who forced them.
- Persisted the House Cup daily allowance per world. Module reads use complete snapshots, and JEI releases listeners on teardown. Added reload and packet limits, heritage variant checks and deterministic resolution for overlapping wood tags. Carving still uses the log under the player's gaze when the action finishes.
- Separated handbook navigation and construction previews, creature goals and loot, player events and Lumos ticks. Capture scripts and probes compile for development runs. GameTest registration stays in the release jar.
- Added a CI check for generated file drift and tests for resource overlaps and module documentation. The loader requires NeoForge 21.11.42 and GeckoLib 5.4.5 or later. Verified the packaged dependency ranges, 11,081 English keys and all six hand-authored asset overrides.

The working tree passed the Gradle build, **3,446 JUnit tests with no skips** and **681 required GameTests**.
Both sets of eight paintings survived normal and rotated placement. The three deliberate admin rollback errors
remain expected. Data generation in the disposable copy matched all 6,201 main and 3,833 generated resources,
excluding generator cache files.

The client used disposable Creative worlds, scripted camera positions and real door and key-brick interactions.
The public hearth was enabled, six shopkeepers loaded and the yard door returned the player to the overworld.
The Lumos comparison used granted training and an applied effect. Four lights were present after holding still.

The first attempt to reopen a disposable world without JEI stalled before joining. A fresh client world
without JEI loaded successfully and captured the heritage gate, handbook entry, map and Floo construction
preview at GUI scales 3 and 4. In that copy a temporary probe blocked the arrival with stone, confirmed the
player and return address stayed put, then simulated layout 10 with a diamond in a barrel. The upgrade
paused with the diamond intact and rebuilt layout 11 after the barrel was emptied.

Still outside this verification are two-player Survival progression, a clean installation missing GeckoLib,
server tick profiling, performance under large mail backlogs and migration of a real older player save.

## Original review

## What was checked

I reviewed the working files, including uncommitted wand, book, bestiary and brewing changes. I used an isolated copy for Gradle, including data generation. I did not edit the live mod or open a player save.

| Check | Result |
|---|---|
| Baseline Gradle build | Passed. JUnit reported 3,439 passed, one skipped and zero failures. The copy initially lacked the local-only `tools/wand_model.py` used for the optional preview parity check. |
| Baseline GameTests | All 679 required scenarios passed. The log still contained the painting errors described below. |
| Extra regression checks on the baseline | Both failed as expected after extending coverage. The Survival owl control passed. |
| Resources | All 7,099 JSON files parsed with no duplicate keys inside a file. No missing English keys surfaced in a scan of literal mod translations. Dynamically assembled keys were outside that scan. |
| Data generation | All providers completed. Byte comparison found no changes, additions or deletions across 6,202 main and 3,833 generated resource files, excluding generator cache files. The combined command returned failure because the extra GameTests failed. |
| Candidate patch | The full Gradle build passed with **3,440 JUnit tests, zero skipped and all 680 required GameTests passing**. The second run included the local preview tool. One GameTest was added and one was extended. The patch also passed `git apply --check --whitespace=error` against the working files. |

This was a broad scan and a focused review of selected gameplay paths across 2,996 main Java files and 494 test Java files. It did not include a live client playthrough, a two-player session, profiling or a line-by-line inspection of every feature. Findings below distinguish test failures, source observations and risks that still need a scenario.

## 1. Two failures with a proposed fix

[Historical patch, already applied](2026-12_LUMOS_OWL.patch) · [Owl post](../../src/main/java/at/koopro/wizardsandbeasts/owlpost/OwlPostService.java) · [Lumos](../../src/main/java/at/koopro/wizardsandbeasts/effect/LumosFieldEffect.java)

**Owl post silently deletes overflow for Creative recipients.** In `OwlPostService.attemptDelivery` around lines 150–156, an empty stack after insertion means the parcel is removed. Minecraft's Creative inventory also empties the stack when it cannot fit the rest. With 60 diamonds in one slot and every other slot full, sending ten left the recipient with 64 and removed the parcel. The other six were gone. This matters even if only the recipient is in Creative.

The patch limits each Creative insert to the space available in a matching or free slot. Anything left goes through the existing return logic. The regression test runs the same partial delivery in both modes. Next, exercise a completely full sender on return, a damaged nonstackable item and an offline recipient across a save and reload.

**A stationary trained Lumos loses its forward light.** In `LumosFieldEffect` lines 55–96, the next update looks only for air ahead. The light it just placed occupies that air. With no change in gaze, the second update reduced the count from two to one. The tick handler calls this every tick, so the next update can put the light back again. The existing test changed training between calls, masking this case.

The patch recognises positions already lit by the same caster in the same level. It also checks that the blocks still exist before skipping an update. The test repeats the update before changing training. Add overlapping casters, moving through water and a replaced block to the next round of tests. Ownership is still tracked by position, so replacing a light with another identical light at the same position is indistinguishable.

## 2. Before distributing another alpha

### Make missing dependencies obvious at launch

The actual jar's [mod metadata](../../src/main/templates/META-INF/neoforge.mods.toml) lists NeoForge, Minecraft and Curios. [Gradle](../../build.gradle) requires GeckoLib, and common classes such as `CauldronBlockEntity` directly implement its interfaces. The jar does not declare GeckoLib as required. The loader also accepts NeoForge `[21,)` while the README specifies 21.11.42 or newer.

Declare GeckoLib on both sides, expand its version from Gradle and align the NeoForge minimum with the tested support policy. Verify the packaged jar in a fresh installation with required dependencies, once without optional JEI, and once with GeckoLib deliberately absent to check the loader message. The normal dev classpath already includes both libraries.

### Prevent unsafe Diagon Alley arrivals and upgrades

* **Missing or unusable template.** [DiagonAlley](../../src/main/java/at/koopro/wizardsandbeasts/diagon/DiagonAlley.java) lines 73–97 and 167–177 return early from construction if the template is absent, but entry still teleports into the void dimension. Placement success is also ignored before marking the layout built. Have construction return a result and validate a solid landing with headroom before remembering the return door or moving anyone. Test an absent template, failed placement and a successful retry.
* **World upgrades.** A layout bump clears every non-air block in a box before placing the replacement. For the shipped 119 × 37 × 82 street that is 196 × 65 × 159 positions. Survival building is restricted, but Creative edits and container contents can still be lost. Validate replacement data first and document the reset area. Test migration using a disposable older save with a marked container. Avoid silently reporting success after a failed rebuild.
* **Conflicting Floo address.** [DiagonAlleyEvents.settle](../../src/main/java/at/koopro/wizardsandbeasts/diagon/DiagonAlleyEvents.java) lines 79–102 mark the grate registered before [the network](../../src/main/java/at/koopro/wizardsandbeasts/floo/FlooNetworkManager.java) accepts the name. An existing address elsewhere can leave the grate claiming a registration the network refused. Confirm the position and accepted address first, then mirror the authoritative entry to the block. Test a pre-existing address, a sealed hearth and a second chunk load.

These are source-level failure paths. They were not observed in a player world. The [Survival checklist](../release/DIAGON_ALLEY_PLAYTEST.md) remains the most useful manual release test. Follow the first character from wand acquisition through the chart, shopping, Floo return and rejoining the save.

### Correct player guidance and noisy validation

* The README suggests all eight heritages can be chosen. The known-issues page says only Wizardkind. [Heritage](../../src/main/java/at/koopro/wizardsandbeasts/heritage/Heritage.java) and [HeritageRules](../../src/main/java/at/koopro/wizardsandbeasts/heritage/rules/HeritageRules.java) open Wizardkind, Half- and Quarter-Veela, and Half-Giant by default. [SkillNodeLoader](../../src/main/java/at/koopro/wizardsandbeasts/skill/SkillNodeLoader.java) lines 122–130 checks the parent flag. It warns about three lineages that the gate excludes. Use the same variant rule once world overrides have loaded. Check both the default and an administrator override.
* [ModuleDefaults](../../src/main/java/at/koopro/wizardsandbeasts/module/ModuleDefaults.java) ships the Chamber as preview. The known-issues page still counts it among four disabled modules. Generate the availability table from defaults and keep editorial descriptions separate.
* The baseline logged **eight invalid block attachment positions** during [FlooHearthTests](../../src/main/java/at/koopro/wizardsandbeasts/gametest/FlooHearthTests.java) lines 193–221. All eight coordinates match the painting `block_pos` values in `structure/showcase/magic/a.nbt`. The current assertions check only grate styles. Verify the paintings after placing the template away from the origin and after rotation. Fix the template placement or spawn decorations with transformed anchors. The three admin rollback errors in the same log belong to intentional failure tests.

## 3. Structure and maintenance

| Area | Targeted change | How to check it |
|---|---|---|
| [HouseService](../../src/main/java/at/koopro/wizardsandbeasts/house/HouseService.java) lines 48–49, 81–86 and 130–142 | House totals persist, while the daily per-player cap lives in a static UUID map. A process restart resets the allowance. Another integrated save on the same day can inherit it. Persist day and amount with the player or world. Put the temporary hat prompt cooldown in the existing `PlayerScopedState` and use its clock rollback handling. | Award 30 points, reconnect, restart, open a second save on the same day and advance one day. Expect independent caps and a usable hat in both saves. |
| [ModuleManager](../../src/main/java/at/koopro/wizardsandbeasts/module/ModuleManager.java) lines 22–23 and 67–76 | The logical client and server both mutate static maps in singleplayer. Settings are cleared and repopulated while readers include world generation. Publish one immutable state-and-settings snapshot, following `ModuleContentIndex`. Use the remote-only pattern in `HeritageRulesClient` and clear remote state on disconnect. | Switch from a remote server to a local save with different settings, then toggle a module while generating chunks. Readers should always see one complete version. |
| [JEI plugin](../../src/main/java/at/koopro/wizardsandbeasts/integration/jei/WizardsAndBeastsJeiPlugin.java) lines 96–110 and 124–150 | Runtime setup appends callbacks to two static lists. Teardown clears runtime fields but leaves both callbacks. Return unsubscribe handles and release them at teardown. Filter out empty stacks and restrict runtime edits to affected items. `ViewerContentFilter.visibleItems` currently includes the entire accessible registry, including air. | Start and stop the runtime three times, then sync once. Expect one refresh and no empty ingredient. Check that unrelated mods' items stay untouched. |
| [Command events](../../src/main/java/at/koopro/wizardsandbeasts/command/WizardsAndBeastsCommands.java) | Keep command registration here. Move Lumos ticks to the effect package and player lifecycle work to an event subscriber beside `PlayerStateSyncService`. Preserve the high-priority beam cleanup before generic logout cleanup. | Exercise death, dimension change and logout mid-channel. Check that login sends the same data once. |
| [HandbookScreen](../../src/main/java/at/koopro/wizardsandbeasts/client/handbook/HandbookScreen.java) | The 1,361-line screen handles navigation, layout, drawing, search and construction previews. Extract navigation and back history first, then the guide preview. Follow the small tested helpers already introduced for the bestiary. | Unit-test search → entry → back, changing GUI scale, and switching between list and map with a selected entry. |
| [GenericBeastEntity](../../src/main/java/at/koopro/wizardsandbeasts/entity/creature/GenericBeastEntity.java) | Extract goal assembly around lines 632–730 and carried loot around lines 810–872 separately. Keep entity lifecycle and save keys stable. | For the Jarvey and Leprechaun, check that stolen items survive save and reload, cannot disappear on natural despawn and drop once on death. Despawn is an unverified risk. |

## 4. Data, performance and CI

1. **Validate brewing data before syncing.** [BrewKnowledgeS2CPayload](../../src/main/java/at/koopro/wizardsandbeasts/brew/knowledge/BrewKnowledgeS2CPayload.java) caps ingredients at 16, book entries at 64 and lists at 512. The procedure and source loaders accept longer lists. The shipped 21 procedures use at most six add steps. Share limits with reload validation, deduplicate known IDs and report the offending file. Test a procedure with 16 and 17 additions. Also fix [module sync](../../src/main/java/at/koopro/wizardsandbeasts/network/module/ModuleStateSyncPayload.java) lines 65–81, where the encoder caps counts at 256 but still writes every entry. Current module counts are well below this limit.
2. **Make carving predictable for datapacks.** [WandBlankItem](../../src/main/java/at/koopro/wizardsandbeasts/item/wand/WandBlankItem.java) rechecks the gaze each tick and uses the first matching registry tag. Two packs can assign the same log to different woods. Validate tag overlap after tags load and report both IDs. Keep the current vanilla fallbacks. Decide whether moving directly between two valid logs should retain progress. The current implementation awards the final log's wood.
3. **Measure before changing tick rates.** Diagon Alley forces 80 chunks at construction with the current template. Compare server startup, idle tick duration and first visit with the existing policy and an on-demand version. Track and release only the tickets owned by the mod if the policy changes. Owl post copies the queue every second and scans the list again for each delivery. Benchmark a backlog of offline recipients before indexing by due time and recipient.
4. **Make data generation reproducible.** CI runs datagen before packaging. Add a check for modified, deleted and untracked resource files afterward. Seven paths differ between main and generated resources. One is the intentionally merged language file with 11,080 packaged keys. Explicitly document the other six overrides and fail CI on new collisions. Move `textures/mob_effect/README.txt` outside assets to remove the invalid resource path warning.
5. **Keep the tests and trim development code carefully.** The baseline jar includes 147 GameTest classes and 107 client debug classes, about 1.66 MB compressed together. Move capture scripts and probes behind a development source set first. Preserve synchronized scenario codec registration and check packaged client/server startup before changing test registration. Avoid blanket jar exclusions while the production entry points reference those types.

## Suggested order

1. Review the small gameplay patch and dependency metadata. Keep regression tests with each fix.
2. Guard Diagon Alley construction, Floo registration and layout migration. Run the Survival checklist with a second player.
3. Fix House Cup persistence, module snapshot ownership and JEI teardown. Align the player documentation with the resulting defaults.
4. Split the screens and entity responsibilities in separate changes, backed by focused tests. Profile the chunk and queue costs before committing to a performance rewrite.
