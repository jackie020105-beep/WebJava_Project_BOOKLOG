package booklog.admin;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;

import booklog.framework.MemberAuthentication;
import booklog.member.vo.MemberSession;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

final class AdminAccess {
    private final MemberAuthentication authentication;

    AdminAccess(MemberAuthentication authentication) {
        this.authentication = authentication;
    }

    MemberSession require(HttpServletRequest request, HttpServletResponse response)
            throws IOException, SQLException {
        MemberSession admin = requireAdmin(request, response);
        return admin != null && (!"POST".equals(request.getMethod()) || requireCsrf(request, response))
                ? admin : null;
    }

    MemberSession requireAdmin(HttpServletRequest request, HttpServletResponse response)
            throws IOException, SQLException {
        response.setHeader("Cache-Control", "no-store");
        MemberSession member = authentication.currentMember(request, response).orElse(null);
        if (member == null) {
            redirect(request, response, "/login.do");
            return null;
        }
        if (!"ADMIN".equals(member.roleCode())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return null;
        }
        MemberAuthentication.exposeCsrf(request);
        return member;
    }

    static boolean requireCsrf(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (MemberAuthentication.validCsrf(request)) {
            return true;
        }
        response.sendError(HttpServletResponse.SC_FORBIDDEN);
        return false;
    }

    static boolean lockCurrentAdmin(Connection connection, MemberSession admin) throws SQLException {
        try (var statement = connection.prepareStatement("""
                SELECT MEMBER_ID FROM T_MEMBER
                WHERE MEMBER_ID = ? AND LOGIN_ID = ? AND AUTH_VERSION = ?
                  AND ROLE_CODE = 'ADMIN' AND ACCOUNT_STATUS = 'ACTIVE'
                FOR UPDATE
                """)) {
            statement.setLong(1, admin.memberId());
            statement.setString(2, admin.loginId());
            statement.setLong(3, admin.authVersion());
            try (var rows = statement.executeQuery()) {
                return rows.next();
            }
        }
    }

    static String redirect(HttpServletRequest request, HttpServletResponse response, String path) throws IOException {
        response.sendRedirect(request.getContextPath() + path, HttpServletResponse.SC_SEE_OTHER);
        return null;
    }

    static String databaseError(HttpServletRequest request, HttpServletResponse response, SQLException error)
            throws IOException {
        request.getServletContext().log("BOOKLOG administrator SQL error: " + error.getErrorCode());
        response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        return null;
    }
}
