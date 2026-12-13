package booklog.shelf.service;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;

import booklog.book.service.Yes24Client;
import booklog.book.service.Yes24Client.BookDetail;
import booklog.book.service.Yes24Client.DetailResult;
import booklog.book.service.Yes24Client.Status;
import booklog.book.vo.Book;
import booklog.member.vo.MemberSession;
import booklog.shelf.dao.BookshelfDAO;
import booklog.shelf.vo.ShelfDetail;
import booklog.shelf.vo.ShelfEntry;
import booklog.util.DbConnection;

public class BookshelfService {
    private static final ZoneId BOOKLOG_ZONE = ZoneId.of("Asia/Seoul");
    private static final Set<String> ROUND_STATES = Set.of("TO_READ", "READING", "PAUSED", "COMPLETED");

    public enum RoundAction {
        START("TO_READ", "READING"),
        RESUME("PAUSED", "READING"),
        PAUSE("READING", "PAUSED"),
        COMPLETE("READING", "COMPLETED");

        private final String fromState;
        private final String toState;

        RoundAction(String fromState, String toState) {
            this.fromState = fromState;
            this.toState = toState;
        }
    }

    public enum RoundUpdateResult {
        UPDATED, NOT_FOUND, MEMBER_UNAVAILABLE
    }

    public enum AddResult {
        ADDED, ALREADY_ON_SHELF, BOOK_NOT_FOUND, MEMBER_UNAVAILABLE
    }

    public enum DeleteResult {
        DELETED, NOT_FOUND, MEMBER_UNAVAILABLE
    }

    public record Search(boolean byAuthor, String keyword, String status, String rating) {
        public static Search from(String field, String keyword, String status, String rating) {
            return new Search("AUTHOR".equals(field), keyword == null ? "" : keyword.strip(),
                    status != null && ROUND_STATES.contains(status) ? status : "",
                    rating != null && rating.matches("[1-5]|UNRATED") ? rating : "");
        }
    }

    public record ShelfPage(List<ShelfEntry> entries, List<Book> availableBooks, boolean empty) {
    }

    private final BookshelfDAO dao;
    private final Yes24Client yes24;

    public BookshelfService(BookshelfDAO dao) {
        this(dao, new Yes24Client());
    }

    public BookshelfService(BookshelfDAO dao, Yes24Client yes24) {
        this.dao = dao;
        this.yes24 = yes24;
    }

    public ShelfPage load(long memberId, Search search) throws SQLException {
        String keyword = search.keyword().isEmpty() ? null : search.keyword();
        String status = search.status().isEmpty() ? null : search.status();
        List<ShelfEntry> matches;
        List<Book> available;
        boolean empty;
        try (var connection = DbConnection.open()) {
            String rating = search.rating().isEmpty() ? null : search.rating();
            matches = dao.findShelf(connection, memberId, search.byAuthor(), keyword, status, rating);
            empty = matches.isEmpty()
                    && ((keyword == null && status == null && rating == null) || !dao.hasShelfBooks(connection, memberId));
            available = dao.findAvailableBooks(connection, memberId);
        }

        return new ShelfPage(resolveEntries(matches, search), available, empty);
    }

    private List<ShelfEntry> resolveEntries(List<ShelfEntry> matches, Search search) {
        List<ShelfEntry> visible = new ArrayList<>();
        boolean remoteAvailable = true;
        String keyword = search.keyword().toLowerCase(Locale.ROOT);
        for (ShelfEntry entry : matches) {
            Book book = entry.book();
            if (book.yes24ItemId() == null) {
                visible.add(entry);
                continue;
            }

            BookDetail detail;
            if (remoteAvailable) {
                DetailResult result = yes24.detail(book.yes24ItemId());
                detail = result.book();
                remoteAvailable = result.status() == Status.OK || result.status() == Status.NOT_FOUND;
            } else {
                detail = yes24.cachedDetail(book.yes24ItemId()).orElse(null);
            }

            Book display = displayBook(book, detail);
            String field = search.byAuthor() ? display.author() : display.title();
            if (keyword.isEmpty() || (detail != null && field.toLowerCase(Locale.ROOT).contains(keyword))) {
                visible.add(new ShelfEntry(entry.shelfId(), display, entry.roundNo(), entry.readStatus(), entry.score()));
            }
        }
        return List.copyOf(visible);
    }

