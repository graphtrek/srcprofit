package co.grtk.srcprofit.controller;

import co.grtk.srcprofit.dto.AlpacaBarsDto;
import co.grtk.srcprofit.dto.CostBasisPeriod;
import co.grtk.srcprofit.dto.CostBasisReportDto;
import co.grtk.srcprofit.service.AlpacaService;
import co.grtk.srcprofit.service.CostBasisService;
import co.grtk.srcprofit.service.NetAssetValueService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class CostBasisControllerTest {

    @Mock
    private CostBasisService costBasisService;
    @Mock
    private AlpacaService alpacaService;
    @Mock
    private NetAssetValueService netAssetValueService;
    @InjectMocks
    private CostBasisController costBasisController;

    @Test
    void returnsViewWithReport() throws Exception {
        CostBasisReportDto report = new CostBasisReportDto(List.of(), List.of(), null, null, null, null);
        when(costBasisService.getReport(CostBasisPeriod.ALL)).thenReturn(report);

        MockMvcBuilders.standaloneSetup(costBasisController).build()
                .perform(get("/costbasis"))
                .andExpect(status().isOk())
                .andExpect(view().name("costbasis_jte"))
                .andExpect(model().attribute("report", report))
                .andExpect(model().attribute("period", CostBasisPeriod.ALL));
    }

    @Test
    void passesTheSelectedPeriodToTheReport() throws Exception {
        CostBasisReportDto report = new CostBasisReportDto(List.of(), List.of(), null, null, null, null);
        when(costBasisService.getReport(CostBasisPeriod.YTD)).thenReturn(report);

        MockMvcBuilders.standaloneSetup(costBasisController).build()
                .perform(get("/costbasis").param("period", "YTD"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("report", report));
    }

    @Test
    void returnsDailyBarsOfTheLastYear() throws Exception {
        AlpacaBarsDto.Bar bar = new AlpacaBarsDto.Bar(LocalDate.now().minusDays(1) + "T05:00:00Z",
                BigDecimal.ONE, BigDecimal.TEN, BigDecimal.ONE, BigDecimal.TWO);
        when(alpacaService.getDailyBars("TMF", LocalDate.now().minusYears(2))).thenReturn(List.of(bar));

        MockMvcBuilders.standaloneSetup(costBasisController).build()
                .perform(get("/costbasis/bars/TMF"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].t").value(bar.t()))
                .andExpect(jsonPath("$[0].h").value(10));
    }
}
