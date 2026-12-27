package webhooks;

/** The result of one attempt: an HTTP status, or the kind of error if there was no answer. */
public record Delivery(Outcome outcome, String result) {

    public enum Outcome {
        DELIVERED,
        /** A temporary problem, so another attempt may work. */
        FAILED,
        /** The receiver doesn't want this webhook, and sending it again won't change that. */
        REJECTED
    }

    public boolean delivered() {
        return outcome == Outcome.DELIVERED;
    }

    static Delivery ofStatus(int status) {
        Outcome outcome = switch (status) {
            case 408, 425, 429 -> Outcome.FAILED; // timed out, too early, too many requests
            default -> switch (status / 100) {
                case 2 -> Outcome.DELIVERED;
                case 5 -> Outcome.FAILED;
                default -> Outcome.REJECTED;
            };
        };
        return new Delivery(outcome, "HTTP " + status);
    }
}
