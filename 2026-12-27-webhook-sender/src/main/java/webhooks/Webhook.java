package webhooks;

/** A message for another system. The id stays the same on every attempt, so receivers can ignore repeats. */
public record Webhook(String id, String type, String body) {
}
