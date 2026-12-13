package booklog.reading;

import java.io.StringReader;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import booklog.member.vo.MemberSession;
import booklog.shelf.dao.BookshelfDAO;
import booklog.util.DbConnection;

public final class ReadingContentDAO {
    public record Round(long shelfId, long roundId, int number, boolean completed, String title) {}
    public record Note(long id, long shelfId, long roundId, String kind, String visibility,
                       String body, LocalDate recordOn) {
        public String visibilityLabel() {
            return switch (visibility) {
                case "ANONYMOUS" -> "익명 공개";
                case "NICKNAME" -> "닉네임 공개";
                default -> "비공개";
            };
        }
    }

    public record Review(long shelfId, String body, Integer score, boolean canWriteReview) {}
    public record PublicPost(long id, String kind, String author, String body, String created) {}
    public record PublicRating(String nickname, int score) {}
    public record PublicNote(PublicPost post, String bookTitle, String publicPath, long views, long likes, boolean liked) {}
    public record PublicContent(Long shelfId, List<PublicRating> ratings, List<PublicPost> posts) {
        public BigDecimal average() {
            if (ratings.isEmpty()) {
                return null;
            }
            long total = ratings.stream().mapToLong(PublicRating::score).sum();
            return BigDecimal.valueOf(total).divide(BigDecimal.valueOf(ratings.size()), 1, RoundingMode.HALF_UP);
        }
    }

    public static final class NotFound extends RuntimeException {}
    public static final class Conflict extends RuntimeException {
        public Conflict(String message) {
            super(message);
        }
    }

    private final BookshelfDAO shelves;

    public ReadingContentDAO(BookshelfDAO shelves) {
        this.shelves = shelves;
    }

    public Optional<Round> round(long memberId, long shelfId, long roundId) throws SQLException {
        try (var connection = DbConnection.open()) {
            return findRound(connection, memberId, shelfId, roundId);
        }
    }

    private Optional<Round> findRound(Connection connection, long memberId, long shelfId, long roundId)
            throws SQLException {
        String sql = """
                SELECT R.ROUND_NO, R.READ_STATUS, B.TITLE
                FROM T_READING_ROUND R
                JOIN T_SHELF S ON S.SHELF_ID = R.SHELF_ID
                JOIN T_BOOK B ON B.BOOK_ID = S.BOOK_ID
                WHERE S.MEMBER_ID = ? AND R.SHELF_ID = ? AND R.ROUND_ID = ?
                """;
        try (var statement = bind(connection, sql, memberId, shelfId, roundId);
             var rows = statement.executeQuery()) {
            if (!rows.next()) {
                return Optional.empty();
            }
            return Optional.of(new Round(shelfId, roundId, rows.getInt("ROUND_NO"),
                    "COMPLETED".equals(rows.getString("READ_STATUS")), rows.getString("TITLE")));
        }
    }

    public List<Note> notes(long memberId, long shelfId, long roundId) throws SQLException {
        String sql = """
                SELECT P.POST_ID, P.SHELF_ID, P.ROUND_ID, P.POST_KIND, P.VISIBILITY, P.BODY, P.RECORD_ON
                FROM T_POST P JOIN T_SHELF S ON S.SHELF_ID = P.SHELF_ID
                WHERE S.MEMBER_ID = ? AND P.SHELF_ID = ? AND P.ROUND_ID = ?
                  AND P.POST_KIND IN ('DAILY', 'FINAL')
                ORDER BY P.RECORD_ON DESC NULLS FIRST, P.CREATED_AT DESC, P.POST_ID DESC
                """;
        try (var connection = DbConnection.open();
             var statement = bind(connection, sql, memberId, shelfId, roundId);
             var rows = statement.executeQuery()) {
            List<Note> notes = new ArrayList<>();
            while (rows.next()) {
                notes.add(readNote(rows));
            }
            return List.copyOf(notes);
        }
    }

    public Optional<Note> ownNote(long memberId, long id) throws SQLException {
        try (var connection = DbConnection.open()) {
            return ownNote(connection, memberId, id);
        }
    }

    private Optional<Note> ownNote(Connection connection, long memberId, long id) throws SQLException {
        String sql = """
                SELECT P.POST_ID, P.SHELF_ID, P.ROUND_ID, P.POST_KIND, P.VISIBILITY, P.BODY, P.RECORD_ON
                FROM T_POST P JOIN T_SHELF S ON S.SHELF_ID = P.SHELF_ID
                WHERE P.POST_ID = ? AND S.MEMBER_ID = ? AND P.POST_KIND IN ('DAILY', 'FINAL')
                """;
        try (var statement = bind(connection, sql, id, memberId); var rows = statement.executeQuery()) {
            return rows.next() ? Optional.of(readNote(rows)) : Optional.empty();
        }
    }

