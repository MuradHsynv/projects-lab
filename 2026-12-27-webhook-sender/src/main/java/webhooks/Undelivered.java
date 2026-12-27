package webhooks;

import java.net.URI;
import java.time.Instant;

/** A webhook that has not been delivered, why, and since when that is known. */
public record Undelivered(URI receiver, Webhook webhook, String reason, int attempts, Instant updatedAt) {
}
