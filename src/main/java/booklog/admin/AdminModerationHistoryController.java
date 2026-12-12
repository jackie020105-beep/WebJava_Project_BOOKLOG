package booklog.admin;

import java.io.IOException;
import java.sql.SQLException;

import booklog.framework.MemberAuthentication;
import booklog.member.vo.MemberSession;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public final class AdminModerationHistoryController {
    private static final String HISTORY_VIEW = "/WEB-INF/admin/moderationHistory.jsp";
    private final AdminAccess access;
    private final AdminModerationHistoryDAO history = new AdminModerationHistoryDAO();

    public AdminModerationHistoryController(MemberAuthentication authentication) {
        access = new AdminAccess(authentication);
    }

    public String list(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            MemberSession administrator = access.requireAdmin(request, response);
            if (administrator == null) {
                return null;
            }
            if (!AdminModerationHistoryDAO.canView(administrator)) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN, "조치 이력을 조회할 권한이 없습니다.");
                return null;
            }

            Long memberId = optionalPositive(request.getParameter("memberId"));
            Long pageInput = optionalPositive(request.getParameter("page"));
            int page = pageInput == null ? 1 : Math.toIntExact(pageInput);
            String action = request.getParameter("action");
            if (action != null && !action.isBlank() && !action.matches("[A-Z][A-Z0-9_]{0,23}")) {
                throw new IllegalArgumentException("Invalid moderation action");
            }
            if (action != null && action.isBlank()) {
                action = null;
            }

            request.setAttribute("moderationHistory", history.find(administrator, memberId, action, page));
            request.setAttribute("historyMemberId", memberId);
            request.setAttribute("historyAction", action);
            request.setAttribute("historyPageNumber", page);
            return HISTORY_VIEW;
        } catch (IllegalArgumentException | ArithmeticException error) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return null;
        } catch (SQLException error) {
            return AdminAccess.databaseError(request, response, error);
        }
    }

    private static Long optionalPositive(String input) {
        if (input == null || input.isBlank()) {
            return null;
        }
        String normalized = input.strip();
        if (!normalized.matches("[1-9][0-9]{0,18}")) {
            throw new IllegalArgumentException("Invalid number");
        }
        return Long.valueOf(normalized);
    }
}
