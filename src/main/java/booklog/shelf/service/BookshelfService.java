package booklog.shelf.service;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;

import booklog.book.vo.Book;
import booklog.member.vo.MemberSession;
import booklog.shelf.dao.BookshelfDAO;
import booklog.shelf.vo.ShelfDetail;
import booklog.shelf.vo.ShelfEntry;
import booklog.util.DbConnection;

public class BookshelfService {
    private static final ZoneId BOOKLOG_ZONE = ZoneId.of("Asia/Seoul");
    private static final Set<String> ROUND_STATES = Set.of("TO_READ", "READING", "COMPLETED");

    public enum RoundUpdateResult {
        UPDATED, NOT_FOUND, MEMBER_UNAVAILABLE
    }

    public enum AddResult {
        ADDED, ALREADY_ON_SHELF, BOOK_NOT_FOUND, MEMBER_UNAVAILABLE
    }

    public enum DeleteResult {
        DELETED, NOT_FOUND, MEMBER_UNAVAILABLE
    }

    public record Search(boolean byAuthor, String keyword, String status) {
        public static Search from(String field, String keyword, String status) {
            return new Search("AUTHOR".equals(field), keyword == null ? "" : keyword.strip(),
                    status != null && ROUND_STATES.contains(status) ? status : "");
        }
    }

    public record ShelfPage(List<ShelfEntry> entries, List<Book> availableBooks, boolean empty) {
    }

    private final BookshelfDAO dao;

    public BookshelfService(BookshelfDAO dao) {
        this.dao = dao;
    }

    public ShelfPage load(long memberId, Search search) throws SQLException {
        String keyword = search.keyword().isEmpty() ? null : search.keyword();
        String status = search.status().isEmpty() ? null : search.status();
        try (var connection = DbConnection.open()) {
            List<ShelfEntry> matches = dao.findShelf(connection, memberId, search.byAuthor(), keyword, status);
            boolean empty = matches.isEmpty()
                    && ((keyword == null && status == null) || !dao.hasShelfBooks(connection, memberId));
            return new ShelfPage(List.copyOf(matches), dao.findAvailableBooks(connection, memberId), empty);
        }
    }

    public Optional<ShelfDetail> loadDetail(long memberId, long shelfId) throws SQLException {
        try (var connection = DbConnection.open()) {
            return dao.findDetail(connection, memberId, shelfId);
        }
    }

    public AddResult addBook(MemberSession member, long bookId) throws SQLException {
        return inTransaction(connection -> addBook(connection, member, bookId));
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

    public LocalDate today() {
        return LocalDate.now(BOOKLOG_ZONE);
    }

    public RoundUpdateResult updateRound(MemberSession member, long shelfId, long roundId,
                                          String readStatus, String startedValue, String finishedValue)
            throws SQLException {
        if (readStatus == null || !ROUND_STATES.contains(readStatus)) {
            throw new IllegalArgumentException("독서 상태를 선택해 주세요.");
        }
        LocalDate today = today();
        LocalDate startedOn = readDate(startedValue, "읽기 시작일", today);
        LocalDate finishedOn = "COMPLETED".equals(readStatus)
                ? readDate(finishedValue, "완독일", today) : null;
        if (startedOn != null && finishedOn != null && finishedOn.isBefore(startedOn)) {
            throw new IllegalArgumentException("완독일은 읽기 시작일과 같거나 이후여야 합니다.");
        }

        return inTransaction(connection -> {
            if (!dao.lockActiveMember(connection, member)) {
                return RoundUpdateResult.MEMBER_UNAVAILABLE;
            }
            boolean updated;
            try {
                updated = dao.updateRound(connection, member.memberId(), shelfId, roundId,
                        readStatus, startedOn, finishedOn);
            } catch (SQLException error) {
                if (error.getErrorCode() == 1) {
                    throw new IllegalArgumentException(
                            "다른 미완독 회독이 있어 이 회독의 상태를 변경할 수 없습니다.", error);
                }
                throw error;
            }
            if (!updated) {
                return RoundUpdateResult.NOT_FOUND;
            }
            dao.markShelfEdited(connection, member.memberId(), shelfId);
            return RoundUpdateResult.UPDATED;
        });
    }

    private static LocalDate readDate(String value, String label, LocalDate today) {
        if (value == null || value.isEmpty()) {
            return null;
        }
        if (!value.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) {
            throw new IllegalArgumentException(label + "을 달력에서 선택해 주세요.");
        }
        LocalDate date;
        try {
            date = LocalDate.parse(value);
        } catch (DateTimeParseException error) {
            throw new IllegalArgumentException(label + "을 달력에서 다시 선택해 주세요.", error);
        }
        if (date.getYear() < 1 || date.isAfter(today)) {
            throw new IllegalArgumentException(label + "은 오늘까지의 날짜만 선택할 수 있습니다.");
        }
        return date;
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
