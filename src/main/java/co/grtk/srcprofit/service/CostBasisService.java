package co.grtk.srcprofit.service;

import co.grtk.srcprofit.dto.CostBasisPeriod;
import co.grtk.srcprofit.dto.CostBasisReportDto;
import co.grtk.srcprofit.dto.CostBasisViewDto;
import co.grtk.srcprofit.entity.FlexCashTransactionEntity;
import co.grtk.srcprofit.entity.OpenPositionEntity;
import co.grtk.srcprofit.entity.OptionEntity;
import co.grtk.srcprofit.entity.OptionStatus;
import co.grtk.srcprofit.entity.OptionType;
import co.grtk.srcprofit.entity.StockTradeEntity;
import co.grtk.srcprofit.repository.FlexCashTransactionRepository;
import co.grtk.srcprofit.repository.OpenPositionRepository;
import co.grtk.srcprofit.repository.OptionRepository;
import co.grtk.srcprofit.repository.StockTradeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Calculates, per underlying symbol, what the open positions cost: stock purchase value and
 * short put strike obligation, reduced by the collected option premium and by dividends/taxes.
 *
 * Stock purchase value comes from the actual stock trades, because IBKR's cost basis of assigned
 * shares is already reduced by the put premium.
 *
 * A period limits which closed option contracts, closed symbols and cash items are counted. What is
 * still held (shares and open options) is always counted with its full purchase value and premium.
 */
@Service
public class CostBasisService {
    private static final Set<String> ADJUSTMENT_TYPES = Set.of(
            "Dividends", "Payment In Lieu Of Dividends", "Withholding Tax", "Commission Adjustments");
    private static final Map<String, String> ADJUSTED_TICKERS = Map.of("LCID1", "LCID", "ETHA1", "ETHA");
    private static final String DEPOSITS = "Deposits/Withdrawals";
    private static final BigDecimal DEFAULT_MULTIPLIER = BigDecimal.valueOf(100);

    private final OpenPositionRepository openPositionRepository;
    private final OptionRepository optionRepository;
    private final StockTradeRepository stockTradeRepository;
    private final FlexCashTransactionRepository flexCashTransactionRepository;

    public CostBasisService(OpenPositionRepository openPositionRepository,
                            OptionRepository optionRepository,
                            StockTradeRepository stockTradeRepository,
                            FlexCashTransactionRepository flexCashTransactionRepository) {
        this.openPositionRepository = openPositionRepository;
        this.optionRepository = optionRepository;
        this.stockTradeRepository = stockTradeRepository;
        this.flexCashTransactionRepository = flexCashTransactionRepository;
    }

