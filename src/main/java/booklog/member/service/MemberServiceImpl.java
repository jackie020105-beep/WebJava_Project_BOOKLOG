package booklog.member.service;

import java.sql.SQLException;
import java.util.Optional;
import java.util.regex.Pattern;

import booklog.member.dao.MemberDAO;
import booklog.member.vo.MemberCredentials;
import booklog.member.vo.MemberProfile;
import booklog.member.vo.MemberSession;
import booklog.util.PasswordHasher;

public class MemberServiceImpl implements MemberService {
    private static final Pattern LOGIN_ID = Pattern.compile("[A-Za-z0-9_]{4,20}");
    private static final Pattern EMAIL = Pattern.compile(
            "[^\\s@]+@[A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)+",
            Pattern.UNICODE_CHARACTER_CLASS);
    private static final Pattern PHONE = Pattern.compile("[0-9]{7,15}");

    private final MemberDAO memberDAO;

    public MemberServiceImpl(MemberDAO memberDAO) {
        this.memberDAO = memberDAO;
    }

    @Override
    public boolean isLoginIdAvailable(String loginId) throws SQLException {
        return loginId != null && LOGIN_ID.matcher(loginId).matches()
                && !memberDAO.existsByLoginId(loginId);
    }

    @Override
    public Optional<MemberSession> authenticate(String loginId, String password)
            throws SQLException {
        return authenticateForStatus(loginId, password, "ACTIVE");
    }

    @Override
    public Optional<MemberSession> verifySuspendedWithdrawal(String loginId, String password)
            throws SQLException {
        return authenticateForStatus(loginId, password, "SUSPENDED")
                .filter(member -> "MEMBER".equals(member.roleCode()));
    }

    @Override
    public boolean withdrawVerifiedSuspendedAccount(MemberSession member) throws SQLException {
        return "MEMBER".equals(member.roleCode()) && memberDAO.deleteOwnSuspendedAccount(member);
    }

    private Optional<MemberSession> authenticateForStatus(String loginId, String password,
                                                          String expectedStatus) throws SQLException {
        if (loginId == null || !LOGIN_ID.matcher(loginId).matches()
                || password == null || password.isEmpty()
                || password.codePointCount(0, password.length()) > 128) {
            return Optional.empty();
        }

        Optional<MemberCredentials> credentials = memberDAO.findCredentialsByLoginId(loginId);
        if (credentials.isEmpty()) {
            return Optional.empty();
        }

        MemberCredentials member = credentials.get();
        if (!expectedStatus.equals(member.accountStatus())
                || !PasswordHasher.matches(password, member.passwordHash())) {
            return Optional.empty();
        }

        return Optional.of(new MemberSession(
                member.memberId(), member.loginId(), member.roleCode(), member.authVersion()));
    }

    @Override
    public Optional<MemberProfile> findOwnProfile(MemberSession member) throws SQLException {
        return memberDAO.findOwnProfile(member);
    }

    @Override
    public boolean withdrawOwnAccount(MemberSession member, String currentPassword) throws SQLException {
        if (!"MEMBER".equals(member.roleCode())) {
            return false;
        }
        Optional<MemberSession> verified = authenticate(member.loginId(), currentPassword);
        if (verified.isEmpty()) {
            throw new IllegalArgumentException("현재 비밀번호 또는 계정 상태를 확인해 주세요.");
        }
        if (!member.equals(verified.get())) {
            return false;
        }
        return memberDAO.deleteOwnActiveAccount(member);
    }

    @Override
    public void register(String loginId, String password, String passwordConfirm,
                         String fullName, String email, String nickname, String phoneNo)
            throws SQLException {
        fullName = stripToEmpty(fullName);
        email = stripToEmpty(email);
        nickname = stripToEmpty(nickname);
        phoneNo = normalizePhone(phoneNo);

        if (loginId == null || !LOGIN_ID.matcher(loginId).matches()) {
            throw new IllegalArgumentException("사용할 수 없는 아이디입니다.");
        }
        requireLength(password, 15, 128, "비밀번호는 15~128자로 입력해 주세요.");
        if (!password.equals(passwordConfirm)) {
            throw new IllegalArgumentException("비밀번호 확인이 일치하지 않습니다.");
        }
        validateProfileFields(fullName, email, nickname);

        checkDuplicates(loginId, nickname, phoneNo);
        String passwordHash = PasswordHasher.hash(password);

        try {
            memberDAO.insert(loginId, passwordHash, fullName, email, nickname, phoneNo);
        } catch (SQLException e) {
            if (e.getErrorCode() == 1) {
                checkDuplicates(loginId, nickname, phoneNo);
            }
            throw e;
        }
    }

