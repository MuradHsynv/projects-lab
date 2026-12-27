package webhooks;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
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
    @CsvSource({
            "200, DELIVERED", "204, DELIVERED",
            "302, REJECTED", "400, REJECTED", "401, REJECTED", "404, REJECTED", "410, REJECTED",
            "408, FAILED", "425, FAILED", "429, FAILED", "500, FAILED", "503, FAILED"
    })
    void onlyTemporaryProblemsAreWorthARetry(int status, Delivery.Outcome outcome) throws InterruptedException {
        receiver.answer(status);

        assertEquals(new Delivery(outcome, "HTTP " + status), sender.send(receiver.uri(), WEBHOOK));
    }

    @Test
    void reportsAReceiverThatCannotBeReached() throws InterruptedException {
        var uri = receiver.uri();
        receiver.close();

        Delivery delivery = sender.send(uri, WEBHOOK);

        assertEquals(new Delivery(Delivery.Outcome.FAILED, "ConnectException"), delivery);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "never answers, ''",
            "never finishes its answer, 'HTTP/1.1 200 OK\r\nContent-Length: 100\r\n\r\nstart'"
    })
    void givesUpOnAReceiverThat(String behaviour, String answer) throws Exception {
        var impatient = new WebhookSender(signature, Clock.systemUTC(), Duration.ofMillis(300));
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            Thread.ofVirtual().start(() -> {
                try {
                    Socket connection = server.accept(); // stays open, because nothing closes it
                    connection.getInputStream().read();
                    connection.getOutputStream().write(answer.getBytes(StandardCharsets.US_ASCII));
                    Thread.sleep(Duration.ofSeconds(30));
                } catch (IOException | InterruptedException e) {
                    throw new IllegalStateException(e);
                }
            });
            URI uri = URI.create("http://127.0.0.1:" + server.getLocalPort());

            Delivery delivery = assertTimeoutPreemptively(Duration.ofSeconds(3), () -> impatient.send(uri, WEBHOOK));

            assertEquals(new Delivery(Delivery.Outcome.FAILED, "TimeoutException"), delivery);
        }
    }
}
