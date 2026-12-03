package at.koopro.wizardsandbeasts.form.state;

import com.mojang.serialization.JsonOps;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FormStateTest {

    private static final Identifier WOLF = Identifier.fromNamespaceAndPath("wizards_and_beasts", "werewolf");

    @Test
    void humanCarriesNoForm() {
        FormState human = new FormState(Optional.of(WOLF), "grey", FormState.Phase.HUMAN, 5, 40,
                FormState.Cause.MOON);
        assertTrue(human.form().isEmpty());
        assertEquals("", human.variant());
        assertEquals(0, human.phaseTicks());
        assertFalse(human.transformed());
    }

    @Test
    void shiftingNeedsFormAndLength() {
        assertThrows(IllegalArgumentException.class, () -> new FormState(Optional.empty(), "",
                FormState.Phase.SHIFTING_IN, 0, 40, FormState.Cause.MOON));
        assertThrows(IllegalArgumentException.class, () -> FormState.shifting(FormState.Phase.SHIFTING_IN, WOLF,
                "grey", 0, 0, FormState.Cause.MOON));
    }

    @Test
    void progressRunsAcrossTheShift() {
        FormState s = FormState.shifting(FormState.Phase.SHIFTING_IN, WOLF, "grey", 100, 80, FormState.Cause.MOON);
        assertEquals(0.0f, s.progress(90));
        assertEquals(0.5f, s.progress(140));
        assertEquals(1.0f, s.progress(500));
        assertFalse(s.shiftDone(179));
        assertTrue(s.shiftDone(180));
    }

    @Test
    void restingPhasesAreAlwaysDone() {
        FormState s = FormState.inForm(WOLF, "grey", 100, FormState.Cause.MOON);
        assertEquals(1.0f, s.progress(0));
        assertFalse(s.shiftDone(1000));
        assertEquals(0, s.phaseTicks());
    }

    @Test
    void codecRoundTrips() {
        FormState s = FormState.shifting(FormState.Phase.SHIFTING_OUT, WOLF, "ash", 1234567L, 60,
                FormState.Cause.SPELL);
        FormState back = FormState.CODEC.parse(JsonOps.INSTANCE,
                FormState.CODEC.encodeStart(JsonOps.INSTANCE, s).getOrThrow()).getOrThrow();
        assertEquals(s, back);
    }

    @Test
    void instantCauses() {
        assertTrue(FormState.Cause.DEATH.instant());
        assertTrue(FormState.Cause.ADMIN.instant());
        assertTrue(FormState.Cause.MODULE_OFF.instant());
        assertFalse(FormState.Cause.MOON.instant());
        assertFalse(FormState.Cause.SPELL.instant());
    }

    @Test
    void legacyFormsMapOrWakeHuman() {
        assertEquals(WOLF, LegacyFormMigration.map("werewolf_wolf").orElseThrow());
        assertEquals("obscurus", LegacyFormMigration.map("obscurial_dark").orElseThrow().getPath());
        assertTrue(LegacyFormMigration.map("vampire_bat").isEmpty());
        assertEquals("animagus_cat", LegacyFormMigration.map("animagus_cat").orElseThrow().getPath());
        assertTrue(LegacyFormMigration.map("animagus_hare").isEmpty());
        assertTrue(LegacyFormMigration.map("merfolk_water").isEmpty());
        assertTrue(LegacyFormMigration.map(null).isEmpty());
        assertEquals(FormState.HUMAN, LegacyFormMigration.migrate("human_default", 10));
        assertEquals(FormState.Phase.IN_FORM, LegacyFormMigration.migrate("werewolf_wolf", 10).phase());
    }
}
