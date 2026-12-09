package org.connecthub.friendship.connection;

import org.connecthub.common.TransactionManager;
import org.connecthub.friendship.connection.persistence.FriendshipRepository;
import org.connecthub.user.dto.UserSummary;

import java.util.List;
import java.util.Objects;

public final class FriendshipService implements Friendships {
    private final TransactionManager transactions;
    private final FriendshipRepository repository;

    public FriendshipService(TransactionManager transactions, FriendshipRepository repository) {
        this.transactions = Objects.requireNonNull(transactions);
        this.repository = Objects.requireNonNull(repository);
    }

    @Override
    public void accept(String actorId, String requestId) {
        throw new UnsupportedOperationException("Friendships.accept");
    }

    @Override
    public void reject(String actorId, String requestId) {
        throw new UnsupportedOperationException("Friendships.reject");
    }

    @Override
    public List<UserSummary> friends(String actorId) {
        throw new UnsupportedOperationException("Friendships.friends");
    }

    @Override
    public void remove(String actorId, String friendId) {
        throw new UnsupportedOperationException("Friendships.remove");
    }
}
