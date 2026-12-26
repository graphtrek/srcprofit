package co.grtk.srcprofit.service;

import co.grtk.srcprofit.dto.StockPnlDto;
import co.grtk.srcprofit.entity.OpenPositionEntity;
import co.grtk.srcprofit.entity.StockTradeEntity;
import co.grtk.srcprofit.repository.OpenPositionRepository;
import co.grtk.srcprofit.repository.OptionRepository;
import co.grtk.srcprofit.repository.StockTradeRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class StockPnlServiceTest {

    private final StockTradeRepository trades = mock(StockTradeRepository.class);
    private final OpenPositionRepository positions = mock(OpenPositionRepository.class);
    private final StockPnlService service =
            new StockPnlService(trades, positions, mock(OptionRepository.class));

    private static StockTradeEntity trade(String date, int quantity, int netCash, Integer ibkrPnl) {
        StockTradeEntity trade = new StockTradeEntity();
        trade.setSymbol("AAPL");
        trade.setTradeDate(LocalDate.parse(date));
        trade.setQuantity(BigDecimal.valueOf(quantity));
        trade.setNetCash(BigDecimal.valueOf(netCash));
        trade.setRealizedPnl(ibkrPnl == null ? null : BigDecimal.valueOf(ibkrPnl));
        return trade;
    }

    @Test
    void realizedIsFifoAndFilteredBySaleDate() {
        when(trades.findAll()).thenReturn(List.of(
                trade("2024-01-10", 100, -1000, null),
                trade("2024-02-10", 100, -2000, null),
                trade("2024-03-10", -50, 800, 1),
                trade("2025-03-10", -100, 1900, 1)));

        assertThat(service.getStockPnl(null).get("AAPL").realized()).isEqualByComparingTo("700");
        // second sale: 50 shares at 10 and 50 at 20, bought before the period
        assertThat(service.getStockPnl(LocalDate.parse("2025-01-01")).get("AAPL").realized())
                .isEqualByComparingTo("400");
    }

    @Test
    void saleWithoutKnownPurchaseUsesIbkrResult() {
        when(trades.findAll()).thenReturn(List.of(trade("2024-03-10", -50, 800, 123)));

        assertThat(service.getStockPnl(null).get("AAPL").realized()).isEqualByComparingTo("123");
    }

    @Test
    void unrealizedIsMarketValueLessPricePaid() {
        OpenPositionEntity position = new OpenPositionEntity();
        position.setSymbol("AAPL");
        position.setQuantity(BigDecimal.valueOf(100));
        position.setMarkPrice(15.0);
        when(trades.findAll()).thenReturn(List.of(trade("2024-01-10", 100, -1000, null)));
        when(positions.findAllStocksWithInstrument()).thenReturn(List.of(position));

        StockPnlDto pnl = service.getStockPnl(null).get("AAPL");

        assertThat(pnl.unrealized()).isEqualByComparingTo("500");
        assertThat(pnl.realized()).isEqualByComparingTo("0");
    }
}
