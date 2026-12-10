package booklog.admin;

import java.io.StringReader;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import booklog.member.dao.MemberDAOImpl;
import booklog.member.vo.MemberSession;
import booklog.util.DbConnection;

public final class AdminMembersDAO {
    public static final int PAGE_SIZE = 10;

    public record Member(long id, String loginId, String name, String nickname, String phone,
                         String email, String status, String joinedAt) {
        public boolean suspended() {
            return "SUSPENDED".equals(status);
        }

        public String statusLabel() {
            return suspended() ? "이용 정지" : "정상";
        }
    }

    public record MemberPage(List<Member> members, long total, long matches, int page, int pageCount) {}

    public enum Action {
        SUSPEND("suspend", "이용 정지", "ACTIVE", "SUSPENDED"),
        RESTORE("restore", "이용 정지 해제", "SUSPENDED", "ACTIVE"),
        WITHDRAW("withdraw", "탈퇴 처리", null, null);

        private final String value;
        private final String label;
        private final String expectedStatus;
        private final String newStatus;

        Action(String value, String label, String expectedStatus, String newStatus) {
            this.value = value;
            this.label = label;
            this.expectedStatus = expectedStatus;
            this.newStatus = newStatus;
        }

        public static Action from(String value) {
            for (Action action : values()) {
                if (action.value.equals(value)) {
                    return action;
                }
            }
            throw new IllegalArgumentException("Unknown member action");
        }

        public String value() {
            return value;
        }

        public String label() {
            return label;
        }

        public boolean appliesTo(String status) {
            return expectedStatus == null || expectedStatus.equals(status);
        }
    }

    public enum Result { CHANGED, NOT_FOUND, CONFLICT, ADMIN_UNAVAILABLE }

    private static final String MEMBER_COLUMNS = """
            MEMBER_ID, LOGIN_ID, FULL_NAME, NICKNAME, PHONE_NO, EMAIL, ACCOUNT_STATUS,
            TO_CHAR(CREATED_AT AT TIME ZONE 'Asia/Seoul', 'YYYY-MM-DD') AS JOINED_AT
            """;
    private static final String MATCH = """
            (? IS NULL OR INSTR(LOWER(CASE WHEN ? = 'name' THEN FULL_NAME ELSE LOGIN_ID END), LOWER(?)) > 0)
            """;

    public MemberPage findMembers(String query, String field, int requestedPage) throws SQLException {
        String countSql = """
                SELECT COUNT(*) AS TOTAL, COUNT(CASE WHEN %s THEN 1 END) AS MATCHES
                FROM T_MEMBER WHERE ROLE_CODE = 'MEMBER'
                """.formatted(MATCH);
        String pageSql = """
                SELECT %s FROM T_MEMBER WHERE ROLE_CODE = 'MEMBER' AND %s
                ORDER BY CREATED_AT DESC, MEMBER_ID DESC
                OFFSET ? ROWS FETCH NEXT ? ROWS ONLY
                """.formatted(MEMBER_COLUMNS, MATCH);

        try (var connection = DbConnection.open();
             var count = connection.prepareStatement(countSql)) {
            bindSearch(count, query, field);
            long total;
            long matches;
            try (var rows = count.executeQuery()) {
                rows.next();
                total = rows.getLong("TOTAL");
                matches = rows.getLong("MATCHES");
            }
            int pageCount = (int) Math.min(Integer.MAX_VALUE, Math.ceilDiv(matches, PAGE_SIZE));
            int page = Math.min(requestedPage, Math.max(1, pageCount));
            List<Member> members = new ArrayList<>();
            if (matches > 0) {
                try (var result = connection.prepareStatement(pageSql)) {
                    bindSearch(result, query, field);
                    result.setLong(4, (long) (page - 1) * PAGE_SIZE);
                    result.setInt(5, PAGE_SIZE);
                    try (var rows = result.executeQuery()) {
                        while (rows.next()) {
                            members.add(readMember(rows));
                        }
                    }
                }
            }
            return new MemberPage(List.copyOf(members), total, matches, page, pageCount);
        }
    }

