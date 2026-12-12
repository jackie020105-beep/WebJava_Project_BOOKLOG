package booklog.reading;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;

public final class MonthlyReadingSchedule {
    public static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private MonthlyReadingSchedule() {}

    public static YearMonth previousMonth(LocalDate today) {
        return YearMonth.from(today).minusMonths(1);
    }

    public static boolean canSelect(YearMonth target, LocalDate today) {
        return target.equals(previousMonth(today)) && today.getDayOfMonth() < 5;
    }

    public static boolean canPublish(YearMonth target, LocalDate today) {
        return target.equals(previousMonth(today)) && today.getDayOfMonth() == 5;
    }

    public static YearMonth target(String input, LocalDate today) {
        YearMonth previous = previousMonth(today);
        if (input == null || input.isBlank()) {
            return previous;
        }
        try {
            if (input.matches("[0-9]{4}-[0-9]{2}")) {
                YearMonth month = YearMonth.parse(input);
                if (month.getYear() > 0 && !month.isAfter(previous)) {
                    return month;
                }
            }
        } catch (DateTimeParseException ignored) {
            // All invalid months receive the same validation response.
        }
        throw new IllegalArgumentException("대상 월을 확인해 주세요.");
    }

    public static int page(String input) {
        if (input == null || input.isBlank()) {
            return 1;
        }
        int page = Integer.parseInt(input);
        if (page < 1) {
            throw new IllegalArgumentException("페이지 번호를 확인해 주세요.");
        }
        return page;
    }
}
