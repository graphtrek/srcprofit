package co.grtk.srcprofit.service;

import co.grtk.srcprofit.config.ObjectMapperConfig;
import co.grtk.srcprofit.dto.PositionDto;
import co.grtk.srcprofit.entity.InstrumentEntity;
import co.grtk.srcprofit.entity.OptionEntity;
import co.grtk.srcprofit.entity.OptionStatus;
import co.grtk.srcprofit.entity.OptionType;
import co.grtk.srcprofit.repository.OptionRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AssignedOptionTest {

    @Mock
    private OptionRepository optionRepository;
    @Spy
    private ObjectMapper objectMapper = new ObjectMapperConfig().getObjectMapper();
    @InjectMocks
    private OptionService optionService;

    @Test
    void assignedCloseShowsThePremiumAsProfit() {
        history(option(1L, OptionStatus.OPEN, -1, 354.45, 0), option(1L, OptionStatus.CLOSED, 1, 0, 0));

        List<PositionDto> rows = optionService.getClosedOptionsByTicker("SOFI");

        assertThat(rows).extracting(PositionDto::getRealizedProfitOrLoss).containsExactly(0.0, 354.45);
        assertThat(rows).extracting(PositionDto::getTradePrice).containsExactly(354.45, 0.0);
        assertThat(rows).extracting(PositionDto::getAssigned).containsExactly(false, true);
    }

    @Test
    void partlyAssignedContractGetsOnlyThePremiumOfTheAssignedPart() {
        history(option(1L, OptionStatus.OPEN, -3, 300.0, 0),
                option(1L, OptionStatus.CLOSED, 2, -50.0, 150.0),
                option(1L, OptionStatus.CLOSED, 1, 0, 0));

        assertThat(optionService.getClosedOptionsByTicker("SOFI"))
                .extracting(PositionDto::getRealizedProfitOrLoss)
                .containsExactly(0.0, 150.0, 100.0);
    }

    private void history(OptionEntity... options) {
        when(optionRepository.findAllClosedByTicker("SOFI")).thenReturn(List.of(options));
    }

    private static OptionEntity option(Long conid, OptionStatus status, int quantity, double price, double realized) {
        InstrumentEntity instrument = new InstrumentEntity();
        instrument.setTicker("SOFI");
        OptionEntity option = new OptionEntity();
        option.setConid(conid);
        option.setStatus(status);
        option.setType(OptionType.PUT);
        option.setQuantity(quantity);
        option.setTradePrice(price);
        option.setRealizedProfitOrLoss(realized);
        option.setPositionValue(1800.0);
        option.setTradeDate(LocalDate.of(2026, 10, 20));
        option.setExpirationDate(LocalDate.of(2027, 1, 15));
        option.setInstrument(instrument);
        return option;
    }
}
