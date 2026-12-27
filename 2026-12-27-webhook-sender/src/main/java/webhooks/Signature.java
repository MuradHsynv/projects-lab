package webhooks;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Proves who sent a webhook and when, with a header such as "t=1767225600,v1=5f2c...".
 * The time is part of the signed text, so an old webhook can't be sent again later with a new time.
 */
public class Signature {

    private static final Pattern HEADER = Pattern.compile("t=(\\d{1,18}),v1=([0-9a-f]{64})");

    private final SecretKeySpec key;
    private final Duration tolerance;

    public Signature(String secret, Duration tolerance) {
        this.key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        this.tolerance = tolerance;
    }

    public String sign(String body, Instant time) {
        long seconds = time.getEpochSecond();
        return "t=" + seconds + ",v1=" + HexFormat.of().formatHex(hash(seconds, body));
    }

    /** Whether the header belongs to this body and was made at most the tolerated time before or after now. */
    public boolean isValid(String header, String body, Instant now) {
        Matcher matcher = HEADER.matcher(header == null ? "" : header);
        if (!matcher.matches()) {
            return false;
        }
        long seconds = Long.parseLong(matcher.group(1));
        // Compares in constant time, so response times don't reveal how much of a guess is right
        boolean genuine = MessageDigest.isEqual(hash(seconds, body), HexFormat.of().parseHex(matcher.group(2)));
        return genuine && Math.abs(now.getEpochSecond() - seconds) <= tolerance.toSeconds();
    }

    private byte[] hash(long seconds, String body) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(key);
            return mac.doFinal((seconds + "." + body).getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Every Java platform must support HmacSHA256", e);
        }
    }
}