    @Transactional(readOnly = true)
    public CostBasisReportDto getReport(CostBasisPeriod period) {
        LocalDate start = period.start(LocalDate.now());
        Map<String, List<OpenPositionEntity>> positions = openPositionRepository.findAllWithInstruments().stream()
                .filter(p -> "STK".equals(p.getAssetClass()) || "OPT".equals(p.getAssetClass()))
                .filter(p -> symbolOf(p) != null)
                .collect(Collectors.groupingBy(CostBasisService::symbolOf, TreeMap::new, Collectors.toList()));

        // Manually entered plans (no account/conid, or pending) are not real cash flows
        Set<Long> unpaired = optionRepository.findConidsClosedWithoutOpen();
        Map<String, List<OptionEntity>> options = optionRepository.findAllWithInstrument().stream()
                .filter(o -> !unpaired.contains(o.getConid()))
                .filter(o -> o.getAccount() != null && o.getConid() != null && o.getTicker() != null)
                .filter(o -> o.getStatus() != OptionStatus.PENDING && o.getTradePrice() != null)
                .collect(Collectors.groupingBy(o -> normalize(o.getTicker())));

        Map<String, List<StockTradeEntity>> stockTrades = stockTradeRepository.findAll().stream()
                .collect(Collectors.groupingBy(StockTradeEntity::getSymbol));

        List<FlexCashTransactionEntity> cash = flexCashTransactionRepository.findAll().stream()
                .filter(c -> c.getAmount() != null && !DEPOSITS.equals(c.getType()))
                .toList();
        List<FlexCashTransactionEntity> periodCash = cash.stream()
                .filter(c -> isInPeriod(c.getReportDate(), start))
                .toList();
        Map<String, List<FlexCashTransactionEntity>> adjustments = periodCash.stream()
                .filter(CostBasisService::isSymbolAdjustment)
                .collect(Collectors.groupingBy(CostBasisService::symbolOf));

        Stream<CostBasisViewDto> openRows = positions.entrySet().stream()
                .map(e -> toRow(e.getKey(), e.getValue(),
                        options.getOrDefault(e.getKey(), List.of()),
                        stockTrades.getOrDefault(e.getKey(), List.of()),
                        adjustments.getOrDefault(e.getKey(), List.of()), start));
        Stream<CostBasisViewDto> closedRows = Stream.concat(options.keySet().stream(), stockTrades.keySet().stream())
                .distinct()
                .filter(symbol -> !positions.containsKey(symbol))
                .filter(symbol -> {
                    LocalDate last = tradeDates(options.getOrDefault(symbol, List.of()),
                            stockTrades.getOrDefault(symbol, List.of())).max(Comparator.naturalOrder()).orElse(null);
                    return last != null && isInPeriod(last, start);
                })
                .map(symbol -> toClosedRow(symbol,
                        options.getOrDefault(symbol, List.of()),
                        stockTrades.getOrDefault(symbol, List.of()),
                        adjustments.getOrDefault(symbol, List.of()), start));
        List<CostBasisViewDto> rows = Stream.concat(openRows, closedRows)
                .sorted(Comparator.comparing(CostBasisViewDto::symbol))
                .toList();

        BigDecimal usd = unallocatedUsd(periodCash);
        // Latest HUF rate seen in the cash report (FXRateToBase, base currency is USD)
        FlexCashTransactionEntity latestHuf = cash.stream()
                .filter(c -> "HUF".equals(c.getCurrency()) && c.getReportDate() != null
                        && c.getFxRateToBase() != null && c.getFxRateToBase() > 0)
                .max(Comparator.comparing(FlexCashTransactionEntity::getReportDate))
                .orElse(null);
        BigDecimal usdHuf = latestHuf == null ? null
                : BigDecimal.ONE.divide(decimal(latestHuf.getFxRateToBase()), 2, RoundingMode.HALF_UP);
        BigDecimal huf = usd != null && usdHuf != null ? usd.multiply(usdHuf).setScale(0, RoundingMode.HALF_UP) : null;

        return new CostBasisReportDto(rows, unallocated(periodCash), usd, huf, usdHuf,
                latestHuf == null ? null : latestHuf.getReportDate());
    }

    /**
     * Unallocated items in USD, each converted at the rate of its own transaction.
     *
     * @return null if a foreign currency item has no rate
     */
    private static BigDecimal unallocatedUsd(List<FlexCashTransactionEntity> cash) {
        BigDecimal sum = BigDecimal.ZERO;
        for (FlexCashTransactionEntity c : cash) {
            if (isSymbolAdjustment(c)) {
                continue;
            }
            if ("USD".equals(c.getCurrency())) {
                sum = sum.add(decimal(c.getAmount()));
            } else if (c.getFxRateToBase() != null) {
                sum = sum.add(decimal(c.getAmount()).multiply(decimal(c.getFxRateToBase())));
            } else {
                return null;
            }
        }
        return money(sum);
    }

    private static boolean isInPeriod(LocalDate date, LocalDate start) {
        return start == null || (date != null && !date.isBefore(start));
    }

    /** All trades of the contracts that are still open or were last traded within the period. */
    private static List<OptionEntity> inPeriod(List<OptionEntity> options, Set<Long> openConids, LocalDate start) {
        Set<Long> counted = options.stream()
                .filter(o -> openConids.contains(o.getConid()) || isInPeriod(o.getTradeDate(), start))
                .map(OptionEntity::getConid)
                .collect(Collectors.toSet());
        return options.stream().filter(o -> counted.contains(o.getConid())).toList();
    }