    private static Note readNote(ResultSet rows) throws SQLException {
        Date date = rows.getDate("RECORD_ON");
        return new Note(rows.getLong("POST_ID"), rows.getLong("SHELF_ID"), rows.getLong("ROUND_ID"),
                rows.getString("POST_KIND"), rows.getString("VISIBILITY"), rows.getString("BODY"),
                date == null ? null : date.toLocalDate());
    }

    public void saveNote(MemberSession member, long shelfId, long roundId, Long postId, String kind,
                         String visibility, String body, LocalDate recordOn) throws SQLException {
        write(member, connection -> {
            Round round = findRound(connection, member.memberId(), shelfId, roundId).orElseThrow(NotFound::new);
            Date date = recordOn == null ? null : Date.valueOf(recordOn);
            if (postId != null) {
                Note old = ownNote(connection, member.memberId(), postId).orElseThrow(NotFound::new);
                if (old.shelfId() != shelfId || old.roundId() != roundId || !old.kind().equals(kind)) {
                    throw new NotFound();
                }
                change(connection, """
                        UPDATE T_POST SET VISIBILITY = ?, BODY = ?, RECORD_ON = ?, UPDATED_AT = SYSTIMESTAMP
                        WHERE POST_ID = ?
                        """, visibility, new StringReader(body), date, postId);
                return;
            }
            if ("FINAL".equals(kind) && !round.completed()) {
                throw new Conflict("완독 후 최종 독후감을 작성할 수 있습니다.");
            }
            try {
                change(connection, """
                        INSERT INTO T_POST (SHELF_ID, ROUND_ID, POST_KIND, VISIBILITY, BODY, RECORD_ON)
                        VALUES (?, ?, ?, ?, ?, ?)
                        """, shelfId, roundId, kind, visibility, new StringReader(body), date);
            } catch (SQLException error) {
                if ("FINAL".equals(kind) && error.getErrorCode() == 1) {
                    throw new Conflict("이 회독의 최종 독후감을 이미 작성했어요.");
                }
                throw error;
            }
        });
    }

    public void deleteNote(MemberSession member, long postId) throws SQLException {
        write(member, connection -> {
            ownNote(connection, member.memberId(), postId).orElseThrow(NotFound::new);
            change(connection, "DELETE FROM T_POST WHERE POST_ID = ?", postId);
        });
    }

    public Optional<Review> review(long memberId, long shelfId) throws SQLException {
        try (var connection = DbConnection.open()) {
            return review(connection, memberId, shelfId);
        }
    }

    private Optional<Review> review(Connection connection, long memberId, long shelfId) throws SQLException {
        String sql = """
                SELECT P.BODY, A.SCORE, CASE WHEN EXISTS (
                    SELECT 1 FROM T_READING_ROUND R
                    WHERE R.SHELF_ID = S.SHELF_ID AND R.READ_STATUS = 'COMPLETED'
                ) THEN 1 ELSE 0 END AS CAN_WRITE_REVIEW
                FROM T_SHELF S
                LEFT JOIN T_POST P ON P.SHELF_ID = S.SHELF_ID AND P.POST_KIND = 'REVIEW'
                LEFT JOIN T_RATING A ON A.SHELF_ID = S.SHELF_ID
                WHERE S.MEMBER_ID = ? AND S.SHELF_ID = ?
                """;
        try (var statement = bind(connection, sql, memberId, shelfId); var rows = statement.executeQuery()) {
            if (!rows.next()) {
                return Optional.empty();
            }
            return Optional.of(new Review(shelfId, rows.getString("BODY"),
                    rows.getObject("SCORE", Integer.class), rows.getInt("CAN_WRITE_REVIEW") == 1));
        }
    }

    public void saveReview(MemberSession member, long shelfId, String body, Integer score) throws SQLException {
        write(member, connection -> {
            Review before = review(connection, member.memberId(), shelfId).orElseThrow(NotFound::new);
            if (body != null && !body.equals(before.body())) {
                if (!before.canWriteReview()) {
                    throw new IllegalArgumentException("이 책을 한 번 완독하면 리뷰를 작성할 수 있어요.");
                }
                int updated = change(connection, """
                        UPDATE T_POST SET BODY = ?, UPDATED_AT = SYSTIMESTAMP
                        WHERE SHELF_ID = ? AND POST_KIND = 'REVIEW'
                        """, new StringReader(body), shelfId);
                if (updated == 0) {
                    change(connection, """
                            INSERT INTO T_POST (SHELF_ID, POST_KIND, VISIBILITY, BODY)
                            VALUES (?, 'REVIEW', 'NICKNAME', ?)
                            """, shelfId, new StringReader(body));
                }
            }
            if (score != null && !score.equals(before.score())) {
                change(connection, """
                        MERGE INTO T_RATING A USING (SELECT ? AS SHELF_ID, ? AS SCORE FROM DUAL) V
                        ON (A.SHELF_ID = V.SHELF_ID)
                        WHEN MATCHED THEN UPDATE SET A.SCORE = V.SCORE, A.UPDATED_AT = SYSTIMESTAMP
                        WHEN NOT MATCHED THEN INSERT (SHELF_ID, SCORE) VALUES (V.SHELF_ID, V.SCORE)
                        """, shelfId, score);
            }
        });
    }

