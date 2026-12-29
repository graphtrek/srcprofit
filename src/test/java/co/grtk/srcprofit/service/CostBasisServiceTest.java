package co.grtk.srcprofit.service;

import co.grtk.srcprofit.dto.CostBasisPeriod;
import co.grtk.srcprofit.dto.CostBasisReportDto;
import co.grtk.srcprofit.dto.CostBasisViewDto;
import co.grtk.srcprofit.entity.FlexCashTransactionEntity;
import co.grtk.srcprofit.entity.InstrumentEntity;
import co.grtk.srcprofit.entity.OpenPositionEntity;
import co.grtk.srcprofit.entity.OptionEntity;
import co.grtk.srcprofit.entity.OptionStatus;
import co.grtk.srcprofit.entity.OptionType;
import co.grtk.srcprofit.entity.StockTradeEntity;
import co.grtk.srcprofit.repository.FlexCashTransactionRepository;
import co.grtk.srcprofit.repository.OpenPositionRepository;
import co.grtk.srcprofit.repository.OptionRepository;
import co.grtk.srcprofit.repository.StockTradeRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CostBasisServiceTest {

    @Mock
    private OpenPositionRepository openPositionRepository;
    @Mock
    private OptionRepository optionRepository;
    @Mock
    private StockTradeRepository stockTradeRepository;
    @Mock
    private FlexCashTransactionRepository flexCashTransactionRepository;
    @InjectMocks
    private CostBasisService costBasisService;

    @Test
    void assignedPutUsesStrikeSoPremiumIsNotDeductedTwice() {
        positions(stock("AG", "100", 2036.06));
        options(option("AG", 1L, 764.0), option("AG", 1L, 0.0));
        trades(trade("AG", "100", "-2800", 1));

        CostBasisViewDto row = singleRow();

        assertThat(row.ibkrFallback()).isFalse();
        assertThat(row.purchaseValue()).isEqualByComparingTo("2800");
        assertThat(row.premium()).isEqualByComparingTo("764");
        assertThat(row.total()).isEqualByComparingTo("2036");
        assertThat(row.totalPerShare()).isEqualByComparingTo("20.36");
    }

    @Test
    void openShortPutCostsStrikeMinusPremium() {
        positions(put("TMF", 5L, "-2", 38));
        options(option("TMF", 5L, 150.0));

        CostBasisViewDto row = singleRow();

        assertThat(row.purchaseValue()).isEqualByComparingTo("7600");
        assertThat(row.total()).isEqualByComparingTo("7450");
        assertThat(row.totalPerShare()).isEqualByComparingTo("37.25");
    }

    @Test
    void coveredCallRollNetsBuybackAndAddsNoPurchaseValue() {
        OpenPositionEntity call = put("AG", 3L, "-1", 30);
        call.setPutCall("C");
        positions(stock("AG", "100", 2800), call);
        options(option("AG", 2L, 100.0), option("AG", 2L, -40.0), option("AG", 3L, 90.0));
        trades(trade("AG", "100", "-2800", 1));

        CostBasisViewDto row = singleRow();

        assertThat(row.purchaseValue()).isEqualByComparingTo("2800");
        assertThat(row.premium()).isEqualByComparingTo("150");
        assertThat(row.total()).isEqualByComparingTo("2650");
        assertThat(row.lines()).extracting(CostBasisViewDto.Line::label).contains("Closed options");
    }

    @Test
    void openLinesShowTheirCurrentMarketValue() {
        OpenPositionEntity call = put("AG", 3L, "-1", 30);
        call.setPutCall("C");
        call.setMarkPrice(1.5);
        OpenPositionEntity stock = stock("AG", "100", 2800);
        stock.setMarkPrice(32.0);
        positions(stock, call);
        options(option("AG", 2L, 100.0), option("AG", 2L, -40.0), option("AG", 3L, 90.0));
        trades(trade("AG", "100", "-2800", 1));

        CostBasisViewDto row = singleRow();

        assertThat(row.lines()).extracting(CostBasisViewDto.Line::marketValue)
                .containsExactly(new BigDecimal("3200.00"), new BigDecimal("-150.00"), null);
    }

    @Test
    void closeWithoutItsOpeningTradeIsLeftOut() {
        positions(stock("PLTR", "100", 1800));
        OptionEntity buyback = option("PLTR", 1L, -4095.71);
        buyback.setStatus(OptionStatus.CLOSED);
        buyback.setRealizedProfitOrLoss(321.46);
        options(buyback, option("PLTR", 2L, 90.0));
        when(optionRepository.findConidsClosedWithoutOpen()).thenReturn(Set.of(1L));
        trades(trade("PLTR", "100", "-1800", 1));

        assertThat(singleRow().premium()).isEqualByComparingTo("90");
    }

    @Test
    void longOptionPremiumIsACost() {
        OpenPositionEntity longCall = put("F", 7L, "1", 12);
        longCall.setPutCall("C");
        positions(longCall);
        options(option("F", 7L, -80.0));

        CostBasisViewDto row = singleRow();

        assertThat(row.purchaseValue()).isEqualByComparingTo("0");
        assertThat(row.total()).isEqualByComparingTo("80");
        assertThat(row.totalPerShare()).isNull();
    }

    @Test
    void manualPlansAreIgnored() {
        positions(put("TMF", 5L, "-1", 38));
        OptionEntity pending = option("TMF", 5L, 500.0);
        pending.setStatus(OptionStatus.PENDING);
        OptionEntity manual = option("TMF", 5L, 500.0);
        manual.setAccount(null);
        options(pending, manual);

        assertThat(singleRow().premium()).isEqualByComparingTo("0");
    }

    @Test
    void dividendAndWithholdingTaxAdjustTotalAndInterestIsListedSeparately() {
        positions(stock("F", "100", 1069));
        when(flexCashTransactionRepository.findAll()).thenReturn(List.of(
                cash("F", "Dividends", "USD", 15.0),
                cash("F", "Withholding Tax", "USD", -2.25),
                cash(null, "Broker Interest Received", "USD", 3.0),
                cash(null, "Deposits/Withdrawals", "HUF", 1000.0)));

        CostBasisReportDto report = costBasisService.getReport(CostBasisPeriod.ALL);
        CostBasisViewDto row = report.rows().get(0);

        assertThat(row.adjustment()).isEqualByComparingTo("12.75");
        assertThat(row.total()).isEqualByComparingTo("1056.25");
        assertThat(report.unallocated()).extracting(CostBasisReportDto.UnallocatedCash::type)
                .containsExactly("Broker Interest Received");
    }

    @Test
    void unallocatedItemsAreTotalledInUsdAndHuf() {
        positions();
        FlexCashTransactionEntity huf = cash(null, "Broker Interest Received", "HUF", 3000.0);
        huf.setFxRateToBase(0.0025);
        huf.setReportDate(LocalDate.of(2026, 1, 1));
        when(flexCashTransactionRepository.findAll())
                .thenReturn(List.of(huf, cash(null, "Other Fees", "USD", -2.5)));

        CostBasisReportDto report = costBasisService.getReport(CostBasisPeriod.ALL);

        assertThat(report.unallocatedUsd()).isEqualByComparingTo("5");
        assertThat(report.usdHufRate()).isEqualByComparingTo("400");
        assertThat(report.unallocatedHuf()).isEqualByComparingTo("2000");
    }

    @Test
    void symbolClosedWithinAYearIsListedWithRealizedProfit() {
        positions();
        OptionEntity recent = option("KSS", 1L, 120.0);
        recent.setTradeDate(LocalDate.now().minusDays(30));
        OptionEntity old = option("OLD", 2L, 50.0);
        old.setTradeDate(LocalDate.now().minusYears(2));
        options(recent, old);
        StockTradeEntity buy = trade("KSS", "100", "-1000", 1);
        buy.setTradeDate(LocalDate.now().minusDays(20));
        StockTradeEntity sell = trade("KSS", "-100", "1100", 2);
        sell.setTradeDate(LocalDate.now().minusDays(10));
        trades(buy, sell);

        List<CostBasisViewDto> rows = costBasisService.getReport(CostBasisPeriod.YEAR).rows();
        assertThat(rows).hasSize(1);
        CostBasisViewDto row = rows.get(0);

        assertThat(row.symbol()).isEqualTo("KSS");
        assertThat(row.openOptions()).isEqualTo("closed");
        assertThat(row.profitOrLoss()).isEqualByComparingTo("220");
        assertThat(row.stockPnl()).isEqualByComparingTo("100");
        assertThat(row.optionPnl()).isEqualByComparingTo("120");
        assertThat(row.totalRoiPercent()).isEqualByComparingTo("22.0");
    }

    @Test
    void closedPutOnlySymbolEarnsOnTheSecuredStrikeValue() {
        positions();
        // Two puts one after the other (roll), so only one strike value is secured at a time
        options(putTrade(1L, OptionStatus.OPEN, -1, 100.0, 100), putTrade(1L, OptionStatus.CLOSED, 1, -40.0, 50),
                putTrade(2L, OptionStatus.OPEN, -1, 90.0, 50), putTrade(2L, OptionStatus.CLOSED, 1, 0.0, 0));

        CostBasisViewDto row = singleRow();

        assertThat(row.purchaseValue()).isEqualByComparingTo("0");
        assertThat(row.roiCapital()).isEqualByComparingTo("2000");
        assertThat(row.totalRoiPercent()).isEqualByComparingTo("7.5");
        assertThat(row.annualizedRoiPercent()).isEqualTo(27);
    }

    private OptionEntity putTrade(Long conid, OptionStatus status, int quantity, double price, int daysAgo) {
        OptionEntity put = option("KSS", conid, price);
        put.setType(OptionType.PUT);
        put.setStatus(status);
        put.setQuantity(quantity);
        put.setPositionValue(2000.0);
        put.setTradeDate(LocalDate.now().minusDays(daysAgo));
        return put;
    }

    @Test
    void soldSharesBoughtBeforeHistoryTakeCostFromIbkrResult() {
        positions();
        StockTradeEntity sell = trade("KSS", "-100", "2300", 1);
        sell.setTradeDate(LocalDate.now().minusDays(5));
        sell.setRealizedPnl(new BigDecimal("612.20"));
        trades(sell);

        CostBasisViewDto row = singleRow();

        assertThat(row.purchaseValue()).isEqualByComparingTo("1687.80");
        assertThat(row.profitOrLoss()).isEqualByComparingTo("612.20");
    }

    @Test
    void missingTradeHistoryFallsBackToIbkrCostAndNetsRolls() {
        positions(stock("HAL", "100", 3107));
        options(option("HAL", 8L, 1500.0), option("HAL", 8L, -1300.0), option("HAL", 9L, 50.0));

        CostBasisViewDto row = singleRow();

        assertThat(row.ibkrFallback()).isTrue();
        assertThat(row.total()).isEqualByComparingTo("2857");
    }

    @Test
    void fallbackDoesNotDeductAssignedPutPremiumAgain() {
        // 200 shares held, only the assignment of 100 is known
        positions(stock("CHWY", "200", 6058));
        OptionEntity assigned = option("CHWY", 4L, 0.0);
        assigned.setStatus(OptionStatus.CLOSED);
        assigned.setType(OptionType.PUT);
        assigned.setTradeDate(LocalDate.of(2026, 1, 1));
        assigned.setPositionValue(3250.0);
        options(option("CHWY", 4L, 150.0), assigned, option("CHWY", 5L, 60.0));
        StockTradeEntity buy = trade("CHWY", "100", "-3250", 1);
        buy.setTradePrice(new BigDecimal("32.5"));
        trades(buy);

        CostBasisViewDto row = singleRow();

        assertThat(row.premium()).isEqualByComparingTo("210");
        // IBKR value 6058 plus the 150 premium IBKR had taken off the assigned shares
        assertThat(row.purchaseValue()).isEqualByComparingTo("6208");
        assertThat(row.total()).isEqualByComparingTo("5998");
    }

    @Test
    void partialSaleConsumesOldestLotFirst() {
        positions(stock("IBIT", "150", 1));
        trades(trade("IBIT", "100", "-5400", 1),
                trade("IBIT", "100", "-4800", 2),
                trade("IBIT", "-50", "3000", 3));

        CostBasisViewDto row = singleRow();

        assertThat(row.ibkrFallback()).isFalse();
        assertThat(row.purchaseValue()).isEqualByComparingTo("7500");
    }

    @Test
    void marketValueUsesInstrumentPriceForHeldAndShortPutShares() {
        InstrumentEntity instrument = new InstrumentEntity();
        instrument.setPrice(30.0);
        OpenPositionEntity stock = stock("AG", "100", 2800);
        stock.setInstrument(instrument);
        positions(stock, put("AG", 5L, "-1", 28));

        CostBasisViewDto row = singleRow();

        assertThat(row.marketPrice()).isEqualByComparingTo("30");
        assertThat(row.marketValue()).isEqualByComparingTo("6000");
        assertThat(row.stockQuantity()).isEqualByComparingTo("100");
        assertThat(row.openOptions()).isEqualTo("-1 PUT");
    }

    @Test
    void profitOfShortPutIsPremiumLessBuybackNotTheShareValue() {
        InstrumentEntity instrument = new InstrumentEntity();
        instrument.setPrice(50.0);
        OpenPositionEntity put = put("TMF", 5L, "-1", 28);
        put.setUnderlyingInstrument(instrument);
        put.setMarkPrice(0.4);
        positions(put);
        options(option("TMF", 5L, 150.0));

        assertThat(singleRow().profitOrLoss()).isEqualByComparingTo("110");
    }

    @Test
    void profitOfStockWithCoveredCallIncludesPremiumAndCallBuyback() {
        OpenPositionEntity stock = stock("AG", "100", 2800);
        stock.setMarkPrice(20.0);
        OpenPositionEntity call = put("AG", 3L, "-1", 30);
        call.setPutCall("C");
        call.setMarkPrice(0.5);
        positions(stock, call);
        options(option("AG", 3L, 90.0));
        trades(trade("AG", "100", "-2800", 1));

        CostBasisViewDto row = singleRow();

        assertThat(row.profitOrLoss()).isEqualByComparingTo("-760");
        assertThat(row.stockPnl()).isEqualByComparingTo("-800");
        assertThat(row.optionPnl()).isEqualByComparingTo("40");
    }

    @Test
    void roiIsProfitOnPurchaseValueProjectedToOneYear() {
        OpenPositionEntity put = put("TMF", 5L, "-1", 20);
        put.setMarkPrice(0.0);
        positions(put);
        OptionEntity sold = option("TMF", 5L, 100.0);
        sold.setTradeDate(LocalDate.now().minusDays(73));
        options(sold);

        // 100 profit on 2000 in 73 days = 5% per fifth of a year
        CostBasisViewDto row = singleRow();
        assertThat(row.totalRoiPercent()).isEqualByComparingTo("5.0");
        assertThat(row.annualizedRoiPercent()).isEqualTo(25);
    }

    @Test
    void soldAndBoughtContractsAreNotNetted() {
        positions(put("NAT", 5L, "-1", 8), put("NAT", 6L, "1", 6));

        assertThat(singleRow().openOptions()).isEqualTo("-1 PUT, +1 PUT");
    }

    @Test
    void marketPriceFallsBackToStockMarkPrice() {
        OpenPositionEntity stock = stock("F", "100", 1069);
        stock.setMarkPrice(12.5);
        positions(stock);

        assertThat(singleRow().marketValue()).isEqualByComparingTo("1250");
    }

    @Test
    void incomeAndMarketValueYields() {
        InstrumentEntity instrument = new InstrumentEntity();
        instrument.setPrice(50.0);
        OpenPositionEntity put = put("TMF", 5L, "-2", 38);
        put.setUnderlyingInstrument(instrument);
        positions(put);
        options(option("TMF", 5L, 150.0));
        when(flexCashTransactionRepository.findAll()).thenReturn(List.of(
                cash("TMF", "Dividends", "USD", 40)));

        CostBasisViewDto row = singleRow();

        assertThat(row.income()).isEqualByComparingTo("190");
        assertThat(row.incomeYieldPercent()).isEqualByComparingTo("2.5");
        assertThat(row.marketYieldPercent()).isEqualByComparingTo("35.0");
    }

    @Test
    void periodDropsOlderClosedContractsAndDividendsButKeepsTheOpenPremium() {
        OpenPositionEntity put = put("TMF", 5L, "-1", 20);
        put.setMarkPrice(0.0);
        positions(put);
        OptionEntity open = option("TMF", 5L, 100.0);
        open.setTradeDate(LocalDate.now().minusYears(3));
        OptionEntity closed = option("TMF", 6L, 50.0);
        closed.setTradeDate(LocalDate.now().minusYears(2));
        options(open, closed);
        FlexCashTransactionEntity dividend = cash("TMF", "Dividends", "USD", 30);
        dividend.setReportDate(LocalDate.now().minusYears(2));
        when(flexCashTransactionRepository.findAll()).thenReturn(List.of(dividend));

        CostBasisViewDto all = singleRow();
        CostBasisViewDto year = costBasisService.getReport(CostBasisPeriod.YEAR).rows().get(0);

        assertThat(all.profitOrLoss()).isEqualByComparingTo("180");
        assertThat(year.profitOrLoss()).isEqualByComparingTo("100");
        assertThat(year.totalRoiPercent()).isEqualByComparingTo("5.0");
        assertThat(year.days()).isEqualTo(365);
        assertThat(year.annualizedRoiPercent()).isEqualTo(5);
    }

    @Test
    void periodStartDates() {
        LocalDate today = LocalDate.of(2026, 3, 15);

        assertThat(CostBasisPeriod.YEAR.start(today)).isEqualTo(LocalDate.of(2025, 3, 15));
        assertThat(CostBasisPeriod.YTD.start(today)).isEqualTo(LocalDate.of(2026, 1, 1));
        assertThat(CostBasisPeriod.ALL.start(today)).isNull();
    }

    private CostBasisViewDto singleRow() {
        List<CostBasisViewDto> rows = costBasisService.getReport(CostBasisPeriod.ALL).rows();
        assertThat(rows).hasSize(1);
        return rows.get(0);
    }

    private void positions(OpenPositionEntity... positions) {
        when(openPositionRepository.findAllWithInstruments()).thenReturn(Arrays.asList(positions));
    }

    private void options(OptionEntity... options) {
        when(optionRepository.findAllWithInstrument()).thenReturn(Arrays.asList(options));
    }

    private void trades(StockTradeEntity... trades) {
        when(stockTradeRepository.findAll()).thenReturn(Arrays.asList(trades));
    }

    private static OpenPositionEntity stock(String symbol, String quantity, double costBasisMoney) {
        OpenPositionEntity position = new OpenPositionEntity();
        position.setAssetClass("STK");
        position.setSymbol(symbol);
        position.setQuantity(new BigDecimal(quantity));
        position.setCostBasisMoney(costBasisMoney);
        return position;
    }

    private static OpenPositionEntity put(String underlying, long conid, String quantity, double strike) {
        OpenPositionEntity position = new OpenPositionEntity();
        position.setAssetClass("OPT");
        position.setUnderlyingSymbol(underlying);
        position.setConid(conid);
        position.setQuantity(new BigDecimal(quantity));
        position.setStrike(strike);
        position.setMultiplier(100.0);
        position.setPutCall("P");
        position.setExpirationDate(LocalDate.of(2027, 1, 15));
        return position;
    }

    private static OptionEntity option(String ticker, long conid, double tradePrice) {
        OptionEntity option = new OptionEntity();
        option.setAccount("U1");
        option.setTicker(ticker);
        option.setConid(conid);
        option.setStatus(OptionStatus.OPEN);
        option.setTradePrice(tradePrice);
        return option;
    }

    private static StockTradeEntity trade(String symbol, String quantity, String netCash, int day) {
        StockTradeEntity trade = new StockTradeEntity();
        trade.setSymbol(symbol);
        trade.setQuantity(new BigDecimal(quantity));
        trade.setNetCash(new BigDecimal(netCash));
        trade.setTradeDate(LocalDate.of(2026, 1, day));
        return trade;
    }

    private static FlexCashTransactionEntity cash(String symbol, String type, String currency, double amount) {
        FlexCashTransactionEntity transaction = new FlexCashTransactionEntity();
        transaction.setSymbol(symbol);
        transaction.setType(type);
        transaction.setCurrency(currency);
        transaction.setAmount(amount);
        return transaction;
    }
}
