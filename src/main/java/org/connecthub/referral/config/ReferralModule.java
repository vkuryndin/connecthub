package org.connecthub.referral.config;

import io.javalin.config.JavalinConfig;
import org.connecthub.common.TransactionManager;
import org.connecthub.config.ApplicationModule;
import org.connecthub.config.RequestValidator;
import org.connecthub.referral.ReferralService;
import org.connecthub.referral.http.ReferralHandler;
import org.connecthub.referral.persistence.ReferralRepository;
import org.connecthub.user.config.UserComponents;

import java.util.List;
import java.util.Map;

/** Реферальные коды и список приглашённых пользователей. */
public final class ReferralModule implements ApplicationModule {
    private final UserComponents users;

    public ReferralModule(UserComponents users) { this.users = users; }

    @Override
    public List<Class<?>> entities() {
        return List.of();
    }

    @Override
    public void registerRoutes(JavalinConfig config, TransactionManager transactions, RequestValidator validator) {
        var service = new ReferralService(transactions, new ReferralRepository());
        var handler = new ReferralHandler(service, users.currentUser(transactions));
        config.routes.get("/api/me/referral-code", handler::referralCode);
        config.routes.get("/api/me/referrals", handler::referrals);
    }

    @Override
    public Map<String, Map<String, Object>> openApiPaths() {
        return ReferralHandler.openApiPaths();
    }
}
