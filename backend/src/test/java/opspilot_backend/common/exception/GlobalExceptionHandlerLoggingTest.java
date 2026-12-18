package opspilot_backend.common.exception;

import static org.junit.jupiter.api.Assertions.*;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.ThrowableProxyUtil;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.http.HttpStatus;

class GlobalExceptionHandlerLoggingTest {
    @Test
    void mapsDependencyTimeoutsToGeneric502WithoutExposingExceptionDetails() {
        String sensitive = "internal-ollama-url-and-prompt";
        var response = new GlobalExceptionHandler().handleAiDependencyFailure(
                new ResourceAccessException(sensitive), new MockHttpServletRequest("POST", "/api/knowledge/ask"));
        assertEquals(502, response.getStatusCode().value());
        assertEquals("The AI provider rejected or could not complete the request. Please try again later.",
                response.getBody().message());
        assertFalse(response.getBody().message().contains(sensitive));
    }

    @Test
    void mapsUpstreamServerErrorsButKeepsClientAndProgrammingErrorsAsServerErrors() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        var request = new MockHttpServletRequest("POST", "/api/ai/diagnose");
        assertEquals(502, handler.handleAiDependencyFailure(
                HttpServerErrorException.create(HttpStatus.BAD_GATEWAY, "upstream", null, null, null), request)
                .getStatusCode().value());
        assertEquals(500, handler.handleAiDependencyFailure(
                new IllegalStateException("bug"), request).getStatusCode().value());
    }

    @Test
    void preservesValidationStatusAndMessage() {
        var response = new GlobalExceptionHandler().handleIllegalArgument(
                new IllegalArgumentException("Search question cannot be empty"),
                new MockHttpServletRequest("POST", "/api/knowledge/search"));
        assertEquals(400, response.getStatusCode().value());
        assertEquals("Search question cannot be empty", response.getBody().message());
    }

    @Test
    void logsMessageFreeStackTraceAndKeepsUnexpectedResponseGeneric() {
        Logger logger = (Logger) LoggerFactory.getLogger(GlobalExceptionHandler.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.setContext(logger.getLoggerContext());
        appender.start();
        logger.addAppender(appender);
        try {
            String sentinel = "private-sql-parameter-and-user-value";
            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/example");
            MDC.put("correlationId", "test-correlation");
            var response = new GlobalExceptionHandler().handleGeneralException(
                    new IllegalStateException(sentinel, new RuntimeException("nested-" + sentinel)), request);

            assertEquals(500, response.getStatusCode().value());
            assertEquals("An unexpected server error occurred.", response.getBody().message());
            assertEquals(1, appender.list.size());
            ILoggingEvent event = appender.list.getFirst();
            assertEquals("ERROR", event.getLevel().levelStr);
            assertTrue(event.getFormattedMessage().contains("test-correlation"));
            String stack = ThrowableProxyUtil.asString(event.getThrowableProxy());
            assertTrue(stack.contains("GlobalExceptionHandler"));
            assertFalse(event.getFormattedMessage().contains(sentinel));
            assertFalse(stack.contains(sentinel));
        } finally {
            MDC.clear();
            logger.detachAppender(appender);
            appender.stop();
        }
    }
}
