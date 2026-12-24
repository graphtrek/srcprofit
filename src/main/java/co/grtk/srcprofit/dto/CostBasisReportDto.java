package co.grtk.srcprofit.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record CostBasisReportDto(
        List<CostBasisViewDto> rows,
        List<UnallocatedCash> unallocated,
        BigDecimal unallocatedUsd,
        BigDecimal unallocatedHuf,
        BigDecimal usdHufRate,
        LocalDate usdHufDate
) {
    /** Cash movement that cannot be assigned to a symbol (interest, fees, tax on interest). */
    public record UnallocatedCash(String currency, String type, BigDecimal amount) {}
}
