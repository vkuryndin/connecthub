package org.connecthub.referral.persistence;

import org.connecthub.common.Page;
import org.connecthub.common.PageRequest;

import org.connecthub.user.dto.UserSummary;
import org.hibernate.Session;

import java.util.List;
import java.util.Optional;

/**
 * Репозиторий чтения реферальных данных пользователей.
 * <p>
 * Выполняет параметризированные HQL-запросы в Hibernate-сессии,
 * переданной сервисом. Не управляет транзакциями и не изменяет
 * данные в базе.
 */
public final class ReferralRepository {

    /**
     * Возвращает сохраненный реферальный код пользователя по его ID.
     */
    public Optional<String> findCode(Session session, String userId) {
        return session.createSelectionQuery("""
                SELECT u.referralCode
                FROM UserEntity u
                WHERE u.id = :userId
                """, String.class).setParameter("userId", userId).uniqueResultOptional();
    }

    /**
     * Возвращает список пользователей, зарегистрированных по коду пригласившего.
     */
    public List<UserSummary> findInvitedUsers(Session session, String inviterId) {
        return session.createSelectionQuery("""
                SELECT new org.connecthub.user.dto.UserSummary(u.id, u.login)
                FROM UserEntity u
                WHERE u.inviterId = :inviterId
                ORDER BY u.id
                """, UserSummary.class).setParameter("inviterId", inviterId).getResultList();
    }

    public Page<UserSummary> findInvitedUsers(Session session, String inviterId, PageRequest page) {
        long total = session.createSelectionQuery("select count(u) from UserEntity u where u.inviterId = :id", Long.class)
                .setParameter("id", inviterId).getSingleResult();
        if (total <= page.offset()) return page.result(List.of(), total);
        var items = session.createSelectionQuery("""
                select new org.connecthub.user.dto.UserSummary(u.id, u.login)
                from UserEntity u where u.inviterId = :id order by u.id
                """, UserSummary.class).setParameter("id", inviterId)
                .setFirstResult(page.offset()).setMaxResults(page.size()).getResultList();
        return page.result(items, total);
    }
}
