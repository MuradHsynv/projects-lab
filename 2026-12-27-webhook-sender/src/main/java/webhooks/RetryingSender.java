package webhooks;

import java.net.URI;
import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.DoubleSupplier;

/** Sends a webhook again when the receiver has a temporary problem. */
public class RetryingSender {

    /** The final result, after one or more attempts. */
    public record Report(Delivery last, int attempts) {

        public boolean delivered() {
            return last.delivered();
        }
    }

    interface Sleeper {
        void sleep(Duration duration) throws InterruptedException;
    }

    private final WebhookSender sender;
    private final RetryPolicy policy;
    private final Sleeper sleeper;
    private final DoubleSupplier random;

    public RetryingSender(WebhookSender sender, RetryPolicy policy) {
        this(sender, policy, Thread::sleep, () -> ThreadLocalRandom.current().nextDouble());
    }

    RetryingSender(WebhookSender sender, RetryPolicy policy, Sleeper sleeper, DoubleSupplier random) {
        this.sender = sender;
        this.policy = policy;
        this.sleeper = sleeper;
        this.random = random;
    }

    /**
     * Blocks until the webhook is delivered or rejected, or every attempt has failed.
     * Also gives up if the receiver asks to wait longer than the maximum wait.
     */
    public Report deliver(URI receiver, Webhook webhook) throws InterruptedException {
        for (int attempt = 1; ; attempt++) {
            Delivery delivery = sender.send(receiver, webhook);
            if (delivery.outcome() != Delivery.Outcome.FAILED || attempt == policy.maxAttempts()) {
                return new Report(delivery, attempt);
            }
            if (delivery.retryAfter().compareTo(policy.maxWait()) > 0) {
                return new Report(delivery, attempt); // trying sooner than asked would only add to its problems
            }
            Duration wait = policy.waitAfter(attempt, random.getAsDouble());
            sleeper.sleep(wait.compareTo(delivery.retryAfter()) > 0 ? wait : delivery.retryAfter());
        }
    }
}
