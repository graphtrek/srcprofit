package co.grtk.srcprofit.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import static co.grtk.srcprofit.mapper.MapperUtils.getLocalDateAsString;

public class NetAssetValueDto {
    Long id;
    LocalDate reportDate;
    Double cash;
    Double stock;
    Double options;
    Double total;
    Double dividendAccruals;
    Double interestAccruals;
    Double dailyPremium;
    /** Time-weighted return since the first report date, percent. */
    BigDecimal roi;
    /** roi projected to a year, percent; null during the first year. */
    BigDecimal annualizedRoi;
    /** Cumulative premium per average net asset value, percent. */
    BigDecimal premiumYield;
    BigDecimal averageNav;

    public String getReportDateStr() {
        return getLocalDateAsString(reportDate);
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public LocalDate getReportDate() {
        return reportDate;
    }

    public void setReportDate(LocalDate reportDate) {
        this.reportDate = reportDate;
    }

    public Double getCash() {
        return cash;
    }

    public void setCash(Double cash) {
        this.cash = cash;
    }

    public Double getStock() {
        return stock;
    }

    public void setStock(Double stock) {
        this.stock = stock;
    }

    public Double getOptions() {
        return options;
    }

    public void setOptions(Double options) {
        this.options = options;
    }

    public Double getTotal() {
        return total;
    }

    public void setTotal(Double total) {
        this.total = total;
    }

    public Double getDividendAccruals() {
        return dividendAccruals;
    }

    public void setDividendAccruals(Double dividendAccruals) {
        this.dividendAccruals = dividendAccruals;
    }

    public Double getInterestAccruals() {
        return interestAccruals;
    }

    public void setInterestAccruals(Double interestAccruals) {
        this.interestAccruals = interestAccruals;
    }

    public Double getDailyPremium() {
        return dailyPremium;
    }

    public void setDailyPremium(Double dailyPremium) {
        this.dailyPremium = dailyPremium;
    }

    public BigDecimal getRoi() {
        return roi;
    }

    public void setRoi(BigDecimal roi) {
        this.roi = roi;
    }

    public BigDecimal getAnnualizedRoi() {
        return annualizedRoi;
    }

    public void setAnnualizedRoi(BigDecimal annualizedRoi) {
        this.annualizedRoi = annualizedRoi;
    }

    public BigDecimal getPremiumYield() {
        return premiumYield;
    }

    public void setPremiumYield(BigDecimal premiumYield) {
        this.premiumYield = premiumYield;
    }

    public BigDecimal getAverageNav() {
        return averageNav;
    }

    public void setAverageNav(BigDecimal averageNav) {
        this.averageNav = averageNav;
    }

    @Override
    public String toString() {
        return "NetAssetValueDto{" +
                "id=" + id +
                ", reportDate=" + reportDate +
                ", cash=" + cash +
                ", stock=" + stock +
                ", option=" + options +
                ", total=" + total +
                ", dividendAccruals=" + dividendAccruals +
                ", interestAccruals=" + interestAccruals +
                '}';
    }
}
