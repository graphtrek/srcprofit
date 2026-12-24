package co.grtk.srcprofit.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Cost basis of one underlying symbol.
 *
 * marketValue = marketPrice * (held shares + shares behind short puts), null without such shares.
 *
 * purchaseValue: price paid for the held shares plus the strike value still payable for short puts.
 * total = purchaseValue - premium - adjustment.
 *
 * roiCapital: base of the ROI. Equals purchaseValue for open rows; for closed rows it also covers
 * the cash that secured sold puts.
 */
public record CostBasisViewDto(
        String symbol,
        BigDecimal stockQuantity,
        String openOptions,
        BigDecimal purchaseValue,
        BigDecimal premium,
        BigDecimal adjustment,
        BigDecimal total,
        BigDecimal totalPerShare,
        BigDecimal marketPrice,
        BigDecimal profitOrLoss,
        BigDecimal marketValue,
        BigDecimal totalRoiPercent,
        Integer annualizedRoiPercent,
        Integer days,
        boolean ibkrFallback,
        BigDecimal roiCapital,
        List<Line> lines
) {
    /** Detail line of a symbol; a null amount means the column does not apply. */
    public record Line(
            String label,
            BigDecimal quantity,
            BigDecimal purchaseValue,
            BigDecimal premium,
            BigDecimal adjustment
    ) {}
}
