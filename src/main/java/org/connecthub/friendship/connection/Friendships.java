package org.connecthub.friendship.connection;

import org.connecthub.user.dto.UserSummary;

import java.util.List;

public interface Friendships {
    /** Принимает входящую заявку и записывает одну пару друзей в той же транзакции. */
    void accept(String actorId, String requestId);

    /** Отклонить заявку может только получатель. Повторное отклонение завершается успешно. */
    void reject(String actorId, String requestId);
    void cancel(String actorId, String requestId);
    List<UserSummary> friends(String actorId);

    /** Удалить дружбу может любой из двух друзей. Повторное удаление завершается успешно. */
    void remove(String actorId, String friendId);
}
