/**
 * Brewing as a process of steps (brewing remake, 2026-12-01; plan {@code tasks/todo_brewing_remake_2026_12_01.md}).
 *
 * <p>A recipe is a {@link at.koopro.wizardsandbeasts.brew.process.BrewProcedure}: an ordered list of steps
 * as a Potions master writes them on the board (OP12: "add powdered moonstone, stir three times anticlockwise,
 * simmer seven minutes, add two drops of syrup of hellebore").
 *
 * <p>A pot does not hold a mutable state machine. It holds a log of what happened to it
 * ({@link at.koopro.wizardsandbeasts.brew.process.PotEvent}: heat changes, things added, stirs, bottling, each
 * with its game time), and {@link at.koopro.wizardsandbeasts.brew.process.PotEvaluator} replays that log against
 * a procedure and the pot's {@link at.koopro.wizardsandbeasts.brew.process.CauldronMetal}. The replay gives the
 * step the pot is on, every slip, the accuracy, the colour and whether it is done. Replaying means a restart, an
 * unloaded chunk catching up, or a datapack reload changing a recipe all give the same answer as watching it live.
 *
 * <p>Everything here is pure: no registries, no level. Items are ids (or {@code #tag} ids), time is game time.
 */
@NullMarked
package at.koopro.wizardsandbeasts.brew.process;

import org.jspecify.annotations.NullMarked;
