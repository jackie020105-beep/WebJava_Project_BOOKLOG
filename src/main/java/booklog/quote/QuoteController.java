package booklog.quote;

import java.io.IOException;
import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import booklog.book.service.Yes24Client;
import booklog.framework.MemberAuthentication;
import booklog.member.vo.MemberSession;
import booklog.quote.QuoteDAO.FeaturedQuote;
import booklog.quote.QuoteDAO.Feed;
import booklog.quote.QuoteDAO.Missing;
import booklog.quote.QuoteDAO.Quote;
import booklog.quote.QuoteDAO.Ranking;
import booklog.quote.QuoteDAO.Reaction;
import booklog.quote.QuoteDAO.Source;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public final class QuoteController {
    private static final String LIST_VIEW = "/WEB-INF/quote/list.jsp";
    private static final String FORM_VIEW = "/WEB-INF/quote/form.jsp";
    private static final String DELETE_VIEW = "/WEB-INF/quote/delete.jsp";
    private static final String BOOK_VIEW = "/quotes.do";
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final DateTimeFormatter LOCAL_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final QuoteDAO dao;
    private final MemberAuthentication authentication;
    private final Yes24Client yes24;

    public QuoteController(QuoteDAO dao, MemberAuthentication authentication, Yes24Client yes24) {
        this.dao = dao;
        this.authentication = authentication;
        this.yes24 = yes24;
    }

    public record Form(Long id, Long shelfId, String body, String pageNo, List<Source> sources) {}

    public String list(HttpServletRequest req, HttpServletResponse res) throws IOException {
        return handle(req, res, member -> {
            boolean mine = "mine".equals(req.getParameter("filter"));
            show(req, dao.list(member.memberId(), mine ? Feed.MINE : Feed.ALL, 0),
                    mine ? "/quotes.do?filter=mine" : BOOK_VIEW);
            req.setAttribute("quotesTab", mine ? "mine" : "all");
            return LIST_VIEW;
        });
    }

    public String saved(HttpServletRequest req, HttpServletResponse res) throws IOException {
        return handle(req, res, member -> {
            show(req, dao.list(member.memberId(), Feed.SAVED, 0), "/savedQuotes.do");
            req.setAttribute("quotesTab", "saved");
            return LIST_VIEW;
        });
    }

    public String ranking(HttpServletRequest req, HttpServletResponse res) throws IOException {
        return handle(req, res, member -> {
            String selected = value(req, "by");
            Ranking criterion = switch (selected) {
                case "likes" -> Ranking.LIKES;
                case "trending" -> Ranking.TRENDING;
                default -> Ranking.VIEWS;
            };
            String tab = criterion.name().toLowerCase(java.util.Locale.ROOT);
            ZonedDateTime now = ZonedDateTime.now(SEOUL);
            ZonedDateTime cutoff = now.withMinute(now.getMinute() / 10 * 10).withSecond(0).withNano(0);
            show(req, dao.rank(member.memberId(), criterion, cutoff.toOffsetDateTime()), "/quoteRanking.do?by=" + tab);
            req.setAttribute("quotesTab", "rank");
            req.setAttribute("rankingBy", tab);
            req.setAttribute("rankingTime", cutoff.format(LOCAL_TIME));
            long refreshMillis = Duration.between(now, cutoff.plusMinutes(10)).toMillis();
            req.setAttribute("rankingRefreshSeconds", Math.max(1, (refreshMillis + 999) / 1000));
            return LIST_VIEW;
        });
    }

    public String featured(HttpServletRequest req, HttpServletResponse res) throws IOException {
        return handle(req, res, member -> {
            LocalDate today = LocalDate.now(SEOUL);
            String input = value(req, "date").strip();
            LocalDate date = input.isEmpty() ? today : featureDate(input);
            List<FeaturedQuote> featured = date.isAfter(today) ? List.of() : dao.featured(member.memberId(), date);
            Map<Long, String> reasons = new HashMap<>();
            for (FeaturedQuote item : featured) {
                reasons.put(item.quote().id(), item.reason());
            }
            show(req, featured.stream().map(FeaturedQuote::quote).toList(), "/featuredQuotes.do?date=" + date);
            req.setAttribute("featuredReasons", reasons);
            req.setAttribute("featuredDate", date.toString());
            req.setAttribute("featuredToday", today.toString());
            req.setAttribute("quotesTab", "featured");
            return LIST_VIEW;
        });
    }

    private static LocalDate featureDate(String input) {
        if (!input.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) {
            throw new IllegalArgumentException();
        }
        try {
            LocalDate parsed = LocalDate.parse(input);
            if (parsed.getYear() < 1) {
                throw new IllegalArgumentException();
            }
            return parsed;
        } catch (DateTimeParseException error) {
            throw new IllegalArgumentException(error);
        }
    }

    public void exposeBook(HttpServletRequest req, long memberId, Long bookId, Long shelfId, String bookPath) {
        req.setAttribute("quotesForBook", true);
        req.setAttribute("quoteShelfId", shelfId);
        try {
            show(req, bookId == null ? List.of() : dao.list(memberId, Feed.BOOK, bookId), bookPath + "#book-quotes");
        } catch (SQLException error) {
            log(req, error);
            req.setAttribute("quotesUnavailable", true);
        }
    }

    public String form(HttpServletRequest req, HttpServletResponse res) throws IOException {
        return handle(req, res, member -> {
            Long id = optionalId(req, "postId");
            if (id != null) {
                Quote quote = dao.own(member.memberId(), id).orElseThrow(Missing::new);
                return form(req, new Form(id, quote.shelfId(), quote.body(),
                        quote.pageNo() == null ? "" : quote.pageNo().toString(), editingSource(quote)));
            }
            Long shelfId = optionalId(req, "shelfId");
            List<Source> sources = sources(member.memberId());
            if (shelfId != null) {
                requireSource(sources, shelfId);
            }
            return form(req, new Form(null, shelfId, "", "", sources));
        });
    }

    public String save(HttpServletRequest req, HttpServletResponse res) throws IOException {
        return handle(req, res, member -> {
            Long id = optionalId(req, "postId");
            Quote original = id == null ? null : dao.own(member.memberId(), id).orElseThrow(Missing::new);
            Long shelfId = original == null ? optionalId(req, "shelfId") : Long.valueOf(original.shelfId());
            String body = value(req, "body");
            String page = value(req, "pageNo").strip();
            List<Source> sources = original == null ? sources(member.memberId()) : editingSource(original);
            try {
                if (shelfId == null) {
                    throw new IllegalArgumentException("출처 도서를 선택해 주세요.");
                }
                requireSource(sources, shelfId);
                String content = body.strip();
                if (content.isEmpty() || content.codePointCount(0, content.length()) > 500) {
                    throw new IllegalArgumentException("글귀를 1자 이상 500자 이내로 입력해 주세요. 공백만 입력할 수 없습니다.");
                }
                if (!page.isEmpty() && !page.matches("[1-9][0-9]{0,8}")) {
                    throw new IllegalArgumentException("페이지 번호는 1 이상 999999999 이하의 정수로 입력해 주세요.");
                }
                dao.save(member, id, shelfId, content, page.isEmpty() ? null : Integer.valueOf(page));
                return redirect(req, res, BOOK_VIEW);
            } catch (IllegalArgumentException error) {
                res.setStatus(400);
                req.setAttribute("quoteError", error.getMessage());
            } catch (SQLException error) {
                log(req, error);
                res.setStatus(503);
                req.setAttribute("quoteError", "글귀를 저장하지 못했습니다. 다시 시도해 주세요.");
            }
            return form(req, new Form(id, shelfId, body, page, sources));
        });
    }

    public String confirmDelete(HttpServletRequest req, HttpServletResponse res) throws IOException {
        return handle(req, res, member -> {
            req.setAttribute("quoteDelete", dao.own(member.memberId(), id(req, "postId")).orElseThrow(Missing::new));
            return DELETE_VIEW;
        });
    }

    public String delete(HttpServletRequest req, HttpServletResponse res) throws IOException {
        return handle(req, res, member -> {
            long id = id(req, "postId");
            Quote quote = dao.own(member.memberId(), id).orElseThrow(Missing::new);
            try {
                dao.delete(member, id);
                return redirect(req, res, BOOK_VIEW);
            } catch (SQLException error) {
                log(req, error);
                res.setStatus(503);
                req.setAttribute("quoteDelete", quote);
                req.setAttribute("quoteError", "글귀를 삭제하지 못했습니다. 다시 시도해 주세요.");
                return DELETE_VIEW;
            }
        });
    }

    public String reaction(HttpServletRequest req, HttpServletResponse res) throws IOException {
        return handle(req, res, member -> {
            Reaction reaction = switch (value(req, "kind")) {
                case "like" -> Reaction.LIKE;
                case "save" -> Reaction.SAVE;
                default -> throw new IllegalArgumentException();
            };
            String enabled = value(req, "enabled");
            if (!"true".equals(enabled) && !"false".equals(enabled)) {
                throw new IllegalArgumentException();
            }
            dao.react(member, id(req, "postId"), reaction, "true".equals(enabled));
            return redirect(req, res, returnPath(req));
        });
    }

    public String open(HttpServletRequest req, HttpServletResponse res) throws IOException {
        return handle(req, res, member -> redirect(req, res, dao.recordView(member, id(req, "postId")) + "#book-quotes"));
    }

    private List<Source> sources(long memberId) throws SQLException {
        return dao.sources(memberId).stream()
                .map(source -> new Source(source.shelfId(), resolveTitle(source.title())))
                .toList();
    }

    private List<Source> editingSource(Quote quote) {
        return List.of(new Source(quote.shelfId(), resolveTitle(quote.bookTitle())));
    }

    private void show(HttpServletRequest req, List<Quote> quotes, String returnTo) {
        Map<String, String> titles = new HashMap<>();
        for (Quote quote : quotes) {
            titles.computeIfAbsent(quote.bookTitle(), this::resolveTitle);
        }
        req.setAttribute("quoteItems", quotes);
        req.setAttribute("quoteTitles", titles);
        req.setAttribute("quoteReturn", returnTo);
    }

    private String resolveTitle(String title) {
        String prefix = "YES24 도서 #";
        if (title.startsWith(prefix)) {
            String item = title.substring(prefix.length());
            if (Yes24Client.validItemId(item)) {
                var detail = yes24.detail(item).book();
                if (detail != null) {
                    return detail.book().title();
                }
            }
        }
        return title;
    }

    private static void requireSource(List<Source> sources, long id) {
        if (sources.stream().noneMatch(source -> source.shelfId() == id)) {
            throw new Missing();
        }
    }

    private static String form(HttpServletRequest req, Form form) {
        req.setAttribute("quoteForm", form);
        return FORM_VIEW;
    }

    private static String returnPath(HttpServletRequest req) {
        String path = value(req, "returnTo");
        return path.matches("/(?:quotes\\.do(?:\\?filter=mine)?|savedQuotes\\.do|featuredQuotes\\.do\\?date=[0-9]{4}-[0-9]{2}-[0-9]{2}|quoteRanking\\.do\\?by=(views|likes|trending)|registeredBook\\.do\\?bookId=[1-9][0-9]{0,18}#book-quotes|publicBook\\.do\\?itemId=[1-9][0-9]{0,18}#book-quotes)")
                ? path : BOOK_VIEW;
    }

    private String handle(HttpServletRequest req, HttpServletResponse res, Action action) throws IOException {
        res.setHeader("Cache-Control", "no-store");
        try {
            MemberSession member = authentication.currentMember(req, res).orElse(null);
            if (member == null) {
                return redirect(req, res, "/login.do");
            }
            if (!"MEMBER".equals(member.roleCode())
                    || ("POST".equals(req.getMethod()) && !MemberAuthentication.validCsrf(req))) {
                res.sendError(403);
                return null;
            }
            MemberAuthentication.exposeCsrf(req);
            return action.run(member);
        } catch (Missing error) {
            res.sendError(404);
        } catch (IllegalArgumentException error) {
            res.sendError(400);
        } catch (SQLException error) {
            log(req, error);
            res.sendError(503);
        }
        return null;
    }

    private static Long optionalId(HttpServletRequest req, String name) {
        return value(req, name).isEmpty() ? null : id(req, name);
    }

    private static long id(HttpServletRequest req, String name) {
        long number = Long.parseLong(req.getParameter(name));
        if (number < 1) {
            throw new IllegalArgumentException();
        }
        return number;
    }

    private static String value(HttpServletRequest req, String name) {
        String value = req.getParameter(name);
        return value == null ? "" : value;
    }

    private static String redirect(HttpServletRequest req, HttpServletResponse res, String path) throws IOException {
        res.sendRedirect(req.getContextPath() + path, 303);
        return null;
    }

    private static void log(HttpServletRequest req, SQLException error) {
        req.getServletContext().log("BOOKLOG quote SQL error: " + error.getErrorCode());
    }

    @FunctionalInterface
    private interface Action {
        String run(MemberSession member) throws IOException, SQLException;
    }
}
