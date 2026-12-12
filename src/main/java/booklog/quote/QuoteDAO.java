package booklog.quote;

import java.io.StringReader;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import booklog.member.vo.MemberSession;
import booklog.shelf.dao.BookshelfDAO;
import booklog.util.DbConnection;

public final class QuoteDAO {
    public enum Feed { ALL, MINE, SAVED, BOOK }
    public enum Ranking { VIEWS, LIKES, TRENDING }
    public enum Reaction {
        LIKE("T_POST_LIKE"), SAVE("T_QUOTE_SAVE");

        private final String table;

        Reaction(String table) {
            this.table = table;
        }
    }

    public record Quote(long id, long shelfId, String bookTitle, String author, String body,
                        Integer pageNo, boolean own, boolean liked, boolean saved,
                        long views, long likes, int rank, String bookPath) {}

    public record FeaturedQuote(Quote quote, String reason) {}

    public record Source(long shelfId, String title) {}

    public static final class Missing extends RuntimeException {}

    private static final String PUBLIC = "P.POST_KIND = 'QUOTE' AND P.VISIBILITY = 'NICKNAME' AND P.HIDDEN_FLAG = 'N'";
    private static final String QUOTE_COLUMNS = """
            P.POST_ID, S.SHELF_ID, S.MEMBER_ID, B.BOOK_ID, B.SOURCE_CODE,
            B.YES24_PRODUCT_ID, B.TITLE, M.NICKNAME, P.BODY, P.PAGE_NO
            """;
    private static final String TABLES = """
            FROM T_POST P JOIN T_SHELF S ON S.SHELF_ID = P.SHELF_ID
            JOIN T_BOOK B ON B.BOOK_ID = S.BOOK_ID
            JOIN T_MEMBER M ON M.MEMBER_ID = S.MEMBER_ID
            """;
    private static final String COUNTS = """
            , (SELECT COUNT(*) FROM T_POST_VIEW V WHERE V.POST_ID = P.POST_ID) AS VIEW_COUNT
            , (SELECT COUNT(*) FROM T_POST_LIKE L WHERE L.POST_ID = P.POST_ID) AS LIKE_COUNT
            , CASE WHEN EXISTS (SELECT 1 FROM T_POST_LIKE L WHERE L.POST_ID = P.POST_ID AND L.MEMBER_ID = ?) THEN 1 ELSE 0 END AS LIKED
            , CASE WHEN EXISTS (SELECT 1 FROM T_QUOTE_SAVE T WHERE T.POST_ID = P.POST_ID AND T.MEMBER_ID = ?) THEN 1 ELSE 0 END AS SAVED
            """;

    private final BookshelfDAO shelves;

    public QuoteDAO(BookshelfDAO shelves) {
        this.shelves = shelves;
    }

    public List<Quote> list(long memberId, Feed feed, long bookId) throws SQLException {
        String filter = switch (feed) {
            case MINE -> " AND S.MEMBER_ID = ?";
            case SAVED -> " AND EXISTS (SELECT 1 FROM T_QUOTE_SAVE Q WHERE Q.POST_ID = P.POST_ID AND Q.MEMBER_ID = ?)";
            case BOOK -> " AND S.BOOK_ID = ?";
            case ALL -> "";
        };
        String order = feed == Feed.SAVED
                ? " ORDER BY (SELECT Q.SAVED_AT FROM T_QUOTE_SAVE Q WHERE Q.POST_ID = P.POST_ID AND Q.MEMBER_ID = ?) DESC, P.POST_ID DESC"
                : " ORDER BY P.CREATED_AT DESC, P.POST_ID DESC";
        String sql = "SELECT " + QUOTE_COLUMNS + COUNTS + ", 0 AS PLACE " + TABLES + " WHERE " + PUBLIC + filter + order;
        return switch (feed) {
            case ALL -> query(memberId, sql, memberId, memberId);
            case BOOK -> query(memberId, sql, memberId, memberId, bookId);
            case MINE -> query(memberId, sql, memberId, memberId, memberId);
            case SAVED -> query(memberId, sql, memberId, memberId, memberId, memberId);
        };
    }

