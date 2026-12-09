package org.connecthub.user;

import org.connecthub.user.dto.RegistrationRequest;
import org.connecthub.user.dto.RegisteredUser;

/** Registration checks the login and invitation and persists the new user in one transaction. */
public interface Accounts extends UserLookup {
    RegisteredUser register(RegistrationRequest request);
}
