package booklog.controller;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;

import booklog.framework.MemberAuthentication;
import booklog.member.vo.MemberSession;
import booklog.reading.ReadingContentController;
import booklog.shelf.service.BookshelfService;
import booklog.shelf.service.BookshelfService.AddResult;
import booklog.shelf.service.BookshelfService.DeleteResult;
import booklog.shelf.service.BookshelfService.RoundAction;
import booklog.shelf.service.BookshelfService.RoundUpdateResult;
import booklog.shelf.service.BookshelfService.Search;
import booklog.shelf.vo.ShelfDetail;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

public class BookshelfController implements Controller {
    private static final String LIBRARY_PATH = "/myLibrary.do";
    private static final String VIEW = "/WEB-INF/shelf/myLibrary.jsp";
    private static final String RESULT = "bookshelfResult";
    private static final String ROUND_SAVED = "bookshelfRoundSaved";

    private final BookshelfService service;
    private final MemberAuthentication authentication;
    private final ReadingContentController reading;

    public BookshelfController(BookshelfService service, MemberAuthentication authentication,
                               ReadingContentController reading) {
        this.service = service;
        this.authentication = authentication;
        this.reading = reading;
    }

    @Override
    public String handleRequest(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        try {
            Optional<MemberSession> member = requireMember(request, response);
            return member.isPresent() ? showShelf(request, response, member.get()) : null;
        } catch (SQLException error) {
            logDatabaseError(request, error);
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            return null;
        }
    }

