package payments;

import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.IntFunction;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class ConcurrencyTest {

    private static final int CLIENTS = 20;

    @Value("${local.server.port}")
    int port;

    private final HttpClient http = HttpClient.newHttpClient();
    private final String key = UUID.randomUUID().toString();

    @RepeatedTest(20)
    void identicalRequestsAtTheSameMomentCreateOnePayment() throws Exception {
        List<HttpResponse<String>> responses = payAtOnce(client -> payment(10));

        assertEquals(1, responses.stream().map(HttpResponse::body).distinct().count(), "different payments");
        assertEquals(1, countCreated(responses), "payments created");
    }

    @RepeatedTest(20)
    void onlyOneOfSeveralDifferentPaymentsWithTheSameKeyIsAccepted() throws Exception {
        List<HttpResponse<String>> responses = payAtOnce(client -> payment(client + 1));

        var byStatus = responses.stream()
                .collect(Collectors.groupingBy(HttpResponse::statusCode, Collectors.counting()));
        assertEquals(Map.of(201, 1L, 422, CLIENTS - 1L), byStatus);
    }

    private static String payment(int amount) {
        return "{\"amount\": %d, \"currency\": \"EUR\"}".formatted(amount);
    }

    private static long countCreated(List<HttpResponse<String>> responses) {
        return responses.stream()
                .filter(response -> response.statusCode() == 201)
                .filter(response -> response.headers().firstValue("Idempotency-Replayed").isEmpty())
                .count();
    }

    /** Sends one request per client with the same key, all released at the same moment. */
    private List<HttpResponse<String>> payAtOnce(IntFunction<String> body) throws Exception {
        CyclicBarrier start = new CyclicBarrier(CLIENTS);
        List<Future<HttpResponse<String>>> pending = new ArrayList<>();
        try (var clients = Executors.newFixedThreadPool(CLIENTS)) {
            for (int i = 0; i < CLIENTS; i++) {
                HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/payments"))
                        .header("Content-Type", "application/json")
                        .header("Idempotency-Key", key)
                        .POST(BodyPublishers.ofString(body.apply(i)))
                        .build();
                pending.add(clients.submit(() -> {
                    start.await();
                    return http.send(request, BodyHandlers.ofString());
                }));
            }
        }

        List<HttpResponse<String>> responses = new ArrayList<>();
        for (Future<HttpResponse<String>> response : pending) {
            responses.add(response.get());
        }
        return responses;
    }
}
