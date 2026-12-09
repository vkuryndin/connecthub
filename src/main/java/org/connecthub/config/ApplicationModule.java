package org.connecthub.config;

import io.javalin.config.JavalinConfig;
import org.connecthub.common.TransactionManager;

import java.util.List;
import java.util.Map;

/** Explicit registration of a functional module, without classpath scanning or DI. */
public interface ApplicationModule {
    /** Entity classes required by this module, registered before schema validation. */
    List<Class<?>> entities();

    /** Wire repositories and services through constructors, then register HTTP handlers. */
    void registerRoutes(JavalinConfig config, TransactionManager transactions, RequestValidator validator);

    /** OpenAPI paths under /api/, keyed by URL and lowercase HTTP method. Use immutable descriptions. */
    Map<String, Map<String, Object>> openApiPaths();
}
