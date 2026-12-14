package org.connecthub.common;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.Test;

import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

// Session and SessionFactory are Mockito mocks, not open Hibernate resources.
@SuppressWarnings("resource")
class TransactionManagerTest {
    @Test
    void delegatesWorkToHibernateAndReturnsResult() {
        var factory = mock(SessionFactory.class);
        var session = mock(Session.class);
        Function<Session, String> work = current -> {
            assertSame(session, current);
            return "result";
        };
        when(factory.fromTransaction(any())).thenAnswer(invocation -> invocation.<Function<Session, String>>getArgument(0).apply(session));
        assertEquals("result", new TransactionManager(factory).execute(work));
        verify(factory).fromTransaction(any());
        verify(session).doWork(any());
        verifyNoMoreInteractions(factory);
    }

    @Test
    void propagatesTransactionFailureUnchanged() {
        var factory = mock(SessionFactory.class);
        Function<Session, String> work = session -> "result";
        var failure = new IllegalStateException("database failure");
        when(factory.fromTransaction(any())).thenThrow(failure);
        assertSame(failure, assertThrows(IllegalStateException.class,
                () -> new TransactionManager(factory).execute(work)));
    }

    @Test
    void rejectsNullFactory() {
        assertThrows(NullPointerException.class, () -> new TransactionManager(null));
    }

    @Test
    void rejectsNullWorkWithoutOpeningTransaction() {
        var factory = mock(SessionFactory.class);
        assertThrows(NullPointerException.class, () -> new TransactionManager(factory).execute(null));
        verifyNoInteractions(factory);
    }
}
