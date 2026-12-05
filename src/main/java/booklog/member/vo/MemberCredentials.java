package booklog.member.vo;

public record MemberCredentials(
        long memberId,
        String loginId,
        String passwordHash,
        String roleCode,
        String accountStatus,
        long authVersion) {
}
