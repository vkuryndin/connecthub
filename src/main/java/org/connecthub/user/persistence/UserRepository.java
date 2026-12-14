package org.connecthub.user.persistence;

import org.hibernate.Session;
import org.connecthub.user.dto.UserSummary;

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

    public Optional<UserSummary> findByLogin(Session session, String login) {
        return session.createSelectionQuery("""
                select new org.connecthub.user.dto.UserSummary(u.id, u.login)
                from UserEntity u where u.login = :login
                """, UserSummary.class)
                .setParameter("login", login).uniqueResultOptional();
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



    public Optional<org.connecthub.user.dto.UserProfile> profile(Session session, String actorId) {
        return session.createSelectionQuery("""
                select new org.connecthub.user.dto.UserProfile(u.id, u.login, u.inviterId, i.login)
                from UserEntity u left join UserEntity i on i.id = u.inviterId
                where u.id = :actorId
                """, org.connecthub.user.dto.UserProfile.class)
                .setParameter("actorId", actorId).uniqueResultOptional();
    }

    public java.util.List<org.connecthub.user.dto.UserSummary> search(Session session, String actorId, String query) {
        return session.createSelectionQuery("""
                select new org.connecthub.user.dto.UserSummary(u.id, u.login)
                from UserEntity u where u.id <> :actorId and (u.id = :q or u.login = :q)
                order by u.id
                """, org.connecthub.user.dto.UserSummary.class)
                .setParameter("actorId", actorId).setParameter("q", query).setMaxResults(2).getResultList();
    }
}
