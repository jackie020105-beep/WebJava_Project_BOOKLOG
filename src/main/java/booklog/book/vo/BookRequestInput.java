package booklog.book.vo;

public record BookRequestInput(String title, String author, String publisher, String isbn13, String reason) {
    public static final int TITLE_LIMIT = 200;
    public static final int NAME_LIMIT = 100;

    public BookRequestInput {
        title = normalized(title);
        author = normalized(author);
        publisher = normalized(publisher);
        isbn13 = normalized(isbn13);
        reason = normalized(reason);
    }

    public String validationMessage() {
        String error = bibliographyValidationMessage();
        if (error != null) {
            return error;
        }
        return reason.isEmpty() ? "등록 요청 사유를 입력해 주세요." : null;
    }

    public String bibliographyValidationMessage() {
        if (title.isEmpty() || title.codePointCount(0, title.length()) > TITLE_LIMIT) {
            return "제목을 1~200자로 입력해 주세요.";
        }
        if (author.isEmpty() || author.codePointCount(0, author.length()) > NAME_LIMIT) {
            return "저자를 1~100자로 입력해 주세요.";
        }
        if (publisher.codePointCount(0, publisher.length()) > NAME_LIMIT) {
            return "출판사는 100자 이내로 입력해 주세요.";
        }
        if (!isbn13.isEmpty() && !isbn13.matches("[0-9]{13}")) {
            return "ISBN은 숫자 13자리로 입력해 주세요.";
        }
        return null;
    }

    private static String normalized(String value) {
        return value == null ? "" : value.strip();
    }
}
