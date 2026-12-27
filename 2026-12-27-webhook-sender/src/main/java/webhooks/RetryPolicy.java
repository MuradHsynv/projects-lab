package webhooks;

import java.time.Duration;

/** How often to try, and how long to wait in between. The wait doubles each time until it reaches the maximum. */
public record RetryPolicy(int maxAttempts, Duration firstWait, Duration maxWait) {

    public RetryPolicy {
        if (maxAttempts < 1 || !firstWait.isPositive() || maxWait.compareTo(firstWait) < 0) {
            throw new IllegalArgumentException("Needs at least one attempt, and a maximum wait of at least the first");
        }
    }

    /**
     * @param attempts how many attempts have failed so far
     * @param random   between 0 and 1. It spreads the second half of the wait, so that many webhooks which failed
     *                 together don't all come back at the same moment.
     */
    Duration waitAfter(int attempts, double random) {
        Duration wait = firstWait;
        for (int i = 1; i < attempts && wait.compareTo(maxWait) < 0; i++) {
            wait = wait.multipliedBy(2);
        }
        long millis = Math.min(wait.toMillis(), maxWait.toMillis());
        return Duration.ofMillis(Math.round(millis * (0.5 + random / 2)));
    }
}
