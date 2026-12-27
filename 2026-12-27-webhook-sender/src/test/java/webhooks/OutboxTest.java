package webhooks;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OutboxTest {

    private static final Webhook WEBHOOK = new Webhook("../evt=1", "order.paid", "{\"name\":\"Zoë\"}\n#second line");

    @TempDir
    Path dir;

    private final TestTime time = new TestTime();
    private Receiver receiver;
    private Outbox outbox;

    @BeforeEach
    void start() throws IOException {
        receiver = new Receiver();
        outbox = newOutbox();
    }

    @AfterEach
    void stop() {
        receiver.close();
    }

    private Outbox newOutbox() throws IOException {
        var signature = new Signature("test-secret", Duration.ofMinutes(5));
        var policy = new RetryPolicy(2, Duration.ofSeconds(1), Duration.ofSeconds(1));
        var sender = new RetryingSender(new WebhookSender(signature, time), policy, time::sleep, () -> 1);
        return new Outbox(sender, new UndeliveredStore(dir.resolve("undelivered")), time);
    }

    @Test
    void keepsNothingWhenAWebhookIsDelivered() throws Exception {
        assertTrue(outbox.send(receiver.uri(), WEBHOOK).delivered());

        assertEquals(List.of(), outbox.undelivered());
    }

    @Test
    void keepsAnUndeliveredWebhookWithTheReason() throws Exception {
        receiver.answer(500, 503);

        assertFalse(outbox.send(receiver.uri(), WEBHOOK).delivered());

        assertEquals(List.of(new Undelivered(receiver.uri(), WEBHOOK, "HTTP 503", 2, time.instant())),
                outbox.undelivered());
    }

    @Test
    void doesNotLoseAWebhookWhenTheAppStopsWhileSending() throws Exception {
        Thread.currentThread().interrupt(); // what an executor does to its threads on shutdown
        assertThrows(InterruptedException.class, () -> outbox.send(receiver.uri(), WEBHOOK));

        assertEquals(List.of(WEBHOOK), newOutbox().undelivered().stream().map(Undelivered::webhook).toList());
    }

    @Test
    void savesTheWebhookBeforeTheReceiverSeesIt() throws Exception {
        var kept = new ArrayList<Undelivered>();
        receiver.onRequest = () -> kept.addAll(outbox.undelivered());

        outbox.send(receiver.uri(), WEBHOOK);

        assertEquals(List.of(WEBHOOK), kept.stream().map(Undelivered::webhook).toList());
        assertEquals(List.of(), outbox.undelivered());
    }

    @Test
    void resendsKeptWebhooksAfterARestart() throws Exception {
        receiver.answer(500, 500);
        outbox.send(receiver.uri(), WEBHOOK);

        Outbox restarted = newOutbox();

        assertEquals(1, restarted.resendUndelivered());
        assertEquals(WEBHOOK.body(), receiver.requests.getLast().body());
        assertEquals(List.of(), restarted.undelivered());
    }

    @Test
    void resendsTheOldestFirstAndKeepsTheOnesThatFailAgain() throws Exception {
        for (String id : List.of("c", "a", "b")) {
            receiver.answer(500, 500);
            outbox.send(receiver.uri(), new Webhook(id, "order.paid", "{}"));
        }
        receiver.requests.clear();
        receiver.answer(200, 500, 500, 200);

        assertEquals(2, outbox.resendUndelivered());

        assertEquals(List.of("c", "a", "a", "b"),
                receiver.requests.stream().map(request -> request.headers().getFirst("Webhook-Id")).toList());
        assertEquals(List.of("a"), outbox.undelivered().stream().map(kept -> kept.webhook().id()).toList());
    }

    @Test
    void ignoresAFileThatWasNotWrittenCompletely() throws Exception {
        receiver.answer(500, 500);
        outbox.send(receiver.uri(), WEBHOOK);
        Files.writeString(dir.resolve("undelivered/half.tmp"), "id=evt");

        assertEquals(1, outbox.undelivered().size());
    }
}
