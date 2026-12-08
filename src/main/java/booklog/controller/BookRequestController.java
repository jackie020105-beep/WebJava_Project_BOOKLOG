package booklog.controller;

import java.io.IOException;
import java.nio.file.NoSuchFileException;
import java.sql.SQLException;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import booklog.book.dao.BookRequestDAO;
import booklog.book.dao.BookRequestDAO.ApprovedBook;
import booklog.book.dao.BookRequestDAO.CoverFile;
import booklog.book.service.BookCoverStorage;
import booklog.book.service.BookCoverStorage.Cover;
import booklog.book.service.Yes24Client;
import booklog.book.vo.BookRequestInput;
import booklog.framework.MemberAuthentication;
import booklog.member.vo.MemberSession;
import booklog.quote.QuoteController;
import booklog.reading.ReadingContentController;
import booklog.shelf.service.BookshelfService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.Part;

public final class BookRequestController {
    private static final String FORM_VIEW = "/WEB-INF/book/bookRequestForm.jsp";
    private static final String LIST_VIEW = "/WEB-INF/book/bookRequestList.jsp";
    private static final String APPROVED_VIEW = "/WEB-INF/book/approvedRequestBook.jsp";
    private static final String LIST_PATH = "/myBookRequests.do";
    private static final String CREATED = "bookRequestCreated";
    private static final String REGISTERED_ADD_NOTICE = "registeredBookAddNotice";

    private final BookRequestDAO dao;
    private final MemberAuthentication authentication;
    private final BookshelfService bookshelf;
    private final ReadingContentController reading;
    private final QuoteController quotes;

    public BookRequestController(BookRequestDAO dao, MemberAuthentication authentication, BookshelfService bookshelf,
                                 ReadingContentController reading, QuoteController quotes) {
        this.dao = dao;
        this.authentication = authentication;
        this.bookshelf = bookshelf;
        this.reading = reading;
        this.quotes = quotes;
    }

