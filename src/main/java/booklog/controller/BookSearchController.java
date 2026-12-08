package booklog.controller;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;

import booklog.book.service.Yes24Client;
import booklog.framework.MemberAuthentication;
import booklog.member.vo.MemberSession;
import booklog.quote.QuoteController;
import booklog.reading.ReadingContentController;
import booklog.shelf.service.BookshelfService;
import booklog.shelf.service.BookshelfService.AddResult;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

public final class BookSearchController implements Controller {
    private static final String SEARCH_VIEW = "/WEB-INF/book/bookSearch.jsp";
    private static final String DETAIL_VIEW = "/WEB-INF/book/bookDetail.jsp";
    private static final String SEARCH_PATH = "/bookSearch.do";
    private static final String DETAIL_PATH = "/publicBook.do";
    private static final String ADD_NOTICE = "yes24ShelfAddNotice";
    private static final int MAX_QUERY_LENGTH = 100;

    private final Yes24Client yes24;
    private final MemberAuthentication authentication;
    private final BookshelfService bookshelf;
    private final ReadingContentController reading;
    private final QuoteController quotes;

    public BookSearchController(Yes24Client yes24, MemberAuthentication authentication, BookshelfService bookshelf,
                                ReadingContentController reading, QuoteController quotes) {
        this.yes24 = yes24;
        this.authentication = authentication;
        this.bookshelf = bookshelf;
        this.reading = reading;
        this.quotes = quotes;
    }

    @Override
    public String handleRequest(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (requireMember(request, response) == null) {
            return null;
        }
        String input = request.getParameter("q");
        if (input == null) {
            return SEARCH_VIEW;
        }

        ReturnTarget target = ReturnTarget.read(request, true);
        if (target.query().isEmpty()) {
            request.setAttribute("searchMessage", "검색어를 1~100자로 입력해 주세요.");
            return SEARCH_VIEW;
        }

        request.setAttribute("searchQuery", target.query());
        showNotice(request, target, null);
        Yes24Client.SearchResult result = yes24.search(target.query(), target.page());
        if (result.status() == Yes24Client.Status.OK) {
            request.setAttribute("searchResult", result);
        } else {
            request.setAttribute("searchMessage", apiMessage(result.status()));
        }
        return SEARCH_VIEW;
    }

    public String detail(HttpServletRequest request, HttpServletResponse response) throws IOException {
        MemberSession member = requireMember(request, response);
        if (member == null) {
            return null;
        }

        ReturnTarget target = ReturnTarget.read(request, false);
        if (!target.query().isEmpty()) {
            request.setAttribute("bookReturnQuery", target.encodedQuery());
            request.setAttribute("bookReturnRawQuery", target.query());
            request.setAttribute("bookReturnPage", target.page());
        }

        String itemId = request.getParameter("itemId");
        if (!Yes24Client.validItemId(itemId)) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            request.setAttribute("bookDetailMessage", "도서 번호를 확인해 주세요.");
            return DETAIL_VIEW;
        }

        showNotice(request, target, itemId);
        Yes24Client.DetailResult result = yes24.detail(itemId);
        if (result.status() == Yes24Client.Status.OK) {
            request.setAttribute("bookDetail", result.book());
            try {
                var bookId = bookshelf.findYes24Book(itemId, result.book().isbn13());
                if (bookId.isPresent()) {
                    var content = reading.exposePublic(request, member.memberId(), bookId.getAsLong());
                    quotes.exposeBook(request, member.memberId(), bookId.getAsLong(),
                            content == null ? null : content.shelfId(), "/publicBook.do?itemId=" + itemId);
                    request.setAttribute("alreadyOnShelf", content == null
                            ? bookshelf.hasYes24Book(member.memberId(), itemId, result.book().isbn13())
                            : content.shelfId() != null);
                } else {
                    reading.exposeEmptyPublic(request);
                    quotes.exposeBook(request, member.memberId(), null, null, "/publicBook.do?itemId=" + itemId);
                }
            } catch (SQLException error) {
                logDatabaseError(request, error);
            }
        } else {
            response.setStatus(result.status() == Yes24Client.Status.NOT_FOUND
                    ? HttpServletResponse.SC_NOT_FOUND : HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            request.setAttribute("bookDetailMessage", apiMessage(result.status()));
        }
        return DETAIL_VIEW;
    }

    public String addYes24Book(HttpServletRequest request, HttpServletResponse response) throws IOException {
        MemberSession member = requireMember(request, response);
        if (member == null) {
            return null;
        }
        if (!MemberAuthentication.validCsrf(request)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return null;
        }

        String itemId = request.getParameter("itemId");
        if (!Yes24Client.validItemId(itemId)) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return null;
        }