    public Optional<Member> findMember(long memberId) throws SQLException {
        String sql = "SELECT " + MEMBER_COLUMNS
                + " FROM T_MEMBER WHERE MEMBER_ID = ? AND ROLE_CODE = 'MEMBER'";
        try (var connection = DbConnection.open(); var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, memberId);
            try (var rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(readMember(rows)) : Optional.empty();
            }
        }
    }

    public Result change(MemberSession administrator, long memberId, Action action, String reason)
            throws SQLException {
        try (var connection = DbConnection.open()) {
            connection.setAutoCommit(false);
            try {
                Result result = change(connection, administrator, memberId, action, reason);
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

    private static Result change(Connection connection, MemberSession administrator, long memberId,
                                 Action action, String reason) throws SQLException {
        if (!AdminAccess.lockCurrentAdmin(connection, administrator)) {
            return Result.ADMIN_UNAVAILABLE;
        }
        String status = lockMemberStatus(connection, memberId);
        if (status == null) {
            return Result.NOT_FOUND;
        }
        if (!action.appliesTo(status)) {
            return Result.CONFLICT;
        }

        recordAction(connection, administrator.memberId(), memberId, action, reason);
        if (action == Action.WITHDRAW) {
            return MemberDAOImpl.deleteLockedMember(connection, memberId) ? Result.CHANGED : Result.CONFLICT;
        }

        String sql = """
                UPDATE T_MEMBER SET ACCOUNT_STATUS = ?, AUTH_VERSION = AUTH_VERSION + 1
                WHERE MEMBER_ID = ? AND ROLE_CODE = 'MEMBER' AND ACCOUNT_STATUS = ?
                """;
        try (var update = connection.prepareStatement(sql)) {
            update.setString(1, action.newStatus);
            update.setLong(2, memberId);
            update.setString(3, action.expectedStatus);
            if (update.executeUpdate() != 1) {
                return Result.CONFLICT;
            }
        }
        try (var tokens = connection.prepareStatement("""
                DELETE FROM T_AUTH_TOKEN WHERE MEMBER_ID = ? AND TOKEN_SCOPE = 'REMEMBER'
                """)) {
            tokens.setLong(1, memberId);
            tokens.executeUpdate();
        }
        return Result.CHANGED;
    }

    private static String lockMemberStatus(Connection connection, long memberId) throws SQLException {
        try (var statement = connection.prepareStatement("""
                SELECT ACCOUNT_STATUS FROM T_MEMBER WHERE MEMBER_ID = ? AND ROLE_CODE = 'MEMBER' FOR UPDATE
                """)) {
            statement.setLong(1, memberId);
            try (var rows = statement.executeQuery()) {
                return rows.next() ? rows.getString("ACCOUNT_STATUS") : null;
            }
        }
    }

    private static void recordAction(Connection connection, long adminId, long memberId, Action action,
                                     String reason) throws SQLException {
        String sql = """
                INSERT INTO T_MOD_ACTION (ADMIN_NO, SUBJECT_NO, ACTION_CODE, REASON)
                VALUES (?, ?, ?, ?)
                """;
        try (var statement = connection.prepareStatement(sql); var text = new StringReader(reason)) {
            statement.setLong(1, adminId);
            statement.setLong(2, memberId);
            statement.setString(3, action.name());
            statement.setClob(4, text, reason.length());
            statement.executeUpdate();
        }
    }

    private static void bindSearch(PreparedStatement statement, String query, String field) throws SQLException {
        String keyword = query.isEmpty() ? null : query;
        statement.setString(1, keyword);
        statement.setString(2, field);
        statement.setString(3, keyword);
    }

    private static Member readMember(ResultSet rows) throws SQLException {
        return new Member(rows.getLong("MEMBER_ID"), rows.getString("LOGIN_ID"), rows.getString("FULL_NAME"),
                rows.getString("NICKNAME"), rows.getString("PHONE_NO"), rows.getString("EMAIL"),
                rows.getString("ACCOUNT_STATUS"), rows.getString("JOINED_AT"));
    }
}
