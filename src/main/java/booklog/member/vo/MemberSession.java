package booklog.member.vo;

import java.io.Serializable;

public record MemberSession(long memberId, String loginId, String roleCode, long authVersion)
        implements Serializable {
}
