package booklog.member.dao;

import java.sql.SQLException;
import java.util.Optional;

import booklog.member.vo.MemberCredentials;
import booklog.member.vo.MemberProfile;
import booklog.member.vo.MemberSession;

public interface MemberDAO {
    boolean existsByLoginId(String loginId) throws SQLException;

    boolean existsByNickname(String nickname) throws SQLException;

    boolean existsByPhoneNo(String phoneNo) throws SQLException;

    Optional<MemberCredentials> findCredentialsByLoginId(String loginId) throws SQLException;

    Optional<MemberProfile> findOwnProfile(MemberSession member) throws SQLException;

    boolean existsNicknameForAnotherMember(String nickname, long memberId) throws SQLException;

    boolean existsPhoneForAnotherMember(String phoneNo, long memberId) throws SQLException;

    boolean updateOwnProfile(MemberSession member, MemberProfile profile, String newPasswordHash)
            throws SQLException;

    boolean deleteOwnActiveAccount(MemberSession member) throws SQLException;

    boolean deleteOwnSuspendedAccount(MemberSession member) throws SQLException;

    void insert(String loginId, String passwordHash, String fullName,
                String email, String nickname, String phoneNo) throws SQLException;
}