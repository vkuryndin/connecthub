package org.connecthub.referral;

import org.connecthub.common.Page;
import org.connecthub.common.PageRequest;

import org.connecthub.common.TransactionManager;
import org.connecthub.common.exception.ServiceFailure;
import org.connecthub.referral.dto.InvitedUsers;
import org.connecthub.referral.dto.ReferralCode;
import org.connecthub.referral.persistence.ReferralRepository;

import java.util.Objects;

public final class ReferralService implements Referrals {
    private final TransactionManager transactions;
    private final ReferralRepository repository;

    public ReferralService(TransactionManager transactions, ReferralRepository repository) {
        this.transactions = Objects.requireNonNull(transactions);
        this.repository = Objects.requireNonNull(repository);
    }

    /**
     * Сервис получения реферального кода и списка приглашенных пользователей.
     * <p>
     * Выполняет каждую операцию в отдельной транзакции.
     * Использует ранее сохраненные реферальные данные,
     * не генерирует новые коды и не изменяет связи пользователей.
     */
    @Override
    public ReferralCode referralCode(String actorId) {
        return transactions.execute(session -> {
            String code = repository.findCode(session, actorId)
                    .orElseThrow(() -> new ServiceFailure(ServiceFailure.Reason.NOT_FOUND, "Пользователь не найден"));
            return new ReferralCode(code);
        });
    }

    /**
     * Возвращает список пользователей, приглашенных текущим пользователем.
     */
    @Override
    public InvitedUsers referrals(String actorId) {
        return transactions.execute(session ->
                new InvitedUsers(repository.findInvitedUsers(session, actorId)));
    }

    @Override
    public Page<org.connecthub.user.dto.UserSummary> referrals(String actorId, PageRequest page) {
        return transactions.execute(session -> repository.findInvitedUsers(session, actorId, page));
    }
}
