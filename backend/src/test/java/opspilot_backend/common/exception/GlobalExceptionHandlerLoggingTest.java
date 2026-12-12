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

class GlobalExceptionHandlerLoggingTest {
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