    public void deleteReviewItem(MemberSession member, long shelfId, boolean rating) throws SQLException {
        write(member, connection -> {
            review(connection, member.memberId(), shelfId).orElseThrow(NotFound::new);
            String sql = rating ? "DELETE FROM T_RATING WHERE SHELF_ID = ?"
                    : "DELETE FROM T_POST WHERE SHELF_ID = ? AND POST_KIND = 'REVIEW'";
            if (change(connection, sql, shelfId) == 0) {
                throw new NotFound();
            }
        });
    }

    public PublicContent publicContent(long memberId, long bookId) throws SQLException {
        try (var connection = DbConnection.open()) {
            Long shelfId = null;
            try (var statement = bind(connection,
                    "SELECT SHELF_ID FROM T_SHELF WHERE MEMBER_ID = ? AND BOOK_ID = ?", memberId, bookId);
                 var rows = statement.executeQuery()) {
                if (rows.next()) {
                    shelfId = rows.getLong("SHELF_ID");
                }
            }
            List<PublicRating> ratings = new ArrayList<>();
            try (var statement = bind(connection, """
                    SELECT M.NICKNAME, A.SCORE
                    FROM T_RATING A JOIN T_SHELF S ON S.SHELF_ID = A.SHELF_ID
                    JOIN T_MEMBER M ON M.MEMBER_ID = S.MEMBER_ID
                    WHERE S.BOOK_ID = ?
                    ORDER BY A.UPDATED_AT DESC, A.SHELF_ID DESC
                    """, bookId); var rows = statement.executeQuery()) {
                while (rows.next()) {
                    ratings.add(new PublicRating(rows.getString("NICKNAME"), rows.getInt("SCORE")));
                }
            }
            List<PublicPost> posts = new ArrayList<>();
            String sql = """
                    SELECT P.POST_ID, P.POST_KIND, CASE WHEN P.VISIBILITY = 'ANONYMOUS' THEN '익명'
                           ELSE M.NICKNAME END AS AUTHOR,
                           CASE WHEN P.POST_KIND = 'REVIEW' THEN DBMS_LOB.SUBSTR(P.BODY, 1000, 1)
                                ELSE DBMS_LOB.SUBSTR(P.BODY, 100, 1) END AS EXCERPT,
                           TO_CHAR(P.CREATED_AT AT TIME ZONE 'Asia/Seoul', 'YYYY-MM-DD') AS CREATED_LABEL
                    FROM T_POST P JOIN T_SHELF S ON S.SHELF_ID = P.SHELF_ID
                    JOIN T_MEMBER M ON M.MEMBER_ID = S.MEMBER_ID
                    WHERE S.BOOK_ID = ? AND P.HIDDEN_FLAG = 'N'
                      AND P.VISIBILITY IN ('ANONYMOUS', 'NICKNAME') AND P.POST_KIND IN ('DAILY', 'FINAL', 'REVIEW')
                    ORDER BY P.CREATED_AT DESC, P.POST_ID DESC
                    """;
            try (var statement = bind(connection, sql, bookId); var rows = statement.executeQuery()) {
                while (rows.next()) {
                    posts.add(new PublicPost(rows.getLong("POST_ID"), rows.getString("POST_KIND"),
                            rows.getString("AUTHOR"), rows.getString("EXCERPT"), rows.getString("CREATED_LABEL")));
                }
            }
            return new PublicContent(shelfId, List.copyOf(ratings), List.copyOf(posts));
        }
    }

