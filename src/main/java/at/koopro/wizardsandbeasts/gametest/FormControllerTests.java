package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.form.constraint.FormConstraint;
import at.koopro.wizardsandbeasts.form.control.FormController;
import at.koopro.wizardsandbeasts.form.control.FormSource;
import at.koopro.wizardsandbeasts.form.control.FormSources;
import at.koopro.wizardsandbeasts.form.def.FormDefinition;
import at.koopro.wizardsandbeasts.form.def.FormDefinitions;
import at.koopro.wizardsandbeasts.form.def.FormShift;
import at.koopro.wizardsandbeasts.form.state.FormState;
import at.koopro.wizardsandbeasts.heritage.ConditionOrigin;
import at.koopro.wizardsandbeasts.heritage.Heritage;
import at.koopro.wizardsandbeasts.heritage.HeritageAPI;
import at.koopro.wizardsandbeasts.heritage.HeritageVariant;
import at.koopro.wizardsandbeasts.heritage.werewolf.WerewolfFormSource;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * {@link FormController}: the shift clock, refusals, death, and the werewolf's canon rules on top of it.
 *
 * <p>The clock is tested on a probe form with its own source, not on the werewolf: the moon scan reverts a wolf
 * with no full moon behind it every 20 ticks, which would race any multi-tick werewolf scenario. The werewolf
 * scenario is same-tick on purpose.
 */
public final class FormControllerTests {

