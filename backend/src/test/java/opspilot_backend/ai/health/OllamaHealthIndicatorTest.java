package opspilot_backend.ai.health;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.boot.health.contributor.Status;

class OllamaHealthIndicatorTest {
    @Test
    void reportsUpForSuccessfulLightweightRootCheckWithoutDetails() throws IOException {
        HttpServer server = server(200, 0);
        try {
            var health = new OllamaHealthIndicator(baseUrl(server)).health();
            assertEquals(Status.UP, health.getStatus());
            assertTrue(health.getDetails().isEmpty());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void reportsDownForUnavailableServerWithoutLeakingEndpointOrError() throws IOException {
        HttpServer server = server(503, 0);
        try {
            var health = new OllamaHealthIndicator(baseUrl(server)).health();
            assertEquals(Status.DOWN, health.getStatus());
            assertTrue(health.getDetails().isEmpty());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void responseTimeoutProducesDownStatusWithinBoundedTime() throws IOException {
        HttpServer server = server(200, 1800);
        try {
            long startedAt = System.nanoTime();
            var health = new OllamaHealthIndicator(baseUrl(server)).health();
            long elapsedMillis = (System.nanoTime() - startedAt) / 1_000_000;

            assertEquals(Status.DOWN, health.getStatus());
            assertTrue(elapsedMillis < 2500, "health probe should respect its response timeout");
            assertTrue(health.getDetails().isEmpty());
        } finally {
            server.stop(0);
        }
    }

    private static HttpServer server(int status, long responseDelayMillis) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "ollama-health-test-server");
            thread.setDaemon(true);
            return thread;
        }));
        server.createContext("/", exchange -> {
            if (responseDelayMillis > 0) {
                try {
                    Thread.sleep(responseDelayMillis);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                }
            }
            byte[] body = "Ollama is running".getBytes(java.nio.charset.StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, body.length);
            try (var output = exchange.getResponseBody()) {
                output.write(body);
            }
        });
        server.start();
        return server;
    }

    private static String baseUrl(HttpServer server) {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }
}
