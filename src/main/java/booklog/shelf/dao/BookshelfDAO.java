package booklog.shelf.dao;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;

import booklog.book.vo.Book;
import booklog.member.vo.MemberSession;
import booklog.shelf.vo.ShelfDetail;
import booklog.shelf.vo.ShelfEntry;

public class BookshelfDAO {
    public List<ShelfEntry> findShelf(Connection connection, long memberId, boolean byAuthor,
                                      String keyword, String status, String rating) throws SQLException {
        String sql = """
                SELECT S.SHELF_ID, B.BOOK_ID, B.TITLE, B.AUTHOR, B.PUBLISHER, B.COVER_URL, B.COVER_FILE_ID,
                       CASE WHEN B.SOURCE_CODE = 'YES24' THEN B.YES24_PRODUCT_ID END AS YES24_ITEM_ID,
                       R.ROUND_NO, R.READ_STATUS, A.SCORE
                FROM T_SHELF S
                JOIN T_BOOK B ON B.BOOK_ID = S.BOOK_ID
                LEFT JOIN (
                    SELECT SHELF_ID, ROUND_NO, READ_STATUS, CREATED_AT,
                           ROW_NUMBER() OVER (PARTITION BY SHELF_ID ORDER BY ROUND_NO DESC) AS ROUND_RANK
                    FROM T_READING_ROUND
                ) R ON R.SHELF_ID = S.SHELF_ID AND R.ROUND_RANK = 1
                LEFT JOIN T_RATING A ON A.SHELF_ID = S.SHELF_ID
                WHERE S.MEMBER_ID = ?
                  AND (? IS NULL OR B.SOURCE_CODE = 'YES24'
                       OR INSTR(LOWER(CASE WHEN ? = 'AUTHOR' THEN B.AUTHOR ELSE B.TITLE END),
                                          LOWER(?)) > 0)
                  AND (? IS NULL OR R.READ_STATUS = ?)
                  AND (? IS NULL OR (? = 'UNRATED' AND A.SCORE IS NULL) OR TO_CHAR(A.SCORE) = ?)
                ORDER BY COALESCE(S.LAST_EDITED_AT, R.CREATED_AT, S.ADDED_AT) DESC, S.SHELF_ID DESC
                """;
        try (var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, memberId);
            statement.setString(2, keyword);
            statement.setString(3, byAuthor ? "AUTHOR" : "TITLE");
            statement.setString(4, keyword);
            statement.setString(5, status);
            statement.setString(6, status);
            statement.setString(7, rating);
            statement.setString(8, rating);
            statement.setString(9, rating);
            try (var rows = statement.executeQuery()) {
                List<ShelfEntry> shelf = new ArrayList<>();
                while (rows.next()) {
                    shelf.add(new ShelfEntry(rows.getLong("SHELF_ID"), readBook(rows),
                            rows.getInt("ROUND_NO"), rows.getString("READ_STATUS"), rows.getObject("SCORE", Integer.class)));
                }
                return shelf;
            }
        }
    }

    public boolean hasShelfBooks(Connection connection, long memberId) throws SQLException {
        String sql = "SELECT 1 FROM T_SHELF WHERE MEMBER_ID = ? FETCH FIRST 1 ROW ONLY";
        try (var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, memberId);
            try (var rows = statement.executeQuery()) {
                return rows.next();
            }
        }
    }

    public Optional<ShelfDetail> findDetail(Connection connection, long memberId, long shelfId)
            throws SQLException {
        String sql = """
                SELECT B.BOOK_ID, B.TITLE, B.AUTHOR, B.PUBLISHER, B.COVER_URL, B.COVER_FILE_ID, B.SUMMARY,
                       CASE WHEN B.SOURCE_CODE = 'YES24' THEN B.YES24_PRODUCT_ID END AS YES24_ITEM_ID,
                       R.ROUND_ID, R.ROUND_NO, R.READ_STATUS, R.STARTED_ON, R.FINISHED_ON
                FROM T_SHELF S
                JOIN T_BOOK B ON B.BOOK_ID = S.BOOK_ID
                LEFT JOIN T_READING_ROUND R ON R.SHELF_ID = S.SHELF_ID
                WHERE S.MEMBER_ID = ? AND S.SHELF_ID = ?
                ORDER BY R.ROUND_NO DESC
                """;
        try (var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, memberId);
            statement.setLong(2, shelfId);
            try (var rows = statement.executeQuery()) {
                if (!rows.next()) {
                    return Optional.empty();
                }
                Book book = readBook(rows);
                String summary = rows.getString("SUMMARY");
                List<ShelfDetail.Round> rounds = new ArrayList<>();
                do {
                    long roundId = rows.getLong("ROUND_ID");
                    if (!rows.wasNull()) {
                        rounds.add(readRound(rows));
                    }
                } while (rows.next());
                return Optional.of(new ShelfDetail(shelfId, book, summary, List.copyOf(rounds)));
            }
        }
    }

    private ShelfDetail.Round readRound(ResultSet rows) throws SQLException {
        return new ShelfDetail.Round(rows.getLong("ROUND_ID"), rows.getInt("ROUND_NO"),
                rows.getString("READ_STATUS"), readDate(rows, "STARTED_ON"), readDate(rows, "FINISHED_ON"));
    }

    public Optional<ShelfDetail.Round> lockRound(Connection connection, long memberId, long shelfId,
                                                  long roundId) throws SQLException {
        String sql = """
                SELECT R.ROUND_ID, R.ROUND_NO, R.READ_STATUS, R.STARTED_ON, R.FINISHED_ON
                FROM T_READING_ROUND R
                JOIN T_SHELF S ON S.SHELF_ID = R.SHELF_ID
                WHERE S.MEMBER_ID = ? AND S.SHELF_ID = ? AND R.ROUND_ID = ?
                FOR UPDATE OF R.READ_STATUS
                """;
        try (var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, memberId);
            statement.setLong(2, shelfId);
            statement.setLong(3, roundId);
            try (var rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(readRound(rows)) : Optional.empty();
            }
        }
    }

    public List<ShelfDetail.Segment> findSegments(Connection connection, long memberId, long shelfId,
                                                   long roundId) throws SQLException {
        String sql = """
                SELECT G.SEGMENT_NO, G.STARTED_ON, G.ENDED_ON
                FROM T_READING_SEGMENT G
                JOIN T_READING_ROUND R ON R.ROUND_ID = G.ROUND_ID
                JOIN T_SHELF S ON S.SHELF_ID = R.SHELF_ID
                WHERE S.MEMBER_ID = ? AND S.SHELF_ID = ? AND R.ROUND_ID = ?
                ORDER BY G.SEGMENT_NO
                """;
        List<ShelfDetail.Segment> segments = new ArrayList<>();
        try (var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, memberId);
            statement.setLong(2, shelfId);
            statement.setLong(3, roundId);
            try (var rows = statement.executeQuery()) {
                while (rows.next()) {
                    segments.add(new ShelfDetail.Segment(rows.getInt("SEGMENT_NO"),
                            readDate(rows, "STARTED_ON"), readDate(rows, "ENDED_ON")));
                }
            }
        }
        return List.copyOf(segments);
    }

    public void openSegment(Connection connection, long roundId, int number, LocalDate date)
            throws SQLException {
        String sql = """
                INSERT INTO T_READING_SEGMENT (ROUND_ID, SEGMENT_NO, STARTED_ON)
                VALUES (?, ?, ?)
                """;
        try (var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, roundId);
            statement.setInt(2, number);
            statement.setDate(3, java.sql.Date.valueOf(date));
            statement.executeUpdate();
        }
    }

    public void closeSegment(Connection connection, long roundId, int number, LocalDate date)
            throws SQLException {
        String sql = """
                UPDATE T_READING_SEGMENT SET ENDED_ON = ?
                WHERE ROUND_ID = ? AND SEGMENT_NO = ? AND ENDED_ON IS NULL
                """;
        try (var statement = connection.prepareStatement(sql)) {
            statement.setDate(1, java.sql.Date.valueOf(date));
            statement.setLong(2, roundId);
            statement.setInt(3, number);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("The current reading segment could not be closed.");
            }
        }
    }

    private LocalDate readDate(ResultSet rows, String column) throws SQLException {
        var date = rows.getDate(column);
        return date == null ? null : date.toLocalDate();
    }

    public List<Book> findAvailableBooks(Connection connection, long memberId) throws SQLException {
        String sql = """
                SELECT B.BOOK_ID, B.TITLE, B.AUTHOR, B.PUBLISHER, B.COVER_URL, B.COVER_FILE_ID,
                       NULL AS YES24_ITEM_ID
                FROM T_BOOK B
                WHERE B.SOURCE_CODE <> 'YES24' AND NOT EXISTS (
                    SELECT 1 FROM T_SHELF S
                    WHERE S.MEMBER_ID = ? AND S.BOOK_ID = B.BOOK_ID
                )
                ORDER BY B.BOOK_ID DESC
                FETCH FIRST 4 ROWS ONLY
                """;
        try (var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, memberId);
            try (var rows = statement.executeQuery()) {
                List<Book> books = new ArrayList<>();
                while (rows.next()) {
                    books.add(readBook(rows));
                }
                return books;
            }
        }
    }

    public boolean lockActiveMember(Connection connection, MemberSession member) throws SQLException {
        String sql = """
                SELECT MEMBER_ID FROM T_MEMBER
                WHERE MEMBER_ID = ? AND AUTH_VERSION = ?
                  AND ACCOUNT_STATUS = 'ACTIVE' AND ROLE_CODE = 'MEMBER'
                FOR UPDATE
                """;
        try (var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, member.memberId());
            statement.setLong(2, member.authVersion());
            try (var rows = statement.executeQuery()) {
                return rows.next();
            }
        }
    }

    public boolean bookExists(Connection connection, long bookId) throws SQLException {
        try (var statement = connection.prepareStatement("SELECT 1 FROM T_BOOK WHERE BOOK_ID = ?")) {
            statement.setLong(1, bookId);
            try (var rows = statement.executeQuery()) {
                return rows.next();
            }
        }
    }

    public OptionalLong findYes24Book(Connection connection, String itemId, String isbn13)
            throws SQLException {
        String sql = """
                SELECT BOOK_ID
                FROM T_BOOK
                WHERE YES24_PRODUCT_ID = ? OR ISBN13 = ?
                ORDER BY CASE WHEN YES24_PRODUCT_ID = ? THEN 0 ELSE 1 END
                FETCH FIRST 1 ROW ONLY
                """;
        try (var statement = connection.prepareStatement(sql)) {
            statement.setString(1, itemId);
            statement.setString(2, isbn13);
            statement.setString(3, itemId);
            try (var rows = statement.executeQuery()) {
                return rows.next() ? OptionalLong.of(rows.getLong("BOOK_ID")) : OptionalLong.empty();
            }
        }
    }

    public long resolveYes24Book(Connection connection, String itemId, String isbn13) throws SQLException {
        OptionalLong existing = findYes24Book(connection, itemId, isbn13);
        if (existing.isPresent()) {
            return existing.getAsLong();
        }

        String sql = """
                INSERT INTO T_BOOK (SOURCE_CODE, YES24_PRODUCT_ID, ISBN13)
                VALUES ('YES24', ?, ?)
                """;
        try (var statement = connection.prepareStatement(sql, new String[] {"BOOK_ID"})) {
            statement.setString(1, itemId);
            statement.setString(2, isbn13);
            statement.executeUpdate();
            try (var keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
            throw new SQLException("The YES24 book insert did not return BOOK_ID.");
        } catch (SQLException error) {
            if (error.getErrorCode() == 1) {
                OptionalLong concurrent = findYes24Book(connection, itemId, isbn13);
                if (concurrent.isPresent()) {
                    return concurrent.getAsLong();
                }
            }
            throw error;
        }
    }

    public boolean isOnShelf(Connection connection, long memberId, long bookId) throws SQLException {
        String sql = "SELECT 1 FROM T_SHELF WHERE MEMBER_ID = ? AND BOOK_ID = ?";
        try (var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, memberId);
            statement.setLong(2, bookId);
            try (var rows = statement.executeQuery()) {
                return rows.next();
            }
        }
    }

    public long insertShelfBook(Connection connection, long memberId, long bookId) throws SQLException {
        String sql = "INSERT INTO T_SHELF (MEMBER_ID, BOOK_ID) VALUES (?, ?)";
        try (var statement = connection.prepareStatement(sql, new String[] {"SHELF_ID"})) {
            statement.setLong(1, memberId);
            statement.setLong(2, bookId);
            statement.executeUpdate();
            try (var keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("The shelf insert did not return SHELF_ID.");
                }
                return keys.getLong(1);
            }
        }
    }

    public void insertFirstRound(Connection connection, long shelfId) throws SQLException {
        String sql = "INSERT INTO T_READING_ROUND (SHELF_ID, ROUND_NO) VALUES (?, 1)";
        try (var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, shelfId);
            statement.executeUpdate();
        }
    }

    public long insertNextRound(Connection connection, long shelfId, int roundNo) throws SQLException {
        String sql = "INSERT INTO T_READING_ROUND (SHELF_ID, ROUND_NO) VALUES (?, ?)";
        try (var statement = connection.prepareStatement(sql, new String[] {"ROUND_ID"})) {
            statement.setLong(1, shelfId);
            statement.setInt(2, roundNo);
            statement.executeUpdate();
            try (var keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("The reading round insert did not return ROUND_ID.");
                }
                return keys.getLong(1);
            }
        }
    }

    public boolean updateRound(Connection connection, long memberId, long shelfId, long roundId,
                               String readStatus, LocalDate startedOn, LocalDate finishedOn)
            throws SQLException {
        String sql = """
                UPDATE T_READING_ROUND R
                SET READ_STATUS = ?, STARTED_ON = ?, FINISHED_ON = ?
                WHERE R.SHELF_ID = ? AND R.ROUND_ID = ?
                  AND EXISTS (
                      SELECT 1 FROM T_SHELF S
                      WHERE S.SHELF_ID = R.SHELF_ID AND S.MEMBER_ID = ?
                  )
                """;
        try (var statement = connection.prepareStatement(sql)) {
            statement.setString(1, readStatus);
            statement.setDate(2, startedOn == null ? null : java.sql.Date.valueOf(startedOn));
            statement.setDate(3, finishedOn == null ? null : java.sql.Date.valueOf(finishedOn));
            statement.setLong(4, shelfId);
            statement.setLong(5, roundId);
            statement.setLong(6, memberId);
            return statement.executeUpdate() == 1;
        }
    }

    public void markShelfEdited(Connection connection, long memberId, long shelfId) throws SQLException {
        String sql = """
                UPDATE T_SHELF
                SET LAST_EDITED_AT = SYSTIMESTAMP
                WHERE SHELF_ID = ? AND MEMBER_ID = ?
                """;
        try (var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, shelfId);
            statement.setLong(2, memberId);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Could not record the shelf edit timestamp.");
            }
        }
    }

    public boolean deleteShelfBook(Connection connection, long memberId, long shelfId) throws SQLException {
        String sql = "DELETE FROM T_SHELF WHERE SHELF_ID = ? AND MEMBER_ID = ?";
        try (var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, shelfId);
            statement.setLong(2, memberId);
            return statement.executeUpdate() == 1;
        }
    }

    private Book readBook(ResultSet rows) throws SQLException {
        return new Book(rows.getLong("BOOK_ID"), rows.getString("TITLE"), rows.getString("AUTHOR"),
                rows.getString("PUBLISHER"), rows.getString("COVER_URL"), rows.getString("YES24_ITEM_ID"),
                rows.getObject("COVER_FILE_ID") != null);
    }
}
