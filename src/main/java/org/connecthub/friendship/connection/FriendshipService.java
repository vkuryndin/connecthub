package org.connecthub.friendship.connection;

import org.connecthub.common.Page;
import org.connecthub.common.PageRequest;

import org.connecthub.common.TransactionManager;
import org.connecthub.friendship.connection.persistence.FriendshipRepository;
import org.connecthub.friendship.UserPair;
import org.connecthub.user.dto.UserSummary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Objects;

public final class FriendshipService implements Friendships {
    private static final Logger LOG = LoggerFactory.getLogger(FriendshipService.class);

    private final TransactionManager transactions;
    private final FriendshipRepository repository;

    public FriendshipService(TransactionManager transactions, FriendshipRepository repository) {
        this.transactions = Objects.requireNonNull(transactions);
        this.repository = Objects.requireNonNull(repository);
    }

    /**
     * Возвращает список действующих друзей пользователя.
     */
    @Override
    public List<UserSummary> friends(String actorId) {
        return transactions.execute(session -> repository.friends(session, actorId));
    }

    /**
     * Удаляет дружбу от имени одного из её участников.
     * Повторное удаление завершается успешно.
     */
    @Override
    public void remove(String actorId, String friendId) {
        var pair = UserPair.of(actorId, friendId);

        boolean removed = transactions.execute(
                session -> repository.remove(session, pair.low(), pair.high()));

        if (removed) {
            LOG.info("Friendship removed");
        }
    }


    @Override
    public Page<UserSummary> friends(String actorId, PageRequest page) {
        return transactions.execute(session -> repository.friends(session, actorId, page));
    }
}
