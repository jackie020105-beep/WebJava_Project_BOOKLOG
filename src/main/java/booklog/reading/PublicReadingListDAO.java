package booklog.reading;

import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

import booklog.util.DbConnection;

public final class PublicReadingListDAO {
    private static final int PAGE_SIZE = 20;
    private static final String PUBLIC_NOTES = """
            FROM T_POST P
            JOIN T_SHELF S ON S.SHELF_ID = P.SHELF_ID
            JOIN T_MEMBER M ON M.MEMBER_ID = S.MEMBER_ID
            JOIN T_BOOK B ON B.BOOK_ID = S.BOOK_ID
            """;
    private static final String VISIBLE = """
            P.POST_KIND IN ('DAILY', 'FINAL') AND P.HIDDEN_FLAG = 'N'
                AND P.VISIBILITY IN ('ANONYMOUS', 'NICKNAME')
            """;
    private static final String NOTE_FIELDS = """
            P.POST_ID, P.POST_KIND, DBMS_LOB.SUBSTR(P.BODY, 160, 1) AS EXCERPT,
            CASE WHEN P.VISIBILITY = 'ANONYMOUS' THEN '익명' ELSE M.NICKNAME END AS AUTHOR,
            TO_CHAR(P.CREATED_AT AT TIME ZONE 'Asia/Seoul', 'YYYY-MM-DD') AS CREATED_LABEL,
            COALESCE(B.TITLE, 'YES24 도서 #' || B.YES24_PRODUCT_ID) AS BOOK_TITLE
            """;

    public enum Sort {
        LATEST("latest", "최신순", ""), VIEWS("views", "누적 조회수순", "VIEW_COUNT DESC, "),
        LIKES("likes", "좋아요순", "LIKE_COUNT DESC, ");

        final String code;
        final String label;
        final String order;

        Sort(String code, String label, String order) {
            this.code = code;
            this.label = label;
            this.order = order;
        }

        public String code() { return code; }
        public String label() { return label; }

        static Sort from(String input) {
            if (input.isEmpty()) {
                return LATEST;
            }
            for (Sort sort : values()) {
                if (sort.code.equals(input)) {
                    return sort;
                }
            }
            throw new IllegalArgumentException("독후감 정렬 기준을 확인해 주세요.");
        }
    }

    public record Entry(long id, String kind, String author, String excerpt, String created, String title,
                        long views, long likes) {}
    public record Selection(Entry note, String reason, String publishedOn) {}
    public record Page(List<Entry> entries, boolean hasNext, Selection selection) {}

    Page find(Sort sort, int page, YearMonth month) throws SQLException {
        String sql = """
                SELECT %s,
                    (SELECT COUNT(*) FROM T_POST_VIEW V WHERE V.POST_ID = P.POST_ID) AS VIEW_COUNT,
                    (SELECT COUNT(*) FROM T_POST_LIKE L WHERE L.POST_ID = P.POST_ID) AS LIKE_COUNT
                %s
                WHERE %s
                ORDER BY %s P.CREATED_AT DESC, P.POST_ID DESC
                OFFSET ? ROWS FETCH NEXT ? ROWS ONLY
                """.formatted(NOTE_FIELDS, PUBLIC_NOTES, VISIBLE, sort.order);
        try (var connection = DbConnection.open(); var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, (page - 1L) * PAGE_SIZE);
            statement.setInt(2, PAGE_SIZE + 1);
            List<Entry> entries = new ArrayList<>();
            try (var rows = statement.executeQuery()) {
                while (rows.next()) {
                    entries.add(entry(rows, rows.getLong("VIEW_COUNT"), rows.getLong("LIKE_COUNT")));
                }
            }
            boolean hasNext = entries.size() > PAGE_SIZE;
            Selection selection = findSelection(connection, month);
            return new Page(List.copyOf(entries.subList(0, Math.min(entries.size(), PAGE_SIZE))), hasNext, selection);
        }
    }

    private static Selection findSelection(java.sql.Connection connection, YearMonth month) throws SQLException {
        String sql = """
                SELECT %s, F.SELECTION_REASON,
                    TO_CHAR(F.PUBLISHED_AT AT TIME ZONE 'Asia/Seoul', 'YYYY-MM-DD') AS PUBLISHED_LABEL
                %s
                JOIN T_FEATURE F ON F.POST_ID = P.POST_ID
                WHERE %s AND F.FEATURE_KIND = 'MONTHLY_NOTE' AND F.TARGET_ON = ?
                    AND F.CANCELED_AT IS NULL AND F.PUBLISHED_AT <= SYSTIMESTAMP
                """.formatted(NOTE_FIELDS, PUBLIC_NOTES, VISIBLE);
        try (var statement = connection.prepareStatement(sql)) {
            statement.setDate(1, Date.valueOf(month.atDay(1)));
            try (var rows = statement.executeQuery()) {
                return rows.next() ? new Selection(entry(rows, 0, 0), rows.getString("SELECTION_REASON"),
                        rows.getString("PUBLISHED_LABEL")) : null;
            }
        }
    }

    private static Entry entry(ResultSet rows, long views, long likes) throws SQLException {
        return new Entry(rows.getLong("POST_ID"), rows.getString("POST_KIND"), rows.getString("AUTHOR"),
                rows.getString("EXCERPT"), rows.getString("CREATED_LABEL"), rows.getString("BOOK_TITLE"), views, likes);
    }
}
