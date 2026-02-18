package co.grtk.srcprofit.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Entity representing a cash transaction record from IBKR Flex Report.
 *
 * Cash transactions include dividends, interest, fees, withholding tax, etc.
 * Each transaction is uniquely identified by transactionId (IBKR TransactionID).
 *
 * Upsert behavior: On re-import, existing transactions are updated (not inserted again).
 * Natural key: transactionId (unique constraint enforced)
 *
 * CSV Source: IBKR Flex Report - Cash Transactions
 *
 * @see FlexCashTransactionRepository for query methods
 * @see FlexCashTransactionService for CSV parsing and persistence
 */
@Entity
@Table(name = "FLEX_CASH_TRX",
    indexes = {
        @Index(name = "fct_transaction_id_idx", columnList = "transactionId", unique = true),
        @Index(name = "fct_account_idx", columnList = "account"),
        @Index(name = "fct_report_date_idx", columnList = "reportDate"),
        @Index(name = "fct_type_idx", columnList = "type")
    })
public class FlexCashTransactionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * IBKR Transaction ID - Natural key for upsert.
     * Populated from CSV column: TransactionID
     */
    @Column(nullable = false, unique = true, length = 50)
    private String transactionId;

    /**
     * Account identifier from IBKR.
     * Populated from CSV column: ClientAccountID
     */
    @Column(nullable = false, length = 50)
    private String account;

    /**
     * Account alias (friendly name) if configured.
     * Populated from CSV column: AccountAlias
     */
    @Column(length = 100)
    private String accountAlias;

    /**
     * Currency code (USD, EUR, HUF, etc.)
     * Populated from CSV column: CurrencyPrimary
     */
    @Column(nullable = false, length = 10)
    private String currency;

    /**
     * Currency conversion rate from asset currency to base currency.
     * Populated from CSV column: FXRateToBase
     */
    @Column
    private Double fxRateToBase;

    /**
     * Asset class (STK, OPT, CASH, etc.)
     * Populated from CSV column: AssetClass
     */
    @Column(length = 20)
    private String assetClass;

    /**
     * Additional asset subcategory classification.
     * Populated from CSV column: SubCategory
     */
    @Column(length = 50)
    private String subCategory;

    /**
     * Symbol or ticker.
     * Populated from CSV column: Symbol
     */
    @Column(length = 50)
    private String symbol;

    /**
     * Full description of the transaction.
     * Populated from CSV column: Description
     */
    @Column(length = 500)
    private String description;

    /**
     * IBKR Contract ID.
     * Populated from CSV column: Conid
     */
    @Column
    private Long conid;

    /**
     * Security identifier code.
     * Populated from CSV column: SecurityID
     */
    @Column(length = 50)
    private String securityId;

    /**
     * Category of the security identifier.
     * Populated from CSV column: SecurityIDType
     */
    @Column(length = 20)
    private String securityIdType;

    /**
     * CUSIP identifier.
     * Populated from CSV column: CUSIP
     */
    @Column(length = 50)
    private String cusip;

    /**
     * ISIN identifier.
     * Populated from CSV column: ISIN
     */
    @Column(length = 50)
    private String isin;

    /**
     * FIGI (Financial Instrument Global Identifier).
     * Populated from CSV column: FIGI
     */
    @Column(length = 50)
    private String figi;

    /**
     * SEDOL identifier.
     * Populated from CSV column: SEDOL
     */
    @Column(length = 50)
    private String sedol;

    /**
     * Contract multiplier.
     * Populated from CSV column: Multiplier
     */
    @Column
    private Double multiplier;

    /**
     * Strike price (for options).
     * Populated from CSV column: Strike
     */
    @Column
    private Double strike;

    /**
     * Expiration date (for options).
     * Populated from CSV column: Expiry
     */
    @Column
    private LocalDate expirationDate;

    /**
     * Put/Call indicator.
     * Populated from CSV column: Put/Call
     */
    @Column(length = 1)
    private String putCall;

    /**
     * Principal adjustment factor.
     * Populated from CSV column: PrincipalAdjustFactor
     */
    @Column
    private Double principalAdjustFactor;

    /**
     * Report date (when IBKR generated the report).
     * Populated from CSV column: ReportDate
     */
    @Column
    private LocalDate reportDate;

    /**
     * Date and time of the transaction.
     * Populated from CSV column: Date/Time
     */
    @Column
    private LocalDateTime dateTime;

    /**
     * Transaction amount (positive = credit, negative = debit).
     * Populated from CSV column: Amount
     */
    @Column(nullable = false)
    private Double amount;

    /**
     * Transaction type (e.g., "Dividends", "Withholding Tax", "Interest").
     * Populated from CSV column: Type
     */
    @Column(nullable = false, length = 100)
    private String type;

    /**
     * Trade ID associated with this transaction.
     * Populated from CSV column: TradeID
     */
    @Column(length = 50)
    private String tradeId;

    /**
     * Order ID associated with this transaction.
     * Populated from CSV column: OrderID
     */
    @Column(length = 50)
    private String orderId;

    /**
     * Exchange where the instrument is listed.
     * Populated from CSV column: ListingExchange
     */
    @Column(length = 50)
    private String listingExchange;

    /**
     * Underlying contract ID (for derivatives).
     * Populated from CSV column: UnderlyingConid
     */
    @Column
    private Long underlyingConid;

    /**
     * Underlying symbol (for derivatives).
     * Populated from CSV column: UnderlyingSymbol
     */
    @Column(length = 50)
    private String underlyingSymbol;

    /**
     * Underlying security ID.
     * Populated from CSV column: UnderlyingSecurityID
     */
    @Column(length = 50)
    private String underlyingSecurityId;

    /**
     * Exchange listing for the underlying instrument.
     * Populated from CSV column: UnderlyingListingExchange
     */
    @Column(length = 50)
    private String underlyingListingExchange;

    /**
     * Issuer name.
     * Populated from CSV column: Issuer
     */
    @Column(length = 200)
    private String issuer;

    /**
     * Code abbreviations.
     * Populated from CSV column: Code
     */
    @Column(length = 50)
    private String code;

    /**
     * Level of detail (e.g., "DETAIL", "SUMMARY").
     * Populated from CSV column: LevelOfDetail
     */
    @Column(length = 50)
    private String levelOfDetail;

    /**
     * Last update timestamp (managed by Hibernate).
     */
    @UpdateTimestamp
    @Column
    private LocalDateTime updatedAt;

    // --- GETTERS AND SETTERS ---

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTransactionId() { return transactionId; }
    public void setTransactionId(String transactionId) { this.transactionId = transactionId; }

    public String getAccount() { return account; }
    public void setAccount(String account) { this.account = account; }

    public String getAccountAlias() { return accountAlias; }
    public void setAccountAlias(String accountAlias) { this.accountAlias = accountAlias; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public Double getFxRateToBase() { return fxRateToBase; }
    public void setFxRateToBase(Double fxRateToBase) { this.fxRateToBase = fxRateToBase; }

    public String getAssetClass() { return assetClass; }
    public void setAssetClass(String assetClass) { this.assetClass = assetClass; }

    public String getSubCategory() { return subCategory; }
    public void setSubCategory(String subCategory) { this.subCategory = subCategory; }

    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public Long getConid() { return conid; }
    public void setConid(Long conid) { this.conid = conid; }

    public String getSecurityId() { return securityId; }
    public void setSecurityId(String securityId) { this.securityId = securityId; }

    public String getSecurityIdType() { return securityIdType; }
    public void setSecurityIdType(String securityIdType) { this.securityIdType = securityIdType; }

    public String getCusip() { return cusip; }
    public void setCusip(String cusip) { this.cusip = cusip; }

    public String getIsin() { return isin; }
    public void setIsin(String isin) { this.isin = isin; }

    public String getFigi() { return figi; }
    public void setFigi(String figi) { this.figi = figi; }

    public String getSedol() { return sedol; }
    public void setSedol(String sedol) { this.sedol = sedol; }

    public Double getMultiplier() { return multiplier; }
    public void setMultiplier(Double multiplier) { this.multiplier = multiplier; }

    public Double getStrike() { return strike; }
    public void setStrike(Double strike) { this.strike = strike; }

    public LocalDate getExpirationDate() { return expirationDate; }
    public void setExpirationDate(LocalDate expirationDate) { this.expirationDate = expirationDate; }

    public String getPutCall() { return putCall; }
    public void setPutCall(String putCall) { this.putCall = putCall; }

    public Double getPrincipalAdjustFactor() { return principalAdjustFactor; }
    public void setPrincipalAdjustFactor(Double principalAdjustFactor) { this.principalAdjustFactor = principalAdjustFactor; }

    public LocalDate getReportDate() { return reportDate; }
    public void setReportDate(LocalDate reportDate) { this.reportDate = reportDate; }

    public LocalDateTime getDateTime() { return dateTime; }
    public void setDateTime(LocalDateTime dateTime) { this.dateTime = dateTime; }

    public Double getAmount() { return amount; }
    public void setAmount(Double amount) { this.amount = amount; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getTradeId() { return tradeId; }
    public void setTradeId(String tradeId) { this.tradeId = tradeId; }

    public String getOrderId() { return orderId; }
    public void setOrderId(String orderId) { this.orderId = orderId; }

    public String getListingExchange() { return listingExchange; }
    public void setListingExchange(String listingExchange) { this.listingExchange = listingExchange; }

    public Long getUnderlyingConid() { return underlyingConid; }
    public void setUnderlyingConid(Long underlyingConid) { this.underlyingConid = underlyingConid; }

    public String getUnderlyingSymbol() { return underlyingSymbol; }
    public void setUnderlyingSymbol(String underlyingSymbol) { this.underlyingSymbol = underlyingSymbol; }

    public String getUnderlyingSecurityId() { return underlyingSecurityId; }
    public void setUnderlyingSecurityId(String underlyingSecurityId) { this.underlyingSecurityId = underlyingSecurityId; }

    public String getUnderlyingListingExchange() { return underlyingListingExchange; }
    public void setUnderlyingListingExchange(String underlyingListingExchange) { this.underlyingListingExchange = underlyingListingExchange; }

    public String getIssuer() { return issuer; }
    public void setIssuer(String issuer) { this.issuer = issuer; }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getLevelOfDetail() { return levelOfDetail; }
    public void setLevelOfDetail(String levelOfDetail) { this.levelOfDetail = levelOfDetail; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    @Override
    public String toString() {
        return "FlexCashTransactionEntity{" +
                "id=" + id +
                ", transactionId='" + transactionId + '\'' +
                ", account='" + account + '\'' +
                ", currency='" + currency + '\'' +
                ", amount=" + amount +
                ", type='" + type + '\'' +
                ", reportDate=" + reportDate +
                ", dateTime=" + dateTime +
                '}';
    }
}
