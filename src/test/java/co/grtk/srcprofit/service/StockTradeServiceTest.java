package co.grtk.srcprofit.service;

import co.grtk.srcprofit.entity.StockTradeEntity;
import co.grtk.srcprofit.repository.StockTradeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StockTradeServiceTest {

    private static final String CSV = """
            ClientAccountID,Conid,AssetClass,Symbol,TradeDate,Quantity,TradePrice,NetCash
            U1,10,STK,TGB,2026-06-29,50,6.3907,-319.0185175790
            U1,10,STK,TGB,2026-06-29,50,6.3907,-319.0185175790
            U1,11,OPT,TGB 260101P,2026-06-29,-1,1,100
            """;

    @Mock
    private StockTradeRepository stockTradeRepository;
    @InjectMocks
    private StockTradeService stockTradeService;

    private final List<StockTradeEntity> stored = new ArrayList<>();

    @BeforeEach
    void setUp() {
        when(stockTradeRepository.findByConid(10L)).thenAnswer(i -> List.copyOf(stored));
        when(stockTradeRepository.save(any())).thenAnswer(i -> {
            stored.add(i.getArgument(0));
            return i.getArgument(0);
        });
    }

    @Test
    void keepsIdenticalFillsAndDoesNotDuplicateOnReimport() {
        assertThat(stockTradeService.saveCSV(CSV)).isEqualTo(2);
        assertThat(stockTradeService.saveCSV(CSV)).isZero();
        assertThat(stored).hasSize(2).allSatisfy(t -> assertThat(t.getSymbol()).isEqualTo("TGB"));
    }
}
