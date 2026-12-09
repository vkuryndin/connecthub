package org.connecthub.referral;

import org.connecthub.common.TransactionManager;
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

    @Override
    public ReferralCode referralCode(String actorId) {
        throw new UnsupportedOperationException("Referrals.referralCode");
    }

    @Override
    public InvitedUsers referrals(String actorId) {
        throw new UnsupportedOperationException("Referrals.referrals");
    }
}