    public Optional<ShelfDetail> loadDetail(long memberId, long shelfId) throws SQLException {
        Optional<ShelfDetail> result;
        try (var connection = DbConnection.open()) {
            result = dao.findDetail(connection, memberId, shelfId);
        }
        return result.map(detail -> {
            Book book = detail.book();
            if (book.yes24ItemId() == null) {
                return detail;
            }
            BookDetail remote = yes24.detail(book.yes24ItemId()).book();
            return new ShelfDetail(detail.shelfId(), displayBook(book, remote),
                    remote == null ? null : remote.introduction(), detail.rounds());
        });
    }

    private static Book displayBook(Book stored, BookDetail detail) {
        String itemId = stored.yes24ItemId();
        if (detail == null) {
            return new Book(stored.bookId(), "YES24 도서 #" + itemId, "", null, stored.coverUrl(), itemId,
                    stored.hasLocalCover());
        }
        var remote = detail.book();
        return new Book(stored.bookId(), remote.title(), remote.author(),
                remote.publisher().isBlank() ? null : remote.publisher(),
                remote.coverUrl().isBlank() ? stored.coverUrl() : remote.coverUrl(), itemId, stored.hasLocalCover());
    }

    public AddResult addBook(MemberSession member, long bookId) throws SQLException {
        return inTransaction(connection -> addBook(connection, member, bookId));
    }

    public OptionalLong findYes24Book(String itemId, String isbn13) throws SQLException {
        try (var connection = DbConnection.open()) {
            return dao.findYes24Book(connection, itemId, validIsbn13(isbn13));
        }
    }

    public boolean hasYes24Book(long memberId, String itemId, String isbn13) throws SQLException {
        try (var connection = DbConnection.open()) {
            OptionalLong bookId = dao.findYes24Book(connection, itemId, validIsbn13(isbn13));
            return bookId.isPresent() && dao.isOnShelf(connection, memberId, bookId.getAsLong());
        }
    }

    public AddResult addYes24Book(MemberSession member, String itemId, String isbn13) throws SQLException {
        return inTransaction(connection -> addYes24Book(connection, member, itemId, isbn13));
    }

    AddResult addYes24Book(Connection connection, MemberSession member, String itemId, String isbn13)
            throws SQLException {
        if (!Yes24Client.validItemId(itemId)) {
            return AddResult.BOOK_NOT_FOUND;
        }
        if (!dao.lockActiveMember(connection, member)) {
            return AddResult.MEMBER_UNAVAILABLE;
        }
        long bookId = dao.resolveYes24Book(connection, itemId, validIsbn13(isbn13));
        return addToShelf(connection, member, bookId);
    }

    private static String validIsbn13(String value) {
        return value != null && value.matches("[0-9]{13}") ? value : null;
    }

    public DeleteResult deleteBook(MemberSession member, long shelfId) throws SQLException {
        return inTransaction(connection -> {
            if (!dao.lockActiveMember(connection, member)) {
                return DeleteResult.MEMBER_UNAVAILABLE;
            }
            return dao.deleteShelfBook(connection, member.memberId(), shelfId)
                    ? DeleteResult.DELETED : DeleteResult.NOT_FOUND;
        });
    }

    public OptionalLong startNextRound(MemberSession member, long shelfId, long selectedRoundId)
            throws SQLException {
        return inTransaction(connection -> {
            if (!dao.lockActiveMember(connection, member)) {
                return OptionalLong.empty();
            }
            Optional<ShelfDetail> result = dao.findDetail(connection, member.memberId(), shelfId);
            if (result.isEmpty()) {
                return OptionalLong.empty();
            }
            ShelfDetail detail = result.get();
            Optional<ShelfDetail.Round> selected = detail.findRound(selectedRoundId);
            if (selected.isEmpty()) {
                return OptionalLong.empty();
            }
            if (!detail.canStartNextRound(selectedRoundId)) {
                throw new IllegalArgumentException("가장 최근 회독이 완독이고 미완독 회독이 없을 때 시작할 수 있습니다.");
            }
            long roundId;
            try {
                roundId = dao.insertNextRound(connection, shelfId, selected.get().roundNo() + 1);
            } catch (SQLException error) {
                if (error.getErrorCode() == 1) {
                    throw new IllegalArgumentException("이미 새 회독이 시작되었습니다. 내 서재에서 확인해 주세요.", error);
                }
                throw error;
            }
            dao.markShelfEdited(connection, member.memberId(), shelfId);
            return OptionalLong.of(roundId);
        });
    }

