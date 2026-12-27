package webhooks;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The id and type are sent as HTTP headers, so text that can't be a header must be refused before it is saved. */
class WebhookTest {

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "evt 1", "evt-1\nX-Admin: true", "evt-1\r", "Zoë"})
    void refusesAnIdOrTypeThatCannotBeAHeader(String text) {
        assertThrows(IllegalArgumentException.class, () -> new Webhook(text, "order.paid", "{}"));
        assertThrows(IllegalArgumentException.class, () -> new Webhook("evt-1", text, "{}"));
    }

    @Test
    void refusesAnIdThatIsTooLong() {
        assertDoesNotThrow(() -> new Webhook("x".repeat(255), "order.paid", "{}"));
        assertThrows(IllegalArgumentException.class, () -> new Webhook("x".repeat(256), "order.paid", "{}"));
    }

    @Test
    void refusesAMissingBody() {
        assertThrows(IllegalArgumentException.class, () -> new Webhook("evt-1", "order.paid", null));
    }
}
