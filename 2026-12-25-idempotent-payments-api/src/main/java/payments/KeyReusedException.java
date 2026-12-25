package payments;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** The client sent a different payment with a key it had already used, which is a mistake on its side. */
public class KeyReusedException extends ResponseStatusException {

    public KeyReusedException(String key) {
        super(HttpStatus.valueOf(422), "Idempotency-Key " + key + " was already used for a different payment");
    }
}
