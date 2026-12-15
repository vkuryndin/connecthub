package org.connecthub.friendship.request;

import org.connecthub.friendship.dto.IncomingRequestDetails;
import org.connecthub.friendship.dto.OutgoingRequestDetails;

import org.connecthub.common.Page;
import org.connecthub.common.PageRequest;

import org.connecthub.common.TransactionManager;
import org.connecthub.common.exception.ServiceFailure;
import org.connecthub.friendship.UserPair;
import org.connecthub.friendship.connection.persistence.FriendshipRepository;
import org.connecthub.friendship.request.persistence.FriendRequestEntity;
import org.hibernate.Session;

import static org.connecthub.common.exception.ServiceFailure.Reason.*;
import static org.connecthub.friendship.FriendRequestStatus.*;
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
    private final FriendshipRepository friendships;

    public RequestService(TransactionManager transactions, RequestRepository repository, FriendshipRepository friendships) {
        this.transactions = Objects.requireNonNull(transactions);
        this.repository = Objects.requireNonNull(repository);
        this.friendships = Objects.requireNonNull(friendships);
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
            if (friendships.areFriends(session, actorId, recipientId)) {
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

    /**
     * Принимает заявку от имени её получателя и создаёт дружбу в той же транзакции.
     * Повторное принятие не восстанавливает удалённую дружбу.
     */
    @Override
    public void accept(String actorId, String requestId) {
        boolean accepted = transactions.execute(session -> {
            var friendRequest = requireRecipient(session, actorId, requestId);

            // П. 3.3. ТЗ: Повторное принятие уже принятой заявки возвращает 200, но не создаёт вторую дружескую связь.
            if (ACCEPTED.value().equals(friendRequest.getStatus())) {
                return false;
            }
            if (!PENDING.value().equals(friendRequest.getStatus())) {
                throw new ServiceFailure(CONFLICT, "Принять можно только открытую заявку.");
            }

            var pair = UserPair.of(friendRequest.getSenderId(), friendRequest.getRecipientId());
            friendships.insert(session, pair.low(), pair.high());
            friendRequest.setStatus(ACCEPTED.value());
            return true;
        });

        if (accepted) {
            LOG.info("Friend request accepted id={}", requestId);
        }
    }

    /**
     * Отклоняет открытую заявку от имени её получателя.
     * Повторное отклонение завершается успешно и не меняет данные.
     */
    @Override
    public void reject(String actorId, String requestId) {
        boolean rejected = transactions.execute(session -> {
            var friendRequest = requireRecipient(session, actorId, requestId);

            // По п. 3.4 ТЗ повторное отклонение возвращает 200. Статус уже сохранён.
            if (REJECTED.value().equals(friendRequest.getStatus())) {
                return false;
            }
            if (!PENDING.value().equals(friendRequest.getStatus())) {
                throw new ServiceFailure(CONFLICT, "Отклонить можно только открытую заявку.");
            }

            friendRequest.setStatus(REJECTED.value());
            return true;
        });

        if (rejected) {
            LOG.info("Friend request rejected id={}", requestId);
        }
    }

    @Override
    public void cancel(String actorId, String requestId) {
        transactions.execute(session -> {
            var request = requireRequest(session, requestId);

            if (!actorId.equals(request.getSenderId())) {
                throw new ServiceFailure(FORBIDDEN, "Отменить заявку может только её отправитель.");
            }

            if (!PENDING.value().equals(request.getStatus())) {
                throw new ServiceFailure(CONFLICT, "Отменить можно только открытую заявку.");
            }

            request.setStatus(CANCELLED.value());
            return null;
        });

        LOG.info("Friend request cancelled id={}", requestId);
    }

    private FriendRequestEntity requireRequest(Session session, String requestId) {
        return repository.findRequestForDecision(session, requestId)
                .orElseThrow(() -> new ServiceFailure(NOT_FOUND, "Заявка не найдена."));
    }

    private FriendRequestEntity requireRecipient(Session session, String actorId, String requestId) {
        var request = requireRequest(session, requestId);
        if (!actorId.equals(request.getRecipientId())) {
            throw new ServiceFailure(FORBIDDEN, "Эта заявка адресована другому пользователю.");
        }
        return request;
    }

    @Override
    public Page<IncomingRequestDetails> incoming(String actorId, PageRequest page) {
        return transactions.execute(session -> repository.incoming(session, actorId, page));
    }

    @Override
    public Page<OutgoingRequestDetails> outgoing(String actorId, PageRequest page, String status) {
        if (status != null && java.util.Arrays.stream(org.connecthub.friendship.FriendRequestStatus.values())
                .noneMatch(value -> value.value().equals(status))) {
            throw new org.connecthub.common.exception.ServiceFailure(
                    org.connecthub.common.exception.ServiceFailure.Reason.INVALID_INPUT, "Invalid request status");
        }
        return transactions.execute(session -> repository.outgoing(session, actorId, page, status));
    }
}
