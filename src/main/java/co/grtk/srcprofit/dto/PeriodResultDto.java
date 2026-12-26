package co.grtk.srcprofit.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Account result of a period: change of the net asset value without the money paid in or taken out. */
public record PeriodResultDto(
        LocalDate startDate,
        BigDecimal startValue,
        LocalDate endDate,
        BigDecimal endValue,
        BigDecimal deposits,
        BigDecimal result
) {}
