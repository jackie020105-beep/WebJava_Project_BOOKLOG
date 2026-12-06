package booklog.book.vo;

public record Book(
        long bookId,
        String title,
        String author,
        String publisher,
        String coverUrl) {
}
