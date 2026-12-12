package opspilot_backend.auth.config;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import jakarta.servlet.ServletException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class CorrelationIdFilterTest {
    private final CorrelationIdFilter filter = new CorrelationIdFilter();

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    void generatesUuidWhenCallerDidNotSupplyCorrelationId() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockHttpServletRequest request = new MockHttpServletRequest();
        AtomicReference<String> observedId = new AtomicReference<>();

        filter.doFilter(request, response, (req, res) -> {
            observedId.set(MDC.get(CorrelationIdFilter.MDC_KEY));
            assertDoesNotThrow(() -> UUID.fromString(observedId.get()));
        });

        assertEquals(observedId.get(), response.getHeader(CorrelationIdFilter.HEADER_NAME));
        assertDoesNotThrow(() -> UUID.fromString(response.getHeader(CorrelationIdFilter.HEADER_NAME)));
        assertNull(MDC.get(CorrelationIdFilter.MDC_KEY));
    }

    @Test
    void acceptsAndReturnsAValidCallerCorrelationId() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        request.addHeader(CorrelationIdFilter.HEADER_NAME, "edge-req_42.trace");

        filter.doFilter(request, response, (req, res) ->
                assertEquals("edge-req_42.trace", MDC.get(CorrelationIdFilter.MDC_KEY)));

        assertEquals("edge-req_42.trace", response.getHeader(CorrelationIdFilter.HEADER_NAME));
        assertNull(MDC.get(CorrelationIdFilter.MDC_KEY));
    }

    @Test
    void replacesInvalidAndOversizedCallerIdsWithGeneratedUuids() throws Exception {
        for (String supplied : new String[]{"bad id", "line1\r\nInjected: true", "x".repeat(65)}) {
            MockHttpServletRequest request = new MockHttpServletRequest();
            MockHttpServletResponse response = new MockHttpServletResponse();
            request.addHeader(CorrelationIdFilter.HEADER_NAME, supplied);

            filter.doFilter(request, response, (req, res) ->
                    assertDoesNotThrow(() -> UUID.fromString(MDC.get(CorrelationIdFilter.MDC_KEY))));

            assertDoesNotThrow(() -> UUID.fromString(response.getHeader(CorrelationIdFilter.HEADER_NAME)));
            assertNull(MDC.get(CorrelationIdFilter.MDC_KEY));
        }
    }

    @Test
    void propagatesResponseHeaderAndClearsMdcWhenDownstreamFails() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        request.addHeader(CorrelationIdFilter.HEADER_NAME, "safe-id");

        assertThrows(ServletException.class, () -> filter.doFilter(request, response,
                (req, res) -> {
                    assertEquals("safe-id", MDC.get(CorrelationIdFilter.MDC_KEY));
                    throw new ServletException("expected test failure");
                }));

        assertEquals("safe-id", response.getHeader(CorrelationIdFilter.HEADER_NAME));
        assertNull(MDC.get(CorrelationIdFilter.MDC_KEY));
    }
}
