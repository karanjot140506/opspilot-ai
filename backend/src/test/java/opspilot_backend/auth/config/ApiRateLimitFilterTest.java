package opspilot_backend.auth.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class ApiRateLimitFilterTest {

    @Test
    void limitsLoginRequestsAndReturnsRetryAfter() throws Exception {
        var filter = new ApiRateLimitFilter(
                Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC));

        for (int i = 0; i < 5; i++) {
            var response = invoke(filter, "/api/auth/login", "192.0.2.10");
            assertEquals(200, response.getStatus());
        }

        var limited = invoke(filter, "/api/auth/login", "192.0.2.10");
        assertEquals(429, limited.getStatus());
        assertEquals("60", limited.getHeader("Retry-After"));
        assertTrue(limited.getContentAsString().contains("Too many requests"));
    }

    @Test
    void tracksDifferentClientAddressesIndependently() throws Exception {
        var filter = new ApiRateLimitFilter(
                Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC));

        for (int i = 0; i < 5; i++) {
            invoke(filter, "/api/auth/login", "192.0.2.10");
        }

        assertEquals(200, invoke(filter, "/api/auth/login", "192.0.2.11").getStatus());
    }

    @Test
    void limitsAssigneeRecommendationsAndEmbeddingDiagnostics() throws Exception {
        var filter = new ApiRateLimitFilter(
                Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC));

        for (int i = 0; i < 10; i++) {
            assertEquals(200, invoke(filter, "/api/ai/recommend-assignee", "192.0.2.20").getStatus());
        }
        assertEquals(429, invoke(filter, "/api/ai/recommend-assignee", "192.0.2.20").getStatus());

        for (int i = 0; i < 10; i++) {
            assertEquals(200, invoke(filter, "/api/ai/test-embedding", "192.0.2.21").getStatus());
        }
        assertEquals(429, invoke(filter, "/api/ai/test-embedding", "192.0.2.21").getStatus());
    }

    @Test
    void doesNotLimitUnconfiguredReadRequests() throws Exception {
        var filter = new ApiRateLimitFilter();
        var request = new MockHttpServletRequest("GET", "/api/knowledge/ask");
        var response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertEquals(200, response.getStatus());
    }

    private MockHttpServletResponse invoke(
            ApiRateLimitFilter filter, String path, String remoteAddress) throws Exception {
        var request = new MockHttpServletRequest("POST", path);
        request.setRemoteAddr(remoteAddress);
        var response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }
}
