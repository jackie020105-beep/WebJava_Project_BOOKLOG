package booklog.reading;

import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;

import booklog.framework.MemberAuthentication;
import booklog.member.vo.MemberSession;
import booklog.reading.ReadingContentDAO.Conflict;
import booklog.reading.ReadingContentDAO.Note;
import booklog.reading.ReadingContentDAO.NotFound;
import booklog.reading.ReadingContentDAO.PublicContent;
import booklog.reading.ReadingContentDAO.Review;
import booklog.reading.ReadingContentDAO.Round;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public final class ReadingContentController {
    private static final String NOTE_SAVED_ROUND = "readingNoteSavedRound";
    private static final String NOTE_FORM = "/WEB-INF/reading/noteForm.jsp";
    private static final String NOTE_VIEW = "/WEB-INF/reading/noteDetail.jsp";
    private static final String REVIEW_SAVED_SHELF = "readingReviewSavedShelf";
    private static final String DELETE_VIEW = "/WEB-INF/reading/deleteConfirm.jsp";

    private final ReadingContentDAO dao;
    private final PublicReadingListDAO publicNotes = new PublicReadingListDAO();
    private final MemberAuthentication authentication;

    public ReadingContentController(ReadingContentDAO dao, MemberAuthentication authentication) {
        this.dao = dao;
        this.authentication = authentication;
    }

    public record NoteForm(Round round, Long id, String kind, String visibility, String body, String date) {}
    public record ReviewForm(Review saved, String body, String score) {}
    public record DeleteForm(String kind, long id, String label, String cancelPath, String successPath, Long roundId) {}

    public void exposeNotes(HttpServletRequest request, long memberId, long shelfId, long roundId) {
        try {
            List<Note> notes = dao.notes(memberId, shelfId, roundId);
            request.setAttribute("readingNotes", notes);
            var session = request.getSession(false);
            if (session != null) {
                synchronized (session) {
                    if (Long.valueOf(roundId).equals(session.getAttribute(NOTE_SAVED_ROUND))) {
                        session.removeAttribute(NOTE_SAVED_ROUND);
                        request.setAttribute("readingNoteSaved", true);
                    }
                }
            }
        } catch (SQLException error) {
            log(request, error);
            request.setAttribute("readingNotesUnavailable", true);
        }
    }

    public PublicContent exposePublic(HttpServletRequest request, long memberId, long bookId) {
        try {
            PublicContent content = dao.publicContent(memberId, bookId);
            request.setAttribute("publicReadingContent", content);
            return content;
        } catch (SQLException error) {
            log(request, error);
            request.setAttribute("publicReadingUnavailable", true);
            return null;
        }
    }

    public void exposeEmptyPublic(HttpServletRequest request) {
        request.setAttribute("publicReadingContent", new PublicContent(null, List.of(), List.of()));
    }

    public String noteForm(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return handle(request, response, member -> {
            NoteForm form = loadNoteForm(request, member);
            if (form.id() == null && "FINAL".equals(form.kind()) && !form.round().completed()) {
                throw new Conflict("완독 후 최종 독후감을 작성할 수 있습니다.");
            }
            if (form.id() == null && "FINAL".equals(form.kind())
                    && dao.notes(member.memberId(), form.round().shelfId(), form.round().roundId())
                            .stream().anyMatch(note -> "FINAL".equals(note.kind()))) {
                throw new Conflict("이 회독의 최종 독후감을 이미 작성했어요.");
            }
            return showNoteForm(request, member.memberId(), form);
        });
    }

    public String saveNote(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return handle(request, response, member -> {
            NoteForm original = loadNoteForm(request, member);
            String body = value(request, "body");
            String visibility = value(request, "visibility");
            String date = value(request, "recordOn");
            NoteForm form = new NoteForm(original.round(), original.id(), original.kind(), visibility, body, date);
            try {
                if (!Set.of("PRIVATE", "ANONYMOUS", "NICKNAME").contains(visibility)) {
                    throw new IllegalArgumentException("공개 방식을 선택해 주세요.");
                }
                LocalDate recordOn = "DAILY".equals(form.kind()) ? readDate(date) : null;
                dao.saveNote(member, form.round().shelfId(), form.round().roundId(), form.id(), form.kind(),
                        visibility, requiredBody(body, 5000), recordOn);
                request.getSession().setAttribute(NOTE_SAVED_ROUND, form.round().roundId());
                return redirect(request, response, shelfPath(form.round().shelfId(), form.round().roundId()));
            } catch (IllegalArgumentException | Conflict error) {
                feedback(request, response, error instanceof Conflict ? 409 : 400, error.getMessage());
                return showNoteForm(request, member.memberId(), form);
            } catch (SQLException error) {
                log(request, error);
                feedback(request, response, 503, "독후감을 저장하지 못했습니다. 다시 시도해 주세요.");
                return showNoteForm(request, member.memberId(), form);
            }
        });
    }

    public String ownNote(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return handle(request, response, member -> {
            Note note = dao.ownNote(member.memberId(), id(request, "postId")).orElseThrow(NotFound::new);
            request.setAttribute("ownReadingNote", note);
            Round round = dao.round(member.memberId(), note.shelfId(), note.roundId()).orElseThrow(NotFound::new);
            request.setAttribute("ownReadingRound", round);
            if ("FINAL".equals(note.kind())) {
                exposeContextNotes(request, member.memberId(), round);
            }
            return NOTE_VIEW;
        });
    }

    public String publicNote(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return handle(request, response, member -> {
            long postId = id(request, "postId");
            if ("GET".equals(request.getMethod())) {
                dao.recordPublicView(member, postId);
            }
            return showPublicNote(request, member, postId);
        });
    }

    public String publicReadingList(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return handle(request, response, member -> {
            var today = LocalDate.now(MonthlyReadingSchedule.SEOUL);
            var sort = PublicReadingListDAO.Sort.from(value(request, "sort"));
            var month = MonthlyReadingSchedule.target(request.getParameter("month"), today);
            int page = MonthlyReadingSchedule.page(request.getParameter("page"));
            request.setAttribute("publicReadingSort", sort);
            request.setAttribute("publicReadingMonth", month.toString());
            request.setAttribute("publicReadingMaxMonth", MonthlyReadingSchedule.previousMonth(today).toString());
            request.setAttribute("publicReadingPage", page);
            request.setAttribute("publicReadingAwaitingPublication", month.equals(MonthlyReadingSchedule.previousMonth(today))
                    && today.getDayOfMonth() < 5);
            try {
                request.setAttribute("publicReadingList", publicNotes.find(sort, page, month));
            } catch (SQLException error) {
                log(request, error);
                response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            }
            return "/WEB-INF/reading/publicList.jsp";
        });
    }

    public String publicNoteLike(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return handle(request, response, member -> {
            long postId = id(request, "postId");
            String enabled = value(request, "enabled");
            if (!Set.of("true", "false").contains(enabled)) {
                throw new IllegalArgumentException("좋아요 요청을 확인해 주세요.");
            }
            dao.setPublicNoteLike(member, postId, Boolean.parseBoolean(enabled));
            return showPublicNote(request, member, postId);
        });
    }

    private String showPublicNote(HttpServletRequest request, MemberSession member, long id) throws SQLException {
        var note = dao.publicNote(id, member.memberId()).orElseThrow(NotFound::new);
        request.setAttribute("publicReadingNote", note);
        return NOTE_VIEW;
    }

    public void exposeReview(HttpServletRequest request, long memberId, long shelfId) {
        if (request.getAttribute("reviewForm") != null) {
            return;
        }
        try {
            Review review = dao.review(memberId, shelfId).orElseThrow(NotFound::new);
            request.setAttribute("reviewForm", new ReviewForm(review,
                    review.body() == null ? "" : review.body(), review.score() == null ? "" : review.score().toString()));
            var session = request.getSession(false);
            if (session != null) {
                synchronized (session) {
                    if (Long.valueOf(shelfId).equals(session.getAttribute(REVIEW_SAVED_SHELF))) {
                        session.removeAttribute(REVIEW_SAVED_SHELF);
                        request.setAttribute("readingReviewSaved", true);
                    }
                }
            }
        } catch (SQLException | NotFound error) {
            if (error instanceof SQLException sqlError) {
                log(request, sqlError);
            }
            request.setAttribute("readingReviewUnavailable", true);
        }
    }

    public String reviewForm(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return handle(request, response, member -> {
            long shelfId = id(request, "shelfId");
            dao.review(member.memberId(), shelfId).orElseThrow(NotFound::new);
            return redirect(request, response, reviewPath(shelfId, selectedRound(request, member, shelfId)));
        });
    }

    public String saveReview(HttpServletRequest request, HttpServletResponse response, ShelfDetailView shelfDetail)
            throws IOException {
        return handle(request, response, member -> {
            Review review = dao.review(member.memberId(), id(request, "shelfId")).orElseThrow(NotFound::new);
            Long roundId = selectedRound(request, member, review.shelfId());
            String body = value(request, "body");
            String score = value(request, "score");
            request.setAttribute("reviewForm", new ReviewForm(review, body, score));
            try {
                String reviewBody = body.isEmpty() ? null : requiredBody(body, 1000);
                Integer rating = parseScore(score);
                if (reviewBody == null && rating == null) {
                    throw new IllegalArgumentException("리뷰 또는 별점을 입력해 주세요.");
                }
                dao.saveReview(member, review.shelfId(), reviewBody, rating);
                request.getSession().setAttribute(REVIEW_SAVED_SHELF, review.shelfId());
                return redirect(request, response, reviewPath(review.shelfId(), roundId));
            } catch (IllegalArgumentException error) {
                feedback(request, response, 400, error.getMessage());
            } catch (SQLException error) {
                log(request, error);
                feedback(request, response, 503, "리뷰와 별점을 저장하지 못했습니다. 다시 시도해 주세요.");
            }
            return shelfDetail.render(request, response);
        });
    }

    public String confirmDelete(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return handle(request, response, member -> {
            request.setAttribute("readingDelete", deleteTarget(request, member));
            return DELETE_VIEW;
        });
    }

    public String delete(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return handle(request, response, member -> {
            DeleteForm target = deleteTarget(request, member);
            try {
                if ("note".equals(target.kind())) {
                    dao.deleteNote(member, target.id());
                } else {
                    dao.deleteReviewItem(member, target.id(), "rating".equals(target.kind()));
                }
                return redirect(request, response, target.successPath());
            } catch (SQLException error) {
                log(request, error);
                feedback(request, response, 503, "삭제하지 못했습니다. 다시 시도해 주세요.");
                request.setAttribute("readingDelete", target);
                return DELETE_VIEW;
            }
        });
    }

    private NoteForm loadNoteForm(HttpServletRequest request, MemberSession member) throws SQLException {
        String existing = value(request, "postId");
        if (!existing.isEmpty()) {
            Note note = dao.ownNote(member.memberId(), id(request, "postId")).orElseThrow(NotFound::new);
            Round round = dao.round(member.memberId(), note.shelfId(), note.roundId()).orElseThrow(NotFound::new);
            return new NoteForm(round, note.id(), note.kind(), note.visibility(), note.body(),
                    note.recordOn() == null ? "" : note.recordOn().toString());
        }
        Round round = dao.round(member.memberId(), id(request, "shelfId"), id(request, "roundId"))
                .orElseThrow(NotFound::new);
        String kind = value(request, "kind");
        if (!Set.of("DAILY", "FINAL").contains(kind)) {
            throw new IllegalArgumentException("독후감 종류를 확인해 주세요.");
        }
        return new NoteForm(round, null, kind, "PRIVATE", "", "");
    }

    private DeleteForm deleteTarget(HttpServletRequest request, MemberSession member) throws SQLException {
        String kind = value(request, "kind");
        long id = id(request, "id");
        if ("note".equals(kind)) {
            Note note = dao.ownNote(member.memberId(), id).orElseThrow(NotFound::new);
            return new DeleteForm(kind, id, "독후감", "/myReadingNote.do?postId=" + id,
                    shelfPath(note.shelfId(), note.roundId()), null);
        }
        if (!Set.of("review", "rating").contains(kind)) {
            throw new IllegalArgumentException("삭제할 항목을 확인해 주세요.");
        }
        Review review = dao.review(member.memberId(), id).orElseThrow(NotFound::new);
        boolean rating = "rating".equals(kind);
        if ((rating && review.score() == null) || (!rating && review.body() == null)) {
            throw new NotFound();
        }
        Long roundId = selectedRound(request, member, id);
        String path = reviewPath(id, roundId);
        return new DeleteForm(kind, id, rating ? "별점" : "리뷰", path, path, roundId);
    }

    private String handle(HttpServletRequest request, HttpServletResponse response, Action action) throws IOException {
        response.setHeader("Cache-Control", "no-store");
        try {
            var member = authentication.currentMember(request, response).orElse(null);
            if (member == null) {
                return redirect(request, response, "/login.do");
            }
            if (!"MEMBER".equals(member.roleCode())
                    || ("POST".equals(request.getMethod()) && !MemberAuthentication.validCsrf(request))) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
                return null;
            }
            MemberAuthentication.exposeCsrf(request);
            return action.run(member);
        } catch (NotFound error) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
        } catch (Conflict error) {
            response.sendError(HttpServletResponse.SC_CONFLICT, error.getMessage());
        } catch (IllegalArgumentException error) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, error.getMessage());
        } catch (SQLException error) {
            log(request, error);
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        }
        return null;
    }

    private static long id(HttpServletRequest request, String name) {
        long id = Long.parseLong(request.getParameter(name));
        if (id < 1) {
            throw new IllegalArgumentException("대상 번호를 확인해 주세요.");
        }
        return id;
    }

    private static String value(HttpServletRequest request, String name) {
        String value = request.getParameter(name);
        return value == null ? "" : value;
    }

    private static LocalDate today() {
        return LocalDate.now(ZoneId.of("Asia/Seoul"));
    }

    private static LocalDate readDate(String value) {
        try {
            LocalDate date = LocalDate.parse(value);
            if (date.getYear() > 0 && !date.isAfter(today())) {
                return date;
            }
        } catch (java.time.format.DateTimeParseException error) {
            // Use the same guidance for malformed, missing and future dates.
        }
        throw new IllegalArgumentException("오늘이나 이전 날짜를 선택해 주세요.");
    }

    private static Integer parseScore(String value) {
        if (value.isEmpty()) {
            return null;
        }
        if (!value.matches("[1-5]")) {
            throw new IllegalArgumentException("별점은 1~5점 중 선택해 주세요.");
        }
        return Integer.valueOf(value);
    }

    private static String requiredBody(String value, int max) {
        String body = value.strip();
        if (body.isEmpty() || body.codePointCount(0, body.length()) > max) {
            throw new IllegalArgumentException("본문을 1~" + max + "자로 입력해 주세요.");
        }
        return body;
    }

    private String showNoteForm(HttpServletRequest request, long memberId, NoteForm form) {
        if ("FINAL".equals(form.kind())) {
            exposeContextNotes(request, memberId, form.round());
        }
        request.setAttribute("readingNoteForm", form);
        request.setAttribute("readingToday", today());
        return NOTE_FORM;
    }

    private void exposeContextNotes(HttpServletRequest request, long memberId, Round round) {
        try {
            List<Note> daily = dao.notes(memberId, round.shelfId(), round.roundId()).stream()
                    .filter(note -> "DAILY".equals(note.kind()))
                    .toList();
            request.setAttribute("finalDailyNotes", daily);
        } catch (SQLException error) {
            log(request, error);
            request.setAttribute("finalDailyNotesUnavailable", true);
        }
    }

    private Long selectedRound(HttpServletRequest request, MemberSession member, long shelfId) throws SQLException {
        if (request.getParameter("roundId") == null) {
            return null;
        }
        long roundId = id(request, "roundId");
        dao.round(member.memberId(), shelfId, roundId).orElseThrow(NotFound::new);
        return roundId;
    }

    private static String reviewPath(long shelfId, Long roundId) {
        String path = roundId == null ? "/myLibraryDetail.do?shelfId=" + shelfId : shelfPath(shelfId, roundId);
        return path + "#review-rating";
    }

    private static void feedback(HttpServletRequest request, HttpServletResponse response, int status, String message) {
        response.setStatus(status);
        request.setAttribute("readingError", message);
    }

    private static String shelfPath(long shelfId, long roundId) {
        return "/myLibraryDetail.do?shelfId=" + shelfId + "&roundId=" + roundId;
    }

    private static String redirect(HttpServletRequest request, HttpServletResponse response, String path)
            throws IOException {
        response.sendRedirect(request.getContextPath() + path, HttpServletResponse.SC_SEE_OTHER);
        return null;
    }

    private static void log(HttpServletRequest request, SQLException error) {
        request.getServletContext().log("BOOKLOG reading content SQL error: " + error.getErrorCode());
    }

    @FunctionalInterface
    public interface ShelfDetailView {
        String render(HttpServletRequest request, HttpServletResponse response) throws IOException;
    }

    @FunctionalInterface
    private interface Action {
        String run(MemberSession member) throws IOException, SQLException;
    }
}
