package co.grtk.srcprofit.service;

import co.grtk.srcprofit.dto.CashFlowDto;
import co.grtk.srcprofit.dto.ChartDataDto;
import co.grtk.srcprofit.dto.CostBasisPeriod;
import co.grtk.srcprofit.dto.NetAssetValueDto;
import co.grtk.srcprofit.dto.PositionDto;
import co.grtk.srcprofit.dto.PeriodResultDto;
import co.grtk.srcprofit.entity.FlexCashTransactionEntity;
import co.grtk.srcprofit.entity.NetAssetValueEntity;
import co.grtk.srcprofit.mapper.Interval;
import co.grtk.srcprofit.repository.FlexCashTransactionRepository;
import co.grtk.srcprofit.repository.NetAssetValueRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.transaction.Transactional;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

import static co.grtk.srcprofit.mapper.MapperUtils.parseDouble;
import static co.grtk.srcprofit.mapper.MapperUtils.round2Digits;
import static org.apache.commons.csv.CSVParser.parse;

@Service
public class NetAssetValueService {
    private static final Logger log = LoggerFactory.getLogger(NetAssetValueService.class);
    private static final String DEPOSITS = "Deposits/Withdrawals";
    private static final Set<String> DIVIDEND_TYPES = Set.of("Dividends", "Payment In Lieu Of Dividends");

    private final NetAssetValueRepository netAssetValueRepository;
    private final ObjectMapper objectMapper;
    private final FlexCashTransactionRepository flexCashTransactionRepository;

    public NetAssetValueService(NetAssetValueRepository netAssetValueRepository, ObjectMapper objectMapper,
                                FlexCashTransactionRepository flexCashTransactionRepository) {
        this.netAssetValueRepository = netAssetValueRepository;
        this.flexCashTransactionRepository = flexCashTransactionRepository;
        this.objectMapper = objectMapper;
    }

    public NetAssetValueDto loadLatestNetAssetValue() {
        NetAssetValueEntity netAssetValueEntity = netAssetValueRepository.findTopByOrderByReportDateDesc();
        if (netAssetValueEntity == null)
            return null;
        return objectMapper.convertValue(netAssetValueEntity, NetAssetValueDto.class);
    }

    public List<NetAssetValueDto> loadAllNetAssetValues() {
        List<NetAssetValueDto> navList = new java.util.ArrayList<>(netAssetValueRepository
                .findAll()
                .stream()
                .map(nav -> objectMapper.convertValue(nav, NetAssetValueDto.class))
                .toList());
        navList.sort(Comparator.comparing(NetAssetValueDto::getReportDate));
        return navList;
    }

    /**
     * All net asset values with return and premium yield, both measured from the first report date.
     * <p>
     * The return is time-weighted: each period's return is (value - deposits) / previous value, and
     * the periods are chained, so deposits and withdrawals do not count as profit or loss.
     * It is left empty from the first period that cannot be calculated.
     *
     * @param cumulativePremiums premium collected up to each trade date
     */
    public List<NetAssetValueDto> loadPerformance(Map<LocalDate, BigDecimal> cumulativePremiums) {
        List<NetAssetValueDto> navs = loadAllNetAssetValues();
        if (navs.isEmpty()) {
            return navs;
        }
        NavigableMap<LocalDate, BigDecimal> premiums = new TreeMap<>(cumulativePremiums);
        List<FlexCashTransactionEntity> deposits = flexCashTransactionRepository.findByType(DEPOSITS)
                .stream()
                .filter(NetAssetValueService::isDeposit)
                .toList();

        LocalDate start = navs.getFirst().getReportDate();
        BigDecimal navSum = BigDecimal.ZERO;
        BigDecimal growth = BigDecimal.ONE;
        NetAssetValueDto previous = null;
        int count = 0;
        for (NetAssetValueDto nav : navs) {
            BigDecimal total = BigDecimal.valueOf(nav.getTotal());
            navSum = navSum.add(total);
            BigDecimal averageNav = navSum.divide(BigDecimal.valueOf(++count), 2, RoundingMode.HALF_UP);
            nav.setAverageNav(averageNav);

            Map.Entry<LocalDate, BigDecimal> premium = premiums.floorEntry(nav.getReportDate());
            if (premium != null) {
                nav.setDailyPremium(premium.getValue().doubleValue());
                if (averageNav.signum() > 0) {
                    nav.setPremiumYield(premium.getValue().multiply(BigDecimal.valueOf(100))
                            .divide(averageNav, 2, RoundingMode.HALF_UP));
                }
            }

            if (previous != null && growth != null) {
                growth = chain(growth, previous, nav, deposits);
            }
            if (growth != null) {
                nav.setRoi(percent(growth));
                long days = ChronoUnit.DAYS.between(start, nav.getReportDate());
                // Projecting less than a year would exaggerate short term swings
                if (days >= 365 && growth.signum() > 0) {
                    nav.setAnnualizedRoi(percent(BigDecimal.valueOf(Math.pow(growth.doubleValue(), 365.0 / days))));
                }
            }
            previous = nav;
        }
        return navs;
    }

