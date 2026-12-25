package payments;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/** Keeps payments and idempotency keys in memory, so they are lost on restart. */
@Service
public class PaymentService {

    /** The outcome of a request, which is a replay when the key was already used for the same payment. */
    public record Result(Payment payment, boolean replayed) {
    }

    private record Processed(PaymentRequest request, Payment payment) {
    }

    private final Map<UUID, Payment> payments = new ConcurrentHashMap<>();
    private final Map<String, Processed> processed = new ConcurrentHashMap<>();
    private final Clock clock;
    private final Duration keyLifetime;

    public PaymentService(Clock clock, @Value("${payments.key-lifetime}") Duration keyLifetime) {
        this.clock = clock;
        this.keyLifetime = keyLifetime;
    }

    /** @throws KeyReusedException if the key was already used for a different payment */
    public Result create(String key, PaymentRequest request) {
        AtomicBoolean created = new AtomicBoolean();
        // Atomic per key: a second request with the same key waits here until the first payment is stored
        Processed first = processed.compute(key, (sameKey, earlier) -> {
            if (earlier != null && !isExpired(earlier)) {
                return earlier;
            }
            created.set(true);
            return new Processed(request, store(request));
        });

        if (!first.request().isSameAs(request)) {
            throw new KeyReusedException(key);
        }
        return new Result(first.payment(), !created.get());
    }

    /** @return how many keys were removed */
    @Scheduled(fixedDelayString = "${payments.key-cleanup-interval}")
    public int forgetExpiredKeys() {
        int before = processed.size();
        processed.values().removeIf(this::isExpired);
        return before - processed.size();
    }

    private boolean isExpired(Processed earlier) {
        return !clock.instant().isBefore(earlier.payment().createdAt().plus(keyLifetime));
    }

    private Payment store(PaymentRequest request) {
        Payment payment = new Payment(UUID.randomUUID(), request.amount(), request.currency(), clock.instant());
        payments.put(payment.id(), payment);
        return payment;
    }

    public Optional<Payment> find(UUID id) {
        return Optional.ofNullable(payments.get(id));
    }
}
