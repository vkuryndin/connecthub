package org.connecthub.config;

import io.javalin.config.JavalinConfig;
import org.connecthub.common.TransactionManager;

import java.util.List;
import java.util.Map;

/** Explicit registration of a functional module, without classpath scanning or DI. */
public interface ApplicationModule {
    List<Class<?>> entities();

    void registerRoutes(JavalinConfig config, TransactionManager transactions, RequestValidator validator);

    /** OpenAPI paths, keyed by URL and then by lowercase HTTP method. */
    Map<String, Map<String, Object>> openApiPaths();
}
