package booklog.shelf.vo;

import booklog.book.vo.Book;

public record ShelfEntry(long shelfId, Book book, int roundNo, String readStatus, Integer score) {
    public String statusLabel() {
        return statusLabel(readStatus);
    }

    public static String statusLabel(String readStatus) {
        if (readStatus == null) {
            return "회독 미등록";
        }
        return switch (readStatus) {
            case "TO_READ" -> "읽기 전";
            case "READING" -> "읽는 중";
            case "PAUSED" -> "중지";
            case "COMPLETED" -> "완독";
            default -> "상태 확인 필요";
        };
    }
}
