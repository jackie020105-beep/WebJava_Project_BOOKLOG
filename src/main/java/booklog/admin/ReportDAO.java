package booklog.admin;

import java.io.StringReader;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

import booklog.member.vo.MemberSession;
import booklog.shelf.dao.BookshelfDAO;
import booklog.util.DbConnection;

public final class ReportDAO {
    public enum Category {
        SPAM("광고·도배"), ABUSE("욕설·괴롭힘"), COPYRIGHT("저작권 침해"), OTHER("기타");
        private final String label;
        Category(String label) { this.label = label; }
        public String label() { return label; }
    }

    public enum Status {
        PENDING("접수"), RESOLVED("처리 완료");
        private final String label;
        Status(String label) { this.label = label; }
        public String label() { return label; }
    }

    public enum Outcome {
        VIOLATION("위반 확인"), NO_VIOLATION("위반 없음"), INSUFFICIENT("확인 불가");
        private final String label;
        Outcome(String label) { this.label = label; }
        public String label() { return label; }
    }

    public enum PostState {
        PUBLIC("공개"), HIDDEN("숨김"), PRIVATE("비공개"), DELETED("삭제");
        private final String label;
        PostState(String label) { this.label = label; }
        public String label() { return label; }
    }

    enum Action { RESOLVE, WARN, HIDE, RESTORE, IDENTITY_VIEW }
    enum Result { SAVED, NOT_FOUND, FORBIDDEN, CONFLICT }
    record ProcessResult(Result result, String loginId) {}
    public record PostTarget(long id, String kind, String bookPath) {
        public String kindLabel() { return ReportDAO.kindLabel(kind); }
    }
    public record ReportSummary(long id, long postId, String kind, Category category, Status status,
                                Outcome outcome, String reportedAt, PostState postState) {
        public String kindLabel() { return ReportDAO.kindLabel(kind); }
    }
    public record ReportDetail(ReportSummary summary, String reportReason, String body, String handledReason,
                               String handledAt, boolean anonymous, boolean hasSubject, boolean warned) {}
    private record CurrentPost(long author, String visibility, boolean hidden) {
        boolean hasPublicEvidence() { return !"PRIVATE".equals(visibility); }
    }

    private static final String CURRENT_PARTY = "(T.RETAIN_UNTIL IS NULL OR T.RETAIN_UNTIL > SYSTIMESTAMP)";
    private static final String REPORT_COLUMNS = """
            R.REPORT_ID, R.POST_NO, R.POST_KIND, R.CATEGORY_CODE, R.REPORT_STATUS, R.OUTCOME_CODE,
            TO_CHAR(R.REPORTED_AT AT TIME ZONE 'Asia/Seoul', 'YYYY-MM-DD HH24:MI') AS REPORTED_LABEL,
            CASE WHEN P.POST_ID IS NULL THEN 'DELETED' WHEN P.VISIBILITY = 'PRIVATE' THEN 'PRIVATE'
                 WHEN P.HIDDEN_FLAG = 'Y' THEN 'HIDDEN' ELSE 'PUBLIC' END AS POST_STATE
            """;
    private static final String REPORT_TABLES = """
            FROM T_REPORT R
            LEFT JOIN T_POST P ON P.POST_ID = R.POST_NO AND P.POST_KIND = R.POST_KIND
            """;
    private static final String PARTY_EXISTS = """
            EXISTS (
                SELECT 1 FROM T_REPORT_PARTY T WHERE T.REPORT_ID = R.REPORT_ID AND %s
                  AND (
                      (T.WITHDRAWN_AT IS NULL AND EXISTS (
                          SELECT 1 FROM T_MEMBER LIVE WHERE LIVE.MEMBER_ID = T.MEMBER_NO
                      ))
                      OR EXISTS (SELECT 1 FROM T_ADMIN_HISTORY_ACCESS G WHERE G.ADMIN_ID = ?)
                  )
            )
            """.formatted(CURRENT_PARTY);

    private static final Pattern EMAIL = Pattern.compile("(?i)[\\w.!#$%&'*+/=?^|{}~-]+@[a-z0-9.-]+\\.[a-z]{2,}");
    private static final Pattern PHONE = Pattern.compile("(?<!\\d)(?:(?:\\+82[- .]?)|0)(?:1\\d|2|[3-6]\\d)[- .]?\\d{3,4}[- .]?\\d{4}(?!\\d)");
    private static final Pattern RESIDENT_NUMBER = Pattern.compile("(?<!\\d)\\d{6}[- ]?[1-8]\\d{6}(?!\\d)");

    private final BookshelfDAO shelves;

