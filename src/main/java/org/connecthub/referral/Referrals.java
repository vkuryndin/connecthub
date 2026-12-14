package org.connecthub.referral;

import org.connecthub.common.Page;
import org.connecthub.common.PageRequest;

import org.connecthub.referral.dto.InvitedUsers;
import org.connecthub.referral.dto.ReferralCode;

public interface Referrals {
    /** Возвращает постоянный реферальный код текущего пользователя. */
    ReferralCode referralCode(String actorId);

    /** Возвращает пользователей, зарегистрировавшихся по коду текущего пользователя. */
    InvitedUsers referrals(String actorId);

    Page<org.connecthub.user.dto.UserSummary> referrals(String actorId, PageRequest page);
}
