package gr.team.app.payment;

import gr.team.app.audit.PaymentAudit;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

/** VIVA_ENV=fake μόνο τοπικά: σε server (APP_ON_SERVER=true) ο VivaClient δεν φτιάχνεται, άρα το backend δεν ξεκινάει. */
class VivaClientServerGuardTest {

    private static VivaClient client(String environment, boolean onServer) {
        return new VivaClient(environment, "", "", "", "", "", "", "", "", onServer, mock(PaymentAudit.class));
    }

    @Test
    void fakeIsRejectedOnServer() {
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> client("fake", true));
        assertEquals("VIVA_ENV=fake δεν επιτρέπεται σε server (μόνο τοπικά)", e.getMessage());
    }

    @Test
    void fakeStartsLocally() {
        VivaClient viva = assertDoesNotThrow(() -> client("fake", false));
        assertTrue(viva.isFake());
        assertTrue(viva.isConfigured());
    }

    @Test
    void realEnvironmentsStartOnServer() {
        assertDoesNotThrow(() -> client("demo", true));
        assertDoesNotThrow(() -> client("live", true));
    }
}
