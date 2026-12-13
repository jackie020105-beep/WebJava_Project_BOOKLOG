package booklog.shelf.vo;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import booklog.book.vo.Book;

public record ShelfDetail(long shelfId, Book book, String summary, List<Round> rounds) {
    public Optional<Round> findRound(long roundId) {
        return rounds.stream().filter(round -> round.roundId() == roundId).findFirst();
    }

    public boolean canStartNextRound(long selectedRoundId) {
        return !rounds.isEmpty() && rounds.getFirst().roundId() == selectedRoundId
                && rounds.stream().allMatch(round -> "COMPLETED".equals(round.readStatus()));
    }

    public record Segment(int number, LocalDate startedOn, LocalDate endedOn) {
    }

    public record Round(long roundId, int roundNo, String readStatus,
                        LocalDate startedOn, LocalDate finishedOn) {
        public String statusLabel() {
            return ShelfEntry.statusLabel(readStatus);
        }
    }
}
