package co.grtk.srcprofit.dto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Cost basis of one underlying symbol.
 *
 * marketValue = marketPrice * (held shares + shares behind short puts), null without such shares.
 *
 * purchaseValue: price paid for the held shares plus the strike value still payable for short puts.
 * total = purchaseValue - premium - adjustment.
 *
 * optionPnl: option part of profitOrLoss (premium plus the value of the open options), null if
 * profitOrLoss is unknown.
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
        BigDecimal optionPnl,
        List<Line> lines
) {
    /** Share price part of profitOrLoss: what is left after options and dividends, null without P&L. */
    public BigDecimal stockPnl() {
        return profitOrLoss == null ? null : profitOrLoss.subtract(optionPnl).subtract(adjustment);
    }

    /** Collected premium plus dividends, net of tax. */
    public BigDecimal income() {
        return premium.add(adjustment);
    }

    /** Income as a percentage of the ROI capital, null without capital. */
    public BigDecimal incomeYieldPercent() {
        return percent(income(), roiCapital);
    }

    /** Income yield projected linearly to 365 days, null without capital or trade date. */
    public BigDecimal annualizedIncomeYieldPercent() {
        if (days == null || roiCapital.signum() <= 0) {
            return null;
        }
        return percent(income().multiply(BigDecimal.valueOf(365)), roiCapital.multiply(BigDecimal.valueOf(days)));
    }

    /** Market value / cost basis * 100 - 100, null without market value or with a cost basis of zero or less. */
    public BigDecimal marketYieldPercent() {
        BigDecimal ratio = marketValue == null ? null : percent(marketValue, total);
        return ratio == null ? null : ratio.subtract(BigDecimal.valueOf(100));
    }

    private static BigDecimal percent(BigDecimal part, BigDecimal whole) {
        if (whole == null || whole.signum() <= 0) {
            return null;
        }
        return part.multiply(BigDecimal.valueOf(100)).divide(whole, 1, RoundingMode.HALF_UP);
    }

    /**
     * Detail line of a symbol; a null amount means the column does not apply.
     *
     * marketValue: current value of an open holding, negative for sold options.
     */
    public record Line(
            String label,
            BigDecimal quantity,
            BigDecimal purchaseValue,
            BigDecimal premium,
            BigDecimal adjustment,
            BigDecimal marketValue
    ) {}
}
