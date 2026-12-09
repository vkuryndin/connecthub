package org.connecthub.referral.persistence;

import org.connecthub.user.dto.UserSummary;
import org.hibernate.Session;

import java.util.List;
import java.util.Optional;

/** Репозиторий выполняет запросы в сессии Hibernate, которую передал сервис. */
public final class ReferralRepository {
    public Optional<String> findCode(Session session, String userId) {
        throw new UnsupportedOperationException("ReferralRepository.findCode");
    }

    public List<UserSummary> findInvitedUsers(Session session, String inviterId) {
        throw new UnsupportedOperationException("ReferralRepository.findInvitedUsers");
    }
}
