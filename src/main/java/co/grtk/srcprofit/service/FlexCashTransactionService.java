package co.grtk.srcprofit.service;

import co.grtk.srcprofit.entity.FlexCashTransactionEntity;
import co.grtk.srcprofit.repository.FlexCashTransactionRepository;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import static org.apache.commons.csv.CSVParser.parse;

/**
 * Service for parsing and persisting IBKR Flex Report Cash Transactions CSV data.
 *
 * Implements the CSV parsing and upsert workflow for cash transactions:
 * 1. Parse CSV using Apache Commons CSV
 * 2. For each row, check if transaction exists by transactionId
 * 3. If exists: update all fields (upsert behavior)
 * 4. If new: create and insert new transaction
 * 5. Return "{saved}/{updated}" count string
 *
 * @see FlexCashTransactionEntity for entity structure
 * @see FlexCashTransactionRepository for persistence methods
 * @see FlexReportsService for orchestration
 */
@Service
public class FlexCashTransactionService {
    private static final Logger log = LoggerFactory.getLogger(FlexCashTransactionService.class);
    private static final DateTimeFormatter FLEX_DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd;HHmmss");

    private final FlexCashTransactionRepository flexCashTransactionRepository;

    public FlexCashTransactionService(FlexCashTransactionRepository flexCashTransactionRepository) {
        this.flexCashTransactionRepository = flexCashTransactionRepository;
    }

    /**
     * Parses IBKR Cash Transactions CSV and persists to database using upsert logic.
     *
     * Required Columns:
     * - ClientAccountID: Account identifier
     * - CurrencyPrimary: Currency code
     * - Amount: Transaction amount
     * - Type: Transaction type
     * - TransactionID: Natural key for upsert
     *
     * @param csv the CSV data as a string (complete file content)
     * @return count in format "saved/updated" (e.g., "40/10" = 40 new, 10 updated)
     * @throws IOException if CSV parsing fails
     */
    @Transactional
    public String saveCSV(String csv) throws IOException {
        int savedCount = 0;
        int updatedCount = 0;

        try (CSVParser csvRecords = parse(csv,
                CSVFormat.Builder.create()
                        .setHeader()
                        .setSkipHeaderRecord(true)
                        .setIgnoreHeaderCase(true)
                        .setTrim(true)
                        .get())) {

            for (CSVRecord csvRecord : csvRecords) {
                try {
                    // Parse required fields
                    String account = csvRecord.get("ClientAccountID");
                    String currency = csvRecord.get("CurrencyPrimary");
                    String transactionId = csvRecord.get("TransactionID");
                    String amountStr = csvRecord.get("Amount");
                    String type = csvRecord.get("Type");

                    if (transactionId == null || transactionId.isEmpty()) {
                        log.warn("Skipping record #{}: missing TransactionID", csvRecord.getRecordNumber());
                        continue;
                    }

                    Double amount = (amountStr == null || amountStr.isEmpty()) ? null : Double.parseDouble(amountStr.trim());

                    // UPSERT LOGIC: Check if transaction already exists
                    FlexCashTransactionEntity entity = flexCashTransactionRepository.findByTransactionId(transactionId);
                    boolean isNew = (entity == null);
                    if (isNew) {
                        entity = new FlexCashTransactionEntity();
                        entity.setTransactionId(transactionId);
                    }

                    // Always update all fields (upsert behavior)
                    entity.setAccount(account);
                    entity.setCurrency(currency);
                    entity.setAmount(amount);
                    entity.setType(type);

                    entity.setAccountAlias(getStringOrNull(csvRecord, "AccountAlias"));
                    entity.setFxRateToBase(parseDoubleOrNull(csvRecord, "FXRateToBase"));
                    entity.setAssetClass(getStringOrNull(csvRecord, "AssetClass"));
                    entity.setSubCategory(getStringOrNull(csvRecord, "SubCategory"));
                    entity.setSymbol(getStringOrNull(csvRecord, "Symbol"));
                    entity.setDescription(getStringOrNull(csvRecord, "Description"));
                    entity.setConid(parseLongOrNull(csvRecord, "Conid"));
                    entity.setSecurityId(getStringOrNull(csvRecord, "SecurityID"));
                    entity.setSecurityIdType(getStringOrNull(csvRecord, "SecurityIDType"));
                    entity.setCusip(getStringOrNull(csvRecord, "CUSIP"));
                    entity.setIsin(getStringOrNull(csvRecord, "ISIN"));
                    entity.setFigi(getStringOrNull(csvRecord, "FIGI"));
                    entity.setSedol(getStringOrNull(csvRecord, "SEDOL"));
                    entity.setMultiplier(parseDoubleOrNull(csvRecord, "Multiplier"));
                    entity.setStrike(parseDoubleOrNull(csvRecord, "Strike"));
                    entity.setExpirationDate(parseDateOrNull(csvRecord, "Expiry"));
                    entity.setPutCall(getStringOrNull(csvRecord, "Put/Call"));
                    entity.setPrincipalAdjustFactor(parseDoubleOrNull(csvRecord, "PrincipalAdjustFactor"));
                    entity.setReportDate(parseDateOrNull(csvRecord, "ReportDate"));
                    entity.setDateTime(parseLocalDateTimeOrNull(csvRecord, "Date/Time"));
                    entity.setTradeId(getStringOrNull(csvRecord, "TradeID"));
                    entity.setOrderId(getStringOrNull(csvRecord, "OrderID"));
                    entity.setListingExchange(getStringOrNull(csvRecord, "ListingExchange"));
                    entity.setUnderlyingConid(parseLongOrNull(csvRecord, "UnderlyingConid"));
                    entity.setUnderlyingSymbol(getStringOrNull(csvRecord, "UnderlyingSymbol"));
                    entity.setUnderlyingSecurityId(getStringOrNull(csvRecord, "UnderlyingSecurityID"));
                    entity.setUnderlyingListingExchange(getStringOrNull(csvRecord, "UnderlyingListingExchange"));
                    entity.setIssuer(getStringOrNull(csvRecord, "Issuer"));
                    entity.setCode(getStringOrNull(csvRecord, "Code"));
                    entity.setLevelOfDetail(getStringOrNull(csvRecord, "LevelOfDetail"));

                    flexCashTransactionRepository.save(entity);

                    if (isNew) {
                        savedCount++;
                    } else {
                        updatedCount++;
                    }

                } catch (Exception e) {
                    log.error("Error processing CSV record #{}: {}", csvRecord.getRecordNumber(), e.getMessage(), e);
                    throw new RuntimeException("Failed to parse record " + csvRecord.getRecordNumber(), e);
                }
            }

            log.info("FlexCashTransactionService.saveCSV() completed: {} saved, {} updated", savedCount, updatedCount);
            return savedCount + "/" + updatedCount;

        } catch (IOException e) {
            log.error("CSV parsing error: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to parse CSV", e);
        }
    }