    ReportDAO(BookshelfDAO shelves) {
        this.shelves = shelves;
    }

    Optional<PostTarget> target(long id) throws SQLException {
        String sql = """
                SELECT P.POST_KIND, S.BOOK_ID, B.SOURCE_CODE, B.YES24_PRODUCT_ID
                FROM T_POST P
                JOIN T_SHELF S ON S.SHELF_ID = P.SHELF_ID
                JOIN T_BOOK B ON B.BOOK_ID = S.BOOK_ID
                WHERE P.POST_ID = ? AND P.POST_KIND IN ('DAILY', 'FINAL', 'REVIEW', 'QUOTE')
                  AND P.VISIBILITY IN ('ANONYMOUS', 'NICKNAME') AND P.HIDDEN_FLAG = 'N'
                """;
        try (var connection = DbConnection.open(); var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (var rows = statement.executeQuery()) {
                if (!rows.next()) {
                    return Optional.empty();
                }
                String itemId = rows.getString("YES24_PRODUCT_ID");
                String path = "YES24".equals(rows.getString("SOURCE_CODE")) && itemId != null
                        && itemId.matches("[1-9][0-9]{0,18}")
                        ? "/publicBook.do?itemId=" + itemId : "/registeredBook.do?bookId=" + rows.getLong("BOOK_ID");
                return Optional.of(new PostTarget(id, rows.getString("POST_KIND"), path));
            }
        }
    }

    Result submit(MemberSession reporter, PostTarget target, Category category, String reason) throws SQLException {
        return transact(connection -> {
            Long author = currentAuthor(connection, target.id());
            if (author == null) {
                return Result.NOT_FOUND;
            }
            // Match the existing member-before-post lock order. Use ID order when locking two members.
            if (author < reporter.memberId() && !lockMember(connection, author)) {
                return Result.NOT_FOUND;
            }
            if (!shelves.lockActiveMember(connection, reporter)) {
                return Result.FORBIDDEN;
            }
            if (author > reporter.memberId() && !lockMember(connection, author)) {
                return Result.NOT_FOUND;
            }
            CurrentPost post = lockPost(connection, target.id(), target.kind());
            if (post == null || post.author() != author || !post.hasPublicEvidence() || post.hidden()) {
                return Result.NOT_FOUND;
            }
            if (pendingReportExists(connection, reporter.memberId(), target.id())) {
                return Result.CONFLICT;
            }

            long reportId;
            try (var statement = connection.prepareStatement("""
                    INSERT INTO T_REPORT (POST_NO, POST_KIND, CATEGORY_CODE, REPORT_STATUS)
                    VALUES (?, ?, ?, 'PENDING')
                    """, new String[] {"REPORT_ID"})) {
                statement.setLong(1, target.id());
                statement.setString(2, target.kind());
                statement.setString(3, category.name());
                statement.executeUpdate();
                try (var keys = statement.getGeneratedKeys()) {
                    if (!keys.next()) {
                        throw new SQLException("The report insert did not return REPORT_ID.");
                    }
                    reportId = keys.getLong(1);
                }
            }
            addReporter(connection, reportId, reporter.memberId(), redact(reason));
            try (var statement = connection.prepareStatement("""
                    INSERT INTO T_REPORT_PARTY (REPORT_ID, PARTY_ROLE, MEMBER_NO)
                    VALUES (?, 'SUBJECT', ?)
                    """)) {
                statement.setLong(1, reportId);
                statement.setLong(2, author);
                statement.executeUpdate();
            }
            return Result.SAVED;
        });
    }

    private static Long currentAuthor(Connection connection, long postId) throws SQLException {
        try (var statement = connection.prepareStatement("""
                SELECT S.MEMBER_ID FROM T_POST P JOIN T_SHELF S ON S.SHELF_ID = P.SHELF_ID
                WHERE P.POST_ID = ?
                """)) {
            statement.setLong(1, postId);
            try (var rows = statement.executeQuery()) {
                return rows.next() ? rows.getLong(1) : null;
            }
        }
    }

    private static boolean lockMember(Connection connection, long id) throws SQLException {
        try (var statement = connection.prepareStatement("""
                SELECT MEMBER_ID FROM T_MEMBER WHERE MEMBER_ID = ? AND ROLE_CODE = 'MEMBER' FOR UPDATE
                """)) {
            statement.setLong(1, id);
            try (var rows = statement.executeQuery()) {
                return rows.next();
            }
        }
    }