    public List<FeaturedQuote> featured(long memberId, LocalDate date) throws SQLException {
        String sql = """
                SELECT %s %s, 0 AS PLACE, F.SELECTION_REASON
                %s
                JOIN T_FEATURE F ON F.POST_ID = P.POST_ID
                WHERE %s AND F.FEATURE_KIND = 'QUOTE' AND F.TARGET_ON = ?
                  AND F.CANCELED_AT IS NULL AND F.PUBLISHED_AT <= SYSTIMESTAMP
                ORDER BY F.SELECTED_AT DESC, F.FEATURE_ID DESC
                """.formatted(QUOTE_COLUMNS, COUNTS, TABLES, PUBLIC);
        try (var connection = DbConnection.open();
             var statement = bind(connection, sql, memberId, memberId, Date.valueOf(date));
             var rows = statement.executeQuery()) {
            List<FeaturedQuote> results = new ArrayList<>();
            while (rows.next()) {
                results.add(new FeaturedQuote(readQuote(rows, memberId), rows.getString("SELECTION_REASON")));
            }
            return List.copyOf(results);
        }
    }

    public List<Quote> rank(long memberId, Ranking ranking, OffsetDateTime cutoff) throws SQLException {
        String score = switch (ranking) {
            case VIEWS -> "COALESCE(V.CURRENT_COUNT, 0)";
            case LIKES -> "COALESCE(L.CURRENT_COUNT, 0)";
            case TRENDING -> """
                    COALESCE(V.CURRENT_COUNT, 0) - COALESCE(V.PREVIOUS_COUNT, 0)
                    + 10 * (COALESCE(L.CURRENT_COUNT, 0) - COALESCE(L.PREVIOUS_COUNT, 0))
                    """;
        };
        OffsetDateTime current = ranking == Ranking.TRENDING ? cutoff.minusHours(1)
                : cutoff.toLocalDate().atStartOfDay().atOffset(cutoff.getOffset());
        OffsetDateTime previous = ranking == Ranking.TRENDING ? cutoff.minusHours(2) : current;
        String sql = """
                WITH BOUNDS AS (
                    SELECT CAST(? AS TIMESTAMP WITH TIME ZONE) AS PREVIOUS_START,
                           CAST(? AS TIMESTAMP WITH TIME ZONE) AS CURRENT_START,
                           CAST(? AS TIMESTAMP WITH TIME ZONE) AS CUT_OFF FROM DUAL
                ), V AS (
                    SELECT E.POST_ID, COUNT(CASE WHEN E.VIEWED_AT >= B.CURRENT_START THEN 1 END) AS CURRENT_COUNT,
                           COUNT(CASE WHEN E.VIEWED_AT < B.CURRENT_START THEN 1 END) AS PREVIOUS_COUNT
                    FROM T_POST_VIEW E CROSS JOIN BOUNDS B
                    WHERE E.VIEWED_AT >= B.PREVIOUS_START AND E.VIEWED_AT < B.CUT_OFF GROUP BY E.POST_ID
                ), L AS (
                    SELECT E.POST_ID, COUNT(CASE WHEN E.LIKED_AT >= B.CURRENT_START THEN 1 END) AS CURRENT_COUNT,
                           COUNT(CASE WHEN E.LIKED_AT < B.CURRENT_START THEN 1 END) AS PREVIOUS_COUNT
                    FROM T_QUOTE_LIKE_INTERVAL E CROSS JOIN BOUNDS B
                    WHERE E.LIKED_AT >= B.PREVIOUS_START AND E.LIKED_AT < B.CUT_OFF
                      AND (E.UNLIKED_AT IS NULL OR E.UNLIKED_AT >= B.CUT_OFF)
                    GROUP BY E.POST_ID
                ), SCORES AS (
                    SELECT P.POST_ID, %s AS SCORE FROM T_POST P
                    LEFT JOIN V ON V.POST_ID = P.POST_ID LEFT JOIN L ON L.POST_ID = P.POST_ID
                    WHERE %s AND P.CREATED_AT < (SELECT CUT_OFF FROM BOUNDS)
                ), PLACES AS (
                    SELECT POST_ID, RANK() OVER (ORDER BY SCORE DESC) AS PLACE FROM SCORES %s
                )
                SELECT %s %s, R.PLACE %s JOIN PLACES R ON R.POST_ID = P.POST_ID
                WHERE R.PLACE <= 10 ORDER BY R.PLACE, P.CREATED_AT DESC, P.POST_ID DESC
                """.formatted(score, PUBLIC, ranking == Ranking.TRENDING ? "WHERE SCORE > 0" : "",
                        QUOTE_COLUMNS, COUNTS, TABLES);
        return query(memberId, sql, previous, current, cutoff, memberId, memberId);
    }