    private Double parseDoubleOrNull(CSVRecord record, String fieldName) {
        try {
            String value = record.get(fieldName);
            if (value == null || value.isEmpty()) {
                return null;
            }
            return Double.parseDouble(value.trim());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private LocalDate parseDateOrNull(CSVRecord record, String fieldName) {
        try {
            String value = record.get(fieldName);
            if (value == null || value.isEmpty()) {
                return null;
            }
            return LocalDate.parse(value.trim());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private Long parseLongOrNull(CSVRecord record, String fieldName) {
        try {
            String value = record.get(fieldName);
            if (value == null || value.isEmpty()) {
                return null;
            }
            return Long.parseLong(value.trim());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private String getStringOrNull(CSVRecord record, String fieldName) {
        try {
            String value = record.get(fieldName);
            if (value == null || value.isEmpty()) {
                return null;
            }
            String trimmed = value.trim();
            return trimmed.isEmpty() ? null : trimmed;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private LocalDateTime parseLocalDateTimeOrNull(CSVRecord record, String fieldName) {
        try {
            String value = record.get(fieldName);
            if (value == null || value.isEmpty()) {
                return null;
            }
            String trimmed = value.trim();
            if (trimmed.isEmpty()) {
                return null;
            }
            // IBKR sends a bare date for entries without a time of day: stored as midnight
            if (trimmed.length() == 10) {
                return LocalDate.parse(trimmed).atStartOfDay();
            }
            if (trimmed.indexOf(';') >= 0) {
                return LocalDateTime.parse(trimmed, FLEX_DATE_TIME);
            }
            try {
                return LocalDateTime.parse(trimmed, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
            } catch (Exception e) {
                return LocalDateTime.parse(trimmed, DateTimeFormatter.ISO_LOCAL_DATE_TIME);
            }
        } catch (IllegalArgumentException e) {
            return null;
        } catch (Exception e) {
            log.warn("Failed to parse LocalDateTime from field '{}': {}", fieldName, e.getMessage());
            return null;
        }
    }
}
