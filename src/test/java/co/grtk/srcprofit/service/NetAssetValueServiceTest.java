package co.grtk.srcprofit.service;

import co.grtk.srcprofit.config.ObjectMapperConfig;
import co.grtk.srcprofit.dto.CashFlowDto;
import co.grtk.srcprofit.dto.ChartDataDto;
import co.grtk.srcprofit.dto.CostBasisPeriod;
import co.grtk.srcprofit.dto.NetAssetValueDto;
import co.grtk.srcprofit.dto.PeriodResultDto;
import co.grtk.srcprofit.entity.FlexCashTransactionEntity;
import co.grtk.srcprofit.entity.NetAssetValueEntity;
import co.grtk.srcprofit.mapper.Interval;
import co.grtk.srcprofit.repository.FlexCashTransactionRepository;
import co.grtk.srcprofit.repository.NetAssetValueRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NetAssetValueServiceTest {
    private static final LocalDate START = LocalDate.of(2025, 1, 2);

    private final NetAssetValueRepository navRepository = mock(NetAssetValueRepository.class);
    private final FlexCashTransactionRepository cashRepository = mock(FlexCashTransactionRepository.class);
    private final NetAssetValueService service = new NetAssetValueService(navRepository,
            new ObjectMapperConfig().getObjectMapper(), cashRepository);

    @Test
    void periodResultIsNavChangeWithoutDeposits() {
        LocalDate newYear = LocalDate.of(2026, 1, 1);
        LocalDate latest = LocalDate.of(2026, 12, 25);
        when(navRepository.findTopByOrderByReportDateDesc()).thenReturn(nav(latest, 163318));
        when(navRepository.findTopByReportDateBeforeOrderByReportDateDesc(newYear))
                .thenReturn(nav(newYear.minusDays(1), 157863));
        when(cashRepository.findAll()).thenReturn(List.of(
                deposit(LocalDate.of(2026, 6, 8), 7_100_000, "HUF", 0.00324, "CASH RECEIPTS"),
                deposit(newYear.minusDays(1), 500, "USD", 1.0, "CASH RECEIPTS")));

        PeriodResultDto result = service.periodResult(CostBasisPeriod.YTD);

        assertThat(result.deposits()).isEqualByComparingTo("23004");
        assertThat(result.result()).isEqualByComparingTo("-17549");
        assertThat(result.startDate()).isEqualTo(newYear.minusDays(1));
    }

    @Test
    void periodResultStartsBeforeThePeriodOrAtTheFirstReport() {
        LocalDate latest = LocalDate.of(2026, 12, 25);
        when(navRepository.findTopByOrderByReportDateDesc()).thenReturn(nav(latest, 2000));
        when(navRepository.findTopByReportDateBeforeOrderByReportDateDesc(latest.minusDays(365)))
                .thenReturn(nav(latest.minusDays(366), 1500));
        when(navRepository.findTopByOrderByReportDateAsc()).thenReturn(nav(START, 1000));

        assertThat(service.periodResult(CostBasisPeriod.YEAR).result()).isEqualByComparingTo("500");
        assertThat(service.periodResult(CostBasisPeriod.ALL).result()).isEqualByComparingTo("1000");
    }

    @Test
    void depositsAreNotProfitAndReturnsAreChained() {
        when(navRepository.findAll()).thenReturn(List.of(
                nav(START, 1000), nav(START.plusDays(1), 1100), nav(START.plusDays(365), 1700)));
        when(cashRepository.findByType("Deposits/Withdrawals")).thenReturn(List.of(
                deposit(START, 999, "USD", 1.0, "CASH RECEIPTS"),
                deposit(START.plusDays(200), 1000, "HUF", 0.5, "CASH RECEIPTS"),
                deposit(START.plusDays(200), -10, "USD", 1.0, "ADJUSTMENT: COMMISSION")));

        List<NetAssetValueDto> result = service.loadPerformance(Map.of());

        assertThat(result.get(0).getRoi()).isEqualByComparingTo("0");
        assertThat(result.get(1).getRoi()).isEqualByComparingTo("10");
        // 1.1 * (1700 - 500) / 1100 = 1.2
        assertThat(result.get(2).getRoi()).isEqualByComparingTo("20");
        assertThat(result.get(1).getAnnualizedRoi()).isNull();
        assertThat(result.get(2).getAnnualizedRoi()).isEqualByComparingTo("20");
    }

    @Test
    void premiumIsCarriedForwardAndDividedByAverageNav() {
        when(navRepository.findAll()).thenReturn(List.of(nav(START, 1000), nav(START.plusDays(1), 3000)));

        List<NetAssetValueDto> result = service.loadPerformance(Map.of(START.minusDays(1), BigDecimal.valueOf(100)));

        assertThat(result.get(1).getDailyPremium()).isEqualTo(100.0);
        assertThat(result.get(1).getAverageNav()).isEqualByComparingTo("2000");
        assertThat(result.get(1).getPremiumYield()).isEqualByComparingTo("5");
    }

    @Test
    void returnIsEmptyWhenADepositCannotBeConverted() {
        when(navRepository.findAll()).thenReturn(List.of(nav(START, 1000), nav(START.plusDays(1), 1100)));
        when(cashRepository.findByType("Deposits/Withdrawals")).thenReturn(List.of(
                deposit(START.plusDays(1), 100, "EUR", null, "CASH RECEIPTS")));

        assertThat(service.loadPerformance(Map.of()).get(1).getRoi()).isNull();
    }

    @Test
    void dashboardCashFlowsAreRunningTotalsInUsd() {
        when(navRepository.findAll()).thenReturn(List.of(nav(START, 1000), nav(START.plusDays(5), 2000)));
        when(cashRepository.findAll()).thenReturn(List.of(
                cash("Deposits/Withdrawals", START.plusDays(1), 1000, "HUF", 0.5, "CASH RECEIPTS"),
                cash("Deposits/Withdrawals", START.plusDays(2), -200, "USD", 1.0, "DISBURSEMENT"),
                cash("Dividends", START, 10, "USD", 1.0, "KSS CASH DIVIDEND"),
                cash("Withholding Tax", START, -3, "USD", 1.0, "KSS CASH DIVIDEND - US TAX"),
                cash("Broker Interest Received", START.plusDays(3), 8, "USD", 1.0, "USD CREDIT INT FOR JAN-2025"),
                cash("Withholding Tax", START.plusDays(3), -1, "USD", 1.0, "WITHHOLDING ON CREDIT INT FOR JAN-2025")));
        ChartDataDto chart = new ChartDataDto(Interval.ALL);

        service.getDailyNav(chart);

        CashFlowDto flows = chart.getCashFlows();
        assertThat(flows.deposits()).isEqualByComparingTo("500");
        assertThat(flows.withdrawals()).isEqualByComparingTo("-200");
        assertThat(flows.dividends()).isEqualByComparingTo("7");
        assertThat(flows.interest()).isEqualByComparingTo("7");
        assertThat(flows.netDeposits().get(START)).isEqualByComparingTo("0");
        assertThat(flows.netDeposits().get(START.plusDays(5))).isEqualByComparingTo("300");
    }

    private static NetAssetValueEntity nav(LocalDate date, double total) {
        NetAssetValueEntity nav = new NetAssetValueEntity();
        nav.setReportDate(date);
        nav.setTotal(total);
        nav.setCash(0.0);
        nav.setStock(0.0);
        nav.setOptions(0.0);
        return nav;
    }

    private static FlexCashTransactionEntity deposit(LocalDate date, double amount, String currency,
                                                     Double fxRate, String description) {
        return cash("Deposits/Withdrawals", date, amount, currency, fxRate, description);
    }

    private static FlexCashTransactionEntity cash(String type, LocalDate date, double amount, String currency,
                                                  Double fxRate, String description) {
        FlexCashTransactionEntity c = new FlexCashTransactionEntity();
        c.setType(type);
        c.setReportDate(date);
        c.setAmount(amount);
        c.setCurrency(currency);
        c.setFxRateToBase(fxRate);
        c.setDescription(description);
        return c;
    }
}
