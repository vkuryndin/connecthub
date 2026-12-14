package org.connecthub.referral.http;

import io.javalin.http.Context;
import org.connecthub.config.OpenApiConfig;
import org.connecthub.referral.Referrals;
import org.connecthub.user.http.CurrentUser;

import java.util.Map;
import java.util.Objects;

/**
 * Обработчик HTTP-запросов, связанных с реферальной системой.
 * <p>
 * Определяет текущего пользователя через CurrentUser,
 * делегирует выполнение операций сервису и возвращает JSON-ответ.
 */
public final class ReferralHandler {
    private final Referrals referrals;
    private final CurrentUser currentUser;

    public ReferralHandler(Referrals referrals, CurrentUser currentUser) {
        this.referrals = Objects.requireNonNull(referrals);
        this.currentUser = Objects.requireNonNull(currentUser);
    }

    // GET /api/me/referral-code
    public void referralCode(Context ctx) {
        String actorId = currentUser.requireId(ctx);
        ctx.json(referrals.referralCode(actorId));
    }

    // GET /api/me/referrals
    public void referrals(Context ctx) {
        String actorId = currentUser.requireId(ctx);
        var page = org.connecthub.common.PageRequest.parse(ctx.queryParam("page"), ctx.queryParam("size"));
        ctx.json(page == null ? referrals.referrals(actorId) : referrals.referrals(actorId, page));
    }

    /**
     * Описание готовых операций из общего контракта API
     */
    public static Map<String, Map<String, Object>> openApiPaths() {
        return OpenApiConfig.contractOperations(Map.of("/api/me/referral-code", "get", "/api/me/referrals", "get"));
    }
}
