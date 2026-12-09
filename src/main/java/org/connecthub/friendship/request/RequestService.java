package org.connecthub.friendship.request;

import org.connecthub.common.TransactionManager;
import org.connecthub.friendship.dto.FriendRequestInput;
import org.connecthub.friendship.dto.IncomingRequest;
import org.connecthub.friendship.dto.SentRequest;
import org.connecthub.friendship.request.persistence.RequestRepository;

import java.util.List;
import java.util.Objects;

public final class RequestService implements Requests {
    private final TransactionManager transactions;
    private final RequestRepository repository;

    public RequestService(TransactionManager transactions, RequestRepository repository) {
        this.transactions = Objects.requireNonNull(transactions);
        this.repository = Objects.requireNonNull(repository);
    }

    @Override
    public SentRequest send(String actorId, FriendRequestInput request) {
        throw new UnsupportedOperationException("Requests.send");
    }

    @Override
    public List<IncomingRequest> incoming(String actorId) {
        throw new UnsupportedOperationException("Requests.incoming");
    }
}
