package co.grtk.srcprofit.controller;

import co.grtk.srcprofit.service.CostBasisService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class CostBasisController {

    private final CostBasisService costBasisService;

    public CostBasisController(CostBasisService costBasisService) {
        this.costBasisService = costBasisService;
    }

    @GetMapping("/costbasis")
    public String costBasis(Model model) {
        model.addAttribute("report", costBasisService.getReport());
        return "costbasis_jte";
    }
}