    public String showForm(HttpServletRequest request, HttpServletResponse response) throws IOException {
        MemberSession member = requireMember(request, response, false);
        if (member == null) {
            return null;
        }

        try {
            Long priorId = positiveId(request.getParameter("priorRequestId"));
            if (priorId == null) {
                request.setAttribute("bookRequestInput", new BookRequestInput(null, null, null, null, null));
                return FORM_VIEW;
            }
            Optional<BookRequestInput> previous = dao.findOwnRejected(member.memberId(), priorId);
            if (previous.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return null;
            }
            request.setAttribute("bookRequestInput", previous.get());
            request.setAttribute("bookPriorRequestId", priorId);
            return FORM_VIEW;
        } catch (IllegalArgumentException error) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return null;
        } catch (SQLException error) {
            logSqlError(request, error);
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            return null;
        }
    }

    public String submit(HttpServletRequest request, HttpServletResponse response) throws IOException {
        MemberSession member = requireMember(request, response, false);
        if (member == null) {
            return null;
        }
        Collection<Part> parts = List.of();
        String contentType = request.getContentType();
        if (contentType != null && contentType.toLowerCase(Locale.ROOT).startsWith("multipart/form-data")) {
            try {
                parts = request.getParts();
            } catch (IllegalStateException error) {
                request.setAttribute("bookRequestInput", new BookRequestInput(null, null, null, null, null));
                return coverError(request, response, HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE);
            } catch (ServletException error) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                return null;
            }
        }
        if (!MemberAuthentication.validCsrf(request)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return null;
        }

        BookRequestInput input = new BookRequestInput(request.getParameter("title"), request.getParameter("author"),
                request.getParameter("publisher"), request.getParameter("isbn13"), request.getParameter("reason"));
        request.setAttribute("bookRequestInput", input);

        try {
            Long priorId = positiveId(request.getParameter("priorRequestId"));
            request.setAttribute("bookPriorRequestId", priorId);
            String validationMessage = input.validationMessage();
            if (validationMessage != null) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                request.setAttribute("bookRequestError", validationMessage);
                return FORM_VIEW;
            }
            Cover cover;
            try {
                cover = BookCoverStorage.readUpload(parts);
            } catch (IllegalArgumentException error) {
                return coverError(request, response, HttpServletResponse.SC_BAD_REQUEST);
            }
            if (!dao.insert(member, priorId, input, cover)) {
                response.setStatus(HttpServletResponse.SC_CONFLICT);
                request.setAttribute("bookRequestError", "계정 상태 또는 이전 요청을 확인한 뒤 다시 시도해 주세요.");
                return FORM_VIEW;
            }

            request.getSession().setAttribute(CREATED, Boolean.TRUE);
            return redirect(request, response, LIST_PATH);
        } catch (IllegalArgumentException error) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return null;
        } catch (SQLException error) {
            logSqlError(request, error);
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            request.setAttribute("bookRequestError", "등록 요청을 저장하지 못했습니다. 잠시 후 다시 시도해 주세요.");
            return FORM_VIEW;
        } catch (IOException error) {
            if (response.isCommitted()) {
                throw error;
            }
            request.getServletContext().log("BOOKLOG cover storage error", error);
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            request.setAttribute("bookRequestError", "표지 파일을 저장하지 못했습니다. 잠시 후 다시 시도해 주세요.");
            return FORM_VIEW;
        }
    }

    public String list(HttpServletRequest request, HttpServletResponse response) throws IOException {
        MemberSession member = requireMember(request, response, false);
        if (member == null) {
            return null;
        }

        try {
            request.setAttribute("bookRequests", dao.findOwn(member.memberId()));
            HttpSession session = request.getSession(false);
            if (session != null) {
                synchronized (session) {
                    if (Boolean.TRUE.equals(session.getAttribute(CREATED))) {
                        request.setAttribute("bookRequestCreated", true);
                        session.removeAttribute(CREATED);
                    }
                }
            }
        } catch (SQLException error) {
            logSqlError(request, error);
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            request.setAttribute("bookRequestError", "등록 요청 목록을 불러오지 못했습니다. 잠시 후 다시 시도해 주세요.");
        }
        return LIST_VIEW;
    }

    public String approvedBook(HttpServletRequest request, HttpServletResponse response) throws IOException {
        MemberSession member = requireMember(request, response, false);
        if (member == null) {
            return null;
        }

        try {
            Long requestId = positiveId(request.getParameter("requestId"));
            if (requestId == null) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                return null;
            }
            Optional<ApprovedBook> approved = dao.findOwnApprovedBook(member.memberId(), requestId);
            if (approved.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return null;
            }
            ApprovedBook book = approved.get();
            if (book.shelfId() != null) {
                return redirect(request, response, "/myLibraryDetail.do?shelfId=" + book.shelfId());
            }
            if (Yes24Client.validItemId(book.yes24ItemId())) {
                return redirect(request, response, "/publicBook.do?itemId=" + book.yes24ItemId());
            }
            return redirect(request, response, registeredBookPath(book.bookId()));
        } catch (IllegalArgumentException error) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return null;
        } catch (SQLException error) {
            logSqlError(request, error);
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            return null;
        }
    }

    public String registeredBook(HttpServletRequest request, HttpServletResponse response) throws IOException {
        MemberSession member = requireMember(request, response, false);
        if (member == null) {
            return null;
        }

        try {
            Long bookId = positiveId(request.getParameter("bookId"));
            if (bookId == null) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                return null;
            }
            var book = dao.findRegisteredBook(member.memberId(), bookId);
            if (book.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return null;
            }
            request.setAttribute("approvedRequestBook", book.get());
            var content = reading.exposePublic(request, member.memberId(), bookId);
            quotes.exposeBook(request, member.memberId(), bookId, content == null ? null : content.shelfId(),
                    "/registeredBook.do?bookId=" + bookId);
            HttpSession session = request.getSession(false);
            if (session != null) {
                synchronized (session) {
                    if (session.getAttribute(REGISTERED_ADD_NOTICE) instanceof RegisteredAddNotice notice
                            && notice.bookId() == bookId && notice.memberId() == member.memberId()) {
                        request.setAttribute(REGISTERED_ADD_NOTICE, notice.message());
                        session.removeAttribute(REGISTERED_ADD_NOTICE);
                    }
                }
            }
            return APPROVED_VIEW;
        } catch (IllegalArgumentException error) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return null;
        } catch (SQLException error) {
            logSqlError(request, error);
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            return null;
        }
    }

    public String addRegisteredBook(HttpServletRequest request, HttpServletResponse response) throws IOException {
        MemberSession member = requireMember(request, response, false);
        if (member == null) {
            return null;
        }
        if (!MemberAuthentication.validCsrf(request)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return null;
        }

        try {
            Long bookId = positiveId(request.getParameter("bookId"));
            if (bookId == null) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                return null;
            }
            if (dao.findRegisteredBook(member.memberId(), bookId).isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return null;
            }
            return switch (bookshelf.addBook(member, bookId)) {
                case ADDED -> finishRegisteredAdd(request, response, member.memberId(), bookId,
                        "내 서재에 책을 담고 1회독을 만들었습니다.");
                case ALREADY_ON_SHELF -> finishRegisteredAdd(request, response, member.memberId(), bookId,
                        "이미 내 서재에 담긴 도서입니다.");
                case BOOK_NOT_FOUND -> {
                    response.sendError(HttpServletResponse.SC_NOT_FOUND);
                    yield null;
                }
                case MEMBER_UNAVAILABLE -> redirect(request, response, "/login.do");
            };
        } catch (IllegalArgumentException error) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return null;
        } catch (SQLException error) {
            logSqlError(request, error);
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            return null;
        }
    }

    private static String finishRegisteredAdd(HttpServletRequest request, HttpServletResponse response, long memberId,
                                              long bookId, String message) throws IOException {
        request.getSession().setAttribute(REGISTERED_ADD_NOTICE, new RegisteredAddNotice(memberId, bookId, message));
        return redirect(request, response, registeredBookPath(bookId));
    }

    private static String registeredBookPath(long bookId) {
        return "/registeredBook.do?bookId=" + bookId;
    }

    private record RegisteredAddNotice(long memberId, long bookId, String message) {
    }

    public String cover(HttpServletRequest request, HttpServletResponse response) throws IOException {
        MemberSession member = requireMember(request, response, true);
        if (member == null) {
            return null;
        }

        try {
            Long id = positiveId(request.getParameter("requestId"));
            if (id == null) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                return null;
            }
            sendCover(response, dao.findCover(id, member.memberId(), "ADMIN".equals(member.roleCode())));
        } catch (IllegalArgumentException error) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
        } catch (SQLException error) {
            logSqlError(request, error);
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        }
        return null;
    }

    public String publicCover(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (requireMember(request, response, false) == null) {
            return null;
        }
        try {
            Long bookId = positiveId(request.getParameter("bookId"));
            if (bookId == null) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                return null;
            }
            sendCover(response, dao.findBookCover(bookId));
        } catch (IllegalArgumentException error) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
        } catch (SQLException error) {
            logSqlError(request, error);
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        }
        return null;
    }

    private static void sendCover(HttpServletResponse response, Optional<CoverFile> file) throws IOException {
        if (file.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        var cover = file.get();
        if (!"image/png".equals(cover.mimeType()) && !"image/jpeg".equals(cover.mimeType())) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        try (var image = BookCoverStorage.open(cover.storageKey())) {
            response.setContentType(cover.mimeType());
            response.setContentLengthLong(cover.size());
            response.setHeader("X-Content-Type-Options", "nosniff");
            image.transferTo(response.getOutputStream());
        } catch (NoSuchFileException error) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    private static String coverError(HttpServletRequest request, HttpServletResponse response, int status) {
        response.setStatus(status);
        request.setAttribute("bookRequestCoverError", BookCoverStorage.INVALID_COVER);
        return FORM_VIEW;
    }

    private MemberSession requireMember(HttpServletRequest request, HttpServletResponse response, boolean allowAdmin)
            throws IOException {
        response.setHeader("Cache-Control", "no-store");
        try {
            MemberSession member = authentication.currentMember(request, response).orElse(null);
            if (member == null) {
                redirect(request, response, "/login.do");
                return null;
            }
            if (!"MEMBER".equals(member.roleCode()) && !(allowAdmin && "ADMIN".equals(member.roleCode()))) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
                return null;
            }
            MemberAuthentication.exposeCsrf(request);
            return member;
        } catch (SQLException error) {
            logSqlError(request, error);
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            return null;
        }
    }

    private static Long positiveId(String value) {
        if (value == null || value.isEmpty()) {
            return null;
        }
        long id = Long.parseLong(value);
        if (id <= 0) {
            throw new IllegalArgumentException("ID must be positive");
        }
        return id;
    }

    private static String redirect(HttpServletRequest request, HttpServletResponse response, String path)
            throws IOException {
        response.sendRedirect(request.getContextPath() + path, HttpServletResponse.SC_SEE_OTHER);
        return null;
    }

    private static void logSqlError(HttpServletRequest request, SQLException error) {
        request.getServletContext().log("BOOKLOG book request SQL error: " + error.getErrorCode());
    }
}
