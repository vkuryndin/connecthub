package org.connecthub.user;

import org.connecthub.TestDatabase;
import org.connecthub.config.DatabaseConfig;
import org.connecthub.user.AccountService;
import org.connecthub.user.persistence.UserEntity;
import org.connecthub.user.persistence.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledIfEnvironmentVariable(named = "RUN_INTEGRATION_TESTS", matches = "true")
class AccountServiceIntegrationTest {

    @Test
    void checksWhetherUserExists() throws Exception {
        try (var database = TestDatabase.open();
             var config = new DatabaseConfig(database.settings(), List.of(UserEntity.class))) {
            var accounts = new AccountService(config.transactions(), new UserRepository());

            assertTrue(accounts.exists("U1"));
            assertFalse(accounts.exists("U999999"));
            assertFalse(accounts.exists(" "));
        }
    }
}