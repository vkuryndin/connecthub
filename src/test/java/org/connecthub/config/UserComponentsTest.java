package org.connecthub.config;

import org.connecthub.common.TransactionManager;
import org.connecthub.user.config.UserComponents;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class UserComponentsTest {
    @Test
    void reusesComponentsWithinOneApplicationAndRebuildsForNewTransactions() {
        var users = new UserComponents();
        var tx = mock(TransactionManager.class);
        var accounts = users.accounts(tx);
        var current = users.currentUser(tx);
        assertSame(accounts, users.accounts(tx));
        assertSame(current, users.currentUser(tx));
        var other = mock(TransactionManager.class);
        assertNotSame(accounts, users.accounts(other));
        assertNotSame(current, users.currentUser(other));
    }
}
