package booklog.admin;

import java.io.IOException;
import java.sql.SQLException;

import booklog.admin.AdminMembersDAO.Action;
import booklog.admin.AdminMembersDAO.Member;
import booklog.framework.MemberAuthentication;
import booklog.member.vo.MemberSession;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public final class AdminMembersController {
    private static final String LIST_PATH = "/adminMembers.do";
    private static final String LIST_VIEW = "/WEB-INF/admin/members.jsp";
    private static final String DETAIL_VIEW = "/WEB-INF/admin/memberDetail.jsp";
    private static final String CONFIRM_VIEW = "/WEB-INF/admin/memberConfirm.jsp";
    private static final String NOTICE_KEY = "adminMemberActionNotice";
    private static final int MAX_REASON_LENGTH = 500;

    private final AdminAccess access;
    private final AdminMembersDAO dao = new AdminMembersDAO();

    public AdminMembersController(MemberAuthentication authentication) {
        access = new AdminAccess(authentication);
    }

    public String list(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return handle(request, response, administrator -> {
            String query = parameter(request, "q").strip();
            if (query.codePointCount(0, query.length()) > 100) {
                throw new IllegalArgumentException("Invalid member search");
            }
            String field = "name".equals(request.getParameter("field")) ? "name" : "id";
            String pageValue = parameter(request, "page");
            int page = pageValue.isEmpty() ? 1 : Math.toIntExact(positiveId(pageValue));
            request.setAttribute("memberPage", dao.findMembers(query, field, page));
            request.setAttribute("memberQuery", query);
            request.setAttribute("memberField", field);
            exposeNotice(request, null);
            return LIST_VIEW;
        });
    }

    public String detail(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return handle(request, response, administrator -> {
            long memberId = positiveId(parameter(request, "memberId"));
            Member member = dao.findMember(memberId).orElse(null);
            if (member == null) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return null;
            }
            exposeDetail(request, administrator, member);
            exposeNotice(request, memberId);
            return DETAIL_VIEW;
        });
    }

    public String confirm(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return handle(request, response, administrator -> {
            long memberId = positiveId(parameter(request, "memberId"));
            Action action = Action.from(request.getParameter("action"));
            Member member = dao.findMember(memberId).orElse(null);
            if (member == null) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return null;
            }
            if (!action.appliesTo(member.status())) {
                response.setStatus(HttpServletResponse.SC_CONFLICT);
                exposeDetail(request, administrator, member);
                request.setAttribute("memberActionError", "회원 상태를 다시 확인해 주세요.");
                return DETAIL_VIEW;
            }
            return showConfirmation(request, member, action, "");
        });
    }

    public String change(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return handle(request, response, administrator -> {
            long memberId = positiveId(parameter(request, "memberId"));
            Action action = Action.from(request.getParameter("action"));
            String reason = parameter(request, "reason").strip();
            if (reason.isEmpty() || reason.codePointCount(0, reason.length()) > MAX_REASON_LENGTH) {
                Member member = dao.findMember(memberId).orElse(null);
                if (member == null) {
                    response.sendError(HttpServletResponse.SC_NOT_FOUND);
                    return null;
                }
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                request.setAttribute("memberActionError", "처리 사유를 1~500자로 입력해 주세요.");
                return showConfirmation(request, member, action, reason);
            }

            return switch (dao.change(administrator, memberId, action, reason)) {
                case CHANGED -> {
                    Long detailId = action == Action.WITHDRAW ? null : memberId;
                    request.getSession().setAttribute(NOTICE_KEY, new Notice(detailId, action.label()));
                    AdminAccess.redirect(request, response, detailId == null ? LIST_PATH : detailPath(detailId));
                    yield null;
                }
                case NOT_FOUND -> {
                    response.sendError(HttpServletResponse.SC_NOT_FOUND);
                    yield null;
                }
                case CONFLICT -> {
                    response.setStatus(HttpServletResponse.SC_CONFLICT);
                    request.setAttribute("memberActionError", "회원 상태가 바뀌었습니다. 상태를 다시 확인해 주세요.");
                    Member member = dao.findMember(memberId).orElse(null);
                    if (member == null) {
                        response.sendError(HttpServletResponse.SC_NOT_FOUND);
                        yield null;
                    }
                    exposeDetail(request, administrator, member);
                    yield DETAIL_VIEW;
                }
                case ADMIN_UNAVAILABLE -> {
                    response.sendError(HttpServletResponse.SC_FORBIDDEN);
                    yield null;
                }
            };
        });
    }

    private String handle(HttpServletRequest request, HttpServletResponse response, RequestAction action)
            throws IOException {
        try {
            MemberSession administrator = access.require(request, response);
            return administrator == null ? null : action.run(administrator);
        } catch (IllegalArgumentException | ArithmeticException error) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
        } catch (SQLException error) {
            AdminAccess.databaseError(request, response, error);
        }
        return null;
    }

    private static void exposeDetail(HttpServletRequest request, MemberSession administrator, Member member) {
        request.setAttribute("memberDetail", member);
        try {
            request.setAttribute("showMemberHistory", AdminModerationHistoryDAO.canView(administrator));
        } catch (SQLException error) {
            request.getServletContext().log("BOOKLOG member history permission SQL error: " + error.getErrorCode());
        }
    }

    private static String showConfirmation(HttpServletRequest request, Member member, Action action, String reason) {
        request.setAttribute("memberDetail", member);
        request.setAttribute("memberAction", action);
        request.setAttribute("memberActionReason", reason);
        return CONFIRM_VIEW;
    }

    private static String detailPath(long memberId) {
        return "/adminMember.do?memberId=" + memberId;
    }

    private static String parameter(HttpServletRequest request, String name) {
        String value = request.getParameter(name);
        return value == null ? "" : value;
    }

    private static long positiveId(String value) {
        if (!value.matches("[1-9][0-9]{0,18}")) {
            throw new IllegalArgumentException("Invalid positive identifier");
        }
        return Long.parseLong(value);
    }

    private static void exposeNotice(HttpServletRequest request, Long memberId) {
        var session = request.getSession(false);
        if (session != null) {
            synchronized (session) {
                if (session.getAttribute(NOTICE_KEY) instanceof Notice notice
                        && java.util.Objects.equals(notice.memberId(), memberId)) {
                    request.setAttribute("memberActionNotice", notice.label() + " 완료");
                    session.removeAttribute(NOTICE_KEY);
                }
            }
        }
    }

    private record Notice(Long memberId, String label) implements java.io.Serializable {}

    @FunctionalInterface
    private interface RequestAction {
        String run(MemberSession administrator) throws IOException, SQLException;
    }
}
