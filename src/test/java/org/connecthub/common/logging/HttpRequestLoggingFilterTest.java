package org.connecthub.common.logging;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class HttpRequestLoggingFilterTest {
    @AfterEach
    void clearContext() {
        MDC.remove(HttpRequestLogging.MDC_KEY);
    }

    @Test
    void restoresPreviousContextAfterSuccessfulRequest() throws Exception {
        var request = mock(HttpServletRequest.class);
        var response = mock(HttpServletResponse.class);
        MDC.put(HttpRequestLogging.MDC_KEY, "outer-context");
        var observed = new AtomicReference<String>();

        new HttpRequestLogging().doFilter(request, response, (req, res) -> {
            String id = MDC.get(HttpRequestLogging.MDC_KEY);
            assertEquals(id, UUID.fromString(id).toString());
            assertNotEquals("outer-context", id);
            observed.set(id);
        });

        verify(response).setHeader(HttpRequestLogging.HEADER, observed.get());
        assertEquals("outer-context", MDC.get(HttpRequestLogging.MDC_KEY));
    }

    @Test
    void clearsContextWhenRequestProcessingThrows() {
        var request = mock(HttpServletRequest.class);
        var response = mock(HttpServletResponse.class);
        MDC.remove(HttpRequestLogging.MDC_KEY);
        var failure = new ServletException("Test failure");

        var thrown = assertThrows(ServletException.class, () ->
                new HttpRequestLogging().doFilter(request, response, (req, res) -> {
                    assertNotNull(MDC.get(HttpRequestLogging.MDC_KEY));
                    throw failure;
                }));

        assertSame(failure, thrown);
        assertNull(MDC.get(HttpRequestLogging.MDC_KEY));
    }
}
