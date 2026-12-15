package org.connecthub.user.persistence;

import org.hibernate.Session;
import org.connecthub.user.dto.UserSummary;
import org.connecthub.user.dto.UserSearchResult;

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

    public java.util.List<UserSearchResult> search(Session session, String actorId, String query,
                                                  boolean includeRelationship) {
        // На одну пару приходится не более одной дружбы и одной открытой заявки.
        // Закрытые заявки не мешают повторной отправке после удаления из друзей.
        String select = includeRelationship ? """
                select u.id, u.login, case
                    when f.user_low_id is not null then 'friend'
                    when r.sender_id = :actorId then 'outgoing'
                    when r.recipient_id = :actorId then 'incoming'
                    else 'available' end as relationship
                from users u
                left join friendships f on f.user_low_id = least(u.id, :actorId)
                    and f.user_high_id = greatest(u.id, :actorId)
                left join friend_requests r on r.status = 'pending'
                    and least(r.sender_id, r.recipient_id) = least(u.id, :actorId)
                    and greatest(r.sender_id, r.recipient_id) = greatest(u.id, :actorId)
                """ : "select u.id, u.login, cast(null as text) as relationship from users u ";
        return session.createNativeQuery(select + """
                where u.id <> :actorId and (u.id = :q or u.login = :q)
                order by u.id
                """, UserSearchResult.class)
                .setParameter("actorId", actorId).setParameter("q", query).setMaxResults(2).getResultList();
    }
}
