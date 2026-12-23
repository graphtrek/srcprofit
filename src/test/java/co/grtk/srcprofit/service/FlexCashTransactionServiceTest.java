package co.grtk.srcprofit.service;

import co.grtk.srcprofit.entity.FlexCashTransactionEntity;
import co.grtk.srcprofit.repository.FlexCashTransactionRepository;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;

import java.io.IOException;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class FlexCashTransactionServiceTest {

    @ParameterizedTest
    @CsvSource({
            "2026-01-06, 2026-01-06T00:00:00",
            "2025-12-24;202000, 2025-12-24T20:20:00",
            "2026-01-05 13:01:23, 2026-01-05T13:01:23"
    })
    void parsesDateTimeFormats(String value, LocalDateTime expected) throws IOException {
        FlexCashTransactionRepository repository = mock(FlexCashTransactionRepository.class);

        new FlexCashTransactionService(repository).saveCSV(
                "ClientAccountID,CurrencyPrimary,TransactionID,Amount,Type,Date/Time\n"
                        + "U1,USD,1,1.5,Dividends," + value + "\n");

        ArgumentCaptor<FlexCashTransactionEntity> saved = ArgumentCaptor.forClass(FlexCashTransactionEntity.class);
        verify(repository).save(saved.capture());
        assertEquals(expected, saved.getValue().getDateTime());
    }
}
