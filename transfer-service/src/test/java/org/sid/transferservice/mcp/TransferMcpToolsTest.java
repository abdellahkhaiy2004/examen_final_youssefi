package org.sid.transferservice.mcp;

import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.sid.commonapi.dtos.TransferResponse;
import org.sid.commonapi.enums.TransferStatus;
import org.sid.commonapi.enums.TransferType;
import org.axonframework.queryhandling.QueryExecutionException;
import org.sid.commonapi.queries.GetAllTransfersQuery;
import org.sid.commonapi.queries.GetTransferByIdQuery;
import org.sid.commonapi.queries.GetTransfersByStatusQuery;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/** The read-only MCP tools, with a mocked QueryGateway. */
@ExtendWith(MockitoExtension.class)
class TransferMcpToolsTest {

    @Mock
    private QueryGateway queryGateway;

    @Test
    @SuppressWarnings("unchecked")
    void statisticsCountAndSumPerStatus() {
        when(queryGateway.query(any(GetAllTransfersQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(new TransferResponse[]{
                        transfer("1", "1500", TransferStatus.PENDING),
                        transfer("2", "500.50", TransferStatus.PENDING),
                        transfer("3", "2000", TransferStatus.EXECUTED),
                        transfer("4", "300", TransferStatus.CANCELED)}));

        TransferStatistics statistics = new TransferMcpTools(queryGateway).getTransferStatistics();

        assertThat(statistics.totalTransfers()).isEqualTo(4);
        assertThat(statistics.totalAmount()).isEqualByComparingTo("4300.50");
        assertThat(statistics.byStatus()).extracting(TransferStatistics.StatusStatistics::status)
                .containsExactly(TransferStatus.values());
        assertThat(statistics.byStatus().get(0).count()).isEqualTo(2);
        assertThat(statistics.byStatus().get(0).totalAmount()).isEqualByComparingTo("2000.50");
        assertThat(statistics.byStatus().get(1).count()).isEqualTo(1);
        assertThat(statistics.byStatus().get(2).count()).isZero();
        assertThat(statistics.byStatus().get(2).totalAmount()).isEqualByComparingTo("0");
        assertThat(statistics.byStatus().get(3).totalAmount()).isEqualByComparingTo("300");
    }

    @Test
    @SuppressWarnings("unchecked")
    void statusIsParsedCaseInsensitively() {
        TransferResponse[] executed = {transfer("3", "2000", TransferStatus.EXECUTED)};
        when(queryGateway.query(eq(new GetTransfersByStatusQuery(TransferStatus.EXECUTED)), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(executed));

        assertThat(new TransferMcpTools(queryGateway).getTransfersByStatus(" executed ")).containsExactly(executed);
    }

    @Test
    void unknownStatusIsRejectedWithAClearMessage() {
        assertThatThrownBy(() -> new TransferMcpTools(queryGateway).getTransfersByStatus("DONE"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("allowed values: [PENDING, EXECUTED, REJECTED, CANCELED]");
    }

    @Test
    @SuppressWarnings("unchecked")
    void unknownTransferGivesTheOriginalMessage() {
        when(queryGateway.query(any(GetTransferByIdQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.failedFuture(new QueryExecutionException("Transfer not found: 42", null)));

        assertThatThrownBy(() -> new TransferMcpTools(queryGateway).getTransferById("42"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Transfer not found: 42");
    }

    @Test
    void resultDatesAreWrittenInIsoFormat() {
        TransferResponse transfer = new TransferResponse("1", "b-1", "011780000012345678901296",
                new BigDecimal("1500"), null, Instant.parse("2026-12-07T09:50:38Z"), TransferType.NORMAL,
                TransferStatus.PENDING, null, Instant.parse("2026-12-07T09:50:38Z"));

        String json = new IsoDateToolResultConverter().convert(transfer, TransferResponse.class);

        assertThat(json).contains("\"date\":\"2026-12-07T09:50:38Z\"").contains("\"amount\":1500");
    }

    private static TransferResponse transfer(String id, String amount, TransferStatus status) {
        Instant now = Instant.now();
        return new TransferResponse(id, "b-1", "011780000012345678901296", new BigDecimal(amount), null, now,
                TransferType.NORMAL, status, null, now);
    }
}
