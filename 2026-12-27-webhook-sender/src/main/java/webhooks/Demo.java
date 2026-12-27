package webhooks;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.PrintStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Clock;
import java.time.Duration;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedDeque;

/** Sends three webhooks to a local receiver that has problems, and shows what happens to each. */
public class Demo {

    public static void main(String[] args) throws IOException, InterruptedException {
        run(System.out);
    }

    static void run(PrintStream out) throws IOException, InterruptedException {
        Signature signature = new Signature(UUID.randomUUID().toString(), Duration.ofMinutes(5));
        Clock clock = Clock.systemUTC();
        // The receiver's answers, in order. After these it answers 200.
        Deque<Integer> answers = new ConcurrentLinkedDeque<>(List.of(503, 200, 400, 500, 500, 500));

        HttpServer receiver = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        receiver.createContext("/", exchange -> {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String header = exchange.getRequestHeaders().getFirst("Webhook-Signature");
            int status = answers.isEmpty() ? 200 : answers.poll();
            out.printf("  receiver: %s, signature %s, answers %d%n", exchange.getRequestHeaders().getFirst("Webhook-Id"),
                    signature.isValid(header, body, clock.instant()) ? "valid" : "invalid", status);
            exchange.sendResponseHeaders(status, -1);
            exchange.close();
        });
        receiver.start();

        try {
            URI uri = URI.create("http://127.0.0.1:" + receiver.getAddress().getPort());
            RetryPolicy policy = new RetryPolicy(3, Duration.ofMillis(100), Duration.ofSeconds(1));
            RetryingSender sender = new RetryingSender(new WebhookSender(signature, clock), policy);
            Outbox outbox = new Outbox(sender, new UndeliveredStore(Files.createTempDirectory("webhooks")), clock);

            for (int order = 1; order <= 3; order++) {
                Webhook webhook = new Webhook("order-" + order, "order.paid", "{\"order\": " + order + "}");
                out.printf("Sending %s%n", webhook.id());
                var report = outbox.send(uri, webhook);
                out.printf("  %s after %d attempt(s)%n", report.delivered() ? "delivered" : "not delivered", report.attempts());
            }

            out.printf("Kept for later: %s%n",
                    String.join(", ", outbox.undelivered().stream().map(kept -> kept.webhook().id()).toList()));
            out.println("The receiver is fixed, so sending them again");
            out.printf("Delivered: %d, still kept: %d%n", outbox.resendUndelivered(), outbox.undelivered().size());
        } finally {
            receiver.stop(0);
        }
    }
}
