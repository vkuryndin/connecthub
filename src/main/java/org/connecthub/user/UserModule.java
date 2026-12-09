package org.connecthub.user;

import io.javalin.config.JavalinConfig;
import org.connecthub.common.TransactionManager;
import org.connecthub.config.ApplicationModule;
import org.connecthub.config.RequestValidator;

import java.util.List;
import java.util.Map;

/** User registration and the users entity. */
public final class UserModule implements ApplicationModule {
    @Override
    public List<Class<?>> entities() {
        return List.of();
    }

    @Override
    public void registerRoutes(JavalinConfig config, TransactionManager transactions, RequestValidator validator) {
        // Wire each handler here once its service implementation is ready.
    }

    @Override
    public Map<String, Map<String, Object>> openApiPaths() {
        return Map.of();
    }
}
