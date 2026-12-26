package co.grtk.srcprofit.service;

import co.grtk.srcprofit.dto.StockPnlDto;
import co.grtk.srcprofit.entity.OpenPositionEntity;
import co.grtk.srcprofit.entity.OptionEntity;
import co.grtk.srcprofit.entity.StockTradeEntity;
import co.grtk.srcprofit.repository.OpenPositionRepository;
import co.grtk.srcprofit.repository.OptionRepository;
import co.grtk.srcprofit.repository.StockTradeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Realized and unrealized stock P&L per symbol, on the price actually paid: option premium is not
 * deducted from the cost of assigned shares, because it is already counted in the option P&L.
 */
@Service
public class StockPnlService {
    private final StockTradeRepository stockTradeRepository;
    private final OpenPositionRepository openPositionRepository;
    private final OptionRepository optionRepository;

    public StockPnlService(StockTradeRepository stockTradeRepository,
                           OpenPositionRepository openPositionRepository,
                           OptionRepository optionRepository) {
        this.stockTradeRepository = stockTradeRepository;
        this.openPositionRepository = openPositionRepository;
        this.optionRepository = optionRepository;
    }

    /**
     * @param start first sale date counted in the realized result, null for all;
     *              the unrealized result is always the current one
     */
    @Transactional(readOnly = true)
    public Map<String, StockPnlDto> getStockPnl(LocalDate start) {
        Map<String, List<StockTradeEntity>> trades = stockTradeRepository.findAll().stream()
                .collect(Collectors.groupingBy(StockTradeEntity::getSymbol));
        Map<String, List<OpenPositionEntity>> held = openPositionRepository.findAllStocksWithInstrument().stream()
                .collect(Collectors.groupingBy(OpenPositionEntity::getSymbol));
        List<OptionEntity> options = optionRepository.findAllWithInstrument().stream()
                .filter(o -> o.getConid() != null && o.getTradePrice() != null)
                .toList();

        Map<String, StockPnlDto> result = new HashMap<>();
        trades.forEach((symbol, symbolTrades) ->
                result.put(symbol, new StockPnlDto(realized(symbolTrades, start), null)));
        held.forEach((symbol, positions) -> {
            StockPnlDto pnl = result.get(symbol);
            List<StockTradeEntity> symbolTrades = trades.getOrDefault(symbol, List.of());
            result.put(symbol, new StockPnlDto(
                    pnl != null ? pnl.realized() : money(BigDecimal.ZERO),
                    unrealized(positions, symbolTrades, options.stream()
                            .filter(o -> symbol.equals(o.getTicker()))
                            .toList())));
        });
        return result;
    }

    /**
     * FIFO result of the sales from the start date. IBKR's result is used for a sale of shares
     * that were bought before the imported history, and for the cover of a short sale.
     */
    private static BigDecimal realized(List<StockTradeEntity> trades, LocalDate start) {
        record Lot(BigDecimal quantity, BigDecimal cost) {}
        Deque<Lot> lots = new ArrayDeque<>();
        BigDecimal result = BigDecimal.ZERO;
        // Same day: buys before sells
        List<StockTradeEntity> ordered = trades.stream()
                .sorted(Comparator.comparing(StockTradeEntity::getTradeDate)
                        .thenComparing(t -> -t.getQuantity().signum()))
                .toList();
        for (StockTradeEntity trade : ordered) {
            boolean counted = start == null || !trade.getTradeDate().isBefore(start);
            BigDecimal ibkr = trade.getRealizedPnl() != null ? trade.getRealizedPnl() : BigDecimal.ZERO;
            if (trade.getQuantity().signum() > 0) {
                if (ibkr.signum() == 0) {
                    lots.addLast(new Lot(trade.getQuantity(), trade.getNetCash().negate()));
                } else if (counted) {
                    result = result.add(ibkr);
                }
                continue;
            }
            BigDecimal toSell = trade.getQuantity().abs();
            BigDecimal cost = BigDecimal.ZERO;
            while (toSell.signum() > 0 && !lots.isEmpty()) {
                Lot lot = lots.removeFirst();
                BigDecimal used = lot.quantity().min(toSell);
                BigDecimal usedCost = lot.cost().multiply(used).divide(lot.quantity(), 6, RoundingMode.HALF_UP);
                if (used.compareTo(lot.quantity()) < 0) {
                    lots.addFirst(new Lot(lot.quantity().subtract(used), lot.cost().subtract(usedCost)));
                }
                cost = cost.add(usedCost);
                toSell = toSell.subtract(used);
            }
            if (counted) {
                result = result.add(toSell.signum() == 0 ? trade.getNetCash().subtract(cost) : ibkr);
            }
        }
        return money(result);
    }

    /** Market value less the price paid for the held shares; null if there is no price. */
    private static BigDecimal unrealized(List<OpenPositionEntity> positions,
                                         List<StockTradeEntity> trades,
                                         List<OptionEntity> options) {
        BigDecimal quantity = positions.stream()
                .map(OpenPositionEntity::getQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        Double price = positions.stream()
                .map(p -> p.getRelatedInstrument() != null && p.getRelatedInstrument().getPrice() != null
                        && p.getRelatedInstrument().getPrice() > 0
                        ? p.getRelatedInstrument().getPrice() : p.getMarkPrice())
                .filter(p -> p != null)
                .findFirst()
                .orElse(null);
        if (price == null) {
            return null;
        }
        BigDecimal cost = CostBasisService.fifoCost(trades, quantity);
        if (cost == null) {
            // IBKR reduces its cost basis by the premium of assigned puts: add it back
            BigDecimal assignedPremium = CostBasisService.premiumOf(
                    CostBasisService.assignedPutIds(options, trades), options);
            cost = positions.stream()
                    .map(p -> p.getCostBasisMoney() != null
                            ? BigDecimal.valueOf(p.getCostBasisMoney()) : BigDecimal.ZERO)
                    .reduce(assignedPremium, BigDecimal::add);
        }
        return money(BigDecimal.valueOf(price).multiply(quantity).subtract(cost));
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }
}
