package at.koopro.wizardsandbeasts.client.spell.protego;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * When the Shield Charm's charge counts as live on the client. The vignette and the wand tint draw while
 * it does, so "never reported" reading as live put both on screen from the moment a world was joined.
 */
class ClientProtegoChargeStateTest {

    @Test
    void neverReportedIsNotCharging() {
        assertFalse(ClientProtegoChargeState.isFresh(0L, Long.MIN_VALUE));
        assertFalse(ClientProtegoChargeState.isFresh(24_000L, Long.MIN_VALUE));
        assertFalse(ClientProtegoChargeState.isFresh(Long.MAX_VALUE, Long.MIN_VALUE));
    }

    @Test
    void aRecentReportIsCharging() {
        assertTrue(ClientProtegoChargeState.isFresh(1_000L, 1_000L));
        assertTrue(ClientProtegoChargeState.isFresh(1_005L, 1_000L));
    }

    @Test
    void silenceEndsTheCharge() {
        assertFalse(ClientProtegoChargeState.isFresh(1_006L, 1_000L));
    }
}
