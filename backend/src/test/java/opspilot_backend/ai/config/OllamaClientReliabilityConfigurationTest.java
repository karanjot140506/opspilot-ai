package opspilot_backend.ai.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.core.retry.RetryException;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

class OllamaClientReliabilityConfigurationTest {
    private final OllamaClientReliabilityConfiguration configuration =
            new OllamaClientReliabilityConfiguration();

    @Test
    void configuredResponseTimeoutBoundsSynchronousHttpResponse() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "ollama-timeout-test-server");
            thread.setDaemon(true);
            return thread;
        }));
        server.createContext("/", exchange -> {
            try {
                Thread.sleep(500);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }
            try {
                exchange.sendResponseHeaders(200, -1);
            } finally {
                exchange.close();
            }
        });
        server.start();
        try {
            RestClient.Builder builder = RestClient.builder();
            configuration.ollamaRequestTimeouts(Duration.ofSeconds(1), Duration.ofMillis(100))
                    .customize(builder);
            RestClient client = builder.build();
            assertThrows(ResourceAccessException.class,
                    () -> client.get().uri("http://127.0.0.1:" + server.getAddress().getPort() + "/")
                            .retrieve().toBodilessEntity());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void ollamaChatRetryTemplateMakesExactlyOneAttemptOnTransientFailure() {
        RetryTemplate retryTemplate = configuration.ollamaNoRetryTemplate();
        AtomicInteger attempts = new AtomicInteger();
        assertThrows(RetryException.class, () -> retryTemplate.execute(() -> {
            attempts.incrementAndGet();
            throw new ResourceAccessException("timeout");
        }));
        assertEquals(1, attempts.get());
    }
}
