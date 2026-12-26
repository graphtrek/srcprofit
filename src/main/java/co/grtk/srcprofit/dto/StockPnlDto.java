package co.grtk.srcprofit.dto;

import java.math.BigDecimal;

/** Stock result of one symbol; unrealized is null if no shares are held or there is no price. */
public record StockPnlDto(BigDecimal realized, BigDecimal unrealized) {}
