package booklog.controller;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Optional;

import booklog.framework.MemberAuthentication;
import booklog.member.service.MemberService;
import booklog.member.vo.MemberProfile;
import booklog.member.vo.MemberSession;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public class MemberProfileController implements Controller {
    private static final String EDIT_FORM = "/WEB-INF/member/profileEdit.jsp";

    private final MemberService memberService;
    private final MemberAuthentication authentication;

    public MemberProfileController(MemberService memberService, MemberAuthentication authentication) {
        this.memberService = memberService;
        this.authentication = authentication;
    }

    @Override
    public String handleRequest(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        return showProfile(request, response, false);
    }

    public String showEdit(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        return showProfile(request, response, true);
    }

    private String showProfile(HttpServletRequest request, HttpServletResponse response, boolean editing)
            throws IOException {
        try {
            Optional<MemberSession> member = requireMember(request, response);
            if (member.isEmpty()) {
                return null;
            }
            Optional<MemberProfile> profile = memberService.findOwnProfile(member.get());
            if (profile.isEmpty()) {
                redirect(request, response, "/login.do");
                return null;
            }
            exposeProfile(request, profile.get(), editing);
            return editing ? EDIT_FORM : "/WEB-INF/member/profile.jsp";
        } catch (SQLException e) {
            return serviceUnavailable(request, response, e);
        }
    }

    public String update(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        try {
            Optional<MemberSession> signedIn = requireMember(request, response);
            if (signedIn.isEmpty()) {
                return null;
            }
            MemberSession member = signedIn.get();
            if (!MemberAuthentication.validCsrf(request)) {
                request.setAttribute("profileError", "수정 화면이 만료되었습니다. 내용을 확인한 뒤 다시 저장해 주세요.");
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                return showEdit(request, response);
            }

            MemberProfile submitted = new MemberProfile(
                    member.loginId(), request.getParameter("fullName"), request.getParameter("email"),
                    request.getParameter("nickname"), request.getParameter("phoneNo"));
            Optional<MemberSession> updated;
            try {
                updated = memberService.updateOwnProfile(
                        member, submitted, request.getParameter("currentPassword"),
                        request.getParameter("newPassword"), request.getParameter("newPasswordConfirm"));
            } catch (IllegalArgumentException e) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                exposeValidationError(request, e.getMessage());
                exposeProfile(request, submitted, true);
                return EDIT_FORM;
            }
            if (updated.isEmpty()) {
                redirect(request, response, "/login.do");
                return null;
            }
            if (updated.get().authVersion() != member.authVersion()) {
                MemberAuthentication.startSession(request, updated.get());
                MemberAuthentication.setRememberCookie(request, response, "", 0);
            }
            redirect(request, response, "/myProfile.do");
            return null;
        } catch (SQLException e) {
            return serviceUnavailable(request, response, e);
        }
    }

    private static void exposeValidationError(HttpServletRequest request, String message) {
        switch (message) {
            case "현재 비밀번호를 확인해 주세요." -> request.setAttribute("profileErrorField", "currentPassword");
            case "현재 비밀번호가 올바르지 않습니다." -> {
                request.setAttribute("profileErrorField", "currentPassword");
                message = "현재 비밀번호가 일치하지 않습니다.";
            }
            case "닉네임은 2~20자로 입력해 주세요." -> request.setAttribute("profileErrorField", "nickname");
            case "이미 사용 중인 닉네임입니다." -> {
                request.setAttribute("profileErrorField", "nickname");
                message = "사용할 수 없는 닉네임입니다.";
            }
            default -> { }
        }
        request.setAttribute("profileError", message);
    }

    private Optional<MemberSession> requireMember(HttpServletRequest request, HttpServletResponse response)
            throws IOException, SQLException {
        response.setHeader("Cache-Control", "no-store");
        Optional<MemberSession> member = authentication.currentMember(request, response);
        if (member.isEmpty()) {
            redirect(request, response, "/login.do");
            return Optional.empty();
        }
        if (!"MEMBER".equals(member.get().roleCode())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return Optional.empty();
        }
        return member;
    }

    private static void exposeProfile(HttpServletRequest request, MemberProfile info, boolean editing) {
        request.setAttribute("profileLoginId", escapeHtml(info.loginId()));
        request.setAttribute("profileFullName", escapeHtml(info.fullName()));
        request.setAttribute("profileEmail", escapeHtml(info.email()));
        request.setAttribute("profileNickname", escapeHtml(info.nickname()));
        request.setAttribute("profilePhoneNo", info.phoneNo() == null && !editing
                ? "미등록" : escapeHtml(info.phoneNo()));
        MemberAuthentication.exposeCsrf(request);
    }

    private static void redirect(HttpServletRequest request, HttpServletResponse response, String path)
            throws IOException {
        response.sendRedirect(request.getContextPath() + path, HttpServletResponse.SC_SEE_OTHER);
    }

    private static String serviceUnavailable(HttpServletRequest request, HttpServletResponse response,
                                             SQLException error) throws IOException {
        request.getServletContext().log("BOOKLOG profile SQL error: " + error.getErrorCode());
        response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        return null;
    }

    private static String escapeHtml(String value) {
        return value == null ? "" : value.replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }
}
