package org.connecthub.contract;

import java.util.List;

public interface Accounts {
    /** A missing invitation is represented by null on both input and output. */
    record Registration(String id, String referralCode, String inviterId) {}

    Registration register(String login, String referralCode);

    boolean exists(String userId);

    String referralCode(String actorId);

    List<UserSummary> referrals(String actorId);
}
