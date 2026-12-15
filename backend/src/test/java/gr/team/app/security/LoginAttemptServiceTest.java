package gr.team.app.security;

import gr.team.app.security.LoginAttemptService.Permit;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class LoginAttemptServiceTest {

    private static final String IP = "10.0.0.1";

    /** Ρολόι που το προχωράμε με το χέρι. */
    private static final class MutableClock extends Clock {
        Instant now = Instant.parse("2026-01-01T10:00:00Z");
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
        void advance(Duration d) { now = now.plus(d); }
    }

    private final MutableClock clock = new MutableClock();
    private final LoginAttemptService s =
            new LoginAttemptService(5, 20, Duration.ofMinutes(5), Duration.ofMinutes(15), clock);

    /** Μια ολόκληρη λάθος προσπάθεια· επιστρέφει πόσες απομένουν. */
    private int fail(String email, String ip) {
        assertThat(s.tryAcquire(email, ip).allowed()).isTrue();
        return s.onFailure(email, ip);
    }

    @Test
    void locksAfterFiveFailuresForFiveMinutes() {
        assertThat(fail("a@test.gr", IP)).isEqualTo(4);
        assertThat(fail("a@test.gr", IP)).isEqualTo(3);
        assertThat(fail("a@test.gr", IP)).isEqualTo(2);
        assertThat(fail("a@test.gr", IP)).isEqualTo(1);
        assertThat(fail("a@test.gr", IP)).isZero();

        Permit p = s.tryAcquire("a@test.gr", IP);
        assertThat(p.allowed()).isFalse();
        assertThat(p.retryAfterSeconds()).isEqualTo(300);

        clock.advance(Duration.ofMinutes(4));
        assertThat(s.secondsLocked("a@test.gr", IP)).isEqualTo(60);

        clock.advance(Duration.ofMinutes(1));
        assertThat(s.secondsLocked("a@test.gr", IP)).isZero();
        // Μετά τη λήξη ξεκινάει πάλι από 5 προσπάθειες
        assertThat(fail("a@test.gr", IP)).isEqualTo(4);
    }

    @Test
    void anotherIpCannotLockOutTheUser() {
        for (int i = 0; i < 5; i++) fail("victim@test.gr", "6.6.6.6");
        assertThat(s.tryAcquire("victim@test.gr", "6.6.6.6").allowed()).isFalse();
        assertThat(s.tryAcquire("victim@test.gr", IP).allowed()).isTrue();
    }

    @Test
    void sprayingManyAccountsFromOneIpLocksTheIp() {
        for (int i = 0; i < 20; i++) fail("user" + i + "@test.gr", "6.6.6.6");
        assertThat(s.tryAcquire("fresh@test.gr", "6.6.6.6").allowed()).isFalse();
        assertThat(s.tryAcquire("fresh@test.gr", IP).allowed()).isTrue();
    }

    @Test
    void concurrentRequestsCannotExceedTheLimit() {
        // 5 δεσμεύσεις σε εξέλιξη (π.χ. παράλληλα requests): η 6η απορρίπτεται πριν φτάσει στον κωδικό
        for (int i = 0; i < 5; i++) assertThat(s.tryAcquire("a@test.gr", IP).allowed()).isTrue();
        assertThat(s.tryAcquire("a@test.gr", IP).allowed()).isFalse();
    }

    @Test
    void successResetsAccountCounter() {
        fail("a@test.gr", IP);
        fail("a@test.gr", IP);
        assertThat(s.tryAcquire("a@test.gr", IP).allowed()).isTrue();
        s.onSuccess("a@test.gr", IP);
        assertThat(fail("a@test.gr", IP)).isEqualTo(4);
    }

    @Test
    void failuresAreForgottenAfterTheWindow() {
        for (int i = 0; i < 4; i++) fail("a@test.gr", IP);
        clock.advance(Duration.ofMinutes(15));
        assertThat(fail("a@test.gr", IP)).isEqualTo(4);
    }

    @Test
    void purgeRemovesExpiredEntries() {
        fail("a@test.gr", IP);
        clock.advance(Duration.ofMinutes(16));
        s.purgeExpired();
        assertThat(fail("a@test.gr", IP)).isEqualTo(4);
    }
}