    public List<Source> sources(long memberId) throws SQLException {
        try (var connection = DbConnection.open();
             var statement = bind(connection, """
                     SELECT S.SHELF_ID, COALESCE(B.TITLE, 'YES24 도서 #' || B.YES24_PRODUCT_ID) AS TITLE
                     FROM T_SHELF S JOIN T_BOOK B ON B.BOOK_ID = S.BOOK_ID
                     WHERE S.MEMBER_ID = ? ORDER BY S.LAST_EDITED_AT DESC NULLS LAST, S.SHELF_ID DESC
                     """, memberId);
             var rows = statement.executeQuery()) {
            List<Source> sources = new ArrayList<>();
            while (rows.next()) {
                sources.add(new Source(rows.getLong("SHELF_ID"), rows.getString("TITLE")));
            }
            return sources;
        }
    }

    public Optional<Quote> own(long memberId, long id) throws SQLException {
        return query(memberId, "SELECT " + QUOTE_COLUMNS + COUNTS + ", 0 AS PLACE " + TABLES
                + " WHERE " + PUBLIC + " AND P.POST_ID = ? AND S.MEMBER_ID = ?", memberId, memberId, id, memberId)
                .stream().findFirst();
    }

    public void save(MemberSession member, Long id, long shelfId, String body, Integer pageNo) throws SQLException {
        write(member, connection -> {
            if (id != null) {
                if (change(connection, """
                        UPDATE T_POST P SET BODY = ?, PAGE_NO = ?, UPDATED_AT = SYSTIMESTAMP
                        WHERE P.POST_ID = ? AND %s AND EXISTS (
                            SELECT 1 FROM T_SHELF S WHERE S.SHELF_ID = P.SHELF_ID AND S.MEMBER_ID = ?
                        )
                        """.formatted(PUBLIC), new StringReader(body), pageNo, id, member.memberId()) != 1) {
                    throw new Missing();
                }
            } else if (change(connection, """
                    INSERT INTO T_POST(SHELF_ID, POST_KIND, VISIBILITY, BODY, PAGE_NO)
                    SELECT S.SHELF_ID, 'QUOTE', 'NICKNAME', ?, ? FROM T_SHELF S
                    WHERE S.SHELF_ID = ? AND S.MEMBER_ID = ?
                    """, new StringReader(body), pageNo, shelfId, member.memberId()) != 1) {
                throw new Missing();
            }
            return null;
        });
    }

    public void delete(MemberSession member, long id) throws SQLException {
        write(member, connection -> {
            String sql = "DELETE FROM T_POST P WHERE P.POST_ID = ? AND " + PUBLIC
                    + " AND EXISTS (SELECT 1 FROM T_SHELF S WHERE S.SHELF_ID = P.SHELF_ID AND S.MEMBER_ID = ?)";
            if (change(connection, sql, id, member.memberId()) != 1) {
                throw new Missing();
            }
            return null;
        });
    }

    public void react(MemberSession member, long id, Reaction reaction, boolean enable) throws SQLException {
        write(member, connection -> {
            String sql = "SELECT P.POST_ID FROM T_POST P WHERE P.POST_ID = ? AND " + PUBLIC + " FOR UPDATE";
            try (var statement = bind(connection, sql, id); var rows = statement.executeQuery()) {
                if (!rows.next()) {
                    throw new Missing();
                }
            }
            if (enable) {
                int added = change(connection, """
                        MERGE INTO %s R USING (SELECT ? AS POST_ID, ? AS MEMBER_ID FROM DUAL) N
                        ON (R.POST_ID = N.POST_ID AND R.MEMBER_ID = N.MEMBER_ID)
                        WHEN NOT MATCHED THEN INSERT (POST_ID, MEMBER_ID) VALUES (N.POST_ID, N.MEMBER_ID)
                        """.formatted(reaction.table), id, member.memberId());
                if (reaction == Reaction.LIKE && added == 1) {
                    change(connection, """
                            INSERT INTO T_QUOTE_LIKE_INTERVAL (POST_ID, MEMBER_ID, LIKED_AT)
                            SELECT POST_ID, MEMBER_ID, LIKED_AT FROM T_POST_LIKE WHERE POST_ID = ? AND MEMBER_ID = ?
                            """, id, member.memberId());
                }
            } else {
                int removed = change(connection, "DELETE FROM " + reaction.table + " WHERE POST_ID = ? AND MEMBER_ID = ?",
                        id, member.memberId());
                if (reaction == Reaction.LIKE && removed == 1 && change(connection, """
                        UPDATE T_QUOTE_LIKE_INTERVAL SET UNLIKED_AT = SYSTIMESTAMP
                        WHERE POST_ID = ? AND MEMBER_ID = ? AND UNLIKED_AT IS NULL
                        """, id, member.memberId()) != 1) {
                    throw new SQLException("Active quote like interval is missing");
                }
            }
            return null;
        });
    }

