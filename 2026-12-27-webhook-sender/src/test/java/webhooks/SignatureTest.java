package webhooks;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SignatureTest {

    private static final Instant SENT = Instant.ofEpochSecond(1767225600);
    private static final String BODY = "{\"order\":1001}";
    // Calculated separately with: printf '1767225600.{"order":1001}' | openssl dgst -sha256 -hmac test-secret
    private static final String HEADER = "t=1767225600,v1=dfd989228955e279453edcf8a9444124672b7ce6da4e2047b96e78f33036e712";

    private final Signature signature = new Signature("test-secret", Duration.ofMinutes(5));

    @Test
    void matchesASignatureMadeWithOpenssl() {
        assertEquals(HEADER, signature.sign(BODY, SENT));
    }

    @Test
    void acceptsAGenuineWebhook() {
        assertTrue(signature.isValid(HEADER, BODY, SENT.plusSeconds(10)));
    }

    @Test
    void rejectsAChangedBody() {
        assertFalse(signature.isValid(HEADER, "{\"order\":1002}", SENT));
    }

    @Test
    void rejectsAChangedTime() {
        assertFalse(signature.isValid(HEADER.replace("t=1767225600", "t=1767225601"), BODY, SENT));
    }

    @Test
    void rejectsAnotherSecret() {
        assertFalse(new Signature("other-secret", Duration.ofMinutes(5)).isValid(HEADER, BODY, SENT));
    }

    @Test
    void rejectsAWebhookThatIsTooOldOrFromTheFuture() {
        assertTrue(signature.isValid(HEADER, BODY, SENT.plusSeconds(300)));
        assertFalse(signature.isValid(HEADER, BODY, SENT.plusSeconds(301)));
        assertFalse(signature.isValid(HEADER, BODY, SENT.minusSeconds(301)));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"nonsense", "t=1767225600", "v1=abc", "t=soon,v1=abc", "t=1767225600,v1=xyz",
            "t=99999999999999999999,v1=abc", "t=9223372036854775807,v1=abc"})
    void rejectsAMalformedHeader(String header) {
        assertFalse(signature.isValid(header, BODY, SENT));
    }
}