    /** Growth factor extended by the period ending at nav, or null if it cannot be calculated. */
    private static BigDecimal chain(BigDecimal growth, NetAssetValueDto previous, NetAssetValueDto nav,
                                    List<FlexCashTransactionEntity> deposits) {
        BigDecimal previousTotal = BigDecimal.valueOf(previous.getTotal());
        BigDecimal value = BigDecimal.valueOf(nav.getTotal());
        if (previousTotal.signum() <= 0) {
            return null;
        }
        for (FlexCashTransactionEntity deposit : deposits) {
            if (!deposit.getReportDate().isAfter(previous.getReportDate())
                    || deposit.getReportDate().isAfter(nav.getReportDate())) {
                continue;
            }
            BigDecimal amount = toUsd(deposit);
            if (amount == null) {
                return null;
            }
            value = value.subtract(amount);
        }
        return growth.multiply(value.divide(previousTotal, MathContext.DECIMAL64), MathContext.DECIMAL64);
    }

    /** IBKR books commission corrections as deposits too, those are part of the result. */
    private static boolean isDeposit(FlexCashTransactionEntity c) {
        return DEPOSITS.equals(c.getType()) && c.getReportDate() != null && c.getAmount() != null
                && (c.getDescription() == null || !c.getDescription().startsWith("ADJUSTMENT"));
    }

    /** Amount in the base currency, or null if a foreign currency item has no rate. */
    private static BigDecimal toUsd(FlexCashTransactionEntity c) {
        BigDecimal amount = BigDecimal.valueOf(c.getAmount());
        if ("USD".equals(c.getCurrency())) {
            return amount;
        }
        return c.getFxRateToBase() == null ? null : amount.multiply(BigDecimal.valueOf(c.getFxRateToBase()));
    }

    /**
     * Result of a period ending at the latest report: from the last value before the period (or the first
     * known one) to the latest value, less deposits and withdrawals.
     *
     * @return null if there is no report or a deposit has no FX rate
     */
    public PeriodResultDto periodResult(CostBasisPeriod period) {
        NetAssetValueEntity end = netAssetValueRepository.findTopByOrderByReportDateDesc();
        if (end == null || end.getTotal() == null) {
            return null;
        }
        LocalDate from = period.start(end.getReportDate());
        NetAssetValueEntity start = from == null ? null
                : netAssetValueRepository.findTopByReportDateBeforeOrderByReportDateDesc(from);
        if (start == null) {
            start = netAssetValueRepository.findTopByOrderByReportDateAsc();
        }
        if (start == null || start.getTotal() == null) {
            return null;
        }

        BigDecimal deposits = BigDecimal.ZERO;
        for (FlexCashTransactionEntity c : flexCashTransactionRepository.findAll()) {
            LocalDate date = c.getReportDate();
            if (date == null || c.getAmount() == null || !isDeposit(c)
                    || !date.isAfter(start.getReportDate()) || date.isAfter(end.getReportDate())) {
                continue;
            }
            BigDecimal amount = toUsd(c);
            if (amount == null) {
                return null;
            }
            deposits = deposits.add(amount);
        }

        BigDecimal startValue = money(BigDecimal.valueOf(start.getTotal()));
        BigDecimal endValue = money(BigDecimal.valueOf(end.getTotal()));
        return new PeriodResultDto(start.getReportDate(), startValue, end.getReportDate(), endValue,
                money(deposits), money(endValue.subtract(startValue).subtract(deposits)));
    }

