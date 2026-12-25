package payments;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/payments")
public class PaymentController {

    private static final int MAX_KEY_LENGTH = 255;

    private final PaymentService service;

    public PaymentController(PaymentService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<Payment> create(
            @RequestHeader("Idempotency-Key") String key, @Valid @RequestBody PaymentRequest request) {
        if (key.isBlank() || key.length() > MAX_KEY_LENGTH) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Idempotency-Key must have between 1 and " + MAX_KEY_LENGTH + " characters");
        }

        PaymentService.Result result = service.create(key, request);
        Payment payment = result.payment();
        var response = ResponseEntity.created(URI.create("/payments/" + payment.id()));
        if (result.replayed()) {
            response.header("Idempotency-Replayed", "true");
        }
        return response.body(payment);
    }

    @GetMapping("/{id}")
    public Payment get(@PathVariable UUID id) {
        return service.find(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No payment with id " + id));
    }
}
