package co.grtk.srcprofit.controller;

import co.grtk.srcprofit.dto.ChartBarDto;
import co.grtk.srcprofit.dto.CostBasisPeriod;
import co.grtk.srcprofit.mapper.MovingAverageMapper;
import co.grtk.srcprofit.service.AlpacaService;
import co.grtk.srcprofit.service.CostBasisService;
import com.fasterxml.jackson.core.JsonProcessingException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.time.LocalDate;
import java.util.List;

@Controller
public class CostBasisController {

    private final CostBasisService costBasisService;
    private final AlpacaService alpacaService;

    public CostBasisController(CostBasisService costBasisService, AlpacaService alpacaService) {
        this.costBasisService = costBasisService;
        this.alpacaService = alpacaService;
    }

    @GetMapping("/costbasis")
    public String costBasis(@RequestParam(defaultValue = "ALL") CostBasisPeriod period, Model model) {
        model.addAttribute("report", costBasisService.getReport(period));
        model.addAttribute("period", period);
        return "costbasis_jte";
    }

    /** Daily bars of the last year with moving averages, for the cost basis chart. */
    @GetMapping("/costbasis/bars/{symbol}")
    @ResponseBody
    public List<ChartBarDto> bars(@PathVariable String symbol) throws JsonProcessingException {
        LocalDate from = LocalDate.now().minusYears(1);
        // one more year of history, so that the 200 day average starts at the left edge
        return MovingAverageMapper.toChartBars(alpacaService.getDailyBars(symbol, from.minusYears(1)), from);
    }
}