    /**
     * Deposits, dividends and interest of the period, with running totals on the given report dates.
     * Foreign currency items without a rate are left out.
     */
    private CashFlowDto cashFlows(LocalDate startDate, LocalDate endDate, Collection<LocalDate> reportDates) {
        NavigableMap<LocalDate, BigDecimal> deposits = new TreeMap<>();
        NavigableMap<LocalDate, BigDecimal> dividends = new TreeMap<>();
        NavigableMap<LocalDate, BigDecimal> interest = new TreeMap<>();
        BigDecimal paidIn = BigDecimal.ZERO;
        BigDecimal takenOut = BigDecimal.ZERO;

        for (FlexCashTransactionEntity c : flexCashTransactionRepository.findAll()) {
            LocalDate date = c.getReportDate();
            if (date == null || c.getAmount() == null || c.getType() == null
                    || startDate != null && (date.isBefore(startDate) || date.isAfter(endDate))) {
                continue;
            }
            BigDecimal amount = toUsd(c);
            if (amount == null) {
                log.warn("No FX rate for cash transaction {}, left out of the dashboard", c.getTransactionId());
                continue;
            }
            if (isDeposit(c)) {
                deposits.merge(date, amount, BigDecimal::add);
                if (amount.signum() > 0) {
                    paidIn = paidIn.add(amount);
                } else {
                    takenOut = takenOut.add(amount);
                }
            } else if (DIVIDEND_TYPES.contains(c.getType())) {
                dividends.merge(date, amount, BigDecimal::add);
            } else if (c.getType().startsWith("Broker Interest")) {
                interest.merge(date, amount, BigDecimal::add);
            } else if ("Withholding Tax".equals(c.getType())) {
                // The tax type covers both, only the description tells what was taxed
                boolean onInterest = c.getDescription() != null && c.getDescription().contains(" INT ");
                (onInterest ? interest : dividends).merge(date, amount, BigDecimal::add);
            }
        }

        return new CashFlowDto(runningTotal(deposits, reportDates), runningTotal(dividends, reportDates),
                runningTotal(interest, reportDates), money(paidIn), money(takenOut),
                money(sum(dividends.values())), money(sum(interest.values())));
    }

    private static Map<LocalDate, BigDecimal> runningTotal(NavigableMap<LocalDate, BigDecimal> amounts,
                                                           Collection<LocalDate> reportDates) {
        return reportDates.stream().collect(Collectors.toMap(
                date -> date, date -> money(sum(amounts.headMap(date, true).values()))));
    }

