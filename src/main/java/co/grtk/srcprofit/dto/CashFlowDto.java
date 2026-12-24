package co.grtk.srcprofit.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

/**
 * Cash movements of a period in USD.
 *
 * @param netDeposits    deposits less withdrawals, cumulative per report date
 * @param dividendIncome dividends less their tax, cumulative per report date
 * @param interestIncome interest less its tax, cumulative per report date
 * @param deposits       total paid in
 * @param withdrawals    total taken out, negative
 * @param dividends      total dividends less their tax
 * @param interest       total interest less its tax
 */
public record CashFlowDto(
        Map<LocalDate, BigDecimal> netDeposits,
        Map<LocalDate, BigDecimal> dividendIncome,
        Map<LocalDate, BigDecimal> interestIncome,
        BigDecimal deposits,
        BigDecimal withdrawals,
        BigDecimal dividends,
        BigDecimal interest) {
}
