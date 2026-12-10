package org.connecthub.user;

import org.connecthub.common.TransactionManager;
import org.connecthub.user.dto.RegisteredUser;
import org.connecthub.user.dto.RegistrationRequest;
import org.connecthub.user.persistence.UserRepository;

import java.util.Objects;

public final class AccountService implements Accounts {
    private final TransactionManager transactions;
    private final UserRepository repository;

    public AccountService(TransactionManager transactions, UserRepository repository) {
        this.transactions = Objects.requireNonNull(transactions);
        this.repository = Objects.requireNonNull(repository);
    }

    @Override
    public RegisteredUser register(RegistrationRequest request) {
        throw new UnsupportedOperationException("Accounts.register");
    }

    @Override
    public boolean exists(String userId) {
        if (userId == null || userId.isBlank()) {
            return false;
        }

        return transactions.execute(session -> repository.existsById(session, userId));
    }
}