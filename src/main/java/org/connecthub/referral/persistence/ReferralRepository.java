package org.connecthub.referral.persistence;

import org.connecthub.user.dto.UserSummary;
import org.hibernate.Session;

import java.util.List;
import java.util.Optional;

/**
 * Репозиторий чтения реферальных данных пользователей.
 *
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
}
