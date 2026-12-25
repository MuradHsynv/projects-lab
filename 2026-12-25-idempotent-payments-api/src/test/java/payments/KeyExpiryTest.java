package payments;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KeyExpiryTest {

    private static final PaymentRequest TEN_EUROS = new PaymentRequest(BigDecimal.TEN, "EUR");

    private final TestClock clock = new TestClock();
    private final PaymentService service = new PaymentService(clock, Duration.ofHours(24));

    @Test
    void aKeyIsRememberedUntilItExpires() {
        var first = service.create("key", TEN_EUROS);

        clock.advance(Duration.ofHours(24).minusSeconds(1));
        var second = service.create("key", TEN_EUROS);

        assertTrue(second.replayed());
        assertEquals(first.payment(), second.payment());
    }

    @Test
    void anExpiredKeyCanBeUsedForANewPayment() {
        var first = service.create("key", TEN_EUROS);

        clock.advance(Duration.ofHours(24));
        var second = service.create("key", new PaymentRequest(BigDecimal.ONE, "USD"));

        assertFalse(second.replayed());
        assertNotEquals(first.payment().id(), second.payment().id());
    }

    @Test
    void aReplayDoesNotExtendTheLifeOfAKey() {
        service.create("key", TEN_EUROS);
        clock.advance(Duration.ofHours(23));
        service.create("key", TEN_EUROS);
        clock.advance(Duration.ofHours(1));

        assertFalse(service.create("key", TEN_EUROS).replayed());
    }

    @Test
    void cleaningUpRemovesOnlyExpiredKeysAndKeepsThePayments() {
        var old = service.create("old", TEN_EUROS);
        clock.advance(Duration.ofHours(23));
        service.create("recent", TEN_EUROS);
        clock.advance(Duration.ofHours(1));

        assertEquals(1, service.forgetExpiredKeys());
        assertTrue(service.create("recent", TEN_EUROS).replayed());
        assertTrue(service.find(old.payment().id()).isPresent());
    }

    private static class TestClock extends Clock {

        private Instant now = Instant.parse("2026-01-01T00:00:00Z");

        void advance(Duration duration) {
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