    private CostBasisViewDto toRow(String symbol,
                                   List<OpenPositionEntity> positions,
                                   List<OptionEntity> allOptions,
                                   List<StockTradeEntity> trades,
                                   List<FlexCashTransactionEntity> cash,
                                   LocalDate start) {
        List<CostBasisViewDto.Line> lines = new ArrayList<>();
        BigDecimal purchaseValue = BigDecimal.ZERO;
        BigDecimal shares = BigDecimal.ZERO;
        boolean ibkrFallback = false;

        Set<Long> openConids = positions.stream()
                .filter(p -> "OPT".equals(p.getAssetClass()))
                .map(OpenPositionEntity::getConid)
                .collect(Collectors.toSet());
        List<OptionEntity> options = inPeriod(allOptions, openConids, start);
        Map<Long, BigDecimal> premiumByConid = premiumByConid(options);
        BigDecimal premium = premiumByConid.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);

        List<OpenPositionEntity> stocks = positions.stream().filter(p -> "STK".equals(p.getAssetClass())).toList();
        if (!stocks.isEmpty()) {
            BigDecimal held = stocks.stream().map(OpenPositionEntity::getQuantity).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal cost = fifoCost(trades, held);
            if (cost == null) {
                ibkrFallback = true;
                // IBKR reduces its cost basis by the premium of assigned puts: add it back to get the price paid
                // All periods: the price paid for held shares does not depend on the filter
                BigDecimal assignedPremium = premiumOf(assignedPutIds(allOptions, trades), allOptions);
                cost = stocks.stream().map(p -> decimal(p.getCostBasisMoney())).reduce(assignedPremium, BigDecimal::add);
            }
            purchaseValue = cost;
            shares = held;
            BigDecimal stockPrice = marketPrice(positions);
            lines.add(new CostBasisViewDto.Line("Stock",
                    held, money(cost), null, null,
                    stockPrice != null ? money(stockPrice.multiply(held)) : null));
        }

