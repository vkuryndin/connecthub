package org.connecthub.user.persistence;

import org.hibernate.Session;

import java.util.Optional;

/** Репозиторий выполняет запросы в сессии Hibernate, которую передал сервис. */
public final class UserRepository {
    public boolean existsById(Session session, String userId) {
        throw new UnsupportedOperationException("UserRepository.existsById");
    }

    public Optional<UserEntity> findByReferralCode(Session session, String referralCode) {
        throw new UnsupportedOperationException("UserRepository.findByReferralCode");
    }

    public UserEntity insert(Session session, String login, String referralCode, String inviterId) {
        throw new UnsupportedOperationException("UserRepository.insert");
    }
}
