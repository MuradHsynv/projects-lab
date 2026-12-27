package webhooks;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;

/** A real HTTP server that records the webhooks it gets and answers with the statuses a test chooses. */
class Receiver implements AutoCloseable {

    record Request(Headers headers, String body) {
    }

    final List<Request> requests = new CopyOnWriteArrayList<>();
    interface Action {
        void run() throws IOException;
    }

    /** Runs when a request arrives, before it is answered. */
    volatile Action onRequest = () -> { };
    /** Sent with every answer, unless it is null. */
    volatile String retryAfter;
    private final Queue<Integer> statuses = new ConcurrentLinkedQueue<>();
    private final HttpServer server;

    Receiver() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            requests.add(new Request(exchange.getRequestHeaders(), body));
            onRequest.run();
            Integer status = statuses.poll();
            if (retryAfter != null) {
                exchange.getResponseHeaders().add("Retry-After", retryAfter);
            }
            exchange.sendResponseHeaders(status == null ? 200 : status, -1);
            exchange.close();
        });
        server.start();
    }

    /** Answers the next requests with these statuses, and with 200 after that. */
    void answer(Integer... next) {
        statuses.addAll(List.of(next));
    }

    URI uri() {
        return URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/webhooks");
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
