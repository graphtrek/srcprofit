package co.grtk.srcprofit.dto;

import java.time.LocalDate;

/** Time range of the records that the cost basis report is calculated from. */
public enum CostBasisPeriod {
    YEAR("1 year"),
    YTD("This year"),
    ALL("All");

    private final String label;

    CostBasisPeriod(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** First day of the period, null if it has no start. */
    public LocalDate start(LocalDate today) {
        return switch (this) {
            case YEAR -> today.minusDays(365);
            case YTD -> today.withDayOfYear(1);
            case ALL -> null;
        };
    }
}