    private static BigDecimal sum(Collection<BigDecimal> values) {
        return values.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal percent(BigDecimal growth) {
        return growth.subtract(BigDecimal.ONE).movePointRight(2).setScale(2, RoundingMode.HALF_UP);
    }

    public void getDailyNav(ChartDataDto chartDataDto) {
        if (Interval.ALL.equals(chartDataDto.getInterval())) {
            List<NetAssetValueEntity> navs =  netAssetValueRepository.findAll();
            chartDataDto.setDailyTotal(getDailyTotal(navs));
            chartDataDto.setDailyCash(getDailyCash(navs));
            chartDataDto.setDailyStock(getDailyStock(navs));
            chartDataDto.setDailyOptions(getDailyOptions(navs));
        } else {
            List<NetAssetValueEntity> navs =
                    netAssetValueRepository.findBetweenDates(chartDataDto.getStartDate(), chartDataDto.getEndDate());
            chartDataDto.setDailyTotal(getDailyTotal(navs));
            chartDataDto.setDailyCash(getDailyCash(navs));
            chartDataDto.setDailyStock(getDailyStock(navs));
            chartDataDto.setDailyOptions(getDailyOptions(navs));
        }
        chartDataDto.setCashFlows(cashFlows(chartDataDto.getStartDate(), chartDataDto.getEndDate(),
                chartDataDto.getDailyTotal().keySet()));
    }

    private Map<LocalDate, BigDecimal> getDailyTotal(List<NetAssetValueEntity> navs) {
        return navs.stream()
                .collect(Collectors.groupingBy(
                        NetAssetValueEntity::getReportDate,
                        Collectors.reducing(
                                BigDecimal.ZERO,
                                nav -> BigDecimal.valueOf(nav.getTotal()),
                                BigDecimal::add
                        )
                ));
    }

    private Map<LocalDate, BigDecimal> getDailyCash(List<NetAssetValueEntity> navs) {
        return navs.stream()
                .collect(Collectors.groupingBy(
                        NetAssetValueEntity::getReportDate,
                        Collectors.reducing(
                                BigDecimal.ZERO,
                                nav -> BigDecimal.valueOf(nav.getCash()),
                                BigDecimal::add
                        )
                ));
    }


    private Map<LocalDate, BigDecimal> getDailyStock(List<NetAssetValueEntity> navs) {
        return navs.stream()
                .collect(Collectors.groupingBy(
                        NetAssetValueEntity::getReportDate,
                        Collectors.reducing(
                                BigDecimal.ZERO,
                                nav -> BigDecimal.valueOf(nav.getStock()),
                                BigDecimal::add
                        )
                ));
    }

    private Map<LocalDate, BigDecimal> getDailyOptions(List<NetAssetValueEntity> navs) {
        return navs.stream()
                .collect(Collectors.groupingBy(
                        NetAssetValueEntity::getReportDate,
                        Collectors.reducing(
                                BigDecimal.ZERO,
                                nav -> BigDecimal.valueOf(nav.getOptions()),
                                BigDecimal::add
                        )
                ));
    }

    @Transactional
    public int saveCSV(String csv) throws IOException {
        int rowCount = 0;
        try (CSVParser csvRecords = parse(csv,
                CSVFormat.Builder.create()
                        .setHeader()                   // első sor fejléc
                        .setSkipHeaderRecord(true)    // ne olvassa be újra a fejlécet
                        .setIgnoreHeaderCase(true)    // fejlécmezők kis/nagybetű érzéketlenek
                        .setTrim(true)                // whitespace-ek levágása
                        .get())) {

            for (CSVRecord csvRecord : csvRecords) {
                String account = csvRecord.get("ClientAccountID");
                LocalDate reportDate = LocalDate.parse(csvRecord.get("reportDate"));
                Double total = 0.0;
                if(csvRecords.getHeaderMap().get("total") != null)
                    total = parseDouble(csvRecord.get("total"),0.0);

                NetAssetValueEntity netAssetValueEntity = netAssetValueRepository.findByReportDate(reportDate);
                if (netAssetValueEntity == null) {
                    Double cash = Double.parseDouble(csvRecord.get("cash"));
                    Double stock = Double.parseDouble(csvRecord.get("stock"));
                    Double options = Double.parseDouble(csvRecord.get("options"));
                    Double dividendAccruals = Double.parseDouble(csvRecord.get("dividendAccruals"));
                    Double interestAccruals = Double.parseDouble(csvRecord.get("interestAccruals"));

                    netAssetValueEntity = new NetAssetValueEntity();
                    netAssetValueEntity.setAccount(account);
                    netAssetValueEntity.setReportDate(reportDate);
                    netAssetValueEntity.setCash(round2Digits(cash));
                    netAssetValueEntity.setStock(round2Digits(stock));
                    netAssetValueEntity.setOptions(round2Digits(options));
                    netAssetValueEntity.setDividendAccruals(round2Digits(dividendAccruals));
                    netAssetValueEntity.setInterestAccruals(round2Digits(interestAccruals));
                    netAssetValueEntity.setTotal(round2Digits(total));
                    netAssetValueRepository.save(netAssetValueEntity);
                    rowCount++;
                }
            }
        }
        return rowCount;
    }
}