    @Override
    public Optional<MemberSession> updateOwnProfile(MemberSession member, MemberProfile profile,
                                                     String currentPassword, String newPassword,
                                                     String newPasswordConfirm) throws SQLException {
        if (!"MEMBER".equals(member.roleCode())) {
            return Optional.empty();
        }
        MemberProfile normalized = new MemberProfile(
                member.loginId(), stripToEmpty(profile.fullName()), stripToEmpty(profile.email()),
                stripToEmpty(profile.nickname()), normalizePhone(profile.phoneNo()));
        validateProfileFields(normalized.fullName(), normalized.email(), normalized.nickname());

        Optional<MemberCredentials> stored = memberDAO.findCredentialsByLoginId(member.loginId());
        if (stored.isEmpty()) {
            return Optional.empty();
        }
        MemberCredentials credentials = stored.get();
        if (credentials.memberId() != member.memberId()
                || credentials.authVersion() != member.authVersion()
                || !"ACTIVE".equals(credentials.accountStatus())
                || !"MEMBER".equals(credentials.roleCode())) {
            return Optional.empty();
        }
        requireLength(currentPassword, 1, 128, "현재 비밀번호를 확인해 주세요.");
        if (!PasswordHasher.matches(currentPassword, credentials.passwordHash())) {
            throw new IllegalArgumentException("현재 비밀번호가 올바르지 않습니다.");
        }

        String newPasswordHash = null;
        if (newPassword != null && !newPassword.isEmpty()) {
            requireLength(newPassword, 15, 128, "새 비밀번호는 15~128자로 입력해 주세요.");
            if (!newPassword.equals(newPasswordConfirm)) {
                throw new IllegalArgumentException("새 비밀번호 확인이 일치하지 않습니다.");
            }
            newPasswordHash = PasswordHasher.hash(newPassword);
        }
        checkProfileDuplicates(member.memberId(), normalized);

        try {
            if (!memberDAO.updateOwnProfile(member, normalized, newPasswordHash)) {
                return Optional.empty();
            }
        } catch (SQLException e) {
            if (e.getErrorCode() == 1) {
                checkProfileDuplicates(member.memberId(), normalized);
            }
            throw e;
        }

        return Optional.of(newPasswordHash == null ? member : new MemberSession(
                member.memberId(), member.loginId(), member.roleCode(), member.authVersion() + 1));
    }

    private void checkProfileDuplicates(long memberId, MemberProfile profile) throws SQLException {
        if (memberDAO.existsNicknameForAnotherMember(profile.nickname(), memberId)) {
            throw new IllegalArgumentException("이미 사용 중인 닉네임입니다.");
        }
        if (profile.phoneNo() != null && memberDAO.existsPhoneForAnotherMember(profile.phoneNo(), memberId)) {
            throw new IllegalArgumentException("이미 사용 중인 전화번호입니다.");
        }
    }

    private static void validateProfileFields(String fullName, String email, String nickname) {
        requireLength(fullName, 1, 50, "이름을 1~50자로 입력해 주세요.");
        requireLength(email, 1, 254, "이메일을 254자 이내로 입력해 주세요.");
        if (!EMAIL.matcher(email).matches()) {
            throw new IllegalArgumentException("올바른 이메일을 입력해 주세요.");
        }
        requireLength(nickname, 2, 20, "닉네임은 2~20자로 입력해 주세요.");
    }

    private void checkDuplicates(String loginId, String nickname, String phoneNo)
            throws SQLException {
        if (memberDAO.existsByLoginId(loginId)) {
            throw new IllegalArgumentException("사용할 수 없는 아이디입니다.");
        }
        if (memberDAO.existsByNickname(nickname)) {
            throw new IllegalArgumentException("이미 사용 중인 닉네임입니다.");
        }
        if (phoneNo != null && memberDAO.existsByPhoneNo(phoneNo)) {
            throw new IllegalArgumentException("이미 사용 중인 전화번호입니다.");
        }
    }

    private static String normalizePhone(String value) {
        String phone = stripToEmpty(value);
        if (phone.isEmpty()) {
            return null;
        }
        phone = phone.replace("-", "");
        if (!PHONE.matcher(phone).matches()) {
            throw new IllegalArgumentException("전화번호는 하이픈을 제외하고 숫자 7~15자리로 입력해 주세요.");
        }
        return phone;
    }

    private static String stripToEmpty(String value) {
        return value == null ? "" : value.strip();
    }

    private static void requireLength(String value, int min, int max, String message) {
        int length = value == null ? 0 : value.codePointCount(0, value.length());
        if (length < min || length > max) {
            throw new IllegalArgumentException(message);
        }
    }
}