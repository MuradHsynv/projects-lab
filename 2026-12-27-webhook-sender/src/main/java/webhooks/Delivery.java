package webhooks;

/** What happened to a webhook. The result is an HTTP status, or the kind of error if there was no answer. */
public record Delivery(boolean delivered, String result) {
}
