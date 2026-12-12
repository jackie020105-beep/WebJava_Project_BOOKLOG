package booklog.admin;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

import booklog.member.vo.MemberSession;
import booklog.util.DbConnection;

public final class AdminModerationHistoryDAO {
    static final int PAGE_SIZE = 20;

    private static final String PERMISSION = """
            SELECT 1 FROM T_ADMIN_HISTORY_ACCESS G
            JOIN T_MEMBER M ON M.MEMBER_ID = G.ADMIN_ID
            WHERE M.MEMBER_ID = ? AND M.LOGIN_ID = ? AND M.AUTH_VERSION = ?
              AND M.ROLE_CODE = 'ADMIN' AND M.ACCOUNT_STATUS = 'ACTIVE'
            """;

    public record Entry(long id, Long reportId, long memberId, Long adminId, String partyRole,
                        Long postId, String postKind, String type, String category, String status, String outcome,
                        String reason, String occurredAt, String handledAt, String withdrawnAt, String retainUntil) {}

    public record HistoryPage(List<Entry> entries, boolean hasMore) {}

    public static boolean canView(MemberSession administrator) throws SQLException {
        if (administrator == null || !"ADMIN".equals(administrator.roleCode())) {
            return false;
        }
        try (var connection = DbConnection.open(); var statement = connection.prepareStatement(PERMISSION)) {
            bindAdministrator(statement, administrator);
            try (var rows = statement.executeQuery()) {
                return rows.next();
            }
        }
    }

    HistoryPage find(MemberSession administrator, Long memberId, String action, int page) throws SQLException {
        // The grant and expiry guards are part of the data query even after the controller checks access.
        String sql = """
                WITH PERMITTED AS (%s), RETAINED_HISTORY AS (
                    SELECT A.ACTION_ID AS ENTRY_ID, A.REPORT_ID, A.SUBJECT_NO AS MEMBER_NO, A.ADMIN_NO,
                           CAST(NULL AS VARCHAR2(10)) AS PARTY_ROLE, A.POST_NO, A.POST_KIND, A.ACTION_CODE,
                           R.CATEGORY_CODE, R.REPORT_STATUS, R.OUTCOME_CODE,
                           DBMS_LOB.SUBSTR(A.REASON, 500, 1) AS REASON_LABEL, A.ACTION_AT AS OCCURRED_AT,
                           R.HANDLED_AT, A.WITHDRAWN_AT, A.RETAIN_UNTIL
                    FROM T_MOD_ACTION A LEFT JOIN T_REPORT R ON R.REPORT_ID = A.REPORT_ID
                    WHERE A.RETAIN_UNTIL IS NULL OR A.RETAIN_UNTIL > SYSTIMESTAMP
                    UNION ALL
                    SELECT R.REPORT_ID AS ENTRY_ID, R.REPORT_ID, P.MEMBER_NO, R.HANDLED_BY AS ADMIN_NO,
                           P.PARTY_ROLE, R.POST_NO, R.POST_KIND, 'REPORT' AS ACTION_CODE,
                           R.CATEGORY_CODE, R.REPORT_STATUS, R.OUTCOME_CODE,
                           DBMS_LOB.SUBSTR(R.HANDLED_REASON, 500, 1) AS REASON_LABEL, R.REPORTED_AT AS OCCURRED_AT,
                           R.HANDLED_AT, P.WITHDRAWN_AT, P.RETAIN_UNTIL
                    FROM T_REPORT R JOIN T_REPORT_PARTY P ON P.REPORT_ID = R.REPORT_ID
                    WHERE P.RETAIN_UNTIL IS NULL OR P.RETAIN_UNTIL > SYSTIMESTAMP
                )
                SELECT H.ENTRY_ID, H.REPORT_ID, H.MEMBER_NO, H.ADMIN_NO, H.PARTY_ROLE, H.POST_NO, H.POST_KIND,
                       H.ACTION_CODE, H.CATEGORY_CODE, H.REPORT_STATUS, H.OUTCOME_CODE, H.REASON_LABEL,
                       TO_CHAR(H.OCCURRED_AT AT TIME ZONE 'Asia/Seoul', 'YYYY-MM-DD HH24:MI') AS OCCURRED_LABEL,
                       TO_CHAR(H.HANDLED_AT AT TIME ZONE 'Asia/Seoul', 'YYYY-MM-DD HH24:MI') AS HANDLED_LABEL,
                       TO_CHAR(H.WITHDRAWN_AT AT TIME ZONE 'Asia/Seoul', 'YYYY-MM-DD HH24:MI') AS WITHDRAWN_LABEL,
                       TO_CHAR(H.RETAIN_UNTIL AT TIME ZONE 'Asia/Seoul', 'YYYY-MM-DD HH24:MI') AS RETAIN_LABEL
                FROM RETAINED_HISTORY H CROSS JOIN PERMITTED G
                WHERE (? IS NULL OR H.MEMBER_NO = ?) AND (? IS NULL OR H.ACTION_CODE = ?)
                ORDER BY H.OCCURRED_AT DESC, H.ENTRY_ID DESC, H.ACTION_CODE, H.PARTY_ROLE
                OFFSET ? ROWS FETCH NEXT ? ROWS ONLY
                """.formatted(PERMISSION);
        try (var connection = DbConnection.open(); var statement = connection.prepareStatement(sql)) {
            bindAdministrator(statement, administrator);
            statement.setObject(4, memberId, Types.BIGINT);
            statement.setObject(5, memberId, Types.BIGINT);
            statement.setString(6, action);
            statement.setString(7, action);
            statement.setLong(8, ((long) page - 1) * PAGE_SIZE);
            statement.setInt(9, PAGE_SIZE + 1);
            try (var rows = statement.executeQuery()) {
                List<Entry> entries = new ArrayList<>(PAGE_SIZE);
                while (entries.size() < PAGE_SIZE && rows.next()) {
                    entries.add(new Entry(rows.getLong("ENTRY_ID"), rows.getObject("REPORT_ID", Long.class),
                            rows.getLong("MEMBER_NO"), rows.getObject("ADMIN_NO", Long.class),
                            rows.getString("PARTY_ROLE"), rows.getObject("POST_NO", Long.class),
                            rows.getString("POST_KIND"), rows.getString("ACTION_CODE"), rows.getString("CATEGORY_CODE"),
                            rows.getString("REPORT_STATUS"), rows.getString("OUTCOME_CODE"),
                            rows.getString("REASON_LABEL"), rows.getString("OCCURRED_LABEL"),
                            rows.getString("HANDLED_LABEL"), rows.getString("WITHDRAWN_LABEL"),
                            rows.getString("RETAIN_LABEL")));
                }
                return new HistoryPage(List.copyOf(entries), entries.size() == PAGE_SIZE && rows.next());
            }
        }
    }

    private static void bindAdministrator(PreparedStatement statement, MemberSession administrator)
            throws SQLException {
        statement.setLong(1, administrator.memberId());
        statement.setString(2, administrator.loginId());
        statement.setLong(3, administrator.authVersion());
    }
}
