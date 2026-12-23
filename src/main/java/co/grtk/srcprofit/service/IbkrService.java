package co.grtk.srcprofit.service;

import co.grtk.srcprofit.dto.FlexStatementResponse;
import co.grtk.srcprofit.dto.IbkrMarketDataDto;
import co.grtk.srcprofit.dto.IbkrTradeExecutionDto;
import co.grtk.srcprofit.dto.IbkrWatchlistDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;

@Service
public class IbkrService {
    private static final Logger log = LoggerFactory.getLogger(IbkrService.class);
    private static final int FLEX_STATEMENT_MAX_ATTEMPTS = 5;
    long flexRetryWaitMs = 15000;

    private final RestClient ibkrRestClient;
    private final RestClient ibkrFlexRestClient;
    private final Environment environment;

    public IbkrService(RestClient ibkrRestClient, RestClient ibkrFlexRestClient, Environment environment) {
        this.ibkrRestClient = ibkrRestClient;
        this.ibkrFlexRestClient = ibkrFlexRestClient;
        this.environment = environment;
    }

    public IbkrWatchlistDto getWatchlist() {
        IbkrWatchlistDto ibkrWatchlistDto = ibkrRestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/v1/api/iserver/watchlist")
                        .queryParam("id", 100)
                        .build())
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .body(new ParameterizedTypeReference<IbkrWatchlistDto>() {
                });
        log.info("getIbkrWatchlist /v1/api/iserver/watchlist returned {}",
                (ibkrWatchlistDto != null) ? ibkrWatchlistDto.getName() : null);
        return ibkrWatchlistDto;
    }

    public List<IbkrMarketDataDto> getMarketDataSnapshots(String conidsCsv) {
        List<IbkrMarketDataDto> ibkrMarketDataDtoList = ibkrRestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/v1/api/iserver/marketdata/snapshot")
                        .queryParam("conids", conidsCsv)
                        .queryParam("fields", "31,55,82,83,7051")
                        .build())
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .body(new ParameterizedTypeReference<List<IbkrMarketDataDto>>() {
                });
        log.info("getMarketDataSnapshots /v1/api/iserver/marketdata/snapshot returned {}", ibkrMarketDataDtoList);
        return ibkrMarketDataDtoList;
    }

    public FlexStatementResponse getFlexWebServiceSendRequest(String IBKR_FLEX_QUERY_ID) {
        String uri = environment.getRequiredProperty("IBKR_FLEX_URL") +
                "/FlexWebService/SendRequest?t=" +
                environment.getRequiredProperty("IBKR_FLEX_API_TOKEN") +
                "&q=" + IBKR_FLEX_QUERY_ID + "&v=3";
        log.debug("getFlexStatement uri:{}", uri);
        FlexStatementResponse response = ibkrFlexRestClient.get().uri(uri)
                .retrieve()
                .body(FlexStatementResponse.class);
        // On failure (bad token/query id, throttling, ...) IBKR returns Status=Fail without Url/ReferenceCode
        if (response == null || response.getUrl() == null || response.getUrl().isBlank()
                || response.getReferenceCode() == null) {
            throw new IllegalStateException("FLEX SendRequest for query " + IBKR_FLEX_QUERY_ID
                    + " did not return a statement url/reference code: " + response);
        }
        return response;
    }

    /**
     * Downloads a generated FLEX statement. While IBKR is still generating it (error 1019),
     * an XML status document is returned instead of the CSV, so wait and ask again.
     *
     * @throws IllegalStateException if IBKR reports another error, or the statement is still not ready
     */
    public String getFlexWebServiceGetStatement(String url, String referenceCode) {
        String uri = url +
                "?t=" +
                environment.getRequiredProperty("IBKR_FLEX_API_TOKEN") +
                "&q=" + referenceCode + "&v=3";
        log.debug("getFlexQuery uri:{}", uri);
        for (int attempt = 1; ; attempt++) {
            String body = ibkrFlexRestClient.get().uri(uri)
                    .retrieve()
                    .body(String.class);
            if (body != null && !body.stripLeading().startsWith("<")) {
                return body;
            }
            boolean inProgress = body != null && body.contains("<ErrorCode>1019</ErrorCode>");
            if (!inProgress || attempt >= FLEX_STATEMENT_MAX_ATTEMPTS) {
                throw new IllegalStateException("FLEX GetStatement for reference code " + referenceCode
                        + " returned no statement after " + attempt + " attempt(s): " + body);
            }
            log.info("FLEX statement {} still generating, attempt {}/{}",
                    referenceCode, attempt, FLEX_STATEMENT_MAX_ATTEMPTS);
            try {
                Thread.sleep(flexRetryWaitMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while waiting for FLEX statement " + referenceCode, e);
            }
        }
    }

    public List<IbkrTradeExecutionDto> getLatestTrades() {
        List<IbkrTradeExecutionDto> ibkrTradeExecutionDtoList = ibkrRestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/v1/api/iserver/account/trades")
                        .queryParam("days", 7)
                        .queryParam("accountId", environment.getRequiredProperty("IBKR_ACCOUNT_ID"))
                        .build())
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .body(new ParameterizedTypeReference<List<IbkrTradeExecutionDto>>() {
                });
        log.info("getLatestTrades /v1/api/iserver/account/trades returned {}", ibkrTradeExecutionDtoList);
        return ibkrTradeExecutionDtoList;
    }

    // https://ndcdyn.interactivebrokers.com/AccountManagement/OtherReports?action=FETCH_REPORT&date=0&format=16&fromDate=0&language=en&reportType=VALUE_AT_RISK&toDate=0

}