    private static CurrentPost lockPost(Connection connection, long postId, String kind) throws SQLException {
        try (var statement = connection.prepareStatement("""
                SELECT S.MEMBER_ID, P.VISIBILITY, P.HIDDEN_FLAG
                FROM T_POST P JOIN T_SHELF S ON S.SHELF_ID = P.SHELF_ID
                WHERE P.POST_ID = ? AND P.POST_KIND = ?
                FOR UPDATE OF P.POST_ID
                """)) {
            statement.setLong(1, postId);
            statement.setString(2, kind);
            try (var rows = statement.executeQuery()) {
                return rows.next() ? new CurrentPost(rows.getLong(1), rows.getString(2), "Y".equals(rows.getString(3))) : null;
            }
        }
    }

    private static boolean pendingReportExists(Connection connection, long reporter, long postId) throws SQLException {
        try (var statement = connection.prepareStatement("""
                SELECT 1 FROM T_REPORT R
                JOIN T_REPORT_PARTY T ON T.REPORT_ID = R.REPORT_ID AND T.PARTY_ROLE = 'REPORTER'
                WHERE R.POST_NO = ? AND R.REPORT_STATUS = 'PENDING' AND T.MEMBER_NO = ?
                FETCH FIRST 1 ROW ONLY
                """)) {
            statement.setLong(1, postId);
            statement.setLong(2, reporter);
            try (var rows = statement.executeQuery()) {
                return rows.next();
            }
        }
    }

    private static void addReporter(Connection connection, long reportId, long reporter, String reason)
            throws SQLException {
        try (var statement = connection.prepareStatement("""
                INSERT INTO T_REPORT_PARTY (REPORT_ID, PARTY_ROLE, MEMBER_NO, REPORT_REASON)
                VALUES (?, 'REPORTER', ?, ?)
                """); var reader = new StringReader(reason)) {
            statement.setLong(1, reportId);
            statement.setLong(2, reporter);
            statement.setClob(3, reader, reason.length());
            statement.executeUpdate();
        }
    }

    List<ReportSummary> list(MemberSession administrator, Status status) throws SQLException {
        String sql = "SELECT " + REPORT_COLUMNS + REPORT_TABLES
                + " WHERE (? IS NULL OR R.REPORT_STATUS = ?) AND " + PARTY_EXISTS
                + " ORDER BY R.REPORTED_AT DESC, R.REPORT_ID DESC";
        String code = status == null ? null : status.name();
        try (var connection = DbConnection.open(); var statement = connection.prepareStatement(sql)) {
            statement.setString(1, code);
            statement.setString(2, code);
            statement.setLong(3, administrator.memberId());
            try (var rows = statement.executeQuery()) {
                List<ReportSummary> reports = new ArrayList<>();
                while (rows.next()) {
                    reports.add(readSummary(rows));
                }
                return List.copyOf(reports);
            }
        }
    }

    Optional<ReportDetail> detail(MemberSession administrator, long id) throws SQLException {
        String sql = "SELECT " + REPORT_COLUMNS + """
                , U.REPORT_REASON, E.BODY AS EVIDENCE_BODY, E.VISIBILITY AS EVIDENCE_VISIBILITY,
                  R.HANDLED_REASON, TO_CHAR(R.HANDLED_AT AT TIME ZONE 'Asia/Seoul', 'YYYY-MM-DD HH24:MI') AS HANDLED_LABEL,
                  CASE WHEN S_MEMBER.MEMBER_ID IS NULL THEN 0 ELSE 1 END AS HAS_SUBJECT,
                  CASE WHEN EXISTS (SELECT 1 FROM T_MOD_ACTION A WHERE A.REPORT_ID = R.REPORT_ID
                    AND A.ACTION_CODE = 'WARN' AND (A.RETAIN_UNTIL IS NULL OR A.RETAIN_UNTIL > SYSTIMESTAMP))
                    THEN 1 ELSE 0 END AS WARNED
                """ + REPORT_TABLES + """
                LEFT JOIN T_POST E ON E.POST_ID = P.POST_ID AND E.VISIBILITY IN ('ANONYMOUS', 'NICKNAME')
                LEFT JOIN T_REPORT_PARTY U ON U.REPORT_ID = R.REPORT_ID AND U.PARTY_ROLE = 'REPORTER'
                    AND (U.RETAIN_UNTIL IS NULL OR U.RETAIN_UNTIL > SYSTIMESTAMP)
                LEFT JOIN T_REPORT_PARTY V ON V.REPORT_ID = R.REPORT_ID AND V.PARTY_ROLE = 'SUBJECT'
                    AND (V.RETAIN_UNTIL IS NULL OR V.RETAIN_UNTIL > SYSTIMESTAMP)
                LEFT JOIN T_MEMBER S_MEMBER ON S_MEMBER.MEMBER_ID = V.MEMBER_NO AND S_MEMBER.ROLE_CODE = 'MEMBER'

                WHERE R.REPORT_ID = ? AND
                """ + PARTY_EXISTS;
        try (var connection = DbConnection.open(); var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            statement.setLong(2, administrator.memberId());
            try (var rows = statement.executeQuery()) {
                if (!rows.next()) {
                    return Optional.empty();
                }
                return Optional.of(new ReportDetail(readSummary(rows), redact(rows.getString("REPORT_REASON")),
                        redact(rows.getString("EVIDENCE_BODY")), redact(rows.getString("HANDLED_REASON")),
                        rows.getString("HANDLED_LABEL"), "ANONYMOUS".equals(rows.getString("EVIDENCE_VISIBILITY")),
                        rows.getInt("HAS_SUBJECT") == 1, rows.getInt("WARNED") == 1));
            }
        }
    }

