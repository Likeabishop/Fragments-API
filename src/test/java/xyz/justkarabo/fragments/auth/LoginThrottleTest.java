package xyz.justkarabo.fragments.auth;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import xyz.justkarabo.fragments.error.ApiException;

class LoginThrottleTest {

    /** Minimal controllable clock. */
    static class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-12-10T10:00:00Z");

        void advance(Duration d) { now = now.plus(d); }

        @Override public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    @Test
    void blocksAfterMaxFailuresThenAllowsAfterWindow() {
        MutableClock clock = new MutableClock();
        LoginThrottle throttle = new LoginThrottle(clock);

        for (int i = 0; i < LoginThrottle.MAX_FAILURES; i++) {
            assertDoesNotThrow(() -> throttle.checkAllowed("1.2.3.4"));
            throttle.recordFailure("1.2.3.4");
        }
        ApiException blocked = assertThrows(ApiException.class, () -> throttle.checkAllowed("1.2.3.4"));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS.value(), blocked.getStatusCode().value());

        clock.advance(LoginThrottle.WINDOW.plusSeconds(1));
        assertDoesNotThrow(() -> throttle.checkAllowed("1.2.3.4"));
    }

    @Test
    void clientsAreIndependentAndSuccessResets() {
        LoginThrottle throttle = new LoginThrottle(new MutableClock());
        for (int i = 0; i < LoginThrottle.MAX_FAILURES; i++) {
            throttle.recordFailure("a");
        }
        assertDoesNotThrow(() -> throttle.checkAllowed("b"));
        throttle.reset("a");
        assertDoesNotThrow(() -> throttle.checkAllowed("a"));
    }
}
