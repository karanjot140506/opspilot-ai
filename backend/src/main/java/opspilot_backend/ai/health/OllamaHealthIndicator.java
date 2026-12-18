package opspilot_backend.ai.health;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component("ollama")
@ConditionalOnProperty(name = "opspilot.ai.ollama.health.enabled", havingValue = "true", matchIfMissing = true)
public class OllamaHealthIndicator implements HealthIndicator {
    private static final Duration CONNECT_TIMEOUT = Duration.ofMillis(500);
    private static final Duration RESPONSE_TIMEOUT = Duration.ofSeconds(1);

    private final RestClient restClient;
    private final URI ollamaRootUri;

    public OllamaHealthIndicator(
            @Value("${spring.ai.ollama.base-url}") String baseUrl) {

        this.ollamaRootUri = URI.create(baseUrl.endsWith("/") ? baseUrl : baseUrl + "/");
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(CONNECT_TIMEOUT)
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(RESPONSE_TIMEOUT);
        this.restClient = RestClient.builder().requestFactory(requestFactory).build();
    }

    @Override
    public Health health() {
        try {
            restClient.get().uri(ollamaRootUri).retrieve().toBodilessEntity();
            return Health.up().build();
        } catch (RestClientException | IllegalArgumentException exception) {
            // Do not expose endpoint, model, or transport error details via Actuator.
            return Health.down().build();
        }
    }
}
