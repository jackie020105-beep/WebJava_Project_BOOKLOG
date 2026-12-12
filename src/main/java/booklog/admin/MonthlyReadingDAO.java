package booklog.admin;

import java.sql.Connection;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

import booklog.member.vo.MemberSession;
import booklog.reading.MonthlyReadingSchedule;
import booklog.util.DbConnection;

public final class MonthlyReadingDAO {
    private static final int PAGE_SIZE = 20;
    private static final String PUBLIC_NOTE = """
            P.POST_KIND IN ('DAILY', 'FINAL') AND P.HIDDEN_FLAG = 'N'
                AND P.VISIBILITY IN ('ANONYMOUS', 'NICKNAME')
            """;
    private static final String FIELDS = """
            P.POST_ID, P.POST_KIND, P.BODY,
            CASE WHEN P.VISIBILITY = 'ANONYMOUS' THEN '익명' ELSE M.NICKNAME END AS AUTHOR,
            TO_CHAR(P.CREATED_AT AT TIME ZONE 'Asia/Seoul', 'YYYY-MM-DD') AS CREATED_LABEL,
            COALESCE(B.TITLE, 'YES24 도서 #' || B.YES24_PRODUCT_ID) AS BOOK_TITLE
            """;
    private static final String JOINS = """
            JOIN T_SHELF S ON S.SHELF_ID = P.SHELF_ID
            JOIN T_MEMBER M ON M.MEMBER_ID = S.MEMBER_ID
            JOIN T_BOOK B ON B.BOOK_ID = S.BOOK_ID
            """;

    public record Candidate(long postId, String kind, String author, String body, String created, String title) {}
    public record Selection(long id, Long postId, String reason, boolean visible, boolean published, boolean canceled,
                            String publishedOn) {
        public boolean active() { return postId != null && !canceled; }
    }
    public record Panel(Selection selection, List<Candidate> candidates, boolean hasNext) {}
    enum Action { SELECT, PUBLISH, CANCEL }
    enum Result { CHANGED, MISSING, CONFLICT, CLOSED, FORBIDDEN }

    Panel find(YearMonth month, int page, boolean review) throws SQLException {
        try (var connection = DbConnection.open()) {
            var selection = selection(connection, month);
            List<Candidate> candidates = review ? candidates(connection, month, page) : List.of();
            boolean more = candidates.size() > PAGE_SIZE;
            return new Panel(selection, List.copyOf(candidates.subList(0, Math.min(candidates.size(), PAGE_SIZE))), more);
        }
    }

