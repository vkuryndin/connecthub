package org.connecthub.referral;

import io.javalin.config.JavalinConfig;
import org.connecthub.common.TransactionManager;
import org.connecthub.config.ApplicationModule;
import org.connecthub.config.RequestValidator;

import java.util.List;
import java.util.Map;

/** Реферальные коды и список приглашённых пользователей. */
public final class ReferralModule implements ApplicationModule {
    @Override
    public List<Class<?>> entities() {
        return List.of();
    }

    @Override
    public void registerRoutes(JavalinConfig config, TransactionManager transactions, RequestValidator validator) {
        // Подключите обработчик здесь, когда будет готов соответствующий сервис.
    }

    @Override
    public Map<String, Map<String, Object>> openApiPaths() {
        return Map.of();
    }
}
