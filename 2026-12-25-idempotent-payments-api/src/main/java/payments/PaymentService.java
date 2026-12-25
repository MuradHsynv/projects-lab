package payments;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Keeps payments in memory, so they are lost on restart. */
@Service
public class PaymentService {

    /** The outcome of a request, which is a replay when the key was already used for the same payment. */
    public record Result(Payment payment, boolean replayed) {
    }

    private record Processed(PaymentRequest request, Payment payment) {
    }

    private final Map<UUID, Payment> payments = new ConcurrentHashMap<>();
    private final Map<String, Processed> processed = new ConcurrentHashMap<>();

    /** @throws KeyReusedException if the key was already used for a different payment */
    public Result create(String key, PaymentRequest request) {
        Processed earlier = processed.get(key);
        if (earlier == null) {
            Payment payment = store(request);
            processed.put(key, new Processed(request, payment));
            return new Result(payment, false);
        }
        if (!earlier.request().isSameAs(request)) {
            throw new KeyReusedException(key);
        }
        return new Result(earlier.payment(), true);
    }

    private Payment store(PaymentRequest request) {
        Payment payment = new Payment(UUID.randomUUID(), request.amount(), request.currency(), Instant.now());
        payments.put(payment.id(), payment);
        return payment;
    }

    public Optional<Payment> find(UUID id) {
        return Optional.ofNullable(payments.get(id));
    }
}
