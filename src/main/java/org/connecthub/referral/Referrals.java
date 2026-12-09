package org.connecthub.referral;

import org.connecthub.referral.dto.InvitedUsers;
import org.connecthub.referral.dto.ReferralCode;

public interface Referrals {
    /** Returns the actor's permanent personal code. */
    ReferralCode referralCode(String actorId);

    /** Returns the users who registered with the actor's code. */
    InvitedUsers referrals(String actorId);
}
