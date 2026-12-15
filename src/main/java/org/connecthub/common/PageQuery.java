package org.connecthub.common;

import jakarta.persistence.Tuple;
import org.hibernate.Session;

import java.util.Map;
import java.util.function.Function;

/** Одна команда PostgreSQL читает количество и страницу из одного снимка данных. */
public final class PageQuery {
    private PageQuery() {}

    // LEFT JOIN сохраняет total даже за последней страницей. Для пустой страницы id будет NULL.
    // NOT MATERIALIZED позволяет планировать подсчёт и выборку по индексу независимо.
    private static final String SQL = """
            with matches as not materialized (%s)
            select totals.total, p.*
            from (select count(*) as total from matches) totals
            left join (select * from matches order by id limit :pageSize offset :pageOffset) p on true
            order by p.id
            """;

    /** Запрос репозитория должен возвращать уникальный непустой id. Значения передаются параметрами. */
    public static <T> Page<T> fetch(Session session, PageRequest page, String select,
                                    Map<String, String> parameters, Function<Tuple, T> mapper) {
        var query = session.createNativeQuery(SQL.formatted(select), Tuple.class)
                .setParameter("pageSize", page.size())
                .setParameter("pageOffset", page.offset());
        parameters.forEach(query::setParameter);
        var rows = query.getResultList();
        long total = rows.get(0).get("total", Long.class);
        var items = rows.stream().filter(row -> row.get("id") != null).map(mapper).toList();
        return page.result(items, total);
    }
}