        ReturnTarget target = ReturnTarget.read(request, "search".equals(request.getParameter("returnTo")));
        Yes24Client.DetailResult details = yes24.detail(itemId);
        if (details.status() != Yes24Client.Status.OK) {
            return finishAdd(request, response, target, itemId, apiMessage(details.status()), false);
        }

        try {
            AddResult result = bookshelf.addYes24Book(member, itemId, details.book().isbn13());
            return switch (result) {
                case ADDED -> finishAdd(request, response, target, itemId, "내 서재에 책을 담고 1회독을 만들었습니다.", true);
                case ALREADY_ON_SHELF -> finishAdd(request, response, target, itemId, "이미 내 서재에 담긴 도서입니다.", true);
                case BOOK_NOT_FOUND -> finishAdd(request, response, target, itemId, "해당 도서 정보를 찾을 수 없습니다.", false);
                case MEMBER_UNAVAILABLE -> redirect(request, response, "/login.do");
            };
        } catch (SQLException error) {
            logDatabaseError(request, error);
            return finishAdd(request, response, target, itemId, "도서를 담지 못했습니다. 잠시 후 다시 시도해 주세요.", false);
        }
    }

    private static String finishAdd(HttpServletRequest request, HttpServletResponse response, ReturnTarget target,
                                    String itemId, String message, boolean canViewShelf) throws IOException {
        request.getSession().setAttribute(ADD_NOTICE, new AddNotice(target, itemId, message, canViewShelf));
        return redirect(request, response, target.path(itemId));
    }

    private static void showNotice(HttpServletRequest request, ReturnTarget target, String itemId) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return;
        }
        synchronized (session) {
            if (session.getAttribute(ADD_NOTICE) instanceof AddNotice notice
                    && target.equals(notice.target())
                    && (target.search() || notice.itemId().equals(itemId))) {
                request.setAttribute("yes24AddMessage", notice.message());
                request.setAttribute("yes24AddCanViewShelf", notice.canViewShelf());
                session.removeAttribute(ADD_NOTICE);
            }
        }
    }

    private MemberSession requireMember(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setHeader("Cache-Control", "no-store");
        MemberSession member;
        try {
            member = authentication.currentMember(request, response).orElse(null);
        } catch (SQLException error) {
            logDatabaseError(request, error);
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            return null;
        }
        if (member == null) {
            redirect(request, response, "/login.do");
            return null;
        }
        if (!"MEMBER".equals(member.roleCode())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return null;
        }
        MemberAuthentication.exposeCsrf(request);
        return member;
    }

    private static String redirect(HttpServletRequest request, HttpServletResponse response, String path)
            throws IOException {
        response.sendRedirect(request.getContextPath() + path, HttpServletResponse.SC_SEE_OTHER);
        return null;
    }

    private static void logDatabaseError(HttpServletRequest request, SQLException error) {
        request.getServletContext().log("BOOKLOG book SQL error: " + error.getErrorCode());
    }

    private static String apiMessage(Yes24Client.Status status) {
        return switch (status) {
            case NOT_FOUND -> "해당 도서 정보를 찾을 수 없습니다.";
            case LIMITED -> "도서 검색 이용 한도를 초과했습니다. 잠시 후 다시 시도해 주세요.";
            case NOT_CONFIGURED -> "YES24 API 키 설정을 확인해 주세요.";
            case UNAVAILABLE -> "YES24 도서 정보를 불러오지 못했습니다. 잠시 후 다시 시도해 주세요.";
            case OK -> "";
        };
    }

    private record AddNotice(ReturnTarget target, String itemId, String message, boolean canViewShelf) {
    }

    private record ReturnTarget(String query, int page, boolean search) {
        static ReturnTarget read(HttpServletRequest request, boolean search) {
            String value = request.getParameter("q");
            String query = value == null ? "" : value.strip();
            if (query.length() > MAX_QUERY_LENGTH) {
                query = "";
            }
            String pageValue = request.getParameter("page");
            int page = 1;
            if (pageValue != null && !query.isEmpty()) {
                try {
                    page = Math.max(1, Integer.parseInt(pageValue));
                } catch (NumberFormatException error) {
                    page = 1;
                }
            }
            return new ReturnTarget(query, page, search);
        }

        String encodedQuery() {
            return URLEncoder.encode(query, StandardCharsets.UTF_8);
        }

        String path(String itemId) {
            String queryPart = query.isEmpty() ? "" : "q=" + encodedQuery() + "&page=" + page;
            if (search) {
                return SEARCH_PATH + (queryPart.isEmpty() ? "" : "?" + queryPart);
            }
            return DETAIL_PATH + "?itemId=" + itemId + (queryPart.isEmpty() ? "" : "&" + queryPart);
        }
    }
}
