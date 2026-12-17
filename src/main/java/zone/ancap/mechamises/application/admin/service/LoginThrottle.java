package zone.ancap.mechamises.application.admin.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * Slows down anyone who guesses passwords.
 *
 * <p>The first tries are free. Each further one is admitted only after a wait, which doubles every time. A login that
 * succeeds clears the count. The count is per client and not per account, so nobody can lock the operator out.
 */
public class LoginThrottle {

    private static final int FREE_TRIES = 3;
    private static final Duration FIRST_WAIT = Duration.ofSeconds(5);
    private static final Duration LONGEST_WAIT = Duration.ofMinutes(15);
    private static final Duration MEMORY = Duration.ofHours(1);

    private record Tries(int count, Instant last) {

        private Duration waitBeforeNext() {
            if (count < FREE_TRIES) {
                return Duration.ZERO;
            }
            // Beyond ten doublings the longest wait applies anyway, and the number could overflow.
            int doublings = Math.min(count - FREE_TRIES, 10);
            Duration wait = FIRST_WAIT.multipliedBy(1L << doublings);
            return wait.compareTo(LONGEST_WAIT) < 0 ? wait : LONGEST_WAIT;
        }
    }

    private final Map<String, Tries> triesByClient = new HashMap<>();
    private final Clock clock;

    public LoginThrottle(Clock clock) {
        this.clock = clock;
    }

    /** Tells whether the client may try a password now. Counts the try, before its outcome is known, if so. */
    public synchronized boolean admit(String client) {
        Instant now = clock.instant();
        triesByClient.values().removeIf(tries -> !now.isBefore(tries.last().plus(MEMORY)));
        Tries tries = triesByClient.getOrDefault(client, new Tries(0, now));
        if (now.isBefore(tries.last().plus(tries.waitBeforeNext()))) {
            return false;
        }
        triesByClient.put(client, new Tries(tries.count() + 1, now));
        return true;
    }

    public synchronized void succeeded(String client) {
        triesByClient.remove(client);
    }
}
