package webhooks;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Clock;
import java.time.Duration;

public class WebhookSender {

    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    // Redirects are not followed, because they could lead a signed webhook to another server
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();
    private final Signature signature;
    private final Clock clock;

    public WebhookSender(Signature signature, Clock clock) {
        this.signature = signature;
        this.clock = clock;
    }

    public Delivery send(URI receiver, Webhook webhook) throws InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(receiver)
                .timeout(TIMEOUT)
                .header("Content-Type", "application/json")
                .header("Webhook-Id", webhook.id())
                .header("Webhook-Type", webhook.type())
                .header("Webhook-Signature", signature.sign(webhook.body(), clock.instant()))
                .POST(BodyPublishers.ofString(webhook.body()))
                .build();
        try {
            int status = http.send(request, BodyHandlers.discarding()).statusCode();
            return new Delivery(status / 100 == 2, "HTTP " + status);
        } catch (IOException e) {
            return new Delivery(false, e.getClass().getSimpleName());
        }
    }
}
