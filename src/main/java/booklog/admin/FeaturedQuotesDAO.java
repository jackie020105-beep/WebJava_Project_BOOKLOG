package booklog.admin;

import java.io.StringReader;
import java.sql.Connection;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

import booklog.member.vo.MemberSession;
import booklog.util.DbConnection;

public final class FeaturedQuotesDAO {
    static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final int PAGE_SIZE = 20;
    private static final String PUBLIC_QUOTE =
            "P.POST_KIND = 'QUOTE' AND P.VISIBILITY = 'NICKNAME' AND P.HIDDEN_FLAG = 'N'";
    private static final String QUOTE_FIELDS = """
            P.POST_ID, P.BODY, M.NICKNAME,
            COALESCE(B.TITLE, 'YES24 도서 #' || B.YES24_PRODUCT_ID) AS BOOK_TITLE
            """;
    private static final String QUOTE_JOINS = """
            FROM T_POST P
            JOIN T_SHELF S ON S.SHELF_ID = P.SHELF_ID
            JOIN T_MEMBER M ON M.MEMBER_ID = S.MEMBER_ID
            JOIN T_BOOK B ON B.BOOK_ID = S.BOOK_ID
            """;

    public record Candidate(long id, String body, String author, String bookTitle) {}
    public record Selection(long id, Candidate quote, String reason, boolean published) {}
    public record Panel(List<Selection> selected, List<Candidate> candidates, boolean hasNext) {}
    public enum Result { CHANGED, MISSING, ALREADY_CHANGED, FORBIDDEN }
    enum Action { SELECT, CANCEL }

    static LocalDate targetDate(String value, LocalDate defaultDate) {
        if (value == null || value.isBlank()) {
            return defaultDate;
        }
        if (!value.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) {
            throw new IllegalArgumentException("추천 날짜를 확인해 주세요.");
        }
        try {
            LocalDate parsed = LocalDate.parse(value);
            if (parsed.getYear() < 1) {
                throw new IllegalArgumentException("추천 날짜를 확인해 주세요.");
            }
            return parsed;
        } catch (DateTimeParseException error) {
            throw new IllegalArgumentException("추천 날짜를 확인해 주세요.", error);
        }
    }

    public Panel find(LocalDate date, String query, int page) throws SQLException {
        try (var conn = DbConnection.open()) {
            List<Selection> selected = findSelected(conn, date);
            List<Candidate> candidates = findCandidates(conn, date, query, page);
            boolean hasNext = candidates.size() > PAGE_SIZE;
            return new Panel(selected, List.copyOf(candidates.subList(0, Math.min(candidates.size(), PAGE_SIZE))),
                    hasNext);
        }
    }

