package booklog.admin;

import java.io.IOException;
import java.sql.SQLException;

import booklog.admin.AdminRequestsDAO.Result;
import booklog.admin.AdminRequestsDAO.Status;
import booklog.framework.MemberAuthentication;
import booklog.member.vo.MemberSession;
import booklog.shelf.dao.BookshelfDAO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

public final class AdminRequestsController {
    private static final String LIST_VIEW = "/WEB-INF/admin/requests.jsp";
    private static final String DETAIL_VIEW = "/WEB-INF/admin/requestDetail.jsp";
    private static final String LIST_PATH = "/adminBookRequests.do";
    private static final String NOTICE = "adminBookRequestNotice";

    private final AdminAccess access;
    private final AdminRequestsDAO dao;

    public AdminRequestsController(MemberAuthentication authentication, BookshelfDAO shelves) {
        access = new AdminAccess(authentication);
        dao = new AdminRequestsDAO(shelves);
    }

    public String list(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            if (access.require(request, response) == null) {
                return null;
            }
            String filter = request.getParameter("status");
            Status status = filter == null || filter.isEmpty() ? null : Status.valueOf(filter);
            request.setAttribute("requestStatus", status);
            request.setAttribute("adminBookRequests", dao.list(status));
            HttpSession session = request.getSession(false);
            if (session != null) {
                synchronized (session) {
                    request.setAttribute(NOTICE, session.getAttribute(NOTICE));
                    session.removeAttribute(NOTICE);
                }
            }
            return LIST_VIEW;
        } catch (IllegalArgumentException error) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return null;
        } catch (SQLException error) {
            return AdminAccess.databaseError(request, response, error);
        }
    }

    public String detail(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            if (access.require(request, response) == null) {
                return null;
            }
            return showDetail(request, response, requestId(request));
        } catch (IllegalArgumentException error) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return null;
        } catch (SQLException error) {
            return AdminAccess.databaseError(request, response, error);
        }
    }

    public String decide(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            MemberSession admin = access.require(request, response);
            if (admin == null) {
                return null;
            }
            long id = requestId(request);
            String choice = request.getParameter("decision");
            Status decision;
            if (Status.APPROVED.name().equals(choice)) {
                decision = Status.APPROVED;
            } else if (Status.REJECTED.name().equals(choice)) {
                decision = Status.REJECTED;
            } else {
                throw new IllegalArgumentException("A decision is required");
            }

            String reason = request.getParameter("reason");
            reason = reason == null ? "" : reason.strip();
            if (decision == Status.REJECTED && reason.isEmpty()) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                request.setAttribute("adminBookRequestError", "반려 사유를 입력해 주세요.");
                return showDetail(request, response, id);
            }
            if (reason.isEmpty()) {
                reason = "요청 내용과 도서 정보를 확인하여 승인했습니다.";
            }

            Result result = dao.decide(admin, id, decision, reason);
            return switch (result) {
                case SAVED -> {
                    request.getSession().setAttribute(NOTICE,
                            decision == Status.APPROVED ? "도서 등록 요청을 승인했습니다." : "도서 등록 요청을 반려했습니다.");
                    yield AdminAccess.redirect(request, response, LIST_PATH);
                }
                case ALREADY_DECIDED -> {
                    response.setStatus(HttpServletResponse.SC_CONFLICT);
                    request.setAttribute("adminBookRequestError", "이미 처리한 요청입니다.");
                    yield showDetail(request, response, id);
                }
                case NOT_FOUND -> {
                    response.sendError(HttpServletResponse.SC_NOT_FOUND);
                    yield null;
                }
                case ADMIN_UNAVAILABLE -> {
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

    private String showDetail(HttpServletRequest request, HttpServletResponse response, long id)
            throws IOException, SQLException {
        var review = dao.reviewPage(id);
        if (review.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return null;
        }
        request.setAttribute("adminBookRequestReview", review.get());
        return DETAIL_VIEW;
    }

    private static long requestId(HttpServletRequest request) {
        long id = Long.parseLong(request.getParameter("requestId"));
        if (id <= 0) {
            throw new IllegalArgumentException("Request ID must be positive");
        }
        return id;
    }
}
