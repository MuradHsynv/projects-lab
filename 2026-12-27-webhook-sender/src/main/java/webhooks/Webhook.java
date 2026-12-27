package webhooks;

import java.util.regex.Pattern;

/**
 * A message for another system. The id stays the same on every attempt, so receivers can ignore repeats.
 * The id and type are sent as headers, so they must be visible ASCII characters without spaces.
 */
public record Webhook(String id, String type, String body) {

    private static final Pattern HEADER_VALUE = Pattern.compile("[\\x21-\\x7E]{1,255}");

    public Webhook {
        check("id", id);
        check("type", type);
        if (body == null) {
            throw new IllegalArgumentException("A webhook needs a body");
        }
    }

    private static void check(String name, String value) {
        if (value == null || !HEADER_VALUE.matcher(value).matches()) {
            throw new IllegalArgumentException(
                    "The webhook " + name + " must have 1 to 255 visible ASCII characters without spaces");
        }
    }
}