    Result change(MemberSession admin, Action action, YearMonth month, long id, String reason, ZonedDateTime now)
            throws SQLException {
        if (action == Action.SELECT && !MonthlyReadingSchedule.canSelect(month, now.toLocalDate())
                || action == Action.PUBLISH && !MonthlyReadingSchedule.canPublish(month, now.toLocalDate())) {
            return Result.CLOSED;
        }
        try (var connection = DbConnection.open()) {
            connection.setAutoCommit(false);
            try {
                if (!AdminAccess.lockCurrentAdmin(connection, admin)) {
                    connection.rollback();
                    return Result.FORBIDDEN;
                }
                Result result = switch (action) {
                    case SELECT -> select(connection, month, id, reason, admin.memberId(), now.toOffsetDateTime());
                    case PUBLISH -> publish(connection, month, id, now.toOffsetDateTime());
                    case CANCEL -> cancel(connection, month, id, reason, admin.memberId(), now.toOffsetDateTime());
                };
                if (result == Result.CHANGED) {
                    connection.commit();
                } else {
                    connection.rollback();
                }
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

    private static Selection selection(Connection connection, YearMonth month) throws SQLException {
        String sql = """
                SELECT F.FEATURE_ID, F.POST_ID, F.SELECTION_REASON, F.PUBLISHED_AT, F.CANCELED_AT,
                    TO_CHAR(F.PUBLISHED_AT AT TIME ZONE 'Asia/Seoul', 'YYYY-MM-DD') AS PUBLISHED_LABEL,
                    CASE WHEN %s THEN 1 ELSE 0 END AS IS_VISIBLE
                FROM T_FEATURE F LEFT JOIN T_POST P ON F.POST_ID = P.POST_ID
                WHERE F.FEATURE_KIND = 'MONTHLY_NOTE' AND F.TARGET_ON = ?
                ORDER BY CASE WHEN F.CANCELED_AT IS NULL AND F.POST_ID IS NOT NULL THEN 0 ELSE 1 END,
                    F.FEATURE_ID DESC FETCH FIRST 1 ROW ONLY
                """.formatted(PUBLIC_NOTE);
        try (var statement = connection.prepareStatement(sql)) {
            statement.setDate(1, targetDate(month));
            try (var rows = statement.executeQuery()) {
                return rows.next() ? new Selection(rows.getLong("FEATURE_ID"), rows.getObject("POST_ID", Long.class),
                        rows.getString("SELECTION_REASON"), rows.getInt("IS_VISIBLE") == 1,
                        rows.getObject("PUBLISHED_AT", OffsetDateTime.class) != null,
                        rows.getObject("CANCELED_AT", OffsetDateTime.class) != null,
                        rows.getString("PUBLISHED_LABEL")) : null;
            }
        }
    }

    private static List<Candidate> candidates(Connection connection, YearMonth month, int page) throws SQLException {
        String sql = """
                SELECT %s FROM T_POST P %s
                WHERE %s AND P.CREATED_AT >= ? AND P.CREATED_AT < ?
                ORDER BY P.CREATED_AT DESC, P.POST_ID DESC
                OFFSET ? ROWS FETCH NEXT ? ROWS ONLY
                """.formatted(FIELDS, JOINS, PUBLIC_NOTE);
        try (var statement = connection.prepareStatement(sql)) {
            statement.setObject(1, startOf(month));
            statement.setObject(2, startOf(month.plusMonths(1)));
            statement.setLong(3, (page - 1L) * PAGE_SIZE);
            statement.setInt(4, PAGE_SIZE + 1);
            try (var rows = statement.executeQuery()) {
                List<Candidate> result = new ArrayList<>();
                while (rows.next()) {
                    result.add(candidate(rows));
                }
                return result;
            }
        }
    }

    private static Candidate candidate(ResultSet rows) throws SQLException {
        return new Candidate(rows.getLong("POST_ID"), rows.getString("POST_KIND"), rows.getString("AUTHOR"),
                rows.getString("BODY"), rows.getString("CREATED_LABEL"), rows.getString("BOOK_TITLE"));
    }

    private static Result select(Connection connection, YearMonth month, long postId, String reason, long adminId,
                                 OffsetDateTime now) throws SQLException {
        if (!lockCandidate(connection, month, postId)) {
            return Result.MISSING;
        }
        try (var statement = connection.prepareStatement("""
                INSERT INTO T_FEATURE (POST_ID, FEATURE_KIND, TARGET_ON, SELECTION_REASON, ADMIN_ID, SELECTED_AT)
                VALUES (?, 'MONTHLY_NOTE', ?, ?, ?, ?)
                """)) {
            statement.setLong(1, postId);
            statement.setDate(2, targetDate(month));
            statement.setCharacterStream(3, new java.io.StringReader(reason), reason.length());
            statement.setLong(4, adminId);
            statement.setObject(5, now);
            statement.executeUpdate();
            return Result.CHANGED;
        } catch (SQLException error) {
            if (error.getErrorCode() == 1) {
                return Result.CONFLICT;
            }
            throw error;
        }
    }

    private static Result publish(Connection connection, YearMonth month, long featureId, OffsetDateTime now)
            throws SQLException {
        Long postId;
        try (var statement = connection.prepareStatement("""
                SELECT POST_ID FROM T_FEATURE
                WHERE FEATURE_ID = ? AND TARGET_ON = ? AND FEATURE_KIND = 'MONTHLY_NOTE' AND CANCELED_AT IS NULL
                """)) {
            statement.setLong(1, featureId);
            statement.setDate(2, targetDate(month));
            try (var row = statement.executeQuery()) {
                postId = row.next() ? row.getObject(1, Long.class) : null;
            }
        }
        if (postId == null || !lockCandidate(connection, month, postId)) {
            return Result.MISSING;
        }
        try (var statement = connection.prepareStatement("""
                UPDATE T_FEATURE SET PUBLISHED_AT = ?
                WHERE FEATURE_ID = ? AND POST_ID = ? AND TARGET_ON = ? AND FEATURE_KIND = 'MONTHLY_NOTE'
                    AND CANCELED_AT IS NULL AND PUBLISHED_AT IS NULL
                """)) {
            statement.setObject(1, now);
            statement.setLong(2, featureId);
            statement.setLong(3, postId);
            statement.setDate(4, targetDate(month));
            return statement.executeUpdate() == 1 ? Result.CHANGED : Result.CONFLICT;
        }
    }

    private static Result cancel(Connection connection, YearMonth month, long featureId, String reason, long adminId,
                                 OffsetDateTime now) throws SQLException {
        try (var statement = connection.prepareStatement("""
                UPDATE T_FEATURE SET CANCELED_AT = ?, CANCELED_BY = ?, CANCEL_REASON = ?
                WHERE FEATURE_ID = ? AND TARGET_ON = ? AND FEATURE_KIND = 'MONTHLY_NOTE'
                    AND CANCELED_AT IS NULL
                """)) {
            statement.setObject(1, now);
            statement.setLong(2, adminId);
            statement.setCharacterStream(3, new java.io.StringReader(reason), reason.length());
            statement.setLong(4, featureId);
            statement.setDate(5, targetDate(month));
            return statement.executeUpdate() == 1 ? Result.CHANGED : Result.CONFLICT;
        }
    }

    private static boolean lockCandidate(Connection connection, YearMonth month, long postId) throws SQLException {
        String sql = """
                SELECT P.POST_ID FROM T_POST P
                WHERE P.POST_ID = ? AND %s AND P.CREATED_AT >= ? AND P.CREATED_AT < ?
                FOR UPDATE
                """.formatted(PUBLIC_NOTE);
        try (var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, postId);
            statement.setObject(2, startOf(month));
            statement.setObject(3, startOf(month.plusMonths(1)));
            try (var row = statement.executeQuery()) {
                return row.next();
            }
        }
    }

    private static Date targetDate(YearMonth month) {
        return Date.valueOf(month.atDay(1));
    }

    private static OffsetDateTime startOf(YearMonth month) {
        return month.atDay(1).atStartOfDay(MonthlyReadingSchedule.SEOUL).toOffsetDateTime();
    }
}
