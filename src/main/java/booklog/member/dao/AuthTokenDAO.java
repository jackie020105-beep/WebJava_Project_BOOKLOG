package booklog.member.dao;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Optional;

import booklog.member.vo.MemberSession;
import booklog.util.DbConnection;

public class AuthTokenDAO {
    public boolean insertRememberToken(byte[] tokenHash, MemberSession member, int lifetimeSeconds)
            throws SQLException {
        String lockMember = """
                SELECT MEMBER_ID FROM T_MEMBER
                WHERE MEMBER_ID = ? AND AUTH_VERSION = ? AND ACCOUNT_STATUS = 'ACTIVE' AND ROLE_CODE = ?
                FOR UPDATE
                """;
        String insert = """
                INSERT INTO T_AUTH_TOKEN (TOKEN_HASH, MEMBER_ID, TOKEN_SCOPE, ISSUED_AT, EXPIRES_AT)
                VALUES (?, ?, 'REMEMBER', SYSTIMESTAMP, SYSTIMESTAMP + NUMTODSINTERVAL(?, 'SECOND'))
                """;
        try (var connection = DbConnection.open()) {
            connection.setAutoCommit(false);
            try (var lock = connection.prepareStatement(lockMember);
                 var statement = connection.prepareStatement(insert)) {
                lock.setLong(1, member.memberId());
                lock.setLong(2, member.authVersion());
                lock.setString(3, member.roleCode());
                try (var row = lock.executeQuery()) {
                    if (!row.next()) {
                        connection.rollback();
                        return false;
                    }
                }
                statement.setBytes(1, tokenHash);
                statement.setLong(2, member.memberId());
                statement.setInt(3, lifetimeSeconds);
                boolean issued = statement.executeUpdate() == 1;
                connection.commit();
                return issued;
            } catch (SQLException error) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackError) {
                    error.addSuppressed(rollbackError);
                }
                throw error;
            }
        }
    }

    public Optional<MemberSession> findByRememberToken(byte[] tokenHash, long authVersion)
            throws SQLException {
        String sql = """
                SELECT M.MEMBER_ID, M.LOGIN_ID, M.ROLE_CODE, M.AUTH_VERSION
                FROM T_AUTH_TOKEN T
                JOIN T_MEMBER M ON M.MEMBER_ID = T.MEMBER_ID
                WHERE T.TOKEN_HASH = ?
                  AND T.TOKEN_SCOPE = 'REMEMBER'
                  AND T.EXPIRES_AT > SYSTIMESTAMP
                  AND M.ACCOUNT_STATUS = 'ACTIVE'
                  AND M.AUTH_VERSION = ?
                """;
        try (var connection = DbConnection.open();
             var statement = connection.prepareStatement(sql)) {
            statement.setBytes(1, tokenHash);
            statement.setLong(2, authVersion);
            try (var rows = statement.executeQuery()) {
                if (!rows.next()) {
                    return Optional.empty();
                }
                return Optional.of(new MemberSession(
                        rows.getLong("MEMBER_ID"), rows.getString("LOGIN_ID"),
                        rows.getString("ROLE_CODE"), rows.getLong("AUTH_VERSION")));
            }
        }
    }

    public boolean isCurrent(MemberSession member) throws SQLException {
        String sql = """
                SELECT 1 FROM T_MEMBER
                WHERE MEMBER_ID = ? AND AUTH_VERSION = ? AND ACCOUNT_STATUS = 'ACTIVE'
                  AND ROLE_CODE = ?
                """;
        try (var connection = DbConnection.open();
             var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, member.memberId());
            statement.setLong(2, member.authVersion());
            statement.setString(3, member.roleCode());
            try (var rows = statement.executeQuery()) {
                return rows.next();
            }
        }
    }

    public void revokeLogin(MemberSession member) throws SQLException {
        String updateVersion = """
                UPDATE T_MEMBER SET AUTH_VERSION = AUTH_VERSION + 1
                WHERE MEMBER_ID = ? AND AUTH_VERSION = ?
                """;
        try (var connection = DbConnection.open()) {
            connection.setAutoCommit(false);
            try (var update = connection.prepareStatement(updateVersion)) {
                update.setLong(1, member.memberId());
                update.setLong(2, member.authVersion());
                if (update.executeUpdate() == 1) {
                    deleteRememberTokens(connection, member.memberId());
                }
                connection.commit();
            } catch (SQLException e) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackError) {
                    e.addSuppressed(rollbackError);
                }
                throw e;
            }
        }
    }

    static void deleteRememberTokens(Connection connection, long memberId) throws SQLException {
        String sql = "DELETE FROM T_AUTH_TOKEN WHERE MEMBER_ID = ? AND TOKEN_SCOPE = 'REMEMBER'";
        try (var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, memberId);
            statement.executeUpdate();
        }
    }
}
