package org.connecthub.common.logging;

import io.javalin.config.JavalinConfig;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletResponse;
import org.eclipse.jetty.ee10.servlet.FilterHolder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

import java.io.IOException;
import java.util.EnumSet;
import java.util.UUID;

/** Correlates application messages with the HTTP access log. */
public final class HttpRequestLogging implements Filter {
    public static final String HEADER = "X-Request-Id";
    static final String MDC_KEY = "requestId";
    private static final String ATTRIBUTE = HttpRequestLogging.class.getName() + ".requestId";
    private static final Logger LOG = LoggerFactory.getLogger(HttpRequestLogging.class);

    public static void register(JavalinConfig config) {
        // A servlet filter gives MDC a lexical scope even if request processing fails.
        config.jetty.modifyServletContextHandler(context -> {
            var holder = new FilterHolder(new HttpRequestLogging());
            holder.setAsyncSupported(true);
            context.addFilter(holder, "/*", EnumSet.of(DispatcherType.REQUEST));
        });
        // Javalin reports the final status and duration after processing the response.
        config.requestLogger.http((ctx, ms) -> {
            String requestId = ctx.attribute(ATTRIBUTE);
            String previous = MDC.get(MDC_KEY);
            setRequestId(requestId);
            try {
                int status = ctx.statusCode();
                var endpoint = ctx.endpoints().matchedHttpEndpoint();
                // Route templates avoid logging user IDs, referral codes and other path values.
                String path = endpoint == null || endpoint.path.isBlank() ? "<unmatched>" : endpoint.path;
                if (status >= 500) {
                    LOG.warn("HTTP {} {} status={} durationMs={}", ctx.method(), path, status, Math.round(ms));
                } else {
                    LOG.info("HTTP {} {} status={} durationMs={}", ctx.method(), path, status, Math.round(ms));
                }
            } finally {
                setRequestId(previous);
            }
        });
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        // Generate IDs locally: an arbitrary client header must not enter the log context.
        String requestId = UUID.randomUUID().toString();
        request.setAttribute(ATTRIBUTE, requestId);
        ((HttpServletResponse) response).setHeader(HEADER, requestId);
        String previous = MDC.get(MDC_KEY);
        MDC.put(MDC_KEY, requestId);
        try {
            chain.doFilter(request, response);
        } finally {
            setRequestId(previous);
        }
    }

    private static void setRequestId(String requestId) {
        if (requestId == null) {
            MDC.remove(MDC_KEY);
        } else {
            MDC.put(MDC_KEY, requestId);
        }
    }
}
