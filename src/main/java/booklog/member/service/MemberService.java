package booklog.member.service;

import java.sql.SQLException;
import java.util.Optional;

import booklog.member.vo.MemberProfile;
import booklog.member.vo.MemberSession;

public interface MemberService {
    boolean isLoginIdAvailable(String loginId) throws SQLException;

    Optional<MemberSession> authenticate(String loginId, String password) throws SQLException;

    Optional<MemberProfile> findOwnProfile(MemberSession member) throws SQLException;

    Optional<MemberSession> updateOwnProfile(MemberSession member, MemberProfile profile,
                                              String currentPassword, String newPassword,
                                              String newPasswordConfirm) throws SQLException;

    boolean withdrawOwnAccount(MemberSession member, String currentPassword) throws SQLException;

    Optional<MemberSession> verifySuspendedWithdrawal(String loginId, String password) throws SQLException;

    boolean withdrawVerifiedSuspendedAccount(MemberSession member) throws SQLException;

    void register(String loginId, String password, String passwordConfirm,
                  String fullName, String email, String nickname, String phoneNo)
            throws SQLException;
}