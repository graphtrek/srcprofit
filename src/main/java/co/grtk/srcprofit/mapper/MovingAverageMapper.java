package co.grtk.srcprofit.mapper;

import co.grtk.srcprofit.dto.AlpacaBarsDto;
import co.grtk.srcprofit.dto.ChartBarDto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Adds 50, 100 and 200 day simple moving averages to daily bars. */
public final class MovingAverageMapper {

    private MovingAverageMapper() {
    }

    /**
     * @param bars daily bars, oldest first, including the history that the averages need
     * @param from first day to return; earlier bars only feed the averages
     */
    public static List<ChartBarDto> toChartBars(List<AlpacaBarsDto.Bar> bars, LocalDate from) {
        List<ChartBarDto> result = new ArrayList<>();
        for (int i = 0; i < bars.size(); i++) {
            AlpacaBarsDto.Bar bar = bars.get(i);
            // t is RFC-3339, it starts with the ISO date
            if (LocalDate.parse(bar.t().substring(0, 10)).isBefore(from)) {
                continue;
            }
            result.add(new ChartBarDto(bar.t(), bar.o(), bar.h(), bar.l(), bar.c(),
                    average(bars, i, 50), average(bars, i, 100), average(bars, i, 200)));
        }
        return result;
    }

    /** Average close of the {@code days} bars ending at {@code end}, null if there are fewer. */
    private static BigDecimal average(List<AlpacaBarsDto.Bar> bars, int end, int days) {
        if (end + 1 < days) {
            return null;
        }
        BigDecimal sum = BigDecimal.ZERO;
        for (int i = end - days + 1; i <= end; i++) {
            sum = sum.add(bars.get(i).c());
        }
        return sum.divide(BigDecimal.valueOf(days), 4, RoundingMode.HALF_UP);
    }
}
