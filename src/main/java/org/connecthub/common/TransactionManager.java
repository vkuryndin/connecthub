package org.connecthub.common;

import org.hibernate.Session;
import org.hibernate.SessionFactory;

import java.util.Objects;
import java.util.function.Function;

/** A transaction boundary for a complete business operation. */
public final class TransactionManager {
    private final SessionFactory sessionFactory;

    public TransactionManager(SessionFactory sessionFactory) {
        this.sessionFactory = Objects.requireNonNull(sessionFactory, "sessionFactory");
    }

    /**
     * Runs one complete operation in a new transaction. Hibernate owns the session lifecycle.
     * Pass the same session to every repository involved; nested calls open independent
     * transactions. Return a DTO or other fully initialized value before the session closes.
     */
    public <T> T execute(Function<Session, T> work) {
        Objects.requireNonNull(work, "work");
        return sessionFactory.fromTransaction(session -> {
            session.doWork(connection -> {
                try (var statement = connection.createStatement()) {
                    statement.execute("""
                            SELECT set_config('statement_timeout', '10s', true),
                                   set_config('lock_timeout', '5s', true),
                                   set_config('idle_in_transaction_session_timeout', '15s', true)
                            """);
                }
            });
            return work.apply(session);
        });
    }
}
