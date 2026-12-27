package webhooks;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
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

    private static List<Duration> seconds(int... values) {
        List<Duration> durations = new ArrayList<>();
        for (int value : values) {
            durations.add(Duration.ofSeconds(value));
        }
        return durations;
    }

    /** A clock that moves only when the sender waits, so the tests don't have to. */
    private static class TestTime extends Clock {

        static final Instant START = Instant.parse("2026-01-01T00:00:00Z");
        final List<Duration> waits = new ArrayList<>();
        private Instant now = START;

        void sleep(Duration duration) {
            waits.add(duration);
            now = now.plus(duration);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }
}
