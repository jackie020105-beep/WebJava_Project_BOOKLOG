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
    private static final String LIBRARY_PATH = "/myLibrary.do";
    private static final String ADMIN_MEMBERS_PATH = "/adminMembers.do";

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
            Optional<MemberSession> current = authentication.currentMember(request, response);
            if (current.isPresent()) {
                redirectToHome(request, response, homePath(current.get()));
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
        String loginId = request.getParameter("id");
        if (loginId != null && loginId.matches("[A-Za-z0-9_]{4,20}")) {
            request.setAttribute("attemptedLoginId", loginId);
        }
        try {
            Optional<MemberSession> found = memberService.authenticate(loginId, request.getParameter("password"));
            if (found.isEmpty()) {
                request.setAttribute("loginError", "아이디 또는 비밀번호를 확인해 주세요.");
                return showLoginForm(request);
            }

            MemberSession member = found.get();
            String home = homePath(member);
            if (home == null) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
                return null;
            }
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
            redirect(request, response, home);
            return null;
        } catch (SQLException e) {
            logDatabaseError(request, e);
            request.setAttribute("loginError", "로그인 요청을 처리하지 못했습니다. 잠시 후 다시 시도해 주세요.");
            return showLoginForm(request);
        }
    }

    public String showSuccess(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        return showDestination(request, response, null);
    }

    public String showLibrary(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        return showDestination(request, response, "MEMBER");
    }

    public String showAdminMembers(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        return showDestination(request, response, "ADMIN");
    }

    private String showDestination(HttpServletRequest request, HttpServletResponse response,
                                   String requiredRole) throws IOException {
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
        MemberSession current = member.get();
        if (requiredRole == null) {
            redirectToHome(request, response, homePath(current));
            return null;
        }
        if (!requiredRole.equals(current.roleCode())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return null;
        }
        return showHomePage(request, current);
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
                return showHomePage(request, member);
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

    private static String showHomePage(HttpServletRequest request, MemberSession member) {
        boolean regularMember = "MEMBER".equals(member.roleCode());
        request.setAttribute("loginId", member.loginId());
        request.setAttribute("canViewProfile", regularMember);
        request.setAttribute("homeTitle", regularMember ? "내 서재" : "관리자 회원 목록");
        MemberAuthentication.exposeCsrf(request);
        return LOGIN_SUCCESS;
    }

    private static String homePath(MemberSession member) {
        if ("MEMBER".equals(member.roleCode())) {
            return LIBRARY_PATH;
        }
        if ("ADMIN".equals(member.roleCode())) {
            return ADMIN_MEMBERS_PATH;
        }
        return null;
    }

    private static void redirectToHome(HttpServletRequest request, HttpServletResponse response,
                                       String home) throws IOException {
        if (home == null) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        redirect(request, response, home);
    }

    private static void redirect(HttpServletRequest request, HttpServletResponse response, String path)
            throws IOException {
        response.sendRedirect(request.getContextPath() + path, HttpServletResponse.SC_SEE_OTHER);
    }

    private static void logDatabaseError(HttpServletRequest request, SQLException e) {
        request.getServletContext().log("BOOKLOG authentication SQL error: " + e.getErrorCode());
    }
}
