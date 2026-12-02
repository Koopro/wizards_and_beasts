package at.koopro.wizardsandbeasts.brew.debug;

import at.koopro.wizardsandbeasts.block.brew.CauldronBlockEntity;
import at.koopro.wizardsandbeasts.block.brew.WizardingCauldronBlock;
import at.koopro.wizardsandbeasts.brew.CauldronVisual;
import at.koopro.wizardsandbeasts.brew.process.PotEvent;
import at.koopro.wizardsandbeasts.brew.process.PotReading;
import at.koopro.wizardsandbeasts.brew.process.PotState;
import at.koopro.wizardsandbeasts.brew.process.Slip;
import at.koopro.wizardsandbeasts.command.debug.inspect.DebugInspector;
import at.koopro.wizardsandbeasts.command.debug.report.DebugReport;
import at.koopro.wizardsandbeasts.util.ChatPalette;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.NullMarked;

import java.util.UUID;

/**
 * What is actually in the pot you are looking at.
 *
 * <h2>Why this exists</h2>
 * <p>Brewing moved onto a block entity, and a block entity is invisible. When a cauldron does not
 * behave, there is no way from inside the game to tell whether the ingredients went in, whether the
 * water registered, whether the phase advanced, or whether the fire underneath counts — and guessing
 * at it from the outside is how the empty-hand interaction bug survived being written, shipped and
 * documented without anybody noticing it did nothing.
 *
 * <p>So this reports <b>every field</b>, including the ones that ought to be uninteresting. A debug
 * dump that only shows what its author expected to matter is a dump that cannot surprise you, which
 * is the only thing they are for.
 *
 * <p>It also reports the blockstate's {@code visual} beside the block entity's phase. Those two
 * disagreeing is a specific, findable bug — the projection failing to run — and it is invisible
 * without putting them on adjacent lines.
 *
 * <p>Used to print into chat from {@code /wandb debug cauldron}. It still can, but the dump is
 * thirty lines and chat is the wrong place to read thirty lines about the thing under your
 * crosshair: it scrolls away the conversation, and by the time you have read it you are no longer
 * looking at the pot. The report is data now, and the panel beside the cauldron draws the same one.
 */
@NullMarked
public final class CauldronDebugInspector implements DebugInspector.OfBlock {

    @Override
    public String id() {
        return "cauldron";
    }

    @Override
    public String summary() {
        return "Metal, heat, the pot's event log, the recipe it is read as, its step, slips and accuracy.";
    }

    @Override
    public boolean matches(ServerLevel level, BlockPos pos, BlockState state) {
        return state.getBlock() instanceof WizardingCauldronBlock;
    }

    @Override
    public DebugReport inspect(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer viewer) {
        DebugReport report = DebugReport.of("Cauldron @ " + pos.toShortString());
        if (!(state.getBlock() instanceof WizardingCauldronBlock cauldron)) {
            return report.warn("not a cauldron");
        }
        if (!(level.getBlockEntity(pos) instanceof CauldronBlockEntity be)) {
            return report.warn("Cauldron has NO BLOCK ENTITY — that is the bug.");
        }
        report.row("metal", cauldron.metal().getSerializedName());
        report.flag("filled", be.isFilled());
        report.row("heat", be.heat().getSerializedName());
        String visual = state.hasProperty(CauldronVisual.PROPERTY)
                ? state.getValue(CauldronVisual.PROPERTY).getSerializedName() : "NO PROPERTY";
        String expected = be.visual().getSerializedName();
        report.state("blockstate visual", visual, visual.equals(expected) ? ChatPalette.OK : ChatPalette.BAD);
        if (!visual.equals(expected)) report.warn("MISMATCH — blockstate should be '" + expected + "'");
        report.row("brewer", be.brewerId().map(UUID::toString).orElse("none"));
        report.row("locked recipe", be.lockedRecipe() == null ? "none (experiment)" : be.lockedRecipe());
        if (be.dosesLeft() > 0) {
            report.row("bottled", be.bottledBrew() + " · " + be.dosesLeft() + " doses left");
        }

        report.section("reading");
        PotReading r = be.reading();
        if (r.muddled()) {
            report.state("status", "MUDDLED", ChatPalette.BAD);
            report.note("no recipe fits what went in; it will bottle as sludge");
        } else if (r.procedure() == null || r.state() == null) {
            report.row("status", be.isFilled() ? "water" : "empty");
        } else {
            PotState s = r.state();
            report.row("recipe", r.procedure().id() + (r.candidates() > 1 ? " (+" + (r.candidates() - 1) + " more fit)" : ""));
            report.state("status", s.status().name(), s.status().spoiled() ? ChatPalette.BAD : ChatPalette.OK);
            report.row("step", (s.step() + 1) + " / " + s.steps() + (s.waitTicks() > 0 ? " · waiting " + s.waitTicks() + " ticks" : ""));
            s.wantHeat().ifPresent(h -> report.row("wants heat", h.getSerializedName()));
            report.row("accuracy", s.accuracy() + (s.princeUsed() > 0 ? " · Prince x" + s.princeUsed() : ""));
            report.row("doses", s.doses());
            report.row("cue", String.format("#%06X · %s", s.cue().colour(), s.cue().vapour().getSerializedName()));
            for (Slip slip : s.slips()) {
                report.row("  slip", "step " + (slip.step() + 1) + ": " + slip.kind() + (slip.critical() ? " (critical)" : ""));
            }
        }

        report.section("events (" + be.events().size() + ")");
        int from = Math.max(0, be.events().size() - 12);
        for (PotEvent e : be.events().subList(from, be.events().size())) {
            report.row("  t" + e.time(), describe(e));
        }
        return report;
    }

    private static String describe(PotEvent e) {
        return switch (e) {
            case PotEvent.Heat h -> "heat " + h.level().getSerializedName();
            case PotEvent.Add a -> "add " + a.item() + (a.prep().getSerializedName().equals("raw") ? ""
                    : " (" + a.prep().getSerializedName() + (a.prepQuality() >= 0 ? " " + a.prepQuality() : "") + ")");
            case PotEvent.Stir st -> "stir " + st.dir().getSerializedName();
            case PotEvent.Bottle b -> "bottle";
        };
    }
}
