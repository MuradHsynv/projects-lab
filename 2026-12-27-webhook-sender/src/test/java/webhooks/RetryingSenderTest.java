package webhooks;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RetryingSenderTest {

    private static final Webhook WEBHOOK = new Webhook("evt-1", "order.paid", "{}");
    private static final RetryPolicy POLICY = new RetryPolicy(5, Duration.ofSeconds(1), Duration.ofSeconds(5));

    private final Signature signature = new Signature("test-secret", Duration.ZERO);
    private final TestTime time = new TestTime();
    private Receiver receiver;

    @BeforeEach
    void startReceiver() throws IOException {
        receiver = new Receiver();
    }

    @AfterEach
    void stopReceiver() {
        receiver.close();
    }

    /** @param random between 0 and 1: how much of the random part of each wait to use */
    private RetryingSender sender(double random) {
        return new RetryingSender(new WebhookSender(signature, time), POLICY, time::sleep, () -> random);
    }

    @Test
    void doesNotWaitWhenTheFirstAttemptWorks() throws InterruptedException {
        var report = sender(1).deliver(receiver.uri(), WEBHOOK);

        assertTrue(report.delivered());
        assertEquals(1, report.attempts());
        assertEquals(List.of(), time.waits);
    }

    @Test
    void triesAgainUntilTheReceiverRecovers() throws InterruptedException {
        receiver.answer(500, 503);

        var report = sender(1).deliver(receiver.uri(), WEBHOOK);

        assertTrue(report.delivered());
        assertEquals(3, report.attempts());
        assertEquals(3, receiver.requests.size());
    }

    @Test
    void doublesTheWaitUpToTheLimitAndThenGivesUp() throws InterruptedException {
        receiver.answer(500, 500, 500, 500, 502, 500);

        var report = sender(1).deliver(receiver.uri(), WEBHOOK);

        assertFalse(report.delivered());
        assertEquals(5, report.attempts());
        assertEquals("HTTP 502", report.last().result());
        assertEquals(seconds(1, 2, 4, 5), time.waits);
    }

    @Test
    void spreadsWaitsRandomlyOverTheirSecondHalf() throws InterruptedException {
        receiver.answer(500, 500);

        sender(0).deliver(receiver.uri(), WEBHOOK);

        assertEquals(List.of(Duration.ofMillis(500), Duration.ofSeconds(1)), time.waits);
    }

    @Test
    void doesNotRetryAWebhookTheReceiverRejects() throws InterruptedException {
        receiver.answer(400);

        var report = sender(1).deliver(receiver.uri(), WEBHOOK);

        assertFalse(report.delivered());
        assertEquals(1, report.attempts());
        assertEquals(1, receiver.requests.size());
    }

    @Test
    void everyAttemptHasTheSameIdAndAFreshSignature() throws InterruptedException {
        receiver.answer(500, 500);

        sender(1).deliver(receiver.uri(), WEBHOOK);

        // Sent at 0, 1 and 3 seconds. The signature allows no difference in time, so an old one would fail.
        List<Integer> sentAt = List.of(0, 1, 3);
        for (int i = 0; i < 3; i++) {
            var request = receiver.requests.get(i);
            assertEquals("evt-1", request.headers().getFirst("Webhook-Id"));
            assertTrue(signature.isValid(request.headers().getFirst("Webhook-Signature"), "{}",
                    TestTime.START.plusSeconds(sentAt.get(i))), "attempt " + (i + 1));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"3", "Thu, 01 Jan 2026 00:00:03 GMT"})
    void waitsAsLongAsTheReceiverAsks(String retryAfter) throws InterruptedException {
        receiver.retryAfter = retryAfter;
        receiver.answer(429);

        assertTrue(sender(1).deliver(receiver.uri(), WEBHOOK).delivered());
        assertEquals(seconds(3), time.waits);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-5", "soon", "Wed, 31 Dec 2025 00:00:00 GMT", "99999999999999999999"})
    void usesItsOwnWaitWhenTheReceiverAsksForNothingUseful(String retryAfter) throws InterruptedException {
        receiver.retryAfter = retryAfter;
        receiver.answer(503);

        assertTrue(sender(1).deliver(receiver.uri(), WEBHOOK).delivered());
        assertEquals(seconds(1), time.waits);
    }

    @Test
    void givesUpWhenTheReceiverAsksForMoreThanTheMaximumWait() throws InterruptedException {
        receiver.retryAfter = "3600";
        receiver.answer(503);

        var report = sender(1).deliver(receiver.uri(), WEBHOOK);

        assertFalse(report.delivered());
        assertEquals(1, report.attempts());
        assertEquals(List.of(), time.waits);
    }

    private static List<Duration> seconds(int... values) {
        List<Duration> durations = new ArrayList<>();
        for (int value : values) {
            durations.add(Duration.ofSeconds(value));
        }
        return durations;
    }
}