        BigDecimal openPremium = BigDecimal.ZERO;
        List<OpenPositionEntity> openOptions = positions.stream()
                .filter(p -> "OPT".equals(p.getAssetClass()))
                .sorted(Comparator.comparing(OpenPositionEntity::getExpirationDate,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        for (OpenPositionEntity option : openOptions) {
            BigDecimal multiplier = multiplierOf(option);
            BigDecimal obligation = putObligation(option);
            if (obligation.signum() > 0) {
                BigDecimal underlyingShares = option.getQuantity().abs().multiply(multiplier);
                shares = shares.add(underlyingShares);
                purchaseValue = purchaseValue.add(obligation);
            }
            BigDecimal ownPremium = premiumByConid.getOrDefault(option.getConid(), BigDecimal.ZERO);
            openPremium = openPremium.add(ownPremium);
            lines.add(new CostBasisViewDto.Line(label(option), option.getQuantity(),
                    money(obligation), money(ownPremium), null, optionValue(option)));
        }

        BigDecimal closedPremium = premium.subtract(openPremium);
        if (closedPremium.signum() != 0) {
            lines.add(new CostBasisViewDto.Line("Closed options", null, null, money(closedPremium), null, null));
        }

        BigDecimal adjustment = BigDecimal.ZERO;
        Map<String, BigDecimal> byType = cash.stream().collect(Collectors.toMap(
                FlexCashTransactionEntity::getType, c -> decimal(c.getAmount()), BigDecimal::add, TreeMap::new));
        for (Map.Entry<String, BigDecimal> entry : byType.entrySet()) {
            adjustment = adjustment.add(entry.getValue());
            lines.add(new CostBasisViewDto.Line(entry.getKey(), null, null, null, money(entry.getValue()), null));
        }

        BigDecimal total = purchaseValue.subtract(premium).subtract(adjustment);
        BigDecimal perShare = shares.signum() > 0 ? total.divide(shares, 2, RoundingMode.HALF_UP) : null;

        BigDecimal marketPrice = marketPrice(positions);
        // Same share count as perShare, so the two are comparable
        BigDecimal marketValue = marketPrice != null && shares.signum() > 0
                ? money(marketPrice.multiply(shares))
                : null;

        BigDecimal stockQuantity = stocks.stream().map(OpenPositionEntity::getQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal stockCost = purchaseValue.subtract(openOptions.stream()
                .map(CostBasisService::putObligation)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        BigDecimal profitOrLoss = profitOrLoss(stockQuantity, marketPrice, openOptions,
                stockCost.subtract(premium).subtract(adjustment));

        // Every open option has a mark if the P&L is known
        BigDecimal optionPnl = profitOrLoss == null ? null : money(openOptions.stream()
                .map(CostBasisService::optionValue)
                .reduce(premium, BigDecimal::add));

        LocalDate since = firstTradeDate(positions, options, trades);
        // A filtered result is annualized over no more than the period
        if (since != null && start != null && since.isBefore(start)) {
            since = start;
        }
        Integer days = since != null ? (int) Math.max(1, ChronoUnit.DAYS.between(since, LocalDate.now())) : null;
        BigDecimal totalRoi = profitOrLoss != null && purchaseValue.signum() > 0
                ? profitOrLoss.multiply(BigDecimal.valueOf(100)).divide(purchaseValue, 1, RoundingMode.HALF_UP)
                : null;
        Integer annualizedRoi = annualizedRoiPercent(profitOrLoss, purchaseValue, days);

        return new CostBasisViewDto(symbol, stockQuantity, optionSummary(openOptions), money(purchaseValue), money(premium), money(adjustment),
                money(total), perShare,
                marketPrice, profitOrLoss, marketValue, totalRoi, annualizedRoi, days, ibkrFallback, money(purchaseValue), optionPnl, lines);
    }

    /** Earliest known trade of the symbol, or null if there is none. */
    private static LocalDate firstTradeDate(List<OpenPositionEntity> positions,
                                            List<OptionEntity> options,
                                            List<StockTradeEntity> trades) {
        return Stream.of(
                        options.stream().map(OptionEntity::getTradeDate),
                        trades.stream().map(StockTradeEntity::getTradeDate),
                        positions.stream().map(OpenPositionEntity::getOpenDateTime)
                                .map(d -> d != null ? d.toLocalDate() : null))
                .flatMap(dates -> dates)
                .filter(Objects::nonNull)
                .min(Comparator.naturalOrder())
                .orElse(null);
    }

    /** Profit on the purchase value, projected linearly to 365 days. */
    private static Integer annualizedRoiPercent(BigDecimal profitOrLoss, BigDecimal purchaseValue, Integer days) {
        if (profitOrLoss == null || days == null || purchaseValue.signum() <= 0) {
            return null;
        }
        return profitOrLoss.multiply(BigDecimal.valueOf(365 * 100))
                .divide(purchaseValue.multiply(BigDecimal.valueOf(days)), 0, RoundingMode.HALF_UP)
                .intValue();
    }

    /** Strike value to be paid if a short put is assigned, otherwise zero. */
    private static BigDecimal putObligation(OpenPositionEntity option) {
        if (!"P".equals(option.getPutCall()) || option.getQuantity().signum() >= 0) {
            return BigDecimal.ZERO;
        }
        return decimal(option.getStrike()).multiply(option.getQuantity().abs()).multiply(multiplierOf(option));
    }

    private static BigDecimal multiplierOf(OpenPositionEntity option) {
        return option.getMultiplier() != null ? decimal(option.getMultiplier()) : DEFAULT_MULTIPLIER;
    }

    /**
     * Result if everything were closed now: held shares at the market price plus the open options
     * at their IBKR mark (negative for sold contracts), less the net money spent.
     *
     * @return null if a price is missing
     */
    private static BigDecimal profitOrLoss(BigDecimal stockQuantity, BigDecimal marketPrice,
                                           List<OpenPositionEntity> openOptions, BigDecimal netCost) {
        BigDecimal value = BigDecimal.ZERO;
        if (stockQuantity.signum() != 0) {
            if (marketPrice == null) {
                return null;
            }
            value = marketPrice.multiply(stockQuantity);
        }
        for (OpenPositionEntity option : openOptions) {
            BigDecimal optionValue = optionValue(option);
            if (optionValue == null) {
                return null;
            }
            value = value.add(optionValue);
        }
        return money(value.subtract(netCost));
    }

    /** Value of an open option at its IBKR mark, negative for sold contracts; null without a mark. */
    private static BigDecimal optionValue(OpenPositionEntity option) {
        if (option.getMarkPrice() == null) {
            return null;
        }
        return money(decimal(option.getMarkPrice())
                .multiply(option.getQuantity())
                .multiply(multiplierOf(option)));
    }

    /** Signed open contract counts, e.g. "-2 PUT, +1 PUT, -1 CALL"; sold and bought are not netted. */
    private static String optionSummary(List<OpenPositionEntity> openOptions) {
        record Key(boolean call, boolean bought) {}
        Map<Key, BigDecimal> contracts = openOptions.stream().collect(Collectors.toMap(
                o -> new Key(!"P".equals(o.getPutCall()), o.getQuantity().signum() > 0),
                OpenPositionEntity::getQuantity, BigDecimal::add,
                () -> new TreeMap<>(Comparator.comparing(Key::call).thenComparing(Key::bought))));
        return contracts.entrySet().stream()
                .map(e -> (e.getKey().bought() ? "+" : "")
                        + e.getValue().stripTrailingZeros().toPlainString()
                        + (e.getKey().call() ? " CALL" : " PUT"))
                .collect(Collectors.joining(", "));
    }

    /** Latest underlying price; the IBKR mark price of the stock position if the instrument has none. */
    private static BigDecimal marketPrice(List<OpenPositionEntity> positions) {
        return positions.stream()
                .map(OpenPositionEntity::getRelatedInstrument)
                .filter(i -> i != null && i.getPrice() != null && i.getPrice() > 0)
                .map(i -> money(decimal(i.getPrice())))
                .findFirst()
                .or(() -> positions.stream()
                        .filter(p -> "STK".equals(p.getAssetClass()) && p.getMarkPrice() != null)
                        .map(p -> money(decimal(p.getMarkPrice())))
                        .findFirst())
                .orElse(null);
    }

    private static Stream<LocalDate> tradeDates(List<OptionEntity> options, List<StockTradeEntity> trades) {
        return Stream.concat(options.stream().map(OptionEntity::getTradeDate),
                        trades.stream().map(StockTradeEntity::getTradeDate))
                .filter(Objects::nonNull);
    }

    /**
     * Symbol without open position: total is the net money spent, so a gain is negative there.
     * Profit is unknown (null) if the stock buys and sells do not add up to zero.
     */
    private CostBasisViewDto toClosedRow(String symbol,
                                         List<OptionEntity> allOptions,
                                         List<StockTradeEntity> allTrades,
                                         List<FlexCashTransactionEntity> cash,
                                         LocalDate start) {
        List<OptionEntity> options = inPeriod(allOptions, Set.of(), start);
        // Stock trades are counted together, otherwise buys and sells would not add up
        List<StockTradeEntity> trades = allTrades.stream().anyMatch(t -> isInPeriod(t.getTradeDate(), start))
                ? allTrades
                : List.of();
        BigDecimal paid = BigDecimal.ZERO;
        BigDecimal proceeds = BigDecimal.ZERO;
        BigDecimal netShares = BigDecimal.ZERO;
        for (StockTradeEntity trade : trades) {
            netShares = netShares.add(trade.getQuantity());
            if (trade.getQuantity().signum() > 0) {
                paid = paid.subtract(trade.getNetCash());
            } else {
                proceeds = proceeds.add(trade.getNetCash());
            }
        }
        boolean complete = netShares.signum() == 0;
        // Sold shares bought before the imported history: take their cost from IBKR's result of the sale
        List<StockTradeEntity> sells = trades.stream().filter(t -> t.getQuantity().signum() < 0).toList();
        if (netShares.signum() < 0 && sells.stream().allMatch(t -> t.getRealizedPnl() != null)) {
            BigDecimal assignedPremium = premiumOf(assignedPutIds(allOptions, trades), allOptions);
            paid = sells.stream()
                    .map(t -> t.getNetCash().subtract(t.getRealizedPnl()))
                    .reduce(assignedPremium, BigDecimal::add);
            complete = true;
        }

        BigDecimal premium = premiumByConid(options).values().stream()
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal adjustment = cash.stream()
                .map(c -> decimal(c.getAmount()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal total = paid.subtract(premium).subtract(adjustment)
                .subtract(complete ? proceeds : BigDecimal.ZERO);
        BigDecimal profitOrLoss = complete ? money(total.negate()) : null;

        List<LocalDate> dates = tradeDates(options, trades).sorted().toList();
        Integer days = (int) Math.max(1, ChronoUnit.DAYS.between(dates.get(0), dates.get(dates.size() - 1)));
        // Symbols traded only with options paid nothing: their capital is the cash securing the sold puts
        BigDecimal capital = paid.max(peakPutCollateral(options));
        BigDecimal totalRoi = profitOrLoss != null && capital.signum() > 0
                ? profitOrLoss.multiply(BigDecimal.valueOf(100)).divide(capital, 1, RoundingMode.HALF_UP)
                : null;

        List<CostBasisViewDto.Line> lines = new ArrayList<>();
        if (!trades.isEmpty()) {
            lines.add(new CostBasisViewDto.Line("Stock buy", null, money(paid), null, null, null));
            lines.add(new CostBasisViewDto.Line("Stock sale: " + money(proceeds).toPlainString(),
                    null, null, null, null, null));
        }
        if (!options.isEmpty()) {
            lines.add(new CostBasisViewDto.Line("Closed options", null, null, money(premium), null, null));
        }
        if (adjustment.signum() != 0) {
            lines.add(new CostBasisViewDto.Line("Dividends / tax", null, null, null, money(adjustment), null));
        }

        return new CostBasisViewDto(symbol, BigDecimal.ZERO, "closed", money(paid), money(premium),
                money(adjustment), money(total), null, null, profitOrLoss, null, totalRoi,
                annualizedRoiPercent(profitOrLoss, capital, days), days, false, money(capital),
                complete ? money(premium) : null, lines);
    }

    /**
     * Largest strike value that was secured at the same time by sold puts. Long puts are not offset,
     * so for spreads this is higher than the broker margin.
     */
    private static BigDecimal peakPutCollateral(List<OptionEntity> options) {
        List<OptionEntity> puts = options.stream()
                .filter(o -> o.getType() == OptionType.PUT && o.getQuantity() != null
                        && o.getPositionValue() != null && o.getTradeDate() != null)
                // Same day: closes before opens, so a roll is not counted twice
                .sorted(Comparator.comparing(OptionEntity::getTradeDate)
                        .thenComparing(o -> o.getStatus() == OptionStatus.CLOSED ? 0 : 1))
                .toList();
        // Only contracts that were sold to open secure cash; buying a long put back or out does not
        Set<Long> sold = puts.stream()
                .filter(o -> o.getStatus() == OptionStatus.OPEN && o.getQuantity() < 0)
                .map(OptionEntity::getConid)
                .collect(Collectors.toSet());
        Map<Long, BigDecimal> secured = new HashMap<>();
        BigDecimal current = BigDecimal.ZERO;
        BigDecimal peak = BigDecimal.ZERO;
        for (OptionEntity put : puts) {
            if (!sold.contains(put.getConid())) {
                continue;
            }
            // quantity is negative when selling, positive when buying back
            BigDecimal change = decimal(put.getPositionValue()).multiply(BigDecimal.valueOf(-put.getQuantity()));
            BigDecimal before = secured.getOrDefault(put.getConid(), BigDecimal.ZERO);
            BigDecimal after = before.add(change).max(BigDecimal.ZERO);
            secured.put(put.getConid(), after);
            current = current.add(after).subtract(before);
            peak = peak.max(current);
        }
        return peak;
    }

    /** Net option cash per contract. */
    private static Map<Long, BigDecimal> premiumByConid(List<OptionEntity> options) {
        return options.stream().collect(Collectors.toMap(OptionEntity::getConid,
                o -> decimal(o.getTradePrice()), BigDecimal::add));
    }

    static BigDecimal premiumOf(Set<Long> conids, List<OptionEntity> options) {
        return options.stream()
                .filter(o -> conids.contains(o.getConid()))
                .map(o -> decimal(o.getTradePrice()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /**
     * Puts that were assigned: closed for zero cash on the day the shares were bought at the strike.
     */
    static Set<Long> assignedPutIds(List<OptionEntity> options, List<StockTradeEntity> trades) {
        return options.stream()
                .filter(o -> o.getStatus() == OptionStatus.CLOSED && o.getType() == OptionType.PUT)
                .filter(o -> o.getTradePrice() == 0 && o.getPositionValue() != null)
                .filter(o -> trades.stream().anyMatch(t -> t.getQuantity().signum() > 0
                        && t.getTradeDate().equals(o.getTradeDate())
                        // OptionEntity stores the strike per contract (strike * 100)
                        && t.getTradePrice().multiply(DEFAULT_MULTIPLIER).compareTo(decimal(o.getPositionValue())) == 0))
                .map(OptionEntity::getConid)
                .collect(Collectors.toSet());
    }

    /**
     * FIFO cost (commission included) of the held shares.
     *
     * @return null if the known trades do not add up to the held quantity (older purchase, split etc.)
     */
    static BigDecimal fifoCost(List<StockTradeEntity> trades, BigDecimal held) {
        record Lot(BigDecimal quantity, BigDecimal cost) {}
        Deque<Lot> lots = new ArrayDeque<>();
        // Same day: buys before sells
        List<StockTradeEntity> ordered = trades.stream()
                .sorted(Comparator.comparing(StockTradeEntity::getTradeDate)
                        .thenComparing(t -> -t.getQuantity().signum()))
                .toList();
        for (StockTradeEntity trade : ordered) {
            if (trade.getQuantity().signum() > 0) {
                lots.addLast(new Lot(trade.getQuantity(), trade.getNetCash().negate()));
                continue;
            }
            BigDecimal toSell = trade.getQuantity().abs();
            while (toSell.signum() > 0 && !lots.isEmpty()) {
                Lot lot = lots.removeFirst();
                if (lot.quantity().compareTo(toSell) > 0) {
                    BigDecimal left = lot.quantity().subtract(toSell);
                    lots.addFirst(new Lot(left,
                            lot.cost().multiply(left).divide(lot.quantity(), 6, RoundingMode.HALF_UP)));
                }
                toSell = toSell.subtract(lot.quantity());
            }
        }
        BigDecimal quantity = lots.stream().map(Lot::quantity).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (quantity.compareTo(held) != 0) {
            return null;
        }
        return lots.stream().map(Lot::cost).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static List<CostBasisReportDto.UnallocatedCash> unallocated(List<FlexCashTransactionEntity> cash) {
        record Key(String currency, String type) {}
        Map<Key, BigDecimal> sums = cash.stream()
                .filter(c -> !isSymbolAdjustment(c))
                .collect(Collectors.toMap(c -> new Key(c.getCurrency(), c.getType()),
                        c -> decimal(c.getAmount()), BigDecimal::add,
                        () -> new TreeMap<>(Comparator.comparing(Key::currency).thenComparing(Key::type))));
        return sums.entrySet().stream()
                .map(e -> new CostBasisReportDto.UnallocatedCash(e.getKey().currency(), e.getKey().type(), money(e.getValue())))
                .toList();
    }

    /** Positions are in USD, so only USD dividends/taxes with a symbol are netted against them. */
    private static boolean isSymbolAdjustment(FlexCashTransactionEntity c) {
        return ADJUSTMENT_TYPES.contains(c.getType()) && "USD".equals(c.getCurrency()) && symbolOf(c) != null;
    }

    private static String symbolOf(OpenPositionEntity p) {
        return normalize("OPT".equals(p.getAssetClass()) ? p.getUnderlyingSymbol() : p.getSymbol());
    }

    private static String symbolOf(FlexCashTransactionEntity c) {
        String underlying = c.getUnderlyingSymbol();
        return normalize(underlying != null && !underlying.isBlank() ? underlying : c.getSymbol());
    }

    private static String normalize(String symbol) {
        if (symbol == null || symbol.isBlank()) {
            return null;
        }
        // Contracts adjusted by a corporate action carry a numbered ticker
        return ADJUSTED_TICKERS.getOrDefault(symbol, symbol);
    }

    private static String label(OpenPositionEntity option) {
        String type = "P".equals(option.getPutCall()) ? "PUT" : "CALL";
        return type + " " + decimal(option.getStrike()).stripTrailingZeros().toPlainString()
                + " " + option.getExpirationDate();
    }

    private static BigDecimal decimal(Double value) {
        return value != null ? BigDecimal.valueOf(value) : BigDecimal.ZERO;
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }
}
