package org.connecthub.friendship.request;

import org.connecthub.common.TransactionManager;
import org.connecthub.common.exception.ServiceFailure;
import org.connecthub.friendship.dto.FriendRequestInput;
import org.connecthub.friendship.dto.IncomingRequest;
import org.connecthub.friendship.dto.OutgoingRequest;
import org.connecthub.friendship.dto.SentRequest;
import org.connecthub.friendship.request.persistence.RequestRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Objects;

public final class RequestService implements Requests {
    private static final Logger LOG = LoggerFactory.getLogger(RequestService.class);

    private final TransactionManager transactions;
    private final RequestRepository repository;

    public RequestService(TransactionManager transactions, RequestRepository repository) {
        this.transactions = Objects.requireNonNull(transactions);
        this.repository = Objects.requireNonNull(repository);
    }

    @Override
    public SentRequest send(String actorId, FriendRequestInput request) {
        String recipientId = request.recipientId();
        if (actorId.equals(recipientId)) {
            throw new ServiceFailure(ServiceFailure.Reason.INVALID_INPUT,
                    "Нельзя отправить заявку самому себе.");
        }

        SendResult result = transactions.execute(session -> {
            if (!repository.lockParticipants(session, actorId, recipientId)) {
                throw new ServiceFailure(ServiceFailure.Reason.NOT_FOUND,
                        "Пользователь с указанным ID не найден.");
            }

            var existing = repository.findPendingBetween(session, actorId, recipientId);
            if (existing.isPresent()) {
                var pending = existing.get();
                if (actorId.equals(pending.getSenderId())) {
                    return new SendResult(new SentRequest(pending.getId()), false);
                }

                throw new ServiceFailure(ServiceFailure.Reason.CONFLICT,
                        "Встречная заявка уже ожидает решения.");
            }

            // Если заявку успели принять, дружба уже видна при следующем чтении.
            if (repository.areFriends(session, actorId, recipientId)) {
                throw new ServiceFailure(ServiceFailure.Reason.CONFLICT,
                        "Пользователи уже являются друзьями.");
            }

            var created = repository.insertPending(session, actorId, recipientId);
            return new SendResult(new SentRequest(created.getId()), true);
        });

        if (result.created()) {
            LOG.info("Friend request created id={}", result.response().id());
        }
        return result.response();
    }

    @Override
    public List<IncomingRequest> incoming(String actorId) {
        return transactions.execute(session -> repository.incoming(session, actorId));
    }

    private record SendResult(SentRequest response, boolean created) {
    }

    @Override
    public List<OutgoingRequest> outgoing(String actorId) {
        return transactions.execute(session -> repository.outgoing(session, actorId));
    }
}
