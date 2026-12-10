package booklog.admin;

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

public final class AdminBooksDAO {
    public static final int PAGE_SIZE = 20;
    public static final int SUMMARY_LIMIT = 5_000;
    private static final String BOOK_COLUMNS = """
            B.BOOK_ID, B.SOURCE_CODE, B.YES24_PRODUCT_ID, B.TITLE, B.AUTHOR, B.PUBLISHER,
            B.ISBN13, B.COVER_URL, B.COVER_FILE_ID
            """;

    public record BookRow(long id, String source, String itemId, String title, String author, String publisher,
                          String isbn13, String coverUrl, Long coverId) {
        public boolean yes24() {
            return "YES24".equals(source);
        }

        public String sourceLabel() {
            return yes24() ? "YES24" : "관리자 등록";
        }
    }

    public record BookDetail(BookRow book, String summary) {
        public Fields fields() {
            return new Fields(book.title(), book.author(), book.publisher(), book.isbn13(), summary);
        }
    }

    public record BookPage(List<BookRow> books, boolean hasNext) {}

    public record Fields(String title, String author, String publisher, String isbn13, String summary) {
        public Fields {
            title = value(title);
            author = value(author);
            publisher = value(publisher);
            isbn13 = value(isbn13);
            summary = value(summary);
        }

        public String validate() {
            String error = new BookRequestInput(title, author, publisher, isbn13, null).bibliographyValidationMessage();
            if (error != null) {
                return error;
            }
            return summary.codePointCount(0, summary.length()) > SUMMARY_LIMIT
                    ? "책 소개는 5,000자 이내로 입력해 주세요." : null;
        }

        private static String value(String text) {
            return text == null ? "" : text.strip();
        }
    }

    public enum SaveResult { SAVED, MISSING, READ_ONLY, DUPLICATE, ACCESS_CHANGED }

    public BookPage find(String query, int page) throws SQLException {
        String sql = """
                WITH SEARCH_INPUT AS (SELECT LOWER(?) AS TERM FROM DUAL)
                SELECT %s
                FROM T_BOOK B CROSS JOIN SEARCH_INPUT S
                WHERE S.TERM IS NULL
                   OR INSTR(LOWER(B.TITLE), S.TERM) > 0
                   OR INSTR(LOWER(B.AUTHOR), S.TERM) > 0
                   OR INSTR(LOWER(B.PUBLISHER), S.TERM) > 0
                   OR INSTR(B.ISBN13, S.TERM) > 0
                   OR INSTR(LOWER(B.YES24_PRODUCT_ID), S.TERM) > 0
                ORDER BY B.UPDATED_AT DESC, B.BOOK_ID DESC
                OFFSET ? ROWS FETCH NEXT ? ROWS ONLY
                """.formatted(BOOK_COLUMNS);
        try (var conn = DbConnection.open(); var statement = conn.prepareStatement(sql)) {
            statement.setString(1, query);
            statement.setLong(2, (long) (page - 1) * PAGE_SIZE);
            statement.setInt(3, PAGE_SIZE + 1);
            try (var rows = statement.executeQuery()) {
                List<BookRow> books = new ArrayList<>(PAGE_SIZE);
                while (books.size() < PAGE_SIZE && rows.next()) {
                    books.add(readBook(rows));
                }
                return new BookPage(List.copyOf(books), books.size() == PAGE_SIZE && rows.next());
            }
        }
    }

    public Optional<BookDetail> detail(long bookId) throws SQLException {
        String sql = "SELECT " + BOOK_COLUMNS + ", B.SUMMARY FROM T_BOOK B WHERE B.BOOK_ID = ?";
        try (var conn = DbConnection.open(); var statement = conn.prepareStatement(sql)) {
            statement.setLong(1, bookId);
            try (var rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(new BookDetail(readBook(rows), rows.getString("SUMMARY")))
                        : Optional.empty();
            }
        }
    }

