package org.connecthub.user;

/**
 * Implemented by the referral module. Validate and record the invitation for the new user
 * in the caller's transaction. Throw InvalidCode when the invitation cannot be used.
 */
public interface ReferralRegistration {

    void redeem(String code, long newUserId);

    class InvalidCode extends RuntimeException {
    }
}
