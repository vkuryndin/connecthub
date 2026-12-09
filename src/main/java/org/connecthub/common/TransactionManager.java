package org.connecthub.common;

import org.hibernate.Session;
import org.hibernate.SessionFactory;

import java.util.Objects;
import java.util.function.Function;

/** A transaction boundary for a complete business operation. */
public final class TransactionManager {
    private final SessionFactory sessionFactory;

    public TransactionManager(SessionFactory sessionFactory) {
        this.sessionFactory = Objects.requireNonNull(sessionFactory);
    }

    /** Hibernate opens/closes the session and commits or rolls back the transaction. */
    public <T> T execute(Function<Session, T> work) {
        return sessionFactory.fromTransaction(Objects.requireNonNull(work));
    }
}