    private static final Identifier PROBE = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID,
            "gametest_probe");
    private static final int IN_TICKS = 10;
    private static final int OUT_TICKS = 6;

    /** What the probe source was told, in order. */
    private static final List<String> HEARD = new CopyOnWriteArrayList<>();

    private static volatile boolean probeInstalled;

    private FormControllerTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.add("form_controller_shift_runs_its_clock",
                "forms: a change shifts in over its ticks, settles, shifts out, and the source hears each step",
                FormControllerTests::shiftRunsItsClock);
        tests.add("form_controller_death_restores_the_human_body",
                "forms: death puts a changed player straight back in the human body, no shift, no refusal",
                FormControllerTests::deathRestoresHumanBody);
        tests.add("form_werewolf_canon_no_choice",
                "forms: only the moon makes the wolf and only moonset ends it; Wolfsbane or not, nobody wills it",
                FormControllerTests::werewolfHasNoChoice);
    }

    // ── scenarios ───────────────────────────────────────────────────────────────────────────────────────────

    private static void shiftRunsItsClock(GameTestHelper helper) {
        installProbe();
        ServerPlayer player = player(helper, "ShiftClock");
        HEARD.removeIf(e -> e.startsWith(player.getUUID() + ":"));
        String me = player.getUUID() + ":";
        var entered = FormController.enter(player, PROBE, FormState.Cause.WILL);
        WizardTestSupport.check(helper, entered.done(), () -> "probe change refused: " + entered.refusal());
        WizardTestSupport.check(helper, FormController.state(player).phase() == FormState.Phase.SHIFTING_IN,
                () -> "not shifting in: " + FormController.state(player));
        var again = FormController.enter(player, PROBE, FormState.Cause.WILL);
        WizardTestSupport.check(helper, !again.done(), () -> "a second change started mid-shift");
        helper.runAfterDelay(IN_TICKS + 2, () -> {
            WizardTestSupport.check(helper, FormController.settledIn(player, PROBE),
                    () -> "not settled after the shift: " + FormController.state(player));
            WizardTestSupport.check(helper, HEARD.contains(me + "shift_in") && HEARD.contains(me + "entered"),
                    () -> "source did not hear the change in: " + HEARD);
            var left = FormController.leave(player, FormState.Cause.WILL);
            WizardTestSupport.check(helper, left.done(), () -> "leave refused: " + left.refusal());
            WizardTestSupport.check(helper, FormController.state(player).phase() == FormState.Phase.SHIFTING_OUT,
                    () -> "not shifting out: " + FormController.state(player));
        });
        helper.runAfterDelay(IN_TICKS + OUT_TICKS + 5, () -> {
            try {
                WizardTestSupport.check(helper, !FormController.state(player).transformed(),
                        () -> "still changed after shifting out: " + FormController.state(player));
                WizardTestSupport.check(helper, HEARD.contains(me + "left:will"),
                        () -> "source did not hear the change out: " + HEARD);
                helper.succeed();
            } finally {
                WizardTestSupport.retire(helper, player);
            }
        });
    }

    private static void deathRestoresHumanBody(GameTestHelper helper) {
        installProbe();
        ServerPlayer player = player(helper, "ShiftDeath");
        String me = player.getUUID() + ":";
        try {
            FormController.force(player, PROBE, FormState.Cause.ADMIN);
            WizardTestSupport.check(helper, FormController.settledIn(player, PROBE),
                    () -> "force did not settle the form: " + FormController.state(player));
            FormController.force(player, null, FormState.Cause.DEATH);
            WizardTestSupport.check(helper, !FormController.state(player).transformed(),
                    () -> "death left the player changed: " + FormController.state(player));
            WizardTestSupport.check(helper, HEARD.contains(me + "left:death"),
                    () -> "source was not told about the death: " + HEARD);
            helper.succeed();
        } finally {
            WizardTestSupport.retire(helper, player);
        }
    }

    private static void werewolfHasNoChoice(GameTestHelper helper) {
        ServerPlayer wizard = player(helper, "NoWolfWizard");
        ServerPlayer bitten = player(helper, "NoChoiceWolf");
        try {
            HeritageAPI.commit(wizard, Heritage.WIZARDKIND, HeritageVariant.HALF_BLOOD);
            HeritageAPI.commit(bitten, Heritage.WIZARDKIND, HeritageVariant.HALF_BLOOD);
            HeritageAPI.afflict(bitten, ConditionOrigin.BITTEN);

            WizardTestSupport.check(helper,
                    !FormController.enter(wizard, WerewolfFormSource.FORM, FormState.Cause.MOON).done(),
                    () -> "the moon made a wolf of someone with no lycanthropy");
            WizardTestSupport.check(helper,
                    !FormController.enter(bitten, WerewolfFormSource.FORM, FormState.Cause.WILL).done(),
                    () -> "a werewolf willed the change");

            FormController.force(bitten, WerewolfFormSource.FORM, FormState.Cause.ADMIN);
            WizardTestSupport.check(helper, FormController.settledIn(bitten, WerewolfFormSource.FORM),
                    () -> "admin force did not make the wolf: " + FormController.state(bitten));
            var hands = FormController.constraints(bitten);
            WizardTestSupport.check(helper, hands.denies(FormConstraint.NO_SPELLCASTING)
                            && hands.denies(FormConstraint.NO_ITEM_USE),
                    () -> "the wolf's paws hold a wand: " + hands);
            WizardTestSupport.check(helper, hands.denies(FormConstraint.NO_VOLUNTARY_EXIT),
                    () -> "the wolf may leave by choice: " + hands);
            WizardTestSupport.check(helper,
                    !FormController.leave(bitten, FormState.Cause.WILL).done(),
                    () -> "a werewolf gave the shape back by will");
            WizardTestSupport.check(helper,
                    FormController.leave(bitten, FormState.Cause.MOON).done(),
                    () -> "moonset could not end the change");
            FormController.force(bitten, null, FormState.Cause.ADMIN);
            WizardTestSupport.check(helper, !FormController.state(bitten).transformed(),
                    () -> "admin reset left the wolf: " + FormController.state(bitten));
            helper.succeed();
        } finally {
            WizardTestSupport.retire(helper, wizard);
            WizardTestSupport.retire(helper, bitten);
        }
    }

    // ── the probe ───────────────────────────────────────────────────────────────────────────────────────────

    /** Adds the probe definition (a copy of the werewolf's body with a short shift) and its listening source. */
    private static synchronized void installProbe() {
        if (FormDefinitions.get(PROBE) == null) {
            FormDefinition wolf = FormDefinitions.get(WerewolfFormSource.FORM);
            if (wolf == null) {
                throw new IllegalStateException("werewolf definition not loaded; probe has nothing to copy");
            }
            FormShift shift = new FormShift(
                    new FormShift.Leg(Optional.empty(), Optional.empty(), IN_TICKS / 20f, true, Optional.empty()),
                    new FormShift.Leg(Optional.empty(), Optional.empty(), OUT_TICKS / 20f, false, Optional.empty()),
                    Optional.empty());
            FormDefinition probe = new FormDefinition(wolf.kind(), wolf.rig(), wolf.body(), Map.of(), java.util.Set.of(),
                    java.util.Set.of(), Optional.empty(), Optional.of(shift), true, wolf.provenance());
            Map<Identifier, FormDefinition> all = new HashMap<>(FormDefinitions.serverSnapshot());
            all.put(PROBE, probe);
            FormDefinitions.replaceServer(all);
        }
        if (!probeInstalled) {
            FormSources.register(new ProbeSource());
            probeInstalled = true;
        }
    }

    private static final class ProbeSource implements FormSource {
        @Override
        public String id() {
            return "gametest_probe";
        }

        @Override
        public boolean owns(Identifier form, FormDefinition definition) {
            return PROBE.equals(form);
        }

        @Override
        public void onShiftIn(ServerPlayer player, FormDefinition definition, FormState.Cause cause) {
            HEARD.add(player.getUUID() + ":shift_in");
        }

        @Override
        public void onEntered(ServerPlayer player, FormDefinition definition, FormState.Cause cause) {
            HEARD.add(player.getUUID() + ":entered");
        }

        @Override
        public void onLeft(ServerPlayer player, FormDefinition definition, FormState.Cause cause) {
            HEARD.add(player.getUUID() + ":left:" + cause.getSerializedName());
        }
    }

    private static ServerPlayer player(GameTestHelper helper, String name) {
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, name);
        WizardTestSupport.parkAtOrigin(helper, player);
        return player;
    }
}
