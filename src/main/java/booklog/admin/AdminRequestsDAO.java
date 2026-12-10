package booklog.admin;

import java.io.StringReader;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import booklog.member.vo.MemberSession;
import booklog.shelf.dao.BookshelfDAO;
import booklog.util.DbConnection;

public final class AdminRequestsDAO {
    public enum Status {
        PENDING("대기"), APPROVED("승인"), REJECTED("반려");

        private final String label;

        Status(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    enum Result { SAVED, ALREADY_DECIDED, NOT_FOUND, ADMIN_UNAVAILABLE }

    public record RequestItem(long id, String title, String requester, String requestedAt, Status status) {
    }

    public record RequestDetail(RequestItem item, String author, String publisher, String isbn13, String reason,
                                Long coverFileId, Long bookId, String reviewer, String decisionReason, String decidedAt) {
    }

    public record BookMatch(long id, String title, String source, String isbn13) {
    }

    public record ReviewPage(RequestDetail detail, BookMatch duplicate) {
    }

    private static final String REQUEST_SUMMARY = """
            R.REQUEST_ID, R.TITLE, M.LOGIN_ID AS REQUESTER,
            TO_CHAR(R.REQUESTED_AT AT TIME ZONE 'Asia/Seoul', 'YYYY-MM-DD HH24:MI') AS REQUESTED_AT,
            COALESCE(V.RESULT_CODE, 'PENDING') AS REVIEW_STATUS
            """;
    private static final String REQUEST_TABLES = """
            FROM T_BOOK_REQUEST R
            JOIN T_MEMBER M ON M.MEMBER_ID = R.REQUESTER_ID
            LEFT JOIN T_BOOK_REQ_REVIEW V ON V.REQUEST_ID = R.REQUEST_ID
            """;

    private final BookshelfDAO shelves;

    AdminRequestsDAO(BookshelfDAO shelves) {
        this.shelves = shelves;
    }

    List<RequestItem> list(Status status) throws SQLException {
        String sql = "SELECT " + REQUEST_SUMMARY + REQUEST_TABLES + """
                WHERE (? IS NULL OR COALESCE(V.RESULT_CODE, 'PENDING') = ?)
                ORDER BY R.REQUESTED_AT DESC, R.REQUEST_ID DESC
                """;
        String code = status == null ? null : status.name();
        try (var connection = DbConnection.open(); var statement = connection.prepareStatement(sql)) {
            statement.setString(1, code);
            statement.setString(2, code);
            try (var rows = statement.executeQuery()) {
                List<RequestItem> requests = new ArrayList<>();
                while (rows.next()) {
                    requests.add(readItem(rows));
                }
                return List.copyOf(requests);
            }
        }
    }

    Optional<ReviewPage> reviewPage(long requestId) throws SQLException {
        try (var connection = DbConnection.open()) {
            Optional<RequestDetail> found = detail(connection, requestId);
            if (found.isEmpty()) {
                return Optional.empty();
            }
            RequestDetail request = found.get();
            BookMatch duplicate = request.item().status() == Status.PENDING
                    ? findDuplicate(connection, request.isbn13(), request.item().title(),
                            request.author(), request.publisher(), null).orElse(null)
                    : null;
            return Optional.of(new ReviewPage(request, duplicate));
        }
    }

    Result decide(MemberSession admin, long requestId, Status decision, String reason) throws SQLException {
        try (var connection = DbConnection.open()) {
            connection.setAutoCommit(false);
            try {
                Result result = decide(connection, admin, requestId, decision, reason);
                if (result == Result.SAVED) {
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

    private Result decide(Connection connection, MemberSession admin, long requestId, Status decision, String reason)
            throws SQLException {
        if (!AdminAccess.lockCurrentAdmin(connection, admin)) {
            return Result.ADMIN_UNAVAILABLE;
        }

        // Other shelf writes and withdrawal also lock the member first.
        Long requester = lockRequester(connection, requestId);
        if (requester == null || !lockRequest(connection, requestId, requester)) {
            return Result.NOT_FOUND;
        }
        RequestDetail request = detail(connection, requestId).orElseThrow();
        if (request.item().status() != Status.PENDING) {
            return Result.ALREADY_DECIDED;
        }

        Long bookId = null;
        if (decision == Status.APPROVED) {
            bookId = resolveBook(connection, request);
            if (!shelves.isOnShelf(connection, requester, bookId)) {
                long shelfId = shelves.insertShelfBook(connection, requester, bookId);
                shelves.insertFirstRound(connection, shelfId);
            }
        }
        recordDecision(connection, requestId, admin.memberId(), decision, reason, bookId);
        return Result.SAVED;
    }

    private static Long lockRequester(Connection connection, long requestId) throws SQLException {
        String sql = """
                SELECT M.MEMBER_ID
                FROM T_MEMBER M
                JOIN T_BOOK_REQUEST R ON R.REQUESTER_ID = M.MEMBER_ID
                WHERE R.REQUEST_ID = ? AND M.ROLE_CODE = 'MEMBER'
                FOR UPDATE OF M.MEMBER_ID
                """;
        try (var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, requestId);
            try (var rows = statement.executeQuery()) {
                return rows.next() ? rows.getLong(1) : null;
            }
        }
    }

    private static boolean lockRequest(Connection connection, long requestId, long requester) throws SQLException {
        try (var statement = connection.prepareStatement("""
                SELECT REQUEST_ID FROM T_BOOK_REQUEST WHERE REQUEST_ID = ? AND REQUESTER_ID = ? FOR UPDATE
                """)) {
            statement.setLong(1, requestId);
            statement.setLong(2, requester);
            try (var rows = statement.executeQuery()) {
                return rows.next();
            }
        }
    }

    private static Optional<RequestDetail> detail(Connection connection, long requestId) throws SQLException {
        String sql = "SELECT " + REQUEST_SUMMARY + """
                , R.AUTHOR, R.PUBLISHER, TRIM(R.ISBN13) AS ISBN13, R.REQUEST_REASON, R.COVER_FILE_ID,
                  V.BOOK_ID, A.LOGIN_ID AS REVIEWER, V.DECISION_REASON,
                  TO_CHAR(V.DECIDED_AT AT TIME ZONE 'Asia/Seoul', 'YYYY-MM-DD HH24:MI') AS DECIDED_AT
                """ + REQUEST_TABLES + """
                LEFT JOIN T_MEMBER A ON A.MEMBER_ID = V.ADMIN_ID
                WHERE R.REQUEST_ID = ?
                """;
        try (var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, requestId);
            try (var rows = statement.executeQuery()) {
                if (!rows.next()) {
                    return Optional.empty();
                }
                return Optional.of(new RequestDetail(readItem(rows), rows.getString("AUTHOR"),
                        rows.getString("PUBLISHER"), rows.getString("ISBN13"), rows.getString("REQUEST_REASON"),
                        rows.getObject("COVER_FILE_ID", Long.class), rows.getObject("BOOK_ID", Long.class),
                        rows.getString("REVIEWER"), rows.getString("DECISION_REASON"), rows.getString("DECIDED_AT")));
            }
        }
    }

    private static RequestItem readItem(ResultSet row) throws SQLException {
        return new RequestItem(row.getLong("REQUEST_ID"), row.getString("TITLE"), row.getString("REQUESTER"),
                row.getString("REQUESTED_AT"), Status.valueOf(row.getString("REVIEW_STATUS")));
    }

    static Optional<BookMatch> findDuplicate(Connection connection, String isbn13, String title, String author,
                                             String publisher, Long excludedBookId) throws SQLException {
        String sql = """
                SELECT B.BOOK_ID, COALESCE(B.TITLE, 'YES24 도서 #' || B.YES24_PRODUCT_ID) AS TITLE,
                       B.SOURCE_CODE, TRIM(B.ISBN13) AS ISBN13
                FROM T_BOOK B
                WHERE (? IS NULL OR B.BOOK_ID <> ?)
                  AND (B.ISBN13 = ? OR (
                      (? IS NULL OR B.ISBN13 IS NULL)
                      AND LOWER(TRIM(REGEXP_REPLACE(B.TITLE, '[[:space:]]+', ' ')))
                        = LOWER(TRIM(REGEXP_REPLACE(?, '[[:space:]]+', ' ')))
                      AND LOWER(TRIM(REGEXP_REPLACE(B.AUTHOR, '[[:space:]]+', ' ')))
                        = LOWER(TRIM(REGEXP_REPLACE(?, '[[:space:]]+', ' ')))
                      AND DECODE(LOWER(TRIM(REGEXP_REPLACE(B.PUBLISHER, '[[:space:]]+', ' '))),
                                 LOWER(TRIM(REGEXP_REPLACE(?, '[[:space:]]+', ' '))), 1, 0) = 1
                  ))
                ORDER BY CASE WHEN B.ISBN13 = ? THEN 0 ELSE 1 END, B.BOOK_ID
                FETCH FIRST 1 ROW ONLY
                """;
        try (var statement = connection.prepareStatement(sql)) {
            statement.setObject(1, excludedBookId, Types.BIGINT);
            statement.setObject(2, excludedBookId, Types.BIGINT);
            statement.setString(3, isbn13);
            statement.setString(4, isbn13);
            statement.setString(5, title);
            statement.setString(6, author);
            statement.setString(7, publisher);
            statement.setString(8, isbn13);
            try (var rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(new BookMatch(rows.getLong("BOOK_ID"), rows.getString("TITLE"),
                        rows.getString("SOURCE_CODE"), rows.getString("ISBN13"))) : Optional.empty();
            }
        }
    }

    private static long resolveBook(Connection connection, RequestDetail request) throws SQLException {
        // Serialize the duplicate check and insert with catalog edits and new external books.
        try (var statement = connection.createStatement()) {
            statement.execute("LOCK TABLE T_BOOK IN SHARE ROW EXCLUSIVE MODE");
        }
        Optional<BookMatch> match = findDuplicate(connection, request.isbn13(), request.item().title(),
                request.author(), request.publisher(), null);
        if (match.isPresent()) {
            return match.get().id();
        }
        try (var statement = connection.prepareStatement("""
                INSERT INTO T_BOOK (SOURCE_CODE, TITLE, AUTHOR, PUBLISHER, ISBN13, COVER_FILE_ID)
                VALUES ('MANUAL', ?, ?, ?, ?, ?)
                """, new String[] {"BOOK_ID"})) {
            statement.setString(1, request.item().title());
            statement.setString(2, request.author());
            statement.setString(3, request.publisher());
            statement.setString(4, request.isbn13());
            statement.setObject(5, request.coverFileId(), Types.BIGINT);
            statement.executeUpdate();
            try (var keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("The book insert did not return BOOK_ID.");
                }
                return keys.getLong(1);
            }
        }
    }

    private static void recordDecision(Connection connection, long requestId, long adminId, Status decision,
                                       String reason, Long bookId) throws SQLException {
        try (var statement = connection.prepareStatement("""
                INSERT INTO T_BOOK_REQ_REVIEW (REQUEST_ID, BOOK_ID, ADMIN_ID, RESULT_CODE, DECISION_REASON)
                VALUES (?, ?, ?, ?, ?)
                """); var reasonReader = new StringReader(reason)) {
            statement.setLong(1, requestId);
            statement.setObject(2, bookId, Types.BIGINT);
            statement.setLong(3, adminId);
            statement.setString(4, decision.name());
            statement.setClob(5, reasonReader, reason.length());
            statement.executeUpdate();
        }
    }
}