    public Optional<PublicNote> publicNote(long id, long viewerId) throws SQLException {
        String sql = """
                SELECT P.POST_ID, P.POST_KIND, CASE WHEN P.VISIBILITY = 'ANONYMOUS' THEN '익명'
                       ELSE M.NICKNAME END AS AUTHOR, P.BODY,
                       TO_CHAR(P.CREATED_AT AT TIME ZONE 'Asia/Seoul', 'YYYY-MM-DD') AS CREATED_LABEL,
                       B.BOOK_ID, COALESCE(B.TITLE, 'YES24 도서 #' || B.YES24_PRODUCT_ID) AS TITLE,
                       B.SOURCE_CODE, B.YES24_PRODUCT_ID,
                       (SELECT COUNT(*) FROM T_POST_VIEW V WHERE V.POST_ID = P.POST_ID) AS VIEW_COUNT,
                       (SELECT COUNT(*) FROM T_POST_LIKE L WHERE L.POST_ID = P.POST_ID) AS LIKE_COUNT,
                       CASE WHEN EXISTS (SELECT 1 FROM T_POST_LIKE L WHERE L.POST_ID = P.POST_ID
                            AND L.MEMBER_ID = ?) THEN 1 ELSE 0 END AS LIKED
                FROM T_POST P JOIN T_SHELF S ON S.SHELF_ID = P.SHELF_ID
                JOIN T_MEMBER M ON M.MEMBER_ID = S.MEMBER_ID
                JOIN T_BOOK B ON B.BOOK_ID = S.BOOK_ID
                WHERE P.POST_ID = ? AND P.HIDDEN_FLAG = 'N'
                  AND P.VISIBILITY IN ('ANONYMOUS', 'NICKNAME') AND P.POST_KIND IN ('DAILY', 'FINAL')
                """;
        try (var connection = DbConnection.open(); var statement = bind(connection, sql, viewerId, id);
             var rows = statement.executeQuery()) {
            if (!rows.next()) {
                return Optional.empty();
            }
            var post = new PublicPost(id, rows.getString("POST_KIND"), rows.getString("AUTHOR"),
                    rows.getString("BODY"), rows.getString("CREATED_LABEL"));
            return Optional.of(new PublicNote(post, rows.getString("TITLE"), publicBookPath(rows),
                    rows.getLong("VIEW_COUNT"), rows.getLong("LIKE_COUNT"), rows.getInt("LIKED") == 1));
        }
    }

    public void recordPublicView(MemberSession member, long id) throws SQLException {
        write(member, connection -> {
            lockPublicNote(connection, id);
            change(connection, "INSERT INTO T_POST_VIEW(POST_ID) VALUES (?)", id);
        });
    }

    public void setPublicNoteLike(MemberSession member, long id, boolean enabled) throws SQLException {
        write(member, connection -> {
            lockPublicNote(connection, id);
            if (enabled) {
                change(connection, """
                        MERGE INTO T_POST_LIKE L USING (SELECT ? AS POST_ID, ? AS MEMBER_ID FROM DUAL) S
                        ON (L.POST_ID = S.POST_ID AND L.MEMBER_ID = S.MEMBER_ID)
                        WHEN NOT MATCHED THEN INSERT (POST_ID, MEMBER_ID) VALUES (S.POST_ID, S.MEMBER_ID)
                        """, id, member.memberId());
            } else {
                change(connection, "DELETE FROM T_POST_LIKE WHERE POST_ID = ? AND MEMBER_ID = ?",
                        id, member.memberId());
            }
        });
    }

    private static void lockPublicNote(Connection connection, long id) throws SQLException {
        String sql = """
                SELECT POST_ID FROM T_POST
                WHERE POST_ID = ? AND POST_KIND IN ('DAILY', 'FINAL') AND HIDDEN_FLAG = 'N'
                    AND VISIBILITY IN ('ANONYMOUS', 'NICKNAME')
                FOR UPDATE
                """;
        try (var statement = bind(connection, sql, id); var result = statement.executeQuery()) {
            if (!result.next()) {
                throw new NotFound();
            }
        }
    }

    private static String publicBookPath(ResultSet rows) throws SQLException {
        String item = rows.getString("YES24_PRODUCT_ID");
        return "YES24".equals(rows.getString("SOURCE_CODE")) && item != null && item.matches("[1-9][0-9]{0,18}")
                ? "/publicBook.do?itemId=" + item
                : "/registeredBook.do?bookId=" + rows.getLong("BOOK_ID");
    }

    private void write(MemberSession member, Write action) throws SQLException {
        try (var connection = DbConnection.open()) {
            connection.setAutoCommit(false);
            try {
                if (!shelves.lockActiveMember(connection, member)) {
                    throw new NotFound();
                }
                action.run(connection);
                connection.commit();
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
            for (int i = 0; i < values.length; i++) {
                Object value = values[i];
                if (value instanceof StringReader body) {
                    statement.setClob(i + 1, body);
                } else if (value == null) {
                    statement.setNull(i + 1, Types.DATE);
                } else {
                    statement.setObject(i + 1, value);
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
    private interface Write {
        void run(Connection connection) throws SQLException;
    }
}
