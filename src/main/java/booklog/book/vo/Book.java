package booklog.book.vo;

public record Book(
        long bookId,
        String title,
        String author,
        String publisher,
        String coverUrl,
        String yes24ItemId,
        boolean hasLocalCover) {

    public Book(long bookId, String title, String author, String publisher, String coverUrl) {
        this(bookId, title, author, publisher, coverUrl, null);
    }

    public Book(long bookId, String title, String author, String publisher, String coverUrl, String yes24ItemId) {
        this(bookId, title, author, publisher, coverUrl, yes24ItemId, false);
    }
}
