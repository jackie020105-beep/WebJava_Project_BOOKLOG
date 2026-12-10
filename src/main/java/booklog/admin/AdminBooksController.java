package booklog.admin;

import java.io.IOException;
import java.net.URI;
import java.nio.file.NoSuchFileException;
import java.sql.SQLException;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

import booklog.admin.AdminBooksDAO.BookDetail;
import booklog.admin.AdminBooksDAO.Fields;
import booklog.book.dao.BookRequestDAO;
import booklog.book.service.BookCoverStorage;
import booklog.book.service.BookCoverStorage.Cover;
import booklog.framework.MemberAuthentication;
import booklog.member.vo.MemberSession;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.Part;

public final class AdminBooksController {
    private static final String LIST = "/WEB-INF/admin/books.jsp";
    private static final String FORM = "/WEB-INF/admin/bookEdit.jsp";
    private static final String LIST_PATH = "/adminBooks.do";
    private static final String SAVED = "adminBookSaved";
    private final AdminAccess access;
    private final AdminBooksDAO books = new AdminBooksDAO();
    private final BookRequestDAO covers = new BookRequestDAO();

    public AdminBooksController(MemberAuthentication authentication) {
        access = new AdminAccess(authentication);
    }

    public String list(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            if (access.require(request, response) == null) {
                return null;
            }
            String query = value(request, "q");
            String page = value(request, "page");
            int pageNumber = page.isEmpty() ? 1 : Integer.parseInt(page);
            if (pageNumber < 1 || query.codePointCount(0, query.length()) > 200) {
                throw new IllegalArgumentException();
            }
            request.setAttribute("catalogPage", books.find(query, pageNumber));
            request.setAttribute("catalogQuery", query);
            request.setAttribute("catalogPageNumber", pageNumber);
            var session = request.getSession(false);
            synchronized (session) {
                if (Boolean.TRUE.equals(session.getAttribute(SAVED))) {
                    request.setAttribute(SAVED, Boolean.TRUE);
                    session.removeAttribute(SAVED);
                }
            }
            return LIST;
        } catch (IllegalArgumentException error) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return null;
        } catch (SQLException error) {
            return AdminAccess.databaseError(request, response, error);
        }
    }

    public String edit(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            if (access.require(request, response) == null) {
                return null;
            }
            BookDetail book = books.detail(bookId(request)).orElse(null);
            if (book == null) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return null;
            }
            return form(request, book, book.fields(), null);
        } catch (IllegalArgumentException error) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return null;
        } catch (SQLException error) {
            return AdminAccess.databaseError(request, response, error);
        }
    }

    public String save(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            MemberSession admin = access.requireAdmin(request, response);
            if (admin == null) {
                return null;
            }

            Collection<Part> parts = List.of();
            String type = request.getContentType();
            if (type != null && type.toLowerCase(Locale.ROOT).startsWith("multipart/form-data")) {
                try {
                    parts = request.getParts();
                } catch (ServletException | IllegalStateException invalidUpload) {
                    response.sendError(HttpServletResponse.SC_BAD_REQUEST, BookCoverStorage.INVALID_COVER);
                    return null;
                }
            }
            if (!AdminAccess.requireCsrf(request, response)) {
                return null;
            }

            long id = bookId(request);
            BookDetail book = books.detail(id).orElse(null);
            if (book == null) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return null;
            }
            if (book.book().yes24()) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
                return null;
            }

            Fields fields = new Fields(request.getParameter("title"), request.getParameter("author"),
                    request.getParameter("publisher"), request.getParameter("isbn13"), request.getParameter("summary"));
            String validation = fields.validate();
            if (validation != null) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                return form(request, book, fields, validation);
            }
            Cover cover;
            try {
                cover = BookCoverStorage.readUpload(parts);
            } catch (IllegalArgumentException invalidCover) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                return form(request, book, fields, BookCoverStorage.INVALID_COVER);
            }
            boolean removeCover = "true".equals(request.getParameter("removeCover"));
            if (removeCover && cover != null) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                return form(request, book, fields, "표지 삭제 또는 새 표지 첨부 중 하나만 선택해 주세요.");
            }
            try {
                return switch (books.save(admin, id, fields, cover, removeCover)) {
                    case SAVED -> {
                        request.getSession(false).setAttribute(SAVED, Boolean.TRUE);
                        yield AdminAccess.redirect(request, response, LIST_PATH);
                    }
                    case DUPLICATE -> {
                        response.setStatus(HttpServletResponse.SC_CONFLICT);
                        yield form(request, book, fields, "같은 ISBN 또는 서지 정보의 도서가 이미 등록되어 있습니다.");
                    }
                    case MISSING -> {
                        response.sendError(HttpServletResponse.SC_NOT_FOUND);
                        yield null;
                    }
                    case READ_ONLY, ACCESS_CHANGED -> {
                        response.sendError(HttpServletResponse.SC_FORBIDDEN);
                        yield null;
                    }
                };
            } catch (IOException storageError) {
                request.getServletContext().log("BOOKLOG administrator cover storage error");
                response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
                return form(request, book, fields, "표지 파일을 저장하지 못했습니다. 잠시 후 다시 시도해 주세요.");
            }
        } catch (IllegalArgumentException error) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return null;
        } catch (SQLException error) {
            return AdminAccess.databaseError(request, response, error);
        }
    }

    public String cover(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            if (access.require(request, response) == null) {
                return null;
            }
            var cover = covers.findBookCover(bookId(request)).orElse(null);
            if (cover == null || (!"image/png".equals(cover.mimeType()) && !"image/jpeg".equals(cover.mimeType()))) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return null;
            }
            try (var image = BookCoverStorage.open(cover.storageKey())) {
                response.setContentType(cover.mimeType());
                response.setContentLengthLong(cover.size());
                response.setHeader("X-Content-Type-Options", "nosniff");
                image.transferTo(response.getOutputStream());
            } catch (NoSuchFileException missingFile) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
            }
        } catch (IllegalArgumentException error) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
        } catch (SQLException error) {
            return AdminAccess.databaseError(request, response, error);
        }
        return null;
    }

    private static String form(HttpServletRequest request, BookDetail book, Fields fields, String error) {
        request.setAttribute("catalogBook", book.book());
        request.setAttribute("catalogFields", fields);
        request.setAttribute("catalogError", error);
        request.setAttribute("catalogExternalCover", displayableCover(book.book().coverUrl()));
        return FORM;
    }

    private static String displayableCover(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        try {
            URI uri = URI.create(value);
            String scheme = uri.getScheme();
            return uri.getHost() != null && uri.getUserInfo() == null
                    && ("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme))
                    ? uri.toASCIIString() : "";
        } catch (IllegalArgumentException error) {
            return "";
        }
    }

    private static long bookId(HttpServletRequest request) {
        long id = Long.parseLong(value(request, "bookId"));
        if (id < 1) {
            throw new IllegalArgumentException();
        }
        return id;
    }

    private static String value(HttpServletRequest request, String name) {
        String value = request.getParameter(name);
        return value == null ? "" : value.strip();
    }
}
