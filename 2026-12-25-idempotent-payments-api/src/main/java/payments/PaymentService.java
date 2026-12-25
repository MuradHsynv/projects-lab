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

    private final Map<UUID, Payment> payments = new ConcurrentHashMap<>();

    public Payment create(PaymentRequest request) {
        Payment payment = new Payment(UUID.randomUUID(), request.amount(), request.currency(), Instant.now());
        payments.put(payment.id(), payment);
        return payment;
    }

    public Optional<Payment> find(UUID id) {
        return Optional.ofNullable(payments.get(id));
    }
}
