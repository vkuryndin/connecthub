package org.connecthub.common.logging;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.AppenderBase;
import io.javalin.Javalin;
import io.javalin.http.ConflictResponse;
import io.javalin.json.JavalinJackson3;
import org.connecthub.common.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class HttpRequestLoggingTest {
    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static final org.slf4j.Logger HANDLER_LOG = LoggerFactory.getLogger(HttpRequestLoggingTest.class);
    private static final String ACCESS_LOGGER = HttpRequestLogging.class.getName();
    private static final String ERROR_LOGGER = GlobalExceptionHandler.class.getName();
    private static Javalin server;

    private final BlockingQueue<ILoggingEvent> events = new LinkedBlockingQueue<>();
    private final List<Logger> loggers = List.of((Logger) LoggerFactory.getLogger(ACCESS_LOGGER),
            (Logger) LoggerFactory.getLogger(ERROR_LOGGER), (Logger) HANDLER_LOG);
    private final List<Level> previousLevels = new ArrayList<>();
    private final AppenderBase<ILoggingEvent> appender = new AppenderBase<>() {
        @Override
        protected void append(ILoggingEvent event) {
            // Freeze the MDC on the request thread before the filter restores it.
            event.prepareForDeferredProcessing();
            events.add(event);
        }
    };

    @BeforeAll
    static void start() {
        server = Javalin.create(config -> {
            config.http.prefer405over404 = true;
            config.jsonMapper(new JavalinJackson3());
            HttpRequestLogging.register(config);
            new GlobalExceptionHandler().register(config);
            config.routes.post("/probe/{code}", ctx -> {
                HANDLER_LOG.info("Probe handled");
                ctx.result(MDC.get(HttpRequestLogging.MDC_KEY));
            });
            config.routes.get("/probe", ctx -> ctx.result(MDC.get(HttpRequestLogging.MDC_KEY)));
            config.routes.get("/conflict", ctx -> { throw new ConflictResponse(); });
            config.routes.get("/failure", ctx -> { throw new IllegalStateException("Test failure"); });
        });
        server.start(0);
    }

    @AfterAll
    static void stop() { if (server != null) server.stop(); }

    @BeforeEach
    void captureLogs() {
        appender.start();
        for (Logger logger : loggers) {
            previousLevels.add(logger.getLevel());
            logger.setLevel(Level.INFO);
            logger.addAppender(appender);
        }
    }

    @AfterEach
    void releaseLogs() {
        for (int i = 0; i < previousLevels.size(); i++) {
            loggers.get(i).detachAppender(appender);
            loggers.get(i).setLevel(previousLevels.get(i));
        }
        appender.stop();
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.port() + path))
                .timeout(Duration.ofSeconds(10));
    }

    private HttpResponse<String> get(String path) throws Exception {
        return HTTP.send(request(path).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private String requestId(HttpResponse<?> response) {
        var values = response.headers().allValues(HttpRequestLogging.HEADER);
        assertEquals(1, values.size());
        String id = values.get(0);
        assertEquals(id, UUID.fromString(id).toString());
        return id;
    }

    private ILoggingEvent awaitLog(String loggerName, String requestId) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        long remaining;
        while ((remaining = deadline - System.nanoTime()) > 0) {
            var event = events.poll(remaining, TimeUnit.NANOSECONDS);
            if (event == null) break;
            if (loggerName.equals(event.getLoggerName())
                    && requestId.equals(event.getMDCPropertyMap().get(HttpRequestLogging.MDC_KEY))) {
                return event;
            }
        }
        throw new AssertionError("Missing log event for " + loggerName + ", requestId=" + requestId);
    }

    private String assertAccessLog(String id, String method, String path, int status, Level level)
            throws InterruptedException {
        var event = awaitLog(ACCESS_LOGGER, id);
        assertEquals(level, event.getLevel());
        String message = event.getFormattedMessage();
        String prefix = "HTTP " + method + " " + path + " status=" + status + " durationMs=";
        assertTrue(message.startsWith(prefix), message);
        assertTrue(Long.parseLong(message.substring(prefix.length())) >= 0);
        return message;
    }

    @Test
    void correlatesHandlerAndAccessLogsWithoutRecordingRequestData() throws Exception {
        var response = HTTP.send(request("/probe/private-code?token=private-query")
                .header(HttpRequestLogging.HEADER, "client-supplied-id")
                .header("Authorization", "Bearer private-token")
                .POST(HttpRequest.BodyPublishers.ofString("private-body")).build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode());
        String id = requestId(response);
        assertEquals(id, response.body());
        assertNotEquals("client-supplied-id", id);
        assertEquals("Probe handled", awaitLog(HANDLER_LOG.getName(), id).getFormattedMessage());
        String message = assertAccessLog(id, "POST", "/probe/{code}", 200, Level.INFO);
        for (String privateValue : List.of("private-code", "private-query", "private-token", "private-body", "client-supplied-id")) {
            assertFalse(message.contains(privateValue), message);
        }
    }

    @Test
    void isolatesConcurrentRequests() throws Exception {
        var requests = new ArrayList<CompletableFuture<HttpResponse<String>>>();
        for (int i = 0; i < 8; i++) {
            requests.add(HTTP.sendAsync(request("/probe").GET().build(), HttpResponse.BodyHandlers.ofString()));
        }
        var ids = new HashSet<String>();
        for (var pending : requests) {
            var response = pending.get(10, TimeUnit.SECONDS);
            assertEquals(200, response.statusCode());
            String id = requestId(response);
            assertEquals(id, response.body());
            assertTrue(ids.add(id));
        }
        // Concurrent responses can finish in a different order from the requests.
        var loggedIds = new HashSet<String>();
        for (int i = 0; i < requests.size(); i++) {
            var event = events.poll(5, TimeUnit.SECONDS);
            assertNotNull(event);
            assertEquals(ACCESS_LOGGER, event.getLoggerName());
            assertTrue(event.getFormattedMessage().startsWith("HTTP GET /probe status=200 durationMs="));
            assertTrue(loggedIds.add(event.getMDCPropertyMap().get(HttpRequestLogging.MDC_KEY)));
        }
        assertEquals(ids, loggedIds);
    }

    @Test
    void logsUnknownRoutesWithoutRawPath() throws Exception {
        var response = get("/not-registered-private-value");
        assertEquals(404, response.statusCode());
        assertAccessLog(requestId(response), "GET", "<unmatched>", 404, Level.INFO);
    }

    @Test
    void logsUnsupportedMethod() throws Exception {
        var response = HTTP.send(request("/probe").DELETE().build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(405, response.statusCode());
        assertAccessLog(requestId(response), "DELETE", "<unmatched>", 405, Level.INFO);
    }

    @Test
    void logsExpectedBusinessConflict() throws Exception {
        var response = get("/conflict");
        assertEquals(409, response.statusCode());
        assertAccessLog(requestId(response), "GET", "/conflict", 409, Level.INFO);
    }

    @Test
    void correlatesUnexpectedErrorWithAccessLog() throws Exception {
        var response = get("/failure");
        assertEquals(500, response.statusCode());
        String id = requestId(response);
        assertFalse(response.body().contains("Test failure"));
        var error = awaitLog(ERROR_LOGGER, id);
        assertEquals(Level.ERROR, error.getLevel());
        assertNotNull(error.getThrowableProxy());
        assertAccessLog(id, "GET", "/failure", 500, Level.WARN);
    }
}
