# Recent Work Summary — 2026-12-12

> **Status:** Snapshot, written 2026-12-12.

This document summarizes the recent wand-wood fixes, broom asset review, Minecraft/NeoForge best-practices audit, and small code cleanup.

## Changes made

### Wand wood and stripping

- Made wand-blank carving resolve wood from each wand-wood definition's `carving_block_tag`, rather than depending on a Java-side list. The generated tags cover the log, stripped log, wood, and stripped wood blocks; vanilla wood donors continue to work.
- Added axe-stripping mappings for all nine mod wood families, including their log and wood blocks.
- Added clearer feedback for invalid carving targets and cancelled carving, and updated refinement/debug paths to use the registry-aware wood resolver.
- Added regression coverage for wand-wood mappings and stripping.

### Broom assets

- Inspected broom model/texture definitions and asset coverage. No source or asset changes were needed: the targeted parity and item-model checks passed, and no structural model/texture mismatch was found.
- This review does not confirm the in-game appearance of every broom; no runtime visual changes were made.

### Minecraft/NeoForge conventions and cleanup

- Updated the repository URL syntax in `build.gradle` to remove the Gradle 10 DSL deprecation warning.
- Added a method-local unchecked-warning suppression for the render-modifier class cast in `MovementPosePass`.
- Reused `PayloadBroadcast.toAll` in `BrewKnowledgeS2CPayload.broadcast` to remove a duplicate player fan-out loop without changing its recipients.
- Audited lifecycle setup, client/server boundaries, unused code, and repository hygiene. No further safe changes were identified. The deprecated Curios `SlotItemHandler` integration was intentionally preserved for compatibility.

## Verification

- `runData` completed successfully; all nine `WandBlankWoodMappingTest` cases passed.
- `BroomModelParityTest` and `BroomItemModelTest` passed.
- `compileJava --rerun-tasks --warning-mode=all` and the Gradle `test` task completed successfully; focused `git diff --check` reported no whitespace errors.
- The Curios `SlotItemHandler` removal warning remains. The test run also reported existing deprecated API usage in `PotionRecipeItem`.