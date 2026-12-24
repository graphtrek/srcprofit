package co.grtk.srcprofit.controller;

import co.grtk.srcprofit.dto.NetAssetValueDto;
import co.grtk.srcprofit.service.NetAssetValueService;
import co.grtk.srcprofit.service.OptionService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

@Controller
public class NetAssetValueController {
    private final NetAssetValueService netAssetValueService;
    private final OptionService optionService;
    private final String NET_ASSET_VALUE_PAGE_PATH = "net_asset_values_jte";
    private final String MODEL_ATTRIBUTE_NET_ASSET_VALUES = "netAssetValues";

    public NetAssetValueController(NetAssetValueService netAssetValueService, OptionService optionService) {
        this.netAssetValueService = netAssetValueService;
        this.optionService = optionService;
    }

    @GetMapping("/netAssetValues")
    public String getNetAssetValues(Model model) {
        List<NetAssetValueDto> netAssetValues = netAssetValueService.loadPerformance(optionService.getDailyPremium());
        model.addAttribute(MODEL_ATTRIBUTE_NET_ASSET_VALUES, netAssetValues);
        return NET_ASSET_VALUE_PAGE_PATH;
    }
}