    public String recordView(MemberSession member, long id) throws SQLException {
        return write(member, connection -> {
            String path;
            try (var statement = bind(connection, "SELECT B.BOOK_ID, B.SOURCE_CODE, B.YES24_PRODUCT_ID " + TABLES
                    + " WHERE P.POST_ID = ? AND " + PUBLIC + " FOR UPDATE OF P.POST_ID", id);
                 var rows = statement.executeQuery()) {
                if (!rows.next()) {
                    throw new Missing();
                }
                path = bookPath(rows);
            }
            change(connection, "INSERT INTO T_POST_VIEW(POST_ID) VALUES (?)", id);
            return path;
        });
    }

    private List<Quote> query(long memberId, String sql, Object... parameters) throws SQLException {
        try (var connection = DbConnection.open();
             var statement = bind(connection, sql, parameters);
             var rows = statement.executeQuery()) {
            List<Quote> result = new ArrayList<>();
            while (rows.next()) {
                result.add(readQuote(rows, memberId));
            }
            return List.copyOf(result);
        }
    }

    private static Quote readQuote(ResultSet rows, long memberId) throws SQLException {
        String title = rows.getString("TITLE");
        if (title == null) {
            title = "YES24 도서 #" + rows.getString("YES24_PRODUCT_ID");
        }
        return new Quote(rows.getLong("POST_ID"), rows.getLong("SHELF_ID"), title,
                rows.getString("NICKNAME"), rows.getString("BODY"), rows.getObject("PAGE_NO", Integer.class),
                rows.getLong("MEMBER_ID") == memberId, rows.getInt("LIKED") != 0, rows.getInt("SAVED") != 0,
                rows.getLong("VIEW_COUNT"), rows.getLong("LIKE_COUNT"), rows.getInt("PLACE"), bookPath(rows));
    }

    private static String bookPath(ResultSet rows) throws SQLException {
        String itemId = rows.getString("YES24_PRODUCT_ID");
        return "YES24".equals(rows.getString("SOURCE_CODE")) && itemId != null && itemId.matches("[1-9][0-9]{0,18}")
                ? "/publicBook.do?itemId=" + itemId : "/registeredBook.do?bookId=" + rows.getLong("BOOK_ID");
    }

    private <T> T write(MemberSession member, Operation<T> operation) throws SQLException {
        try (var connection = DbConnection.open()) {
            connection.setAutoCommit(false);
            try {
                if (!shelves.lockActiveMember(connection, member)) {
                    throw new Missing();
                }
                T result = operation.run(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException error) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackError) {
                    error.addSuppressed(rollbackError);
                }
                throw error;
            }
        }
    }

    private static int change(Connection connection, String sql, Object... values) throws SQLException {
        try (var statement = bind(connection, sql, values)) {
            return statement.executeUpdate();
        }
    }

    private static PreparedStatement bind(Connection connection, String sql, Object... values) throws SQLException {
        PreparedStatement statement = connection.prepareStatement(sql);
        try {
            for (int index = 0; index < values.length; index++) {
                Object value = values[index];
                if (value instanceof StringReader body) {
                    statement.setClob(index + 1, body);
                } else if (value == null) {
                    statement.setNull(index + 1, Types.NUMERIC);
                } else {
                    statement.setObject(index + 1, value);
                }
            }
            return statement;
        } catch (SQLException error) {
            try {
                statement.close();
            } catch (SQLException closeError) {
                error.addSuppressed(closeError);
            }
            throw error;
        }
    }

    @FunctionalInterface
    private interface Operation<T> {
        T run(Connection connection) throws SQLException;
    }
}
