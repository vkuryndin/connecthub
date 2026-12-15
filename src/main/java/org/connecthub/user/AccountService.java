package org.connecthub.user;

import org.connecthub.common.TransactionManager;
import org.connecthub.user.dto.LoginRequest;
import org.connecthub.user.dto.UserSummary;
import org.connecthub.user.dto.UserSearchResult;
import org.connecthub.user.dto.RegisteredUser;
import org.connecthub.user.dto.RegistrationRequest;
import org.connecthub.user.persistence.UserRepository;

import java.util.Objects;
import java.security.SecureRandom;

import org.connecthub.common.exception.ServiceFailure;
import org.hibernate.exception.ConstraintViolationException;

import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class AccountService implements Accounts {
    private static final Logger LOG = LoggerFactory.getLogger(AccountService.class);
    private static final String CODE_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final int CODE_LENGTH = 8;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final TransactionManager transactions;
    private final UserRepository repository;
    private final Supplier<String> referralCodes;

    public AccountService(TransactionManager transactions, UserRepository repository) {
        this(transactions, repository, AccountService::generateReferralCode);
    }

    AccountService(TransactionManager transactions, UserRepository repository,
                   Supplier<String> referralCodes) {
        this.transactions = Objects.requireNonNull(transactions);
        this.repository = Objects.requireNonNull(repository);
        this.referralCodes = Objects.requireNonNull(referralCodes);
    }

    @Override
    public RegisteredUser register(RegistrationRequest request) {
        for (int attempt = 0; attempt < 5; attempt++) {
            try {
                RegisteredUser registered = transactions.execute(session -> {
                    if (repository.existsByLogin(session, request.login())) {
                        throw new ServiceFailure(
                                ServiceFailure.Reason.CONFLICT, "Login is already registered");
                    }

                    String inviterId = null;
                    if (request.referralCode() != null) {
                        inviterId = repository.findByReferralCode(session, request.referralCode())
                                .orElseThrow(() -> new ServiceFailure(
                                        ServiceFailure.Reason.INVALID_INPUT, "Unknown referral code"))
                                .getId();
                    }

                    var user = repository.insert(
                            session, request.login(), referralCodes.get(), inviterId);
                    return new RegisteredUser(
                            user.getId(), user.getReferralCode(), user.getInviterId());
                });

                LOG.info("User registered id={}", registered.id());
                return registered;

            } catch (ConstraintViolationException failure) {
                String constraint = failure.getConstraintName();
                if ("users_login_key".equals(constraint)) {
                    throw new ServiceFailure(
                            ServiceFailure.Reason.CONFLICT, "Login is already registered");
                }
                if (!"users_referral_code_key".equals(constraint)) {
                    throw failure;
                }
            }
        }

        throw new IllegalStateException("Could not allocate a unique referral code");
    }

    @Override
    public UserSummary login(LoginRequest request) {
        return transactions.execute(session -> repository.findByLogin(session, request.login())
                .orElseThrow(() -> new ServiceFailure(ServiceFailure.Reason.NOT_FOUND, "User not found")));
    }

    @Override
    public boolean referralCodeExists(String code) {
        if (code == null || !code.matches("[A-Z0-9]{8}")) {
            throw new ServiceFailure(ServiceFailure.Reason.INVALID_INPUT, "Invalid referral code format");
        }
        return transactions.execute(session -> repository.findByReferralCode(session, code).isPresent());
    }

    @Override
    public boolean exists(String userId) {
        if (userId == null || userId.isBlank()) {
            return false;
        }

        return transactions.execute(session -> repository.existsById(session, userId));
    }

    private static String generateReferralCode() {
        var code = new StringBuilder(CODE_LENGTH);

        for (int i = 0; i < CODE_LENGTH; i++) {
            int index = RANDOM.nextInt(CODE_ALPHABET.length());
            code.append(CODE_ALPHABET.charAt(index));
        }

        return code.toString();
    }

    @Override
    public org.connecthub.user.dto.UserProfile profile(String actorId) {
        return transactions.execute(session -> repository.profile(session, actorId)
                .orElseThrow(() -> new ServiceFailure(ServiceFailure.Reason.NOT_FOUND, "User not found")));
    }

    @Override
    public java.util.List<UserSearchResult> search(String actorId, String query, boolean includeRelationship) {
        if (query == null || query.isBlank() || query.codePointCount(0, query.length()) > 255
                || !query.matches(org.connecthub.common.IdentifierRules.SAFE_TEXT)) {
            throw new ServiceFailure(ServiceFailure.Reason.INVALID_INPUT, "Enter a valid login or ID");
        }
        return transactions.execute(session -> repository.search(session, actorId, query, includeRelationship));
    }
}
