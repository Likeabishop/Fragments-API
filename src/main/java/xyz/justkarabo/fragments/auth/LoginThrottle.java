package xyz.justkarabo.fragments.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;
import xyz.justkarabo.fragments.error.ApiException;

/**
 * In-memory limiter: at most {@value #MAX_FAILURES} failed sign-ins per client in a sliding window.
 * Sufficient for a single-author, single-instance deployment; use a shared store if scaled out.
 * Trade-off: someone hammering the endpoint can also lock the author out for the window.
 */
@Component
public class LoginThrottle {

    static final int MAX_FAILURES = 5;
    static final Duration WINDOW = Duration.ofMinutes(15);

    private final Clock clock;
    private final Map<String, Deque<Instant>> failures = new ConcurrentHashMap<>();

    public LoginThrottle(Clock clock) {
        this.clock = clock;
    }

    /** Throws 429 if the client has used up its failures. */
    public void checkAllowed(String clientKey) {
        Deque<Instant> recent = failures.get(clientKey);
        if (recent == null) {
            return;
        }
        synchronized (recent) {
            prune(recent);
            if (recent.size() >= MAX_FAILURES) {
                Instant freeAt = recent.peekFirst().plus(WINDOW);
                long seconds = Math.max(1, Duration.between(clock.instant(), freeAt).toSeconds() + 1);
                throw ApiException.tooManyRequests(seconds);
            }
        }
    }

    public void recordFailure(String clientKey) {
        Deque<Instant> recent = failures.computeIfAbsent(clientKey, k -> new ArrayDeque<>());
        synchronized (recent) {
            prune(recent);
            recent.addLast(clock.instant());
        }
    }

    public void reset(String clientKey) {
        failures.remove(clientKey);
    }

    private void prune(Deque<Instant> recent) {
        Instant cutoff = clock.instant().minus(WINDOW);
        while (!recent.isEmpty() && recent.peekFirst().isBefore(cutoff)) {
            recent.removeFirst();
        }
    }
}
