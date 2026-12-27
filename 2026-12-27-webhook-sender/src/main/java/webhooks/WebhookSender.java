package webhooks;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME;

public class WebhookSender {

    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(10);

    // Redirects are not followed, because they could lead a signed webhook to another server
    private final HttpClient http = HttpClient.newHttpClient();
    private final Signature signature;
    private final Clock clock;
    private final Duration timeout;

    public WebhookSender(Signature signature, Clock clock) {
        this(signature, clock, DEFAULT_TIMEOUT);
    }

    /** @param timeout the longest an attempt may take, from connecting to the end of the answer */
    public WebhookSender(Signature signature, Clock clock, Duration timeout) {
        this.signature = signature;
        this.clock = clock;
        this.timeout = timeout;
    }

    /** Makes one attempt. */
    public Delivery send(URI receiver, Webhook webhook) throws InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(receiver)
                .header("Content-Type", "application/json")
                .header("Webhook-Id", webhook.id())
                .header("Webhook-Type", webhook.type())
                .header("Webhook-Signature", signature.sign(webhook.body(), clock.instant()))
                .POST(BodyPublishers.ofString(webhook.body()))
                .build();
        // HttpRequest.timeout() stops at the headers, so a receiver could keep the sender waiting for the body forever
        Future<HttpResponse<Void>> response = http.sendAsync(request, BodyHandlers.discarding());
        try {
            HttpResponse<Void> answer = response.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
            return Delivery.ofStatus(answer.statusCode(), retryAfter(answer));
        } catch (ExecutionException e) {
            return new Delivery(Delivery.Outcome.FAILED, e.getCause().getClass().getSimpleName());
        } catch (TimeoutException e) {
            return new Delivery(Delivery.Outcome.FAILED, "TimeoutException");
        } finally {
            response.cancel(true); // closes the connection if the attempt was given up
        }
    }

    /** Reads Retry-After, which is a number of seconds or a date. Anything else counts as not asking to wait. */
    private Duration retryAfter(HttpResponse<?> answer) {
        String value = answer.headers().firstValue("Retry-After").orElse("");
        try {
            Duration wait = value.matches("\\d{1,9}")
                    ? Duration.ofSeconds(Long.parseLong(value))
                    : Duration.between(clock.instant(), Instant.from(RFC_1123_DATE_TIME.parse(value)));
            return wait.isNegative() ? Duration.ZERO : wait;
        } catch (DateTimeException e) {
            return Duration.ZERO;
        }
    }
}