    ProcessResult process(MemberSession admin, long id, Action action, Outcome outcome, String reason)
            throws SQLException {
        return transact(connection -> {
            if (!AdminAccess.lockCurrentAdmin(connection, admin)) {
                return result(Result.FORBIDDEN);
            }
            Long subject = subject(connection, id);
            boolean liveSubject = subject != null && lockMember(connection, subject);
            if (!lockReport(connection, id, admin.memberId())) {
                return result(Result.NOT_FOUND);
            }
            ReportSummary report = summary(connection, id);
            CurrentPost post = lockPost(connection, report.postId(), report.kind());
            boolean hasEvidence = post != null && post.hasPublicEvidence();
            boolean canActOnMember = liveSubject && hasEvidence && post.author() == subject;
            String moderatedReason = redact(reason);

            return switch (action) {
                case RESOLVE -> {
                    if (report.status() != Status.PENDING || (outcome == Outcome.VIOLATION && !hasEvidence)) {
                        yield result(Result.CONFLICT);
                    }
                    resolve(connection, id, admin.memberId(), outcome, moderatedReason);
                    yield result(Result.SAVED);
                }
                case WARN, HIDE -> {
                    if (!canActOnMember || (report.status() == Status.RESOLVED && report.outcome() != Outcome.VIOLATION)
                            || (report.status() == Status.PENDING && outcome != Outcome.VIOLATION)
                            || (action == Action.WARN && warned(connection, id))
                            || (action == Action.HIDE && post.hidden())) {
                        yield result(Result.CONFLICT);
                    }
                    if (action == Action.HIDE) {
                        setHidden(connection, report.postId(), true);
                    }
                    if (report.status() == Status.PENDING) {
                        resolve(connection, id, admin.memberId(), outcome, moderatedReason);
                    }
                    recordAction(connection, report, admin.memberId(), subject, action, moderatedReason);
                    yield result(Result.SAVED);
                }
                case RESTORE -> {
                    if (!canActOnMember || !post.hidden()) {
                        yield result(Result.CONFLICT);
                    }
                    setHidden(connection, report.postId(), false);
                    recordAction(connection, report, admin.memberId(), subject, action, moderatedReason);
                    yield result(Result.SAVED);
                }
                case IDENTITY_VIEW -> {
                    if (!canActOnMember || !"ANONYMOUS".equals(post.visibility())) {
                        yield result(Result.CONFLICT);
                    }
                    String loginId = authorLoginId(connection, subject);
                    recordAction(connection, report, admin.memberId(), subject, action, moderatedReason);
                    yield new ProcessResult(Result.SAVED, loginId);
                }
            };
        });
    }

    private static ProcessResult result(Result result) {
        return new ProcessResult(result, null);
    }

    private static Long subject(Connection connection, long id) throws SQLException {
        try (var statement = connection.prepareStatement("""
                SELECT T.MEMBER_NO FROM T_REPORT_PARTY T
                WHERE T.REPORT_ID = ? AND T.PARTY_ROLE = 'SUBJECT' AND
                """ + CURRENT_PARTY)) {
            statement.setLong(1, id);
            try (var rows = statement.executeQuery()) {
                return rows.next() ? rows.getLong(1) : null;
            }
        }
    }

    private static boolean lockReport(Connection connection, long id, long adminId) throws SQLException {
        try (var statement = connection.prepareStatement("""
                SELECT R.REPORT_ID FROM T_REPORT R WHERE R.REPORT_ID = ? AND
                """ + PARTY_EXISTS + " FOR UPDATE")) {
            statement.setLong(1, id);
            statement.setLong(2, adminId);
            try (var rows = statement.executeQuery()) {
                return rows.next();
            }
        }
    }

