package booklog.controller;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Optional;

import booklog.framework.MemberAuthentication;
import booklog.member.service.AuthTokenService;
import booklog.member.service.MemberService;
import booklog.member.vo.MemberSession;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

public class LoginController implements Controller {
    static final String WITHDRAWAL_COMPLETED = "withdrawalCompleted";
    private static final String LOGIN_FORM = "/member/loginForm.jsp";
    private static final String LOGIN_SUCCESS = "/WEB-INF/member/loginSuccess.jsp";

    private final MemberService memberService;
    private final AuthTokenService authTokens;
    private final MemberAuthentication authentication;

    public LoginController(MemberService memberService, AuthTokenService authTokens,
                           MemberAuthentication authentication) {
        this.memberService = memberService;
        this.authTokens = authTokens;
        this.authentication = authentication;
    }

    @Override
    public String handleRequest(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        response.setHeader("Cache-Control", "no-store");
        try {
            if (authentication.currentMember(request, response).isPresent()) {
                redirect(request, response, "/loginSuccess.do");
                return null;
            }
        } catch (SQLException e) {
            logDatabaseError(request, e);
            request.setAttribute("loginError", "로그인 상태를 확인하지 못했습니다. 잠시 후 다시 시도해 주세요.");
        }
        showWithdrawalNotice(request);
        return showLoginForm(request);
    }

    public String login(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        response.setHeader("Cache-Control", "no-store");
        if (!MemberAuthentication.validCsrf(request)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Open the login page again.");
            return null;
        }

        boolean remember = "true".equals(request.getParameter("rememberMe"));
        request.setAttribute("rememberSelected", remember);
        try {
            Optional<MemberSession> found = memberService.authenticate(
                    request.getParameter("id"), request.getParameter("password"));
            if (found.isEmpty()) {
                request.setAttribute("loginError", "아이디 또는 비밀번호를 확인해 주세요.");
                return showLoginForm(request);
            }

            MemberSession member = found.get();
            if (remember) {
                Optional<String> token = authTokens.issueRememberToken(member);
                if (token.isEmpty()) {
                    request.setAttribute("loginError", "로그인 상태가 바뀌었습니다. 다시 로그인해 주세요.");
                    return showLoginForm(request);
                }
                MemberAuthentication.setRememberCookie(request, response, token.get(), AuthTokenService.REMEMBER_SECONDS);
            } else {
                MemberAuthentication.setRememberCookie(request, response, "", 0);
            }

            MemberAuthentication.startSession(request, member);
            redirect(request, response, "/loginSuccess.do");
            return null;
        } catch (SQLException e) {
            logDatabaseError(request, e);
            request.setAttribute("loginError", "로그인 요청을 처리하지 못했습니다. 잠시 후 다시 시도해 주세요.");
            return showLoginForm(request);
        }
    }

    public String showSuccess(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        response.setHeader("Cache-Control", "no-store");
        Optional<MemberSession> member;
        try {
            member = authentication.currentMember(request, response);
        } catch (SQLException e) {
            logDatabaseError(request, e);
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            return null;
        }
        if (member.isEmpty()) {
            redirect(request, response, "/login.do");
            return null;
        }
        return showSuccessPage(request, member.get());
    }

    public String logout(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        response.setHeader("Cache-Control", "no-store");
        if (!MemberAuthentication.validCsrf(request)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Open the current page again.");
            return null;
        }
        HttpSession session = request.getSession(false);
        Object value = session.getAttribute(MemberAuthentication.MEMBER);
        if (value instanceof MemberSession member) {
            try {
                authTokens.revokeLogin(member);
            } catch (SQLException e) {
                logDatabaseError(request, e);
                response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
                request.setAttribute("logoutError", "로그아웃을 완료하지 못했습니다. 다시 시도해 주세요.");
                return showSuccessPage(request, member);
            }
        }
        session.invalidate();
        MemberAuthentication.setRememberCookie(request, response, "", 0);
        redirect(request, response, "/login.do");
        return null;
    }

    private static void showWithdrawalNotice(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return;
        }
        synchronized (session) {
            if (Boolean.TRUE.equals(session.getAttribute(WITHDRAWAL_COMPLETED))) {
                session.removeAttribute(WITHDRAWAL_COMPLETED);
                request.setAttribute(WITHDRAWAL_COMPLETED, Boolean.TRUE);
            }
        }
    }

    private static String showLoginForm(HttpServletRequest request) {
        MemberAuthentication.exposeCsrf(request);
        return LOGIN_FORM;
    }

    private static String showSuccessPage(HttpServletRequest request, MemberSession member) {
        request.setAttribute("loginId", member.loginId());
        request.setAttribute("canViewProfile", "MEMBER".equals(member.roleCode()));
        MemberAuthentication.exposeCsrf(request);
        return LOGIN_SUCCESS;
    }

    private static void redirect(HttpServletRequest request, HttpServletResponse response, String path)
            throws IOException {
        response.sendRedirect(request.getContextPath() + path, HttpServletResponse.SC_SEE_OTHER);
    }

    private static void logDatabaseError(HttpServletRequest request, SQLException e) {
        request.getServletContext().log("BOOKLOG authentication SQL error: " + e.getErrorCode());
    }
}
