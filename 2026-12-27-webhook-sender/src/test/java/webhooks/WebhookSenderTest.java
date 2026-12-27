package webhooks;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebhookSenderTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
    private static final Webhook WEBHOOK = new Webhook("evt-1", "order.paid", "{\"customer\":\"Zoë\"}");

    private final Signature signature = new Signature("test-secret", Duration.ofMinutes(5));
    private final WebhookSender sender = new WebhookSender(signature, Clock.fixed(NOW, ZoneOffset.UTC));
    private Receiver receiver;

    @BeforeEach
    void startReceiver() throws IOException {
        receiver = new Receiver();
    }

    @AfterEach
    void stopReceiver() {
        receiver.close();
    }

    @Test
    void sendsTheBodyWithItsIdTypeAndAValidSignature() throws InterruptedException {
        assertTrue(sender.send(receiver.uri(), WEBHOOK).delivered());

        assertEquals(1, receiver.requests.size());
        var request = receiver.requests.getFirst();
        assertEquals(WEBHOOK.body(), request.body());
        assertEquals("application/json", request.headers().getFirst("Content-Type"));
        assertEquals("evt-1", request.headers().getFirst("Webhook-Id"));
        assertEquals("order.paid", request.headers().getFirst("Webhook-Type"));
        assertTrue(signature.isValid(request.headers().getFirst("Webhook-Signature"), request.body(), NOW));
    }

    @ParameterizedTest
    @CsvSource({"200, true", "204, true", "302, false", "400, false", "500, false"})
    void onlyA2xxAnswerCountsAsDelivered(int status, boolean delivered) throws InterruptedException {
        receiver.status = status;

        assertEquals(new Delivery(delivered, "HTTP " + status), sender.send(receiver.uri(), WEBHOOK));
    }

    @Test
    void reportsAReceiverThatCannotBeReached() throws InterruptedException {
        var uri = receiver.uri();
        receiver.close();

        Delivery delivery = sender.send(uri, WEBHOOK);

        assertFalse(delivery.delivered());
        assertEquals("ConnectException", delivery.result());
    }
}