    private static ReportSummary summary(Connection connection, long id) throws SQLException {
        try (var statement = connection.prepareStatement("SELECT " + REPORT_COLUMNS + REPORT_TABLES
                + " WHERE R.REPORT_ID = ?")) {
            statement.setLong(1, id);
            try (var rows = statement.executeQuery()) {
                if (!rows.next()) {
                    throw new SQLException("The locked report was unavailable.");
                }
                return readSummary(rows);
            }
        }
    }

    private static ReportSummary readSummary(ResultSet rows) throws SQLException {
        String outcome = rows.getString("OUTCOME_CODE");
        return new ReportSummary(rows.getLong("REPORT_ID"), rows.getLong("POST_NO"), rows.getString("POST_KIND"),
                Category.valueOf(rows.getString("CATEGORY_CODE")), Status.valueOf(rows.getString("REPORT_STATUS")),
                outcome == null ? null : Outcome.valueOf(outcome), rows.getString("REPORTED_LABEL"),
                PostState.valueOf(rows.getString("POST_STATE")));
    }

    private static boolean warned(Connection connection, long id) throws SQLException {
        try (var statement = connection.prepareStatement("""
                SELECT 1 FROM T_MOD_ACTION WHERE REPORT_ID = ? AND ACTION_CODE = 'WARN' FETCH FIRST 1 ROW ONLY
                """)) {
            statement.setLong(1, id);
            try (var rows = statement.executeQuery()) {
                return rows.next();
            }
        }
    }

    private static void setHidden(Connection connection, long id, boolean hidden) throws SQLException {
        try (var statement = connection.prepareStatement("UPDATE T_POST SET HIDDEN_FLAG = ? WHERE POST_ID = ?")) {
            statement.setString(1, hidden ? "Y" : "N");
            statement.setLong(2, id);
            statement.executeUpdate();
        }
    }

    private static void resolve(Connection connection, long id, long admin, Outcome outcome, String reason)
            throws SQLException {
        try (var statement = connection.prepareStatement("""
                UPDATE T_REPORT SET REPORT_STATUS = 'RESOLVED', OUTCOME_CODE = ?, HANDLED_BY = ?,
                    HANDLED_AT = SYSTIMESTAMP, HANDLED_REASON = ?
                WHERE REPORT_ID = ?
                """); var reader = new StringReader(reason)) {
            statement.setString(1, outcome.name());
            statement.setLong(2, admin);
            statement.setClob(3, reader, reason.length());
            statement.setLong(4, id);
            statement.executeUpdate();
        }
    }

    private static void recordAction(Connection connection, ReportSummary report, long admin, long subject,
                                     Action action, String reason) throws SQLException {
        try (var statement = connection.prepareStatement("""
                INSERT INTO T_MOD_ACTION (REPORT_ID, ADMIN_NO, SUBJECT_NO, POST_NO, POST_KIND, ACTION_CODE, REASON)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """); var reader = new StringReader(reason)) {
            statement.setLong(1, report.id());
            statement.setLong(2, admin);
            statement.setLong(3, subject);
            statement.setLong(4, report.postId());
            statement.setString(5, report.kind());
            statement.setString(6, action.name());
            statement.setClob(7, reader, reason.length());
            statement.executeUpdate();
        }
    }

    private static String authorLoginId(Connection connection, long subject) throws SQLException {
        try (var statement = connection.prepareStatement("SELECT LOGIN_ID FROM T_MEMBER WHERE MEMBER_ID = ?")) {
            statement.setLong(1, subject);
            try (var rows = statement.executeQuery()) {
                if (!rows.next()) {
                    throw new SQLException("The locked author was unavailable.");
                }
                return rows.getString(1);
            }
        }
    }

    private static String redact(String value) {
        if (value == null) {
            return null;
        }
        String redacted = EMAIL.matcher(value).replaceAll("[이메일 숨김]");
        redacted = PHONE.matcher(redacted).replaceAll("[전화번호 숨김]");
        return RESIDENT_NUMBER.matcher(redacted).replaceAll("[개인 식별번호 숨김]");
    }

    private static String kindLabel(String kind) {
        return switch (kind) {
            case "REVIEW" -> "리뷰";
            case "QUOTE" -> "글귀";
            default -> "독후감";
        };
    }

    private static <T> T transact(Transaction<T> operation) throws SQLException {
        try (var connection = DbConnection.open()) {
            connection.setAutoCommit(false);
            try {
                T value = operation.run(connection);
                connection.commit();
                return value;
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

    @FunctionalInterface
    private interface Transaction<T> {
        T run(Connection connection) throws SQLException;
    }
}
