package org.connecthub.user;

/** Protected routes use this lookup to verify the identity supplied in X-User-Id. */
@FunctionalInterface
public interface UserLookup {
    boolean exists(String userId);
}