    public SaveResult save(MemberSession admin, long bookId, Fields fields, Cover cover, boolean removeCover)
            throws SQLException, IOException {
        try (var conn = DbConnection.open()) {
            conn.setAutoCommit(false);
            try {
                SaveResult result = saveLocked(conn, admin, bookId, fields, cover, removeCover);
                if (result == SaveResult.SAVED) {
                    conn.commit();
                } else {
                    conn.rollback();
                }
                return result;
            } catch (SQLException | IOException | RuntimeException error) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackError) {
                    error.addSuppressed(rollbackError);
                }
                throw error;
            }
        } catch (SQLException | IOException | RuntimeException error) {
            if (cover != null) {
                try {
                    AdminCoverCleanup.queueAfterFailure(cover.storageKey());
                } catch (SQLException recoveryError) {
                    error.addSuppressed(recoveryError);
                }
            }
            throw error;
        }
    }

    private static SaveResult saveLocked(Connection conn, MemberSession admin, long bookId,
                                         Fields fields, Cover upload, boolean removeCover)
            throws SQLException, IOException {
        if (!AdminAccess.lockCurrentAdmin(conn, admin)) {
            return SaveResult.ACCESS_CHANGED;
        }
        // Serialize the lookup with approval of concurrent requests without a known ISBN.
        try (var lock = conn.createStatement()) {
            lock.execute("LOCK TABLE T_BOOK IN SHARE ROW EXCLUSIVE MODE");
        }
        Long previousCover;
        boolean bibliographyChanged;
        try (var select = conn.prepareStatement("""
                SELECT SOURCE_CODE, COVER_FILE_ID, TITLE, AUTHOR, PUBLISHER, ISBN13
                FROM T_BOOK WHERE BOOK_ID = ? FOR UPDATE
                """)) {
            select.setLong(1, bookId);
            try (var rows = select.executeQuery()) {
                if (!rows.next()) {
                    return SaveResult.MISSING;
                }
                if ("YES24".equals(rows.getString("SOURCE_CODE"))) {
                    return SaveResult.READ_ONLY;
                }
                previousCover = rows.getObject("COVER_FILE_ID", Long.class);
                var previous = new Fields(rows.getString("TITLE"), rows.getString("AUTHOR"),
                        rows.getString("PUBLISHER"), rows.getString("ISBN13"), "");
                var submitted = new Fields(fields.title(), fields.author(), fields.publisher(), fields.isbn13(), "");
                bibliographyChanged = !previous.equals(submitted);
            }
        }
        if (bibliographyChanged && AdminRequestsDAO.findDuplicate(conn, fields.isbn13(), fields.title(), fields.author(),
                fields.publisher(), bookId).isPresent()) {
            return SaveResult.DUPLICATE;
        }

        boolean replaceCover = upload != null || removeCover;
        Long coverId = previousCover;
        if (replaceCover) {
            coverId = upload == null ? null : Long.valueOf(insertCover(conn, upload));
        }
        try (var update = conn.prepareStatement("""
                UPDATE T_BOOK
                SET TITLE = ?, AUTHOR = ?, PUBLISHER = ?, ISBN13 = ?, SUMMARY = ?, COVER_FILE_ID = ?,
                    COVER_URL = CASE WHEN ? = 1 THEN NULL ELSE COVER_URL END,
                    UPDATED_AT = SYSTIMESTAMP
                WHERE BOOK_ID = ? AND SOURCE_CODE <> 'YES24'
                """); var summary = new StringReader(fields.summary())) {
            update.setString(1, fields.title());
            update.setString(2, fields.author());
            update.setString(3, fields.publisher());
            update.setString(4, fields.isbn13());
            if (fields.summary().isEmpty()) {
                update.setNull(5, Types.CLOB);
            } else {
                update.setClob(5, summary, fields.summary().length());
            }
            update.setObject(6, coverId, Types.BIGINT);
            update.setInt(7, replaceCover ? 1 : 0);
            update.setLong(8, bookId);
            if (update.executeUpdate() != 1) {
                throw new SQLException("Book update was not applied");
            }
        }
        if (replaceCover && previousCover != null) {
            AdminCoverCleanup.queueCover(conn, previousCover);
        }
        if (upload != null) {
            BookCoverStorage.write(upload);
        }
        return SaveResult.SAVED;
    }

    private static long insertCover(Connection conn, Cover upload) throws SQLException {
        try (var insert = conn.prepareStatement(
                "INSERT INTO T_LOCAL_FILE (STORAGE_KEY, MIME_TYPE, BYTE_SIZE) VALUES (?, ?, ?)",
                new String[]{"FILE_ID"})) {
            insert.setString(1, upload.storageKey());
            insert.setString(2, upload.mimeType());
            insert.setInt(3, upload.bytes().length);
            insert.executeUpdate();
            try (var keys = insert.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
            throw new SQLException("Cover file ID was not generated");
        }
    }

    private static BookRow readBook(ResultSet row) throws SQLException {
        return new BookRow(row.getLong("BOOK_ID"), row.getString("SOURCE_CODE"),
                row.getString("YES24_PRODUCT_ID"), row.getString("TITLE"), row.getString("AUTHOR"),
                row.getString("PUBLISHER"), row.getString("ISBN13"), row.getString("COVER_URL"),
                row.getObject("COVER_FILE_ID", Long.class));
    }
}
