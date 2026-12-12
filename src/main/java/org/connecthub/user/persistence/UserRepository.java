package org.connecthub.user.persistence;

import org.hibernate.Session;

import java.util.Optional;

/** Репозиторий выполняет запросы в сессии Hibernate, которую передал сервис. */
public final class UserRepository {
    public boolean existsById(Session session, String userId) {
        return session.find(UserEntity.class, userId) != null;
    }

    public boolean existsByLogin(Session session, String login) {
        return session.createSelectionQuery(
                        "select count(u) from UserEntity u where u.login = :login", Long.class)
                .setParameter("login", login)
                .getSingleResult() > 0;
    }

    public Optional<UserEntity> findByReferralCode(Session session, String referralCode) {
        return session.createSelectionQuery(
                        "from UserEntity u where u.referralCode = :code", UserEntity.class)
                .setParameter("code", referralCode)
                .uniqueResultOptional();
    }

    public UserEntity insert(Session session, String login, String referralCode, String inviterId) {
        var user = new UserEntity(login, referralCode, inviterId);
        session.persist(user);
        session.flush();
        return user;
    }


}
