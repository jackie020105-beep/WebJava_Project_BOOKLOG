package booklog.book.dao;

import java.io.IOException;
import java.io.StringReader;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import booklog.book.service.BookCoverStorage;
import booklog.book.service.BookCoverStorage.Cover;
import booklog.book.vo.BookRequestInput;
import booklog.member.vo.MemberSession;
import booklog.util.DbConnection;

public final class BookRequestDAO {
    public record RequestRow(long id, String title, String author, String requestedAt,
                             String status, String decisionReason, boolean hasCover) {
        public String statusLabel() {
            return switch (status) {
                case "APPROVED" -> "승인";
                case "REJECTED" -> "반려";
                default -> "대기";
            };
        }
    }

    public record CoverFile(String storageKey, String mimeType, long size) {
    }

    public record ApprovedBook(long bookId, Long shelfId, String yes24ItemId, String title, String author,
                               String publisher, String isbn, String summary, String coverUrl, boolean hasLocalCover) {
    }

    public List<RequestRow> findOwn(long memberId) throws SQLException {
        String sql = """
                SELECT R.REQUEST_ID, R.TITLE, R.AUTHOR, R.COVER_FILE_ID,
                       TO_CHAR(R.REQUESTED_AT AT TIME ZONE 'Asia/Seoul', 'YYYY-MM-DD HH24:MI') AS REQUESTED_LABEL,
                       COALESCE(V.RESULT_CODE, 'PENDING') AS REQUEST_STATUS, V.DECISION_REASON
                FROM T_BOOK_REQUEST R
                LEFT JOIN T_BOOK_REQ_REVIEW V ON V.REQUEST_ID = R.REQUEST_ID
                WHERE R.REQUESTER_ID = ?
                ORDER BY R.REQUESTED_AT DESC, R.REQUEST_ID DESC
                """;
        try (var connection = DbConnection.open(); var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, memberId);
            try (var rows = statement.executeQuery()) {
                List<RequestRow> requests = new ArrayList<>();
                while (rows.next()) {
                    requests.add(new RequestRow(rows.getLong("REQUEST_ID"), rows.getString("TITLE"),
                            rows.getString("AUTHOR"), rows.getString("REQUESTED_LABEL"),
                            rows.getString("REQUEST_STATUS"), rows.getString("DECISION_REASON"),
                            rows.getObject("COVER_FILE_ID") != null));
                }
                return List.copyOf(requests);
            }
        }
    }

    public Optional<BookRequestInput> findOwnRejected(long memberId, long requestId) throws SQLException {
        String sql = """
                SELECT R.TITLE, R.AUTHOR, R.PUBLISHER, R.ISBN13, R.REQUEST_REASON
                FROM T_BOOK_REQUEST R
                JOIN T_BOOK_REQ_REVIEW V ON V.REQUEST_ID = R.REQUEST_ID
                WHERE R.REQUESTER_ID = ? AND R.REQUEST_ID = ? AND V.RESULT_CODE = 'REJECTED'
                """;
        try (var connection = DbConnection.open(); var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, memberId);
            statement.setLong(2, requestId);
            try (var rows = statement.executeQuery()) {
                if (!rows.next()) {
                    return Optional.empty();
                }
                return Optional.of(new BookRequestInput(rows.getString("TITLE"), rows.getString("AUTHOR"),
                        rows.getString("PUBLISHER"), rows.getString("ISBN13"), rows.getString("REQUEST_REASON")));
            }
        }
    }

    public boolean insert(MemberSession member, Long priorRequestId, BookRequestInput input, Cover cover)
            throws SQLException, IOException {
        String sql = """
                INSERT INTO T_BOOK_REQUEST
                    (REQUESTER_ID, PRIOR_REQUEST_ID, TITLE, AUTHOR, PUBLISHER, ISBN13, REQUEST_REASON, COVER_FILE_ID)
                SELECT M.MEMBER_ID, ?, ?, ?, ?, ?, ?, ?
                FROM T_MEMBER M
                WHERE M.MEMBER_ID = ? AND M.AUTH_VERSION = ?
                  AND M.ROLE_CODE = 'MEMBER' AND M.ACCOUNT_STATUS = 'ACTIVE'
                  AND (? IS NULL OR EXISTS (
                      SELECT 1 FROM T_BOOK_REQUEST R
                      JOIN T_BOOK_REQ_REVIEW V ON V.REQUEST_ID = R.REQUEST_ID
                      WHERE R.REQUEST_ID = ? AND R.REQUESTER_ID = M.MEMBER_ID
                        AND V.RESULT_CODE = 'REJECTED'
                  ))
                """;

        try (var connection = DbConnection.open()) {
            connection.setAutoCommit(false);
            try {
                // Withdrawal collects request covers while holding the same member row.
                if (!lockRequester(connection, member)) {
                    connection.rollback();
                    return false;
                }
                Long coverId = cover == null ? null : insertCover(connection, cover);
                try (var statement = connection.prepareStatement(sql); var reason = new StringReader(input.reason())) {
                    statement.setObject(1, priorRequestId, Types.BIGINT);
                    statement.setString(2, input.title());
                    statement.setString(3, input.author());
                    statement.setString(4, input.publisher());
                    statement.setString(5, input.isbn13());
                    statement.setClob(6, reason, input.reason().length());
                    statement.setObject(7, coverId, Types.BIGINT);
                    statement.setLong(8, member.memberId());
                    statement.setLong(9, member.authVersion());
                    statement.setObject(10, priorRequestId, Types.BIGINT);
                    statement.setObject(11, priorRequestId, Types.BIGINT);
                    if (statement.executeUpdate() != 1) {
                        connection.rollback();
                        return false;
                    }
                }
                if (cover != null) {
                    BookCoverStorage.write(cover);
                }
                connection.commit();
                return true;
            } catch (SQLException | IOException | RuntimeException error) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackError) {
                    error.addSuppressed(rollbackError);
                }
                throw error;
            }
        }
    }

    private static boolean lockRequester(Connection connection, MemberSession member) throws SQLException {
        try (var statement = connection.prepareStatement("""
                SELECT MEMBER_ID FROM T_MEMBER
                WHERE MEMBER_ID = ? AND AUTH_VERSION = ?
                  AND ROLE_CODE = 'MEMBER' AND ACCOUNT_STATUS = 'ACTIVE'
                FOR UPDATE
                """)) {
            statement.setLong(1, member.memberId());
            statement.setLong(2, member.authVersion());
            try (var row = statement.executeQuery()) {
                return row.next();
            }
        }
    }

    private static long insertCover(Connection connection, Cover cover) throws SQLException {
        String sql = "INSERT INTO T_LOCAL_FILE (STORAGE_KEY, MIME_TYPE, BYTE_SIZE) VALUES (?, ?, ?)";
        try (var statement = connection.prepareStatement(sql, new String[] {"FILE_ID"})) {
            statement.setString(1, cover.storageKey());
            statement.setString(2, cover.mimeType());
            statement.setInt(3, cover.bytes().length);
            statement.executeUpdate();
            try (var keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("Cover file ID was not generated");
                }
                return keys.getLong(1);
            }
        }
    }

    public Optional<CoverFile> findCover(long requestId, long memberId, boolean admin) throws SQLException {
        String sql = """
                SELECT F.STORAGE_KEY, F.MIME_TYPE, F.BYTE_SIZE
                FROM T_BOOK_REQUEST R
                JOIN T_LOCAL_FILE F ON F.FILE_ID = R.COVER_FILE_ID
                WHERE R.REQUEST_ID = ? AND (R.REQUESTER_ID = ? OR ? = 1)
                """;
        try (var connection = DbConnection.open(); var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, requestId);
            statement.setLong(2, memberId);
            statement.setInt(3, admin ? 1 : 0);
            try (var rows = statement.executeQuery()) {
                return readCover(rows);
            }
        }
    }

    public Optional<CoverFile> findBookCover(long bookId) throws SQLException {
        String sql = """
                SELECT F.STORAGE_KEY, F.MIME_TYPE, F.BYTE_SIZE
                FROM T_BOOK B
                JOIN T_LOCAL_FILE F ON F.FILE_ID = B.COVER_FILE_ID
                WHERE B.BOOK_ID = ?
                """;
        try (var connection = DbConnection.open(); var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, bookId);
            try (var rows = statement.executeQuery()) {
                return readCover(rows);
            }
        }
    }

    private static Optional<CoverFile> readCover(ResultSet rows) throws SQLException {
        if (!rows.next()) {
            return Optional.empty();
        }
        return Optional.of(new CoverFile(rows.getString("STORAGE_KEY"), rows.getString("MIME_TYPE"),
                rows.getLong("BYTE_SIZE")));
    }

    public Optional<ApprovedBook> findOwnApprovedBook(long memberId, long requestId) throws SQLException {
        String sql = """
                SELECT S.SHELF_ID, B.BOOK_ID, B.TITLE, B.AUTHOR, B.PUBLISHER, B.ISBN13, B.SUMMARY,
                       B.COVER_URL, B.COVER_FILE_ID,
                       CASE WHEN B.SOURCE_CODE = 'YES24' THEN B.YES24_PRODUCT_ID END AS YES24_ITEM_ID
                FROM T_BOOK_REQUEST R
                JOIN T_BOOK_REQ_REVIEW V ON V.REQUEST_ID = R.REQUEST_ID AND V.RESULT_CODE = 'APPROVED'
                JOIN T_BOOK B ON B.BOOK_ID = V.BOOK_ID
                LEFT JOIN T_SHELF S ON S.MEMBER_ID = R.REQUESTER_ID AND S.BOOK_ID = B.BOOK_ID
                WHERE R.REQUESTER_ID = ? AND R.REQUEST_ID = ?
                """;
        try (var connection = DbConnection.open(); var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, memberId);
            statement.setLong(2, requestId);
            try (var rows = statement.executeQuery()) {
                if (!rows.next()) {
                    return Optional.empty();
                }
                return Optional.of(readApprovedBook(rows));
            }
        }
    }

    public Optional<ApprovedBook> findRegisteredBook(long memberId, long bookId) throws SQLException {
        String sql = """
                SELECT S.SHELF_ID, B.BOOK_ID, B.TITLE, B.AUTHOR, B.PUBLISHER, B.ISBN13, B.SUMMARY,
                       B.COVER_URL, B.COVER_FILE_ID, NULL AS YES24_ITEM_ID
                FROM T_BOOK B
                LEFT JOIN T_SHELF S ON S.BOOK_ID = B.BOOK_ID AND S.MEMBER_ID = ?
                WHERE B.BOOK_ID = ? AND B.SOURCE_CODE <> 'YES24'
                """;
        try (var connection = DbConnection.open(); var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, memberId);
            statement.setLong(2, bookId);
            try (var rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(readApprovedBook(rows)) : Optional.empty();
            }
        }
    }

    private static ApprovedBook readApprovedBook(ResultSet rows) throws SQLException {
        long shelfId = rows.getLong("SHELF_ID");
        Long shelf = rows.wasNull() ? null : shelfId;
        return new ApprovedBook(rows.getLong("BOOK_ID"), shelf, rows.getString("YES24_ITEM_ID"),
                rows.getString("TITLE"), rows.getString("AUTHOR"), rows.getString("PUBLISHER"),
                rows.getString("ISBN13"), rows.getString("SUMMARY"), rows.getString("COVER_URL"),
                rows.getObject("COVER_FILE_ID") != null);
    }
}
