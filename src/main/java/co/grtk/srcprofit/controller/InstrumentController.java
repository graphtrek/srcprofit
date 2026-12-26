package co.grtk.srcprofit.controller;

import co.grtk.srcprofit.dto.CostBasisPeriod;
import co.grtk.srcprofit.dto.InstrumentDto;
import co.grtk.srcprofit.dto.InstrumentPnlTotalDto;
import co.grtk.srcprofit.dto.PositionDto;
import co.grtk.srcprofit.dto.StockPnlDto;
import co.grtk.srcprofit.service.InstrumentService;
import co.grtk.srcprofit.service.MarketDataService;
import co.grtk.srcprofit.service.OpenPositionService;
import co.grtk.srcprofit.service.OptionService;
import co.grtk.srcprofit.service.StockPnlService;
import com.fasterxml.jackson.core.JsonProcessingException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

@Controller
public class InstrumentController {
    public static final String MODEL_ATTRIBUTE_INSTRUMENTS = "instruments";
    private static final String INSTRUMENTS_PAGE_PATH = "instruments_jte";
    private final InstrumentService instrumentService;
    private final MarketDataService marketDataService;
    private final OptionService optionService;
    private final OpenPositionService openPositionService;
    private final StockPnlService stockPnlService;

    public InstrumentController(InstrumentService instrumentService, MarketDataService marketDataService, OptionService optionService, OpenPositionService openPositionService, StockPnlService stockPnlService) {
        this.instrumentService = instrumentService;
        this.marketDataService = marketDataService;
        this.optionService = optionService;
        this.openPositionService = openPositionService;
        this.stockPnlService = stockPnlService;
    }

    @GetMapping("/instruments")
    public String getInstruments(@RequestParam(defaultValue = "ALL") CostBasisPeriod period, Model model) {
        return instrumentsPage(period, model);
    }

    @GetMapping("/ibkrWatchlist")
    public String ibkrWatchlist(Model model) {
        marketDataService.refreshIbkrMarketData();
        return instrumentsPage(CostBasisPeriod.ALL, model);
    }

    @GetMapping("/ibkrMarketData")
    public String ibkrMarketData(Model model) {
        marketDataService.refreshIbkrMarketData();
        return instrumentsPage(CostBasisPeriod.ALL, model);
    }

    @GetMapping("/alpacaMarketData")
    public String alpacaMarketData(Model model) throws JsonProcessingException {
        marketDataService.refreshAlpacaMarketData();
        return instrumentsPage(CostBasisPeriod.ALL, model);
    }

    private String instrumentsPage(CostBasisPeriod period, Model model) {
        LocalDate start = period.start(LocalDate.now());
        List<InstrumentDto> instruments = instrumentService.loadAllInstruments();
        List<PositionDto> optionHistory = optionService.getAllClosedOptions(start);
        List<PositionDto> openOptions = openPositionService.getAllOpenOptionDtos(null);
        Map<String, StockPnlDto> stockPnl = stockPnlService.getStockPnl(start);
        for (InstrumentDto instrument : instruments) {
            PositionDto positionDto = new PositionDto();
            positionDto.setTicker(instrument.getTicker());
            List<PositionDto> instrumentOpenPositions =
                    openOptions.stream().filter(p -> p.getTicker().equals(instrument.getTicker())).toList();
            List<PositionDto> instrumentClosedPositions =
                    optionHistory.stream().filter(p -> p.getTicker().equals(instrument.getTicker())).toList();
            optionService.calculatePosition(positionDto, instrumentOpenPositions, instrumentClosedPositions);
            instrument.setUnRealizedProfitOrLoss(positionDto.getUnRealizedProfitOrLoss());
            instrument.setRealizedProfitOrLoss(positionDto.getRealizedProfitOrLoss());
            instrument.setCollectedPremium(positionDto.getCollectedPremium());
            StockPnlDto stock = stockPnl.get(instrument.getTicker());
            if (stock != null) {
                instrument.setStockRealizedProfitOrLoss(stock.realized());
                instrument.setStockUnRealizedProfitOrLoss(stock.unrealized());
            }
        }
        model.addAttribute(MODEL_ATTRIBUTE_INSTRUMENTS, instruments);
        model.addAttribute("period", period);
        model.addAttribute("total", new InstrumentPnlTotalDto(
                sum(instruments, i -> decimal(i.getRealizedProfitOrLoss())),
                sum(instruments, i -> decimal(i.getUnRealizedProfitOrLoss())),
                sum(instruments, InstrumentDto::getStockRealizedProfitOrLoss),
                sum(instruments, InstrumentDto::getStockUnRealizedProfitOrLoss)));
        return INSTRUMENTS_PAGE_PATH;
    }

    private static BigDecimal decimal(Double value) {
        return value != null ? BigDecimal.valueOf(value) : null;
    }

    private static BigDecimal sum(List<InstrumentDto> instruments, Function<InstrumentDto, BigDecimal> value) {
        return instruments.stream()
                .map(value)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
