package co.grtk.srcprofit.service;

import co.grtk.srcprofit.entity.StockTradeEntity;
import co.grtk.srcprofit.repository.StockTradeRepository;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.apache.commons.csv.CSVParser.parse;

/** Persists the STK rows of the IBKR Flex Trades report (options are handled by OptionService). */
@Service
public class StockTradeService {
    private static final Logger log = LoggerFactory.getLogger(StockTradeService.class);

    private final StockTradeRepository stockTradeRepository;

    public StockTradeService(StockTradeRepository stockTradeRepository) {
        this.stockTradeRepository = stockTradeRepository;
    }

    private record Key(Long conid, LocalDate tradeDate, BigDecimal quantity, BigDecimal tradePrice, BigDecimal netCash) {}

    /**
     * Saves the stock trades that are not stored yet. Of N identical rows in the report,
     * only as many are inserted as are missing from the database.
     *
     * @return number of inserted trades
     */
    @Transactional
    public int saveCSV(String csv) {
        Map<Key, List<StockTradeEntity>> incoming = new LinkedHashMap<>();
        try (CSVParser records = parse(csv,
                CSVFormat.Builder.create()
                        .setHeader()
                        .setSkipHeaderRecord(true)
                        .setIgnoreHeaderCase(true)
                        .setTrim(true)
                        .get())) {
            for (CSVRecord record : records) {
                try {
                    if (!"STK".equals(record.get("AssetClass"))) {
                        continue;
                    }
                    StockTradeEntity trade = toEntity(record);
                    incoming.computeIfAbsent(keyOf(trade), k -> new ArrayList<>()).add(trade);
                } catch (RuntimeException e) {
                    log.error("Stock trade CSV record #{} skipped: {}", record.getRecordNumber(), e.getMessage(), e);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to parse stock trades CSV", e);
        }

        int saved = 0;
        for (Map.Entry<Key, List<StockTradeEntity>> entry : incoming.entrySet()) {
            List<StockTradeEntity> stored = stockTradeRepository.findByConid(entry.getKey().conid()).stream()
                    .filter(trade -> keyOf(trade).equals(entry.getKey()))
                    .toList();
            // Rows stored before the realized result was imported get it on the next import
            for (StockTradeEntity trade : stored) {
                if (trade.getRealizedPnl() == null) {
                    trade.setRealizedPnl(entry.getValue().get(0).getRealizedPnl());
                }
            }
            for (int i = stored.size(); i < entry.getValue().size(); i++) {
                stockTradeRepository.save(entry.getValue().get(i));
                saved++;
            }
        }
        log.info("Stock trades import: {} new", saved);
        return saved;
    }

    private StockTradeEntity toEntity(CSVRecord record) {
        StockTradeEntity trade = new StockTradeEntity();
        trade.setAccount(record.get("ClientAccountID"));
        trade.setConid(Long.parseLong(record.get("Conid")));
        trade.setSymbol(record.get("Symbol"));
        trade.setTradeDate(LocalDate.parse(record.get("TradeDate")));
        trade.setQuantity(decimal(record.get("Quantity")));
        trade.setTradePrice(decimal(record.get("TradePrice")));
        trade.setNetCash(decimal(record.get("NetCash")));
        if (record.isMapped("FifoPnlRealized") && !record.get("FifoPnlRealized").isEmpty()) {
            trade.setRealizedPnl(decimal(record.get("FifoPnlRealized")));
        }
        return trade;
    }

    private static BigDecimal decimal(String value) {
        return new BigDecimal(value).setScale(6, RoundingMode.HALF_UP);
    }

    private static Key keyOf(StockTradeEntity trade) {
        return new Key(trade.getConid(), trade.getTradeDate(),
                trade.getQuantity().setScale(6, RoundingMode.HALF_UP),
                trade.getTradePrice().setScale(6, RoundingMode.HALF_UP),
                trade.getNetCash().setScale(6, RoundingMode.HALF_UP));
    }
}
