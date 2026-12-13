package org.connecthub.friendship.connection;

import org.connecthub.common.TransactionManager;
import org.connecthub.common.exception.ServiceFailure;
import org.connecthub.friendship.connection.persistence.FriendshipRepository;
import org.connecthub.friendship.request.persistence.FriendRequestEntity;
import org.connecthub.user.dto.UserSummary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Objects;

import static org.connecthub.common.exception.ServiceFailure.Reason.CONFLICT;
import static org.connecthub.common.exception.ServiceFailure.Reason.FORBIDDEN;
import static org.connecthub.common.exception.ServiceFailure.Reason.NOT_FOUND;
import static org.connecthub.friendship.request.FriendRequestStatus.ACCEPTED;
import static org.connecthub.friendship.request.FriendRequestStatus.PENDING;
import static org.connecthub.friendship.request.FriendRequestStatus.CANCELLED;
import static org.connecthub.friendship.request.FriendRequestStatus.REJECTED;


public final class FriendshipService implements Friendships {
    private static final Logger LOG = LoggerFactory.getLogger(FriendshipService.class);

    private final TransactionManager transactions;
    private final FriendshipRepository repository;

    public FriendshipService(TransactionManager transactions, FriendshipRepository repository) {
        this.transactions = Objects.requireNonNull(transactions);
        this.repository = Objects.requireNonNull(repository);
    }

    /**
     * Принимает заявку от имени её получателя и создаёт дружбу в той же транзакции.
     * Повторное принятие не восстанавливает удалённую дружбу.
     */
    @Override
    public void accept(String actorId, String requestId) {
        boolean accepted = transactions.execute(session -> {
            FriendRequestEntity friendRequest = repository.findRequestForDecision(session, requestId)
                    .orElseThrow(() -> new ServiceFailure(NOT_FOUND, "Заявка не найдена."));

            if (!actorId.equals(friendRequest.getRecipientId())) {
                throw new ServiceFailure(FORBIDDEN, "Эта заявка адресована другому пользователю.");
            }

            // П. 3.3. ТЗ: Повторное принятие уже принятой заявки возвращает 200, но не создаёт вторую дружескую связь.
            if (ACCEPTED.value().equals(friendRequest.getStatus())) {
                return false;
            }
            if (!PENDING.value().equals(friendRequest.getStatus())) {
                throw new ServiceFailure(CONFLICT, "Принять можно только открытую заявку.");
            }

            String senderId = friendRequest.getSenderId();
            String recipientId = friendRequest.getRecipientId();
            boolean senderFirst = senderId.compareTo(recipientId) < 0;
            repository.insert(session,
                    senderFirst ? senderId : recipientId,
                    senderFirst ? recipientId : senderId);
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
            FriendRequestEntity friendRequest = repository.findRequestForDecision(session, requestId)
                    .orElseThrow(() -> new ServiceFailure(NOT_FOUND, "Заявка не найдена."));

            if (!actorId.equals(friendRequest.getRecipientId())) {
                throw new ServiceFailure(FORBIDDEN, "Эта заявка адресована другому пользователю.");
            }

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
        boolean actorFirst = actorId.compareTo(friendId) < 0;
        String userLowId = actorFirst ? actorId : friendId;
        String userHighId = actorFirst ? friendId : actorId;

        boolean removed = transactions.execute(
                session -> repository.remove(session, userLowId, userHighId));

        if (removed) {
            LOG.info("Friendship removed");
        }
    }

    @Override
    public void cancel(String actorId, String requestId) {
        transactions.execute(session -> {
            var request = repository.findRequestForDecision(session, requestId)
                    .orElseThrow(() -> new ServiceFailure(NOT_FOUND, "Заявка не найдена."));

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
}
