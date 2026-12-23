package co.grtk.srcprofit.service;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.anything;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class IbkrServiceTest {

    private static final String URL = "https://flex.test/GetStatement";
    private static final String CSV = "\"ClientAccountID\"\n\"U1\"\n";

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final IbkrService service = new IbkrService(null, builder.build(),
            new MockEnvironment().withProperty("IBKR_FLEX_API_TOKEN", "token"));

    private void respond(int count, String body) {
        server.expect(times(count), anything()).andRespond(withSuccess(body, MediaType.TEXT_PLAIN));
    }

    private static String status(int errorCode) {
        return "<FlexStatementResponse><Status>Warn</Status><ErrorCode>" + errorCode
                + "</ErrorCode></FlexStatementResponse>";
    }

    @Test
    void retriesWhileStatementIsGenerating() {
        service.flexRetryWaitMs = 0;
        respond(2, status(1019));
        respond(1, CSV);

        assertEquals(CSV, service.getFlexWebServiceGetStatement(URL, "1"));
        server.verify();
    }

    @Test
    void givesUpAfterFiveAttempts() {
        service.flexRetryWaitMs = 0;
        respond(5, status(1019));

        assertThrows(IllegalStateException.class, () -> service.getFlexWebServiceGetStatement(URL, "1"));
        server.verify();
    }

    @Test
    void doesNotRetryOtherErrors() {
        respond(1, status(1012));

        assertThrows(IllegalStateException.class, () -> service.getFlexWebServiceGetStatement(URL, "1"));
        server.verify();
    }
}
