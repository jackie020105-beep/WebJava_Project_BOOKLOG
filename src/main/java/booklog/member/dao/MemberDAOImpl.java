package booklog.member.dao;

import java.sql.SQLException;
import java.util.Optional;

import booklog.member.vo.MemberCredentials;
import booklog.member.vo.MemberProfile;
import booklog.member.vo.MemberSession;
import booklog.util.DbConnection;

public class MemberDAOImpl implements MemberDAO {
    @Override
    public boolean existsByLoginId(String loginId) throws SQLException {
        return exists("SELECT 1 FROM T_MEMBER WHERE LOGIN_ID = ?", loginId, null);
    }

    @Override
    public boolean existsByNickname(String nickname) throws SQLException {
        return exists("SELECT 1 FROM T_MEMBER WHERE NICKNAME = ?", nickname, null);
    }

    @Override
    public boolean existsByPhoneNo(String phoneNo) throws SQLException {
        return exists("SELECT 1 FROM T_MEMBER WHERE PHONE_NO = ?", phoneNo, null);
    }

    private boolean exists(String sql, String value, Long excludedMemberId) throws SQLException {
        try (var connection = DbConnection.open();
             var statement = connection.prepareStatement(sql)) {
            statement.setString(1, value);
            if (excludedMemberId != null) {
                statement.setLong(2, excludedMemberId);
            }
            try (var rows = statement.executeQuery()) {
                return rows.next();
            }
        }
    }

    @Override
    public Optional<MemberCredentials> findCredentialsByLoginId(String loginId)
            throws SQLException {
        String sql = """
                SELECT MEMBER_ID, LOGIN_ID, PASSWORD_HASH, ROLE_CODE, ACCOUNT_STATUS, AUTH_VERSION
                FROM T_MEMBER
                WHERE LOGIN_ID = ?
                """;

        try (var connection = DbConnection.open();
             var statement = connection.prepareStatement(sql)) {
            statement.setString(1, loginId);
            try (var rows = statement.executeQuery()) {
                if (!rows.next()) {
                    return Optional.empty();
                }
                return Optional.of(new MemberCredentials(
                        rows.getLong("MEMBER_ID"),
                        rows.getString("LOGIN_ID"),
                        rows.getString("PASSWORD_HASH"),
                        rows.getString("ROLE_CODE"),
                        rows.getString("ACCOUNT_STATUS"),
                        rows.getLong("AUTH_VERSION")));
            }
        }
    }

