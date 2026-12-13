package booklog.admin;

import java.io.IOException;
import java.sql.SQLException;
import java.time.YearMonth;
import java.time.ZonedDateTime;

import booklog.admin.MonthlyReadingDAO.Action;
import booklog.framework.MemberAuthentication;
import booklog.reading.MonthlyReadingSchedule;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public final class AdminMonthlyReadingController {
    private static final String PATH = "/adminMonthlyReading.do";
    private static final String VIEW = "/WEB-INF/admin/monthlyReading.jsp";
    private static final String NOTICE = "monthlyReadingNotice";
    private final AdminAccess access;
    private final MonthlyReadingDAO dao = new MonthlyReadingDAO();

    public AdminMonthlyReadingController(MemberAuthentication authentication) {
        access = new AdminAccess(authentication);
    }

    public String list(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            if (access.require(request, response) == null) {
                return null;
            }
            var now = ZonedDateTime.now(MonthlyReadingSchedule.SEOUL);
            var month = MonthlyReadingSchedule.target(request.getParameter("month"), now.toLocalDate());
            var session = request.getSession(false);
            synchronized (session) {
                request.setAttribute(NOTICE, session.getAttribute(NOTICE));
                session.removeAttribute(NOTICE);
            }
            return render(request, response, now, month, MonthlyReadingSchedule.page(request.getParameter("page")));
        } catch (IllegalArgumentException error) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, error.getMessage());
            return null;
        } catch (SQLException error) {
            return AdminAccess.databaseError(request, response, error);
        }
    }

    public String change(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            var admin = access.require(request, response);
            if (admin == null) {
                return null;
            }
            var now = ZonedDateTime.now(MonthlyReadingSchedule.SEOUL);
            YearMonth month = MonthlyReadingSchedule.target(request.getParameter("month"), now.toLocalDate());
            String actionValue = value(request, "action");
            Action action = Action.valueOf(actionValue);
            long id = Long.parseLong(value(request, action == Action.SELECT ? "postId" : "featureId"));
            if (id < 1) {
                throw new IllegalArgumentException();
            }
            String reason = value(request, "reason");
            if (action != Action.PUBLISH && (reason.isEmpty() || reason.codePointCount(0, reason.length()) > 1000)) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                request.setAttribute("monthlyReadingError", "사유를 1~1,000자로 입력해 주세요.");
                return render(request, response, now, month, 1);
            }
            var result = dao.change(admin, action, month, id, reason, now);
            return switch (result) {
                case CHANGED -> {
                    request.getSession(false).setAttribute(NOTICE, switch (action) {
                        case SELECT -> "월별 독후감을 선정했어요.";
                        case PUBLISH -> "월별 선정작을 발표했어요.";
                        case CANCEL -> "월별 선정을 취소했어요.";
                    });
                    yield AdminAccess.redirect(request, response, PATH + "?month=" + month);
                }
                case CONFLICT, CLOSED, MISSING -> {
                    response.setStatus(result == MonthlyReadingDAO.Result.MISSING
                            ? HttpServletResponse.SC_NOT_FOUND : HttpServletResponse.SC_CONFLICT);
                    request.setAttribute("monthlyReadingError", switch (result) {
                        case CLOSED -> "전월 글은 매월 1~4일에 선정하고 5일에 발표할 수 있어요.";
                        case MISSING -> "선정 대상 월과 독후감의 공개 상태를 확인해 주세요.";
                        default -> "이미 처리한 선정입니다. 현재 상태를 확인해 주세요.";
                    });
                    yield render(request, response, now, month, 1);
                }
                case FORBIDDEN -> {
                    response.sendError(HttpServletResponse.SC_FORBIDDEN);
                    yield null;
                }
            };
        } catch (IllegalArgumentException error) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, "선정 요청을 확인해 주세요.");
            return null;
        } catch (SQLException error) {
            return AdminAccess.databaseError(request, response, error);
        }
    }

    private String render(HttpServletRequest request, HttpServletResponse response,
                          ZonedDateTime now, YearMonth month, int page) {
        boolean review = MonthlyReadingSchedule.canSelect(month, now.toLocalDate());
        request.setAttribute("monthlyReadingMonth", month.toString());
        request.setAttribute("monthlyReadingMaxMonth", MonthlyReadingSchedule.previousMonth(now.toLocalDate()).toString());
        request.setAttribute("monthlyReadingPage", page);
        request.setAttribute("monthlyReadingReview", review);
        request.setAttribute("monthlyReadingPublish", MonthlyReadingSchedule.canPublish(month, now.toLocalDate()));
        try {
            request.setAttribute("monthlyReadingPanel", dao.find(month, page, review));
        } catch (SQLException error) {
            request.getServletContext().log("BOOKLOG monthly reading SQL error: " + error.getErrorCode());
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        }
        return VIEW;
    }

    private static String value(HttpServletRequest request, String name) {
        String value = request.getParameter(name);
        return value == null ? "" : value.strip();
    }
}
