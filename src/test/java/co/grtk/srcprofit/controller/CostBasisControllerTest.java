package co.grtk.srcprofit.controller;

import co.grtk.srcprofit.dto.CostBasisReportDto;
import co.grtk.srcprofit.service.CostBasisService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class CostBasisControllerTest {

    @Mock
    private CostBasisService costBasisService;
    @InjectMocks
    private CostBasisController costBasisController;

    @Test
    void returnsViewWithReport() throws Exception {
        CostBasisReportDto report = new CostBasisReportDto(List.of(), List.of(), null, null, null, null);
        when(costBasisService.getReport()).thenReturn(report);

        MockMvcBuilders.standaloneSetup(costBasisController).build()
                .perform(get("/costbasis"))
                .andExpect(status().isOk())
                .andExpect(view().name("costbasis_jte"))
                .andExpect(model().attribute("report", report));
    }
}
