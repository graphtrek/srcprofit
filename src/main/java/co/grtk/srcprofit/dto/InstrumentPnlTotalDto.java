package co.grtk.srcprofit.dto;

import java.math.BigDecimal;

/** Sums of the P&L columns of the instruments page. */
public record InstrumentPnlTotalDto(BigDecimal optionRealized, BigDecimal optionUnrealized,
                                    BigDecimal stockRealized, BigDecimal stockUnrealized) {}