    public String detail(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            Optional<MemberSession> member = requireMember(request, response);
            if (member.isEmpty()) {
                return null;
            }

            long shelfId;
            long roundId = 0;
            String selectedId = request.getParameter("roundId");
            try {
                shelfId = Long.parseLong(request.getParameter("shelfId"));
                if (selectedId != null) {
                    roundId = Long.parseLong(selectedId);
                }
            } catch (NumberFormatException error) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                return null;
            }
            if (shelfId < 1 || (selectedId != null && roundId < 1)) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                return null;
            }

            return showDetail(request, response, member.get().memberId(), shelfId, roundId);
        } catch (SQLException error) {
            logDatabaseError(request, error);
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            return null;
        }
    }

    public String actOnRound(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            Optional<MemberSession> signedIn = requireMember(request, response);
            if (signedIn.isEmpty()) {
                return null;
            }
            if (!MemberAuthentication.validCsrf(request)) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
                return null;
            }
            RoundTarget target = readRoundTarget(request, response);
            if (target == null) {
                return null;
            }

            MemberSession member = signedIn.get();
            long shelfId = target.shelfId();
            long roundId = target.roundId();
            try {
                RoundAction action;
                int expectedSegment;
                try {
                    action = RoundAction.valueOf(java.util.Objects.toString(request.getParameter("action"), ""));
                    expectedSegment = Integer.parseInt(request.getParameter("segment"));
                    if (expectedSegment < 0) {
                        throw new IllegalArgumentException();
                    }
                } catch (IllegalArgumentException error) {
                    throw new IllegalArgumentException("독서 동작과 구간을 다시 선택해 주세요.");
                }
                RoundUpdateResult result = service.applyRoundAction(member, shelfId, roundId, action, expectedSegment);
                switch (result) {
                    case UPDATED -> {
                        request.getSession().setAttribute(ROUND_SAVED, target);
                        redirect(request, response, "/myLibraryDetail.do?shelfId=" + shelfId + "&roundId=" + roundId);
                    }
                    case NOT_FOUND -> response.sendError(HttpServletResponse.SC_NOT_FOUND);
                    case MEMBER_UNAVAILABLE -> redirect(request, response, "/login.do");
                }
                return null;
            } catch (IllegalArgumentException error) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                request.setAttribute("roundEditError", error.getMessage());
                return showDetail(request, response, member.memberId(), shelfId, roundId);
            } catch (SQLException error) {
                logDatabaseError(request, error);
                response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
                request.setAttribute("roundEditError", "회독 정보를 저장하지 못했습니다. 다시 시도해 주세요.");
                return showDetail(request, response, member.memberId(), shelfId, roundId);
            }
        } catch (SQLException error) {
            logDatabaseError(request, error);
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            return null;
        }
    }

    private String showDetail(HttpServletRequest request, HttpServletResponse response, long memberId,
                              long shelfId, long roundId) throws IOException, SQLException {
        Optional<ShelfDetail> result = service.loadDetail(memberId, shelfId);
        if (result.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return null;
        }
        ShelfDetail detail = result.get();
        ShelfDetail.Round selected = roundId == 0
                ? (detail.rounds().isEmpty() ? null : detail.rounds().getFirst())
                : detail.findRound(roundId).orElse(null);
        if (roundId != 0 && selected == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return null;
        }

        request.setAttribute("shelfDetail", detail);
        request.setAttribute("selectedRound", selected);
        reading.exposeReview(request, memberId, shelfId);
        MemberAuthentication.exposeCsrf(request);
        if (selected != null) {
            reading.exposeNotes(request, memberId, shelfId, selected.roundId());
            request.setAttribute("readingSegments", service.loadSegments(memberId, shelfId, selected.roundId()));

            HttpSession session = request.getSession(false);
            synchronized (session) {
                if (request.getAttribute("roundEditError") == null
                        && new RoundTarget(shelfId, selected.roundId()).equals(session.getAttribute(ROUND_SAVED))) {
                    session.removeAttribute(ROUND_SAVED);
                    request.setAttribute("roundSaveNotice", "독서 기록을 저장했어요.");
                }
            }
        }
        return "/WEB-INF/shelf/myLibraryDetail.jsp";
    }

    public String confirmStartRound(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        return handleStartRound(request, response, false);
    }

    public String createRound(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return handleStartRound(request, response, true);
    }

    private String handleStartRound(HttpServletRequest request, HttpServletResponse response, boolean create)
            throws IOException {
        try {
            Optional<MemberSession> signedIn = requireMember(request, response);
            if (signedIn.isEmpty()) {
                return null;
            }
            if (create && !MemberAuthentication.validCsrf(request)) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
                return null;
            }
            RoundTarget target = readRoundTarget(request, response);
            if (target == null) {
                return null;
            }
            MemberSession member = signedIn.get();
            if (!create) {
                return showStartRound(request, response, member.memberId(), target);
            }

            try {
                OptionalLong newRound = service.startNextRound(member, target.shelfId(), target.roundId());
                if (newRound.isEmpty()) {
                    response.sendError(HttpServletResponse.SC_NOT_FOUND);
                    return null;
                }
                redirect(request, response,
                        "/myLibraryDetail.do?shelfId=" + target.shelfId() + "&roundId=" + newRound.getAsLong());
                return null;
            } catch (IllegalArgumentException error) {
                response.setStatus(HttpServletResponse.SC_CONFLICT);
                request.setAttribute("roundStartError", error.getMessage());
                return showStartRound(request, response, member.memberId(), target);
            }
        } catch (SQLException error) {
            logDatabaseError(request, error);
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            return null;
        }
    }

    private String showStartRound(HttpServletRequest request, HttpServletResponse response, long memberId,
                                  RoundTarget target) throws IOException, SQLException {
        Optional<ShelfDetail> result = service.loadDetail(memberId, target.shelfId());
        if (result.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return null;
        }
        ShelfDetail detail = result.get();
        Optional<ShelfDetail.Round> selected = detail.findRound(target.roundId());
        if (selected.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return null;
        }
        boolean allowed = detail.canStartNextRound(target.roundId());
        if (!allowed && request.getAttribute("roundStartError") == null) {
            response.setStatus(HttpServletResponse.SC_CONFLICT);
            request.setAttribute("roundStartError", "가장 최근 회독이 완독이고 미완독 회독이 없을 때 시작할 수 있습니다.");
        }
        request.setAttribute("shelfDetail", detail);
        request.setAttribute("selectedRound", selected.get());
        request.setAttribute("roundStartAllowed", allowed);
        MemberAuthentication.exposeCsrf(request);
        return "/WEB-INF/shelf/readingRoundStart.jsp";
    }

    private static RoundTarget readRoundTarget(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        try {
            long shelfId = Long.parseLong(request.getParameter("shelfId"));
            long roundId = Long.parseLong(request.getParameter("roundId"));
            if (shelfId > 0 && roundId > 0) {
                return new RoundTarget(shelfId, roundId);
            }
        } catch (NumberFormatException error) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return null;
        }
        response.sendError(HttpServletResponse.SC_BAD_REQUEST);
        return null;
    }

    private record RoundTarget(long shelfId, long roundId) {
    }

    public String add(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            Optional<MemberSession> member = requireMember(request, response);
            if (member.isEmpty()) {
                return null;
            }
            if (!MemberAuthentication.validCsrf(request)) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
                return null;
            }

            long bookId;
            try {
                bookId = Long.parseLong(request.getParameter("bookId"));
            } catch (NumberFormatException invalidId) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                return null;
            }
            if (bookId < 1) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                return null;
            }

            AddResult result;
            try {
                result = service.addBook(member.get(), bookId);
            } catch (SQLException error) {
                logDatabaseError(request, error);
                response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
                request.setAttribute("shelfError", "도서를 담지 못했습니다. 잠시 후 다시 시도해 주세요.");
                return showShelf(request, response, member.get());
            }
            if (result == AddResult.MEMBER_UNAVAILABLE) {
                redirect(request, response, "/login.do");
                return null;
            }
            request.getSession().setAttribute(RESULT, result);
            redirect(request, response, LIBRARY_PATH);
            return null;
        } catch (SQLException error) {
            logDatabaseError(request, error);
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            return null;
        }
    }

    public String confirmDelete(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return handleDelete(request, response, false);
    }

    public String delete(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return handleDelete(request, response, true);
    }

    private String handleDelete(HttpServletRequest request, HttpServletResponse response, boolean remove)
            throws IOException {
        try {
            Optional<MemberSession> signedIn = requireMember(request, response);
            if (signedIn.isEmpty()) {
                return null;
            }
            if (remove && !MemberAuthentication.validCsrf(request)) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
                return null;
            }

            long shelfId;
            Long roundId;
            String selectedId = request.getParameter("roundId");
            try {
                shelfId = Long.parseLong(request.getParameter("shelfId"));
                roundId = selectedId == null ? null : Long.parseLong(selectedId);
                if (shelfId < 1 || (roundId != null && roundId < 1)) {
                    throw new NumberFormatException();
                }
            } catch (NumberFormatException error) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                return null;
            }

            MemberSession member = signedIn.get();
            if (!remove) {
                return showDelete(request, response, member.memberId(), shelfId, roundId);
            }

            DeleteResult result;
            try {
                result = service.deleteBook(member, shelfId);
            } catch (SQLException error) {
                logDatabaseError(request, error);
                response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
                request.setAttribute("shelfDeleteError", "도서를 삭제하지 못했습니다. 잠시 후 다시 시도해 주세요.");
                return showDelete(request, response, member.memberId(), shelfId, roundId);
            }
            switch (result) {
                case DELETED -> {
                    request.getSession().setAttribute(RESULT, result);
                    redirect(request, response, LIBRARY_PATH);
                }
                case NOT_FOUND -> response.sendError(HttpServletResponse.SC_NOT_FOUND);
                case MEMBER_UNAVAILABLE -> redirect(request, response, "/login.do");
            }
            return null;
        } catch (SQLException error) {
            logDatabaseError(request, error);
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "서재 도서를 불러오지 못했습니다. 잠시 후 다시 시도해 주세요.");
            return null;
        }
    }

    private String showDelete(HttpServletRequest request, HttpServletResponse response, long memberId,
                              long shelfId, Long roundId) throws IOException, SQLException {
        Optional<ShelfDetail> result = service.loadDetail(memberId, shelfId);
        if (result.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return null;
        }
        ShelfDetail detail = result.get();
        request.setAttribute("shelfDetail", detail);
        if (roundId != null && detail.findRound(roundId).isPresent()) {
            request.setAttribute("shelfDeleteRoundId", roundId);
        }
        MemberAuthentication.exposeCsrf(request);
        return "/WEB-INF/shelf/shelfDeleteConfirm.jsp";
    }

    private String showShelf(HttpServletRequest request, HttpServletResponse response, MemberSession member) {
        MemberAuthentication.exposeCsrf(request);
        HttpSession session = request.getSession(false);
        synchronized (session) {
            if (session.getAttribute(RESULT) instanceof AddResult result) {
                session.removeAttribute(RESULT);
                switch (result) {
                    case ADDED -> request.setAttribute("shelfNotice", "내 서재에 도서를 담았습니다.");
                    case ALREADY_ON_SHELF -> request.setAttribute("shelfNotice", "이미 내 서재에 담은 도서입니다.");
                    case BOOK_NOT_FOUND -> request.setAttribute("shelfError", "선택한 도서를 찾을 수 없습니다.");
                    case MEMBER_UNAVAILABLE -> { }
                }
            } else if (session.getAttribute(RESULT) == DeleteResult.DELETED) {
                session.removeAttribute(RESULT);
                request.setAttribute("shelfNotice", "내 서재에서 도서를 삭제했습니다.");
            }
        }
        Search search = Search.from(request.getParameter("field"), request.getParameter("keyword"),
                request.getParameter("status"), request.getParameter("rating"));
        request.setAttribute("shelfSearch", search);
        try {
            var page = service.load(member.memberId(), search);
            request.setAttribute("shelfEntries", page.entries());
            request.setAttribute("availableBooks", page.availableBooks());
            request.setAttribute("shelfIsEmpty", page.empty());
        } catch (SQLException error) {
            logDatabaseError(request, error);
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            request.setAttribute("shelfError", "서재를 불러오지 못했습니다. 잠시 후 다시 시도해 주세요.");
            request.setAttribute("shelfLoadFailed", Boolean.TRUE);
            request.setAttribute("shelfEntries", List.of());
            request.setAttribute("availableBooks", List.of());
        }
        return VIEW;
    }

    private Optional<MemberSession> requireMember(HttpServletRequest request, HttpServletResponse response)
            throws IOException, SQLException {
        response.setHeader("Cache-Control", "no-store");
        Optional<MemberSession> member = authentication.currentMember(request, response);
        if (member.isEmpty()) {
            redirect(request, response, "/login.do");
            return Optional.empty();
        }
        if (!"MEMBER".equals(member.get().roleCode())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return Optional.empty();
        }
        return member;
    }

    private static void redirect(HttpServletRequest request, HttpServletResponse response, String path)
            throws IOException {
        response.sendRedirect(request.getContextPath() + path, HttpServletResponse.SC_SEE_OTHER);
    }

    private static void logDatabaseError(HttpServletRequest request, SQLException error) {
        request.getServletContext().log("BOOKLOG bookshelf SQL error: " + error.getErrorCode());
    }
}
