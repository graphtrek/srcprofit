package co.grtk.srcprofit.controller;

import co.grtk.srcprofit.dto.FlexCashTransactionDto;
import co.grtk.srcprofit.service.FlexReportsService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

@Controller
public class FlexCashTransactionController {
    private static final Logger log = LoggerFactory.getLogger(FlexCashTransactionController.class);
    private final FlexReportsService flexReportsService;
    private final String PAGE_PATH = "flex_cash_transactions_jte";
    private final String MODEL_ATTR = "cashTransactions";

    public FlexCashTransactionController(FlexReportsService flexReportsService) {
        this.flexReportsService = flexReportsService;
    }

    @GetMapping("/flexCashTransactions")
    public String getFlexCashTransactions(Model model) {
        log.debug("Loading FLEX cash transactions");
        List<FlexCashTransactionDto> txns = flexReportsService.getAllCashTransactions();
        log.debug("Loaded {} cash transaction records", txns.size());
        model.addAttribute(MODEL_ATTR, txns);
        return PAGE_PATH;
    }
}
