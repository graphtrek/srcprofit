package co.grtk.srcprofit.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Stock (STK) execution from the IBKR Flex Trades report.
 *
 * The report carries no transaction id, so there is no natural key: identical fills are legitimate
 * and deduplication is count based, see StockTradeService.
 */
@Entity
@Table(name = "STOCK_TRADE",
        indexes = {
                @Index(name = "st_conid_idx", columnList = "conid"),
                @Index(name = "st_symbol_idx", columnList = "symbol")
        })
public class StockTradeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String account;

    @Column(nullable = false)
    private Long conid;

    @Column(nullable = false, length = 50)
    private String symbol;

    @Column(nullable = false)
    private LocalDate tradeDate;

    /** Signed: positive for buys, negative for sells. */
    @Column(nullable = false, precision = 19, scale = 6)
    private BigDecimal quantity;

    @Column(nullable = false, precision = 19, scale = 6)
    private BigDecimal tradePrice;

    /** Signed cash flow including commission: negative for buys. */
    @Column(nullable = false, precision = 19, scale = 6)
    private BigDecimal netCash;

    /** IBKR's FIFO result of a sell; null if the report does not carry it. */
    @Column(precision = 19, scale = 6)
    private BigDecimal realizedPnl;

    public BigDecimal getRealizedPnl() { return realizedPnl; }
    public void setRealizedPnl(BigDecimal realizedPnl) { this.realizedPnl = realizedPnl; }
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getAccount() { return account; }
    public void setAccount(String account) { this.account = account; }
    public Long getConid() { return conid; }
    public void setConid(Long conid) { this.conid = conid; }
    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }
    public LocalDate getTradeDate() { return tradeDate; }
    public void setTradeDate(LocalDate tradeDate) { this.tradeDate = tradeDate; }
    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
    public BigDecimal getTradePrice() { return tradePrice; }
    public void setTradePrice(BigDecimal tradePrice) { this.tradePrice = tradePrice; }
    public BigDecimal getNetCash() { return netCash; }
    public void setNetCash(BigDecimal netCash) { this.netCash = netCash; }
}
