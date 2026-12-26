package co.grtk.srcprofit.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** Response of the Alpaca historical stock bars endpoint. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record AlpacaBarsDto(Map<String, List<Bar>> bars) {

    /** Time (RFC-3339), open, high, low and close of one period. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Bar(String t, BigDecimal o, BigDecimal h, BigDecimal l, BigDecimal c) {}
}
