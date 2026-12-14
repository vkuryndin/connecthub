package org.connecthub.user.config;

import org.connecthub.common.TransactionManager;
import org.connecthub.user.AccountService;
import org.connecthub.user.Accounts;
import org.connecthub.user.http.CurrentUser;
import org.connecthub.user.http.HeaderCurrentUser;
import org.connecthub.user.persistence.UserRepository;

/** One set of user components per application startup; no global mutable state. */
public final class UserComponents {
    private TransactionManager owner;
    private Accounts accounts;
    private CurrentUser currentUser;

    public synchronized Accounts accounts(TransactionManager transactions) {
        java.util.Objects.requireNonNull(transactions, "transactions");
        if (owner != transactions) {
            accounts = new AccountService(transactions, new UserRepository());
            currentUser = new HeaderCurrentUser(accounts);
            owner = transactions;
        }
        return accounts;
    }

    public synchronized CurrentUser currentUser(TransactionManager transactions) {
        accounts(transactions);
        return currentUser;
    }
}
