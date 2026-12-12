package booklog.admin;

import java.io.IOException;
import java.sql.SQLException;


import booklog.admin.ReportDAO.Action;
import booklog.admin.ReportDAO.Category;
import booklog.admin.ReportDAO.Outcome;
import booklog.admin.ReportDAO.PostTarget;
import booklog.admin.ReportDAO.ReportDetail;
import booklog.admin.ReportDAO.Status;
import booklog.framework.MemberAuthentication;
import booklog.member.vo.MemberSession;
import booklog.shelf.dao.BookshelfDAO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public final class ReportController {
    private static final String FORM_VIEW = "/WEB-INF/moderation/reportForm.jsp";
    private static final String LIST_VIEW = "/WEB-INF/admin/reports.jsp";
    private static final String DETAIL_VIEW = "/WEB-INF/admin/reportDetail.jsp";
    private static final String DETAIL_PATH = "/adminReport.do?reportId=";
    private static final String SUBMITTED = "reportSubmitted";
    private static final String PROCESSED = "reportProcessed";


    private final MemberAuthentication authentication;
    private final AdminAccess adminAccess;
    private final ReportDAO dao;

    public ReportController(MemberAuthentication authentication, BookshelfDAO shelves) {
        this.authentication = authentication;
        this.adminAccess = new AdminAccess(authentication);
        this.dao = new ReportDAO(shelves);
    }

    public String form(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            if (requireMember(request, response) == null) {
                return null;
            }
            PostTarget target = target(request, response);
            return target == null ? null : showForm(request, target);
        } catch (IllegalArgumentException error) {
            return send(response, HttpServletResponse.SC_BAD_REQUEST);
        } catch (SQLException error) {
            return AdminAccess.databaseError(request, response, error);
        }
    }

    public String submit(HttpServletRequest request, HttpServletResponse response) throws IOException {
        PostTarget target = null;
        try {
            MemberSession reporter = requireMember(request, response);
            if (reporter == null) {
                return null;
            }
            target = target(request, response);
            if (target == null) {
                return null;
            }
            String reason = reason(request);
            Category category;
            try {
                category = Category.valueOf(parameter(request, "category"));
            } catch (IllegalArgumentException error) {
                return reportError(request, response, target, HttpServletResponse.SC_BAD_REQUEST,
                        "신고 유형을 선택해 주세요.");
            }
            if (reason.isEmpty()) {
                return reportError(request, response, target, HttpServletResponse.SC_BAD_REQUEST,
                        "신고 사유를 입력해 주세요.");
            }

            return switch (dao.submit(reporter, target, category, reason)) {
                case SAVED -> {
                    request.getSession().setAttribute(SUBMITTED, Boolean.TRUE);
                    yield AdminAccess.redirect(request, response, returnPath(request, target));
                }
                case NOT_FOUND -> send(response, HttpServletResponse.SC_NOT_FOUND);
                case FORBIDDEN -> send(response, HttpServletResponse.SC_FORBIDDEN);
                case CONFLICT -> reportError(request, response, target, HttpServletResponse.SC_CONFLICT,
                        "이미 접수한 신고를 처리 중입니다.");
            };
        } catch (IllegalArgumentException error) {
            return send(response, HttpServletResponse.SC_BAD_REQUEST);
        } catch (SQLException error) {
            if (target == null) {
                return AdminAccess.databaseError(request, response, error);
            }
            request.getServletContext().log("BOOKLOG report submission SQL error: " + error.getErrorCode());
            return reportError(request, response, target, HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "신고를 접수하지 못했습니다. 다시 시도해 주세요.");
        }
    }

    public String list(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            MemberSession administrator = adminAccess.require(request, response);
            if (administrator == null) {
                return null;
            }
            request.setAttribute("mayViewModerationHistory", AdminModerationHistoryDAO.canView(administrator));
            String filter = parameter(request, "status");
            Status status = filter.isEmpty() ? null : Status.valueOf(filter);
            request.setAttribute("reportStatus", status);
            request.setAttribute("adminReports", dao.list(administrator, status));
            return LIST_VIEW;
        } catch (IllegalArgumentException error) {
            return send(response, HttpServletResponse.SC_BAD_REQUEST);
        } catch (SQLException error) {
            return AdminAccess.databaseError(request, response, error);
        }
    }

    public String detail(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            MemberSession admin = adminAccess.require(request, response);
            if (admin == null) {
                return null;
            }
            long id = positiveId(request, "reportId");
            var session = request.getSession(false);
            if (session != null) {
                synchronized (session) {
                    if (Long.valueOf(id).equals(session.getAttribute(PROCESSED))) {
                        request.setAttribute(PROCESSED, true);
                        session.removeAttribute(PROCESSED);
                    }
                }
            }
            return showAdmin(request, response, admin, id);
        } catch (IllegalArgumentException error) {
            return send(response, HttpServletResponse.SC_BAD_REQUEST);
        } catch (SQLException error) {
            return AdminAccess.databaseError(request, response, error);
        }
    }

    public String process(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            MemberSession admin = adminAccess.require(request, response);
            if (admin == null) {
                return null;
            }
            long id = positiveId(request, "reportId");
            Action action = Action.valueOf(parameter(request, "action"));
            request.setAttribute("reportAction", action.name());
            String selectedOutcome = parameter(request, "outcome");
            Outcome outcome = selectedOutcome.isEmpty() ? null : Outcome.valueOf(selectedOutcome);
            String reason = reason(request);

            if (reason.isEmpty() || (action == Action.RESOLVE && outcome == null)) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                request.setAttribute("reportError", reason.isEmpty()
                        ? "처리 사유를 입력해 주세요." : "처리 결과를 선택해 주세요.");
                return showAdmin(request, response, admin, id);
            }

            var result = dao.process(admin, id, action, outcome, reason);
            return switch (result.result()) {
                case SAVED -> {
                    if (result.loginId() != null) {
                        request.setAttribute("reportIdentity", result.loginId());
                        yield showAdmin(request, response, admin, id);
                    }
                    request.getSession().setAttribute(PROCESSED, id);
                    yield AdminAccess.redirect(request, response, DETAIL_PATH + id);
                }
                case NOT_FOUND -> send(response, HttpServletResponse.SC_NOT_FOUND);
                case FORBIDDEN -> send(response, HttpServletResponse.SC_FORBIDDEN);
                case CONFLICT -> {
                    response.setStatus(HttpServletResponse.SC_CONFLICT);
                    request.setAttribute("reportError", "이미 처리했거나 대상의 현재 상태로는 이 조치를 적용할 수 없습니다.");
                    yield showAdmin(request, response, admin, id);
                }
            };
        } catch (IllegalArgumentException error) {
            return send(response, HttpServletResponse.SC_BAD_REQUEST);
        } catch (SQLException error) {
            return AdminAccess.databaseError(request, response, error);
        }
    }

    private MemberSession requireMember(HttpServletRequest request, HttpServletResponse response)
            throws IOException, SQLException {
        response.setHeader("Cache-Control", "no-store");
        MemberSession member = authentication.currentMember(request, response).orElse(null);
        if (member == null) {
            AdminAccess.redirect(request, response, "/login.do");
            return null;
        }
        if (!"MEMBER".equals(member.roleCode())
                || ("POST".equals(request.getMethod()) && !MemberAuthentication.validCsrf(request))) {
            send(response, HttpServletResponse.SC_FORBIDDEN);
            return null;
        }
        MemberAuthentication.exposeCsrf(request);
        return member;
    }

    private PostTarget target(HttpServletRequest request, HttpServletResponse response)
            throws IOException, SQLException {
        PostTarget result = dao.target(positiveId(request, "postId")).orElse(null);
        if (result == null) {
            send(response, HttpServletResponse.SC_NOT_FOUND);
        }
        return result;
    }

    private static String showForm(HttpServletRequest request, PostTarget target) {
        request.setAttribute("reportTarget", target);
        request.setAttribute("reportReturnTo", returnPath(request, target));
        return FORM_VIEW;
    }

    private static String reportError(HttpServletRequest request, HttpServletResponse response, PostTarget target,
                                      int code, String message) {
        response.setStatus(code);
        request.setAttribute("reportError", message);
        return showForm(request, target);
    }

    private String showAdmin(HttpServletRequest request, HttpServletResponse response, MemberSession admin, long id)
            throws IOException, SQLException {
        ReportDetail detail = dao.detail(admin, id).orElse(null);
        if (detail == null) {
            return send(response, HttpServletResponse.SC_NOT_FOUND);
        }
        request.setAttribute("adminReport", detail);
        return DETAIL_VIEW;
    }

    private static String returnPath(HttpServletRequest request, PostTarget target) {
        String desired = parameter(request, "returnTo");
        if ("QUOTE".equals(target.kind())) {
            if (desired.matches("/(?:quotes\\.do(?:\\?filter=mine)?|savedQuotes\\.do|quoteRanking\\.do(?:\\?by=(views|likes|trending))?|featuredQuotes\\.do(?:\\?date=\\d{4}-\\d{2}-\\d{2})?)")) {
                return desired;
            }
            if (desired.equals(target.bookPath()) || desired.equals(target.bookPath() + "#book-quotes")) {
                return target.bookPath() + "#book-quotes";
            }
            return "/quotes.do";
        }
        if ("REVIEW".equals(target.kind())) {
            return target.bookPath() + "#book-reviews";
        }
        return "/publicReadingNote.do?postId=" + target.id();
    }

    private static long positiveId(HttpServletRequest request, String key) {
        long id = Long.parseLong(parameter(request, key));
        if (id <= 0) {
            throw new IllegalArgumentException("Positive ID required");
        }
        return id;
    }

    private static String reason(HttpServletRequest request) {
        return parameter(request, "reason").strip();
    }

    private static String parameter(HttpServletRequest request, String name) {
        String value = request.getParameter(name);
        return value == null ? "" : value;
    }

    private static String send(HttpServletResponse response, int status) throws IOException {
        response.sendError(status);
        return null;
    }
}
