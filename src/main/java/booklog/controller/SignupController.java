package booklog.controller;

import java.io.IOException;
import java.sql.SQLException;

import booklog.member.service.MemberService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public class SignupController {
    private final MemberService memberService;

    public SignupController(MemberService memberService) {
        this.memberService = memberService;
    }

    public String showForm(HttpServletRequest request, HttpServletResponse response) {
        return "/WEB-INF/member/signupForm.jsp";
    }

    public String checkLoginId(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        response.setHeader("Cache-Control", "no-store");
        try {
            boolean available = memberService.isLoginIdAvailable(request.getParameter("loginId"));
            response.setContentType("application/json; charset=UTF-8");
            response.getWriter().print("{\"available\":" + available + "}");
        } catch (SQLException e) {
            logDatabaseError(request, e);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "아이디 확인을 완료하지 못했습니다.");
        }
        return null;
    }

    public String register(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        try {
            memberService.register(
                    request.getParameter("loginId"),
                    request.getParameter("password"),
                    request.getParameter("passwordConfirm"),
                    request.getParameter("fullName"),
                    request.getParameter("email"),
                    request.getParameter("nickname"),
                    request.getParameter("phoneNo"));
        } catch (IllegalArgumentException e) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
            return null;
        } catch (SQLException e) {
            logDatabaseError(request, e);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "회원가입을 완료하지 못했습니다.");
            return null;
        }

        String loginUrl = response.encodeRedirectURL(request.getContextPath() + "/login.do");
        response.sendRedirect(loginUrl, HttpServletResponse.SC_SEE_OTHER);
        return null;
    }

    private static void writeError(HttpServletResponse response, int status, String message)
            throws IOException {
        response.setStatus(status);
        response.setContentType("text/plain; charset=UTF-8");
        response.getWriter().print(message);
    }

    private static void logDatabaseError(HttpServletRequest request, SQLException e) {
        request.getServletContext().log("BOOKLOG signup SQL error: " + e.getErrorCode());
    }
}
