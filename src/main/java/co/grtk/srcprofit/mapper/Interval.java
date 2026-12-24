package co.grtk.srcprofit.mapper;

public enum Interval {
    WEEK, MONTH, YEAR, LAST_3_MONTHS, LAST_6_MONTHS, LAST_YEAR, ALL;

    public static Interval fromString(String intervalStr) {
        if (intervalStr == null) {
           return ALL;
        }
        return switch (intervalStr.trim().toLowerCase()) {
            case "week" -> WEEK;
            case "month" -> MONTH;
            case "year" -> YEAR;
            case "3m" -> LAST_3_MONTHS;
            case "6m" -> LAST_6_MONTHS;
            case "1y" -> LAST_YEAR;
            default -> ALL;
        };
    }
}