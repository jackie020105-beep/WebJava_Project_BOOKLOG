package booklog.admin;

import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;

import booklog.admin.FeaturedQuotesDAO.Action;
import booklog.framework.MemberAuthentication;
import booklog.member.vo.MemberSession;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public final class AdminFeaturedQuotesController {
    private static final String PATH = "/adminFeaturedQuotes.do";
    private static final String VIEW = "/WEB-INF/admin/featuredQuotes.jsp";
    private static final String NOTICE = "adminFeaturedQuoteNotice";
    private static final int REASON_LIMIT = 1000;

    private final AdminAccess access;
    private final FeaturedQuotesDAO quotes = new FeaturedQuotesDAO();

    public AdminFeaturedQuotesController(MemberAuthentication authentication) {
        access = new AdminAccess(authentication);
    }

    public String list(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            if (access.require(request, response) == null) {
                return null;
            }
            LocalDate date = parseDate(request, LocalDate.now(FeaturedQuotesDAO.SEOUL));
            String query = value(request, "q");
            String pageInput = value(request, "page");
            int page = pageInput.isEmpty() ? 1 : Integer.parseInt(pageInput);
            if (page < 1 || query.codePointCount(0, query.length()) > 200) {
                throw new IllegalArgumentException();
            }
            var session = request.getSession(false);
            synchronized (session) {
                request.setAttribute(NOTICE, session.getAttribute(NOTICE));
                session.removeAttribute(NOTICE);
            }
            return page(request, date, query, page);
        } catch (IllegalArgumentException error) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return null;
        } catch (SQLException error) {
            return AdminAccess.databaseError(request, response, error);
        }
    }

    public String select(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return change(request, response, Action.SELECT);
    }

    public String cancel(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return change(request, response, Action.CANCEL);
    }

    private String change(HttpServletRequest request, HttpServletResponse response, Action action)
            throws IOException {
        try {
            MemberSession admin = access.require(request, response);
            if (admin == null) {
                return null;
            }
            LocalDate date = parseDate(request, null);
            boolean select = action == Action.SELECT;
            long id = Long.parseLong(value(request, select ? "postId" : "featureId"));
            if (id < 1 || date == null) {
                throw new IllegalArgumentException();
            }
            String reason = value(request, "reason");
            if ((select && reason.isEmpty()) || reason.codePointCount(0, reason.length()) > REASON_LIMIT) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                request.setAttribute("adminFeaturedQuoteError", select
                        ? "추천 이유를 1~1,000자로 입력해 주세요." : "해제 이유를 1,000자 이내로 입력해 주세요.");
                return page(request, date, "", 1);
            }
            return switch (quotes.change(admin, action, date, id, reason)) {
                case CHANGED -> {
                    request.getSession(false).setAttribute(NOTICE, select ? "추천 글귀를 선정했어요." : "추천을 해제했어요.");
                    yield AdminAccess.redirect(request, response, PATH + "?date=" + date);
                }
                case ALREADY_CHANGED -> {
                    response.setStatus(HttpServletResponse.SC_CONFLICT);
                    request.setAttribute("adminFeaturedQuoteError", "이미 처리된 추천입니다. 목록을 확인해 주세요.");
                    yield page(request, date, "", 1);
                }
                case MISSING -> {
                    response.sendError(HttpServletResponse.SC_NOT_FOUND);
                    yield null;
                }
                case FORBIDDEN -> {
                    response.sendError(HttpServletResponse.SC_FORBIDDEN);
                    yield null;
                }
            };
        } catch (IllegalArgumentException error) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return null;
        } catch (SQLException error) {
            return AdminAccess.databaseError(request, response, error);
        }
    }

    private String page(HttpServletRequest request, LocalDate date, String query, int page) throws SQLException {
        request.setAttribute("adminFeaturedDate", date.toString());
        request.setAttribute("adminFeaturedQuery", query);
        request.setAttribute("adminFeaturedPage", page);
        request.setAttribute("adminFeaturedQuotes", quotes.find(date, query, page));
        return VIEW;
    }

    private static LocalDate parseDate(HttpServletRequest request, LocalDate fallback) {
        return FeaturedQuotesDAO.targetDate(value(request, "date"), fallback);
    }

    private static String value(HttpServletRequest request, String name) {
        String value = request.getParameter(name);
        return value == null ? "" : value.strip();
    }
}
