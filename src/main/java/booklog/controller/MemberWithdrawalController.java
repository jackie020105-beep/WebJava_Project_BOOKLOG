package booklog.controller;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Optional;

import booklog.framework.MemberAuthentication;
import booklog.member.service.MemberService;
import booklog.member.vo.MemberSession;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

public class MemberWithdrawalController implements Controller {
    private static final String CONFIRMATION_VIEW = "/WEB-INF/member/withdrawalConfirm.jsp";

    private final MemberService memberService;
    private final MemberAuthentication authentication;

    public MemberWithdrawalController(MemberService memberService, MemberAuthentication authentication) {
        this.memberService = memberService;
        this.authentication = authentication;
    }

    @Override
    public String handleRequest(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        try {
            if (requireMember(request, response).isEmpty()) {
                return null;
            }
            return confirmation(request);
        } catch (SQLException e) {
            return databaseError(request, response, e);
        }
    }

    public String withdraw(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        try {
            Optional<MemberSession> currentMember = requireMember(request, response);
            if (currentMember.isEmpty()) {
                return null;
            }
            if (!MemberAuthentication.validCsrf(request)) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                request.setAttribute("withdrawalError", "확인 화면이 만료되었습니다. 다시 확인해 주세요.");
                return confirmation(request);
            }

            boolean deleted;
            try {
                deleted = memberService.withdrawOwnAccount(currentMember.get(),
                        request.getParameter("currentPassword"));
            } catch (IllegalArgumentException e) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                request.setAttribute("withdrawalError", e.getMessage());
                return confirmation(request);
            }
            if (!deleted) {
                response.setStatus(HttpServletResponse.SC_CONFLICT);
                request.setAttribute("withdrawalError", "계정 상태가 바뀌었습니다. 다시 확인해 주세요.");
                return confirmation(request);
            }

            completeWithdrawal(request, response);
            return null;
        } catch (SQLException e) {
            return databaseError(request, response, e);
        }
    }

    private Optional<MemberSession> requireMember(HttpServletRequest request, HttpServletResponse response)
            throws IOException, SQLException {
        response.setHeader("Cache-Control", "no-store");
        Optional<MemberSession> member = authentication.currentMember(request, response);
        if (member.isEmpty()) {
            redirectToLogin(request, response);
            return Optional.empty();
        }
        if (!"MEMBER".equals(member.get().roleCode())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return Optional.empty();
        }
        return member;
    }

    private static String confirmation(HttpServletRequest request) {
        MemberAuthentication.exposeCsrf(request);
        return CONFIRMATION_VIEW;
    }

    private static String databaseError(HttpServletRequest request, HttpServletResponse response,
                                        SQLException error) throws IOException {
        request.getServletContext().log("BOOKLOG withdrawal SQL error: " + error.getErrorCode());
        response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        return null;
    }

    static void completeWithdrawal(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        MemberAuthentication.setRememberCookie(request, response, "", 0);
        request.getSession(true).setAttribute(LoginController.WITHDRAWAL_COMPLETED, Boolean.TRUE);
        redirectToLogin(request, response);
    }

    private static void redirectToLogin(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        response.sendRedirect(request.getContextPath() + "/login.do", HttpServletResponse.SC_SEE_OTHER);
    }
}
