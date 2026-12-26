package co.grtk.srcprofit.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public class FlexCashTransactionDto {
    Long id;
    LocalDate reportDate;
    String type;
    Double amount;
    String currency;
    String description;
    String symbol;
    Double fxRateToBase;

    public String getReportDateStr() {
        return reportDate != null ? reportDate.toString() : "";
    }

    public String getAmountFormatted() {
        return amount != null ? String.format("%,.2f", amount) : "";
    }

    /** Amount in USD, the base currency; null if a foreign currency item has no rate. */
    public BigDecimal getAmountUsd() {
        if (amount == null) {
            return null;
        }
        if ("USD".equals(currency)) {
            return BigDecimal.valueOf(amount);
        }
        return fxRateToBase == null ? null : BigDecimal.valueOf(amount).multiply(BigDecimal.valueOf(fxRateToBase));
    }

    public Double getFxRateToBase() {
        return fxRateToBase;
    }

    public void setFxRateToBase(Double fxRateToBase) {
        this.fxRateToBase = fxRateToBase;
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

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public Double getAmount() {
        return amount;
    }

    public void setAmount(Double amount) {
        this.amount = amount;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getSymbol() {
        return symbol;
    }

    public void setSymbol(String symbol) {
        this.symbol = symbol;
    }

    @Override
    public String toString() {
        return "FlexCashTransactionDto{" +
                "id=" + id +
                ", reportDate=" + reportDate +
                ", type='" + type + '\'' +
                ", amount=" + amount +
                ", currency='" + currency + '\'' +
                ", description='" + description + '\'' +
                ", symbol='" + symbol + '\'' +
                '}';
    }
}
