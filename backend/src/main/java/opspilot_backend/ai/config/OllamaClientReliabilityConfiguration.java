package opspilot_backend.ai.config;

import java.net.http.HttpClient;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.restclient.RestClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.http.client.JdkClientHttpRequestFactory;

/** Bounded, single-attempt HTTP access for Spring AI's synchronous Ollama calls. */
@Configuration
public class OllamaClientReliabilityConfiguration {

    @Bean
    RestClientCustomizer ollamaRequestTimeouts(
            @Value("${opspilot.ai.ollama.connect-timeout:2s}") Duration connectTimeout,
            @Value("${opspilot.ai.ollama.response-timeout:120s}") Duration responseTimeout) {
        if (connectTimeout.isZero() || connectTimeout.isNegative()
                || responseTimeout.isZero() || responseTimeout.isNegative()) {
            throw new IllegalArgumentException("Ollama timeouts must be positive durations");
        }

        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(connectTimeout)
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(responseTimeout);
        return builder -> builder.requestFactory(requestFactory);
    }

    /** Spring AI 2.0.2 otherwise supplies a retrying chat template by default. */
    @Bean
    RetryTemplate ollamaNoRetryTemplate() {
        return new RetryTemplate(RetryPolicy.withMaxRetries(0));
    }
}
