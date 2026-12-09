package org.connecthub.referral.http;

import io.javalin.http.Context;
import org.connecthub.referral.Referrals;
import org.connecthub.user.http.CurrentUser;

import java.util.Map;
import java.util.Objects;

public final class ReferralHandler {
    private final Referrals referrals;
    private final CurrentUser currentUser;

    public ReferralHandler(Referrals referrals, CurrentUser currentUser) {
        this.referrals = Objects.requireNonNull(referrals);
        this.currentUser = Objects.requireNonNull(currentUser);
    }

    // GET /api/me/referral-code
    public void referralCode(Context ctx) {
        throw new UnsupportedOperationException("ReferralHandler.referralCode");
    }

    // GET /api/me/referrals
    public void referrals(Context ctx) {
        throw new UnsupportedOperationException("ReferralHandler.referrals");
    }

    /** Верните описания OpenAPI для тех операций, которые готовы к подключению. */
    public static Map<String, Map<String, Object>> openApiPaths() {
        return Map.of();
    }
}
