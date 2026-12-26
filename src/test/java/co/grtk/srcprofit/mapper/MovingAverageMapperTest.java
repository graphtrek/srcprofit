package co.grtk.srcprofit.mapper;

import co.grtk.srcprofit.dto.AlpacaBarsDto;
import co.grtk.srcprofit.dto.ChartBarDto;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class MovingAverageMapperTest {

    private static final LocalDate FIRST = LocalDate.of(2025, 1, 1);

    /** Closes 1, 2, 3, ... on consecutive days. */
    private static List<AlpacaBarsDto.Bar> bars(int count) {
        return IntStream.rangeClosed(1, count).mapToObj(i -> {
            BigDecimal close = BigDecimal.valueOf(i);
            return new AlpacaBarsDto.Bar(FIRST.plusDays(i - 1) + "T05:00:00Z", close, close, close, close);
        }).toList();
    }

    @Test
    void averagesTheClosesEndingAtEachBar() {
        List<ChartBarDto> result = MovingAverageMapper.toChartBars(bars(200), FIRST);

        assertThat(result.get(48).sma50()).isNull();
        assertThat(result.get(49).sma50()).isEqualByComparingTo("25.5");
        assertThat(result.get(99).sma100()).isEqualByComparingTo("50.5");
        assertThat(result.get(198).sma200()).isNull();
        assertThat(result.get(199).sma200()).isEqualByComparingTo("100.5");
        assertThat(result.get(199).sma50()).isEqualByComparingTo("175.5");
    }

    @Test
    void usesEarlierBarsForTheAveragesWithoutReturningThem() {
        List<ChartBarDto> result = MovingAverageMapper.toChartBars(bars(60), FIRST.plusDays(55));

        assertThat(result).hasSize(5);
        assertThat(result.getFirst().c()).isEqualByComparingTo("56");
        assertThat(result.getFirst().sma50()).isEqualByComparingTo("31.5");
    }
}
