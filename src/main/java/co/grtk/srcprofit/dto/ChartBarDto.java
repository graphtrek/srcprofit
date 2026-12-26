package co.grtk.srcprofit.dto;

import java.math.BigDecimal;

/**
 * Daily bar of the cost basis chart with the simple moving averages of the closes.
 * An average is null until there are enough bars before it.
 */
public record ChartBarDto(
        String t,
        BigDecimal o,
        BigDecimal h,
        BigDecimal l,
        BigDecimal c,
        BigDecimal sma50,
        BigDecimal sma100,
        BigDecimal sma200
) {}