    @Override
    public Optional<MemberProfile> findOwnProfile(MemberSession member) throws SQLException {
        String sql = """
                SELECT LOGIN_ID, FULL_NAME, EMAIL, NICKNAME, PHONE_NO
                FROM T_MEMBER
                WHERE MEMBER_ID = ? AND AUTH_VERSION = ?
                  AND ACCOUNT_STATUS = 'ACTIVE' AND ROLE_CODE = 'MEMBER'
                """;
        try (var connection = DbConnection.open();
             var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, member.memberId());
            statement.setLong(2, member.authVersion());
            try (var rows = statement.executeQuery()) {
                if (!rows.next()) {
                    return Optional.empty();
                }
                return Optional.of(new MemberProfile(
                        rows.getString("LOGIN_ID"), rows.getString("FULL_NAME"),
                        rows.getString("EMAIL"), rows.getString("NICKNAME"),
                        rows.getString("PHONE_NO")));
            }
        }
    }

    @Override
    public boolean existsNicknameForAnotherMember(String nickname, long memberId) throws SQLException {
        return exists("SELECT 1 FROM T_MEMBER WHERE NICKNAME = ? AND MEMBER_ID <> ?", nickname, memberId);
    }

    @Override
    public boolean existsPhoneForAnotherMember(String phoneNo, long memberId) throws SQLException {
        return exists("SELECT 1 FROM T_MEMBER WHERE PHONE_NO = ? AND MEMBER_ID <> ?", phoneNo, memberId);
    }

    @Override
    public boolean updateOwnProfile(MemberSession member, MemberProfile profile, String newPasswordHash)
            throws SQLException {
        String sql = """
                UPDATE T_MEMBER
                SET FULL_NAME = ?, EMAIL = ?, NICKNAME = ?, PHONE_NO = ?,
                    PASSWORD_HASH = COALESCE(?, PASSWORD_HASH), AUTH_VERSION = AUTH_VERSION + ?
                WHERE MEMBER_ID = ? AND AUTH_VERSION = ?
                  AND ROLE_CODE = 'MEMBER' AND ACCOUNT_STATUS = 'ACTIVE'
                """;

        try (var connection = DbConnection.open()) {
            connection.setAutoCommit(false);
            try (var statement = connection.prepareStatement(sql)) {
                statement.setString(1, profile.fullName());
                statement.setString(2, profile.email());
                statement.setString(3, profile.nickname());
                statement.setString(4, profile.phoneNo());
                statement.setString(5, newPasswordHash);
                statement.setInt(6, newPasswordHash == null ? 0 : 1);
                statement.setLong(7, member.memberId());
                statement.setLong(8, member.authVersion());

                boolean updated = statement.executeUpdate() == 1;
                if (updated && newPasswordHash != null) {
                    AuthTokenDAO.deleteRememberTokens(connection, member.memberId());
                }
                connection.commit();
                return updated;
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

    @Override
    public boolean deleteOwnActiveAccount(MemberSession member) throws SQLException {
        return deleteOwnAccount(member, "ACTIVE");
    }

    @Override
    public boolean deleteOwnSuspendedAccount(MemberSession member) throws SQLException {
        return deleteOwnAccount(member, "SUSPENDED");
    }

    private boolean deleteOwnAccount(MemberSession member, String accountStatus) throws SQLException {
        String lockMember = """
                SELECT MEMBER_ID FROM T_MEMBER
                WHERE MEMBER_ID = ? AND LOGIN_ID = ? AND AUTH_VERSION = ?
                  AND ROLE_CODE = 'MEMBER' AND ACCOUNT_STATUS = ?
                FOR UPDATE
                """;
        String deleteTokens = "DELETE FROM T_AUTH_TOKEN WHERE MEMBER_ID = ?";
        String deleteMember = "DELETE FROM T_MEMBER WHERE MEMBER_ID = ?";

        try (var connection = DbConnection.open()) {
            connection.setAutoCommit(false);
            try (var lock = connection.prepareStatement(lockMember);
                 var tokens = connection.prepareStatement(deleteTokens);
                 var account = connection.prepareStatement(deleteMember)) {
                lock.setLong(1, member.memberId());
                lock.setString(2, member.loginId());
                lock.setLong(3, member.authVersion());
                lock.setString(4, accountStatus);

                boolean current;
                try (var rows = lock.executeQuery()) {
                    current = rows.next();
                }
                if (!current) {
                    connection.rollback();
                    return false;
                }

                tokens.setLong(1, member.memberId());
                tokens.executeUpdate();
                account.setLong(1, member.memberId());
                if (account.executeUpdate() != 1) {
                    connection.rollback();
                    return false;
                }

                connection.commit();
                return true;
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

    @Override
    public void insert(String loginId, String passwordHash, String fullName,
                       String email, String nickname, String phoneNo) throws SQLException {
        String sql = """
                INSERT INTO T_MEMBER (
                    LOGIN_ID, PASSWORD_HASH, FULL_NAME, EMAIL,
                    NICKNAME, PHONE_NO, ROLE_CODE, ACCOUNT_STATUS
                ) VALUES (?, ?, ?, ?, ?, ?, 'MEMBER', 'ACTIVE')
                """;

        try (var connection = DbConnection.open();
             var statement = connection.prepareStatement(sql)) {
            statement.setString(1, loginId);
            statement.setString(2, passwordHash);
            statement.setString(3, fullName);
            statement.setString(4, email);
            statement.setString(5, nickname);
            statement.setString(6, phoneNo);
            statement.executeUpdate();
        }
    }
}