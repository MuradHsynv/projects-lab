package webhooks;

import java.net.URI;
import java.time.Instant;

/** A webhook that could not be delivered, and why. */
public record Undelivered(URI receiver, Webhook webhook, String reason, int attempts, Instant failedAt) {
}
