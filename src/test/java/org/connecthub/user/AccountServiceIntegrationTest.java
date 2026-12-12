package org.connecthub.user;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.connecthub.TestDatabase;
import org.connecthub.common.exception.ServiceFailure;
import org.connecthub.config.DatabaseConfig;
import org.connecthub.user.dto.RegisteredUser;
import org.connecthub.user.dto.RegistrationRequest;
import org.connecthub.user.persistence.UserEntity;
import org.connecthub.user.persistence.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.slf4j.LoggerFactory;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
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

    @Test
    void insertsUserWithoutInviterAndReceivesId() throws Exception {
        try (var database = TestDatabase.open();
             var config = new DatabaseConfig(database.settings(), List.of(UserEntity.class))) {
            var repository = new UserRepository();

            var user = config.transactions().execute(
                    session -> repository.insert(session, "alice", "ALICE001", null));

            assertNotNull(user.getId());
            assertNull(user.getInviterId());

            var accounts = new AccountService(config.transactions(), repository);
            assertTrue(accounts.exists(user.getId()));
        }
    }

    @Test
    void registersWithInvitationAndStoresOwnCode() throws Exception {
        try (var database = TestDatabase.open();
             var config = new DatabaseConfig(database.settings(), List.of(UserEntity.class))) {
            var repository = new UserRepository();
            var accounts = new AccountService(config.transactions(), repository);

            var registered = accounts.register(
                    new RegistrationRequest("invited_alice", "DEMO0001"));

            assertEquals("U1", registered.inviterId());
            assertTrue(registered.referralCode().matches("[A-Z0-9]{8}"));

            var saved = config.transactions().execute(session ->
                    repository.findByReferralCode(session, registered.referralCode()).orElseThrow());

            assertEquals(registered.id(), saved.getId());
            assertEquals("invited_alice", saved.getLogin());
            assertEquals("U1", saved.getInviterId());
        }
    }

    @Test
    void registersWithoutInvitationAndRejectsDuplicateLogin() throws Exception {
        try (var database = TestDatabase.open();
             var config = new DatabaseConfig(database.settings(), List.of(UserEntity.class))) {
            var repository = new UserRepository();
            var accounts = new AccountService(config.transactions(), repository);

            var registered = accounts.register(new RegistrationRequest("plain_alice", null));
            assertNull(registered.inviterId());
            assertTrue(registered.referralCode().matches("[A-Z0-9]{8}"));

            var failure = assertThrows(ServiceFailure.class, () ->
                    accounts.register(new RegistrationRequest("plain_alice", registered.referralCode())));
            assertEquals(ServiceFailure.Reason.CONFLICT, failure.reason());

            var saved = config.transactions().execute(session ->
                    repository.findByReferralCode(session, registered.referralCode()).orElseThrow());

            assertEquals(registered.id(), saved.getId());
            assertNull(saved.getInviterId());
        }
    }

    @Test
    void rejectsUnknownInvitationWithoutCreatingUser() throws Exception {
        try (var database = TestDatabase.open();
             var config = new DatabaseConfig(database.settings(), List.of(UserEntity.class))) {
            var repository = new UserRepository();
            var accounts = new AccountService(config.transactions(), repository);

            var failure = assertThrows(ServiceFailure.class, () ->
                    accounts.register(new RegistrationRequest("rejected_alice", "ZZZZ9999")));
            assertEquals(ServiceFailure.Reason.INVALID_INPUT, failure.reason());

            boolean loginExists = config.transactions().execute(
                    session -> repository.existsByLogin(session, "rejected_alice"));
            assertFalse(loginExists);
        }
    }

    @Test
    void retriesWhenGeneratedReferralCodeAlreadyExists() throws Exception {
        try (var database = TestDatabase.open();
             var config = new DatabaseConfig(database.settings(), List.of(UserEntity.class))) {
            var repository = new UserRepository();
            var codes = List.of("DEMO0001", "DEMO0099").iterator();
            var accounts = new AccountService(config.transactions(), repository, codes::next);

            var logger = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
            var events = new ListAppender<ILoggingEvent>();
            events.start();
            logger.addAppender(events);
            RegisteredUser registered;
            try {
                registered = accounts.register(new RegistrationRequest("retry_alice", "DEMO0001"));
                // Воспроизводим конфликт в БД, если второй запрос прошёл предварительную проверку логина.
                assertThrows(org.hibernate.exception.ConstraintViolationException.class, () ->
                        config.transactions().execute(session ->
                                repository.insert(session, "retry_alice", "DEMO0098", null)));
            } finally {
                logger.detachAppender(events);
                events.stop();
            }
            for (var event : events.list) {
                assertFalse(event.getFormattedMessage().contains("DEMO0001"));
                assertFalse(event.getFormattedMessage().contains("retry_alice"));
            }

            assertEquals("DEMO0099", registered.referralCode());
            assertEquals("U1", registered.inviterId());
            assertFalse(codes.hasNext());

            var saved = config.transactions().execute(session ->
                    repository.findByReferralCode(session, "DEMO0099").orElseThrow());

            assertEquals(registered.id(), saved.getId());
            assertEquals("U1", saved.getInviterId());
        }
    }
}