    Result change(MemberSession admin, Action action, LocalDate date, long id, String reason) throws SQLException {
        try (var conn = DbConnection.open()) {
            conn.setAutoCommit(false);
            try {
                Result result = !AdminAccess.lockCurrentAdmin(conn, admin) ? Result.FORBIDDEN
                        : action == Action.SELECT ? select(conn, admin.memberId(), date, id, reason)
                        : cancel(conn, admin.memberId(), date, id, reason);
                if (result == Result.CHANGED) {
                    conn.commit();
                } else {
                    conn.rollback();
                }
                return result;
            } catch (SQLException | RuntimeException error) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackError) {
                    error.addSuppressed(rollbackError);
                }
                throw error;
            }
        }
    }

    private static List<Selection> findSelected(Connection conn, LocalDate date) throws SQLException {
        String sql = """
                SELECT %s, F.FEATURE_ID, F.SELECTION_REASON,
                       CASE WHEN F.PUBLISHED_AT <= SYSTIMESTAMP THEN 1 ELSE 0 END AS IS_PUBLISHED
                %s
                JOIN T_FEATURE F ON F.POST_ID = P.POST_ID
                WHERE %s AND F.FEATURE_KIND = 'QUOTE' AND F.TARGET_ON = ? AND F.CANCELED_AT IS NULL
                ORDER BY F.SELECTED_AT DESC, F.FEATURE_ID DESC
                """.formatted(QUOTE_FIELDS, QUOTE_JOINS, PUBLIC_QUOTE);

        try (var statement = conn.prepareStatement(sql)) {
            statement.setDate(1, Date.valueOf(date));
            try (var rows = statement.executeQuery()) {
                List<Selection> selections = new ArrayList<>();
                while (rows.next()) {
                    selections.add(new Selection(rows.getLong("FEATURE_ID"), candidate(rows),
                            rows.getString("SELECTION_REASON"), rows.getInt("IS_PUBLISHED") == 1));
                }
                return List.copyOf(selections);
            }
        }
    }

    private static List<Candidate> findCandidates(Connection conn, LocalDate date, String query, int page)
            throws SQLException {
        String sql = """
                WITH SEARCH_INPUT AS (SELECT LOWER(?) AS TERM FROM DUAL)
                SELECT %s
                %s
                CROSS JOIN SEARCH_INPUT Q
                WHERE %s AND NOT EXISTS (
                    SELECT 1 FROM T_FEATURE F WHERE F.POST_ID = P.POST_ID
                      AND F.FEATURE_KIND = 'QUOTE' AND F.TARGET_ON = ? AND F.CANCELED_AT IS NULL
                )
                  AND (Q.TERM IS NULL
                    OR INSTR(LOWER(DBMS_LOB.SUBSTR(P.BODY, 500, 1)), Q.TERM) > 0
                    OR INSTR(LOWER(B.TITLE), Q.TERM) > 0
                    OR INSTR(LOWER(B.YES24_PRODUCT_ID), Q.TERM) > 0
                    OR INSTR(LOWER(M.NICKNAME), Q.TERM) > 0)
                ORDER BY P.CREATED_AT DESC, P.POST_ID DESC
                OFFSET ? ROWS FETCH NEXT ? ROWS ONLY
                """.formatted(QUOTE_FIELDS, QUOTE_JOINS, PUBLIC_QUOTE);

        try (var statement = conn.prepareStatement(sql)) {
            statement.setString(1, query);
            statement.setDate(2, Date.valueOf(date));
            statement.setLong(3, (long) (page - 1) * PAGE_SIZE);
            statement.setInt(4, PAGE_SIZE + 1);
            try (var rows = statement.executeQuery()) {
                List<Candidate> candidates = new ArrayList<>(PAGE_SIZE + 1);
                while (rows.next()) {
                    candidates.add(candidate(rows));
                }
                return candidates;
            }
        }
    }

    private static Result select(Connection conn, long adminId, LocalDate date, long postId, String reason)
            throws SQLException {
        String lockPost = "SELECT P.POST_ID FROM T_POST P WHERE P.POST_ID = ? AND " + PUBLIC_QUOTE + " FOR UPDATE";
        try (var statement = conn.prepareStatement(lockPost)) {
            statement.setLong(1, postId);
            try (var rows = statement.executeQuery()) {
                if (!rows.next()) {
                    return Result.MISSING;
                }
            }
        }
        try (var insert = conn.prepareStatement("""
                INSERT INTO T_FEATURE (POST_ID, FEATURE_KIND, TARGET_ON, SELECTION_REASON, ADMIN_ID, PUBLISHED_AT)
                SELECT ?, 'QUOTE', ?, ?, ?, GREATEST(SYSTIMESTAMP, CAST(? AS TIMESTAMP WITH TIME ZONE))
                FROM DUAL
                WHERE NOT EXISTS (
                    SELECT 1 FROM T_FEATURE F WHERE F.POST_ID = ? AND F.FEATURE_KIND = 'QUOTE'
                      AND F.TARGET_ON = ? AND F.CANCELED_AT IS NULL
                )
                """); var body = new StringReader(reason)) {
            Date target = Date.valueOf(date);
            insert.setLong(1, postId);
            insert.setDate(2, target);
            insert.setClob(3, body, reason.length());
            insert.setLong(4, adminId);
            insert.setObject(5, date.atStartOfDay(SEOUL).toOffsetDateTime());
            insert.setLong(6, postId);
            insert.setDate(7, target);
            return insert.executeUpdate() == 1 ? Result.CHANGED : Result.ALREADY_CHANGED;
        }
    }

    private static Result cancel(Connection conn, long adminId, LocalDate date, long featureId, String reason)
            throws SQLException {
        try (var statement = conn.prepareStatement("""
                SELECT CANCELED_AT FROM T_FEATURE
                WHERE FEATURE_ID = ? AND FEATURE_KIND = 'QUOTE' AND TARGET_ON = ?
                FOR UPDATE
                """)) {
            statement.setLong(1, featureId);
            statement.setDate(2, Date.valueOf(date));
            try (var rows = statement.executeQuery()) {
                if (!rows.next()) {
                    return Result.MISSING;
                }
                if (rows.getObject("CANCELED_AT") != null) {
                    return Result.ALREADY_CHANGED;
                }
            }
        }
        try (var update = conn.prepareStatement("""
                UPDATE T_FEATURE SET CANCELED_AT = SYSTIMESTAMP, CANCELED_BY = ?, CANCEL_REASON = ?
                WHERE FEATURE_ID = ?
                """); var body = new StringReader(reason)) {
            update.setLong(1, adminId);
            if (reason.isEmpty()) {
                update.setNull(2, Types.CLOB);
            } else {
                update.setClob(2, body, reason.length());
            }
            update.setLong(3, featureId);
            if (update.executeUpdate() != 1) {
                throw new SQLException("Recommendation change was not saved");
            }
            return Result.CHANGED;
        }
    }

    private static Candidate candidate(ResultSet row) throws SQLException {
        return new Candidate(row.getLong("POST_ID"), row.getString("BODY"),
                row.getString("NICKNAME"), row.getString("BOOK_TITLE"));
    }
}