    public List<ShelfDetail.Segment> loadSegments(long memberId, long shelfId, long roundId)
            throws SQLException {
        try (var connection = DbConnection.open()) {
            return dao.findSegments(connection, memberId, shelfId, roundId);
        }
    }

    public RoundUpdateResult applyRoundAction(MemberSession member, long shelfId, long roundId,
                                               RoundAction action, int expectedSegment) throws SQLException {
        return inTransaction(connection -> {
            if (!dao.lockActiveMember(connection, member)) {
                return RoundUpdateResult.MEMBER_UNAVAILABLE;
            }
            long memberId = member.memberId();
            var result = dao.lockRound(connection, memberId, shelfId, roundId);
            if (result.isEmpty()) {
                return RoundUpdateResult.NOT_FOUND;
            }

            ShelfDetail.Round round = result.get();
            List<ShelfDetail.Segment> segments = dao.findSegments(connection, memberId, shelfId, roundId);
            ShelfDetail.Segment last = segments.isEmpty() ? null : segments.getLast();
            int number = last == null ? 0 : last.number();
            if (!action.fromState.equals(round.readStatus()) || number != expectedSegment) {
                throw new IllegalArgumentException("독서 상태나 구간이 바뀌었어요. 현재 기록을 확인해 주세요.");
            }

            LocalDate today = LocalDate.now(BOOKLOG_ZONE);
            LocalDate started = round.startedOn();
            LocalDate lastDate = last == null ? started
                    : (last.endedOn() == null ? last.startedOn() : last.endedOn());
            if ((started != null && today.isBefore(started)) || (lastDate != null && today.isBefore(lastDate))) {
                throw new IllegalArgumentException("현재 날짜가 기존 독서 기록보다 앞서 있어요. 서버 날짜를 확인해 주세요.");
            }

            if ("READING".equals(action.toState)) {
                dao.openSegment(connection, roundId, number + 1, today);
            } else {
                if (last == null || last.endedOn() != null) {
                    throw new IllegalArgumentException("진행 중인 독서 구간을 찾을 수 없어요.");
                }
                dao.closeSegment(connection, roundId, number, today);
            }

            LocalDate firstStart = started == null ? today : started;
            LocalDate finished = action == RoundAction.COMPLETE ? today : null;
            if (!dao.updateRound(connection, memberId, shelfId, roundId, action.toState, firstStart, finished)) {
                throw new SQLException("The locked reading round could not be updated.");
            }
            dao.markShelfEdited(connection, memberId, shelfId);
            return RoundUpdateResult.UPDATED;
        });
    }

    private <T> T inTransaction(Transaction<T> action) throws SQLException {
        try (var connection = DbConnection.open()) {
            connection.setAutoCommit(false);
            try {
                T result = action.run(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException error) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackError) {
                    error.addSuppressed(rollbackError);
                }
                throw error;
            }
        }
    }

    @FunctionalInterface
    private interface Transaction<T> {
        T run(Connection connection) throws SQLException;
    }

    private AddResult addBook(Connection connection, MemberSession member, long bookId)
            throws SQLException {
        if (!dao.lockActiveMember(connection, member)) {
            return AddResult.MEMBER_UNAVAILABLE;
        }
        if (!dao.bookExists(connection, bookId)) {
            return AddResult.BOOK_NOT_FOUND;
        }
        return addToShelf(connection, member, bookId);
    }

    private AddResult addToShelf(Connection connection, MemberSession member, long bookId)
            throws SQLException {
        if (dao.isOnShelf(connection, member.memberId(), bookId)) {
            return AddResult.ALREADY_ON_SHELF;
        }
        long shelfId;
        try {
            shelfId = dao.insertShelfBook(connection, member.memberId(), bookId);
        } catch (SQLException error) {
            if (error.getErrorCode() == 1 && dao.isOnShelf(connection, member.memberId(), bookId)) {
                return AddResult.ALREADY_ON_SHELF;
            }
            throw error;
        }
        dao.insertFirstRound(connection, shelfId);
        return AddResult.ADDED;
    }
}
