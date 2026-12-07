package org.sid.transferservice.mcp;

import lombok.RequiredArgsConstructor;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.sid.commonapi.dtos.TransferResponse;
import org.sid.commonapi.enums.TransferStatus;
import org.sid.commonapi.queries.GetAllTransfersQuery;
import org.sid.commonapi.queries.GetTransferByIdQuery;
import org.sid.commonapi.queries.GetTransfersByBeneficiaryQuery;
import org.sid.commonapi.queries.GetTransfersByStatusQuery;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/**
 * Tools exposed to the chatbot through the MCP server.
 * <p>
 * They are strictly READ-ONLY: each tool sends an Axon query to the read side (CQRS).
 * No tool is allowed to send a command.
 */
@Component
@RequiredArgsConstructor
public class TransferMcpTools {

    private final QueryGateway queryGateway;

    @Tool(description = "List all the bank transfers, most recent first. Each transfer has an id, beneficiaryId, "
            + "sourceRib, amount (DH), description, date, type (NORMAL or INSTANT), status "
            + "(PENDING, EXECUTED, REJECTED, CANCELED), statusReason and lastUpdate.",
            resultConverter = IsoDateToolResultConverter.class)
    public List<TransferResponse> listTransfers() {
        return queryList(new GetAllTransfersQuery());
    }

    @Tool(description = "Get one bank transfer by its id.",
            resultConverter = IsoDateToolResultConverter.class)
    public TransferResponse getTransferById(@ToolParam(description = "Id (UUID) of the transfer") String id) {
        return await(queryGateway.query(new GetTransferByIdQuery(id), ResponseTypes.instanceOf(TransferResponse.class)));
    }

    @Tool(description = "List the bank transfers having a given status: PENDING, EXECUTED, REJECTED or CANCELED.",
            resultConverter = IsoDateToolResultConverter.class)
    public List<TransferResponse> getTransfersByStatus(
            @ToolParam(description = "Status: PENDING, EXECUTED, REJECTED or CANCELED") String status) {
        return queryList(new GetTransfersByStatusQuery(parseStatus(status)));
    }

    @Tool(description = "List the bank transfers sent to a given beneficiary.",
            resultConverter = IsoDateToolResultConverter.class)
    public List<TransferResponse> getTransfersByBeneficiary(
            @ToolParam(description = "Id (UUID) of the beneficiary") String beneficiaryId) {
        return queryList(new GetTransfersByBeneficiaryQuery(beneficiaryId));
    }

    @Tool(description = "Statistics on the bank transfers: total number and total amount (DH), "
            + "then the number of transfers and the total amount for each status.",
            resultConverter = IsoDateToolResultConverter.class)
    public TransferStatistics getTransferStatistics() {
        List<TransferResponse> transfers = listTransfers();
        List<TransferStatistics.StatusStatistics> byStatus = Arrays.stream(TransferStatus.values())
                .map(status -> {
                    List<TransferResponse> ofStatus = transfers.stream()
                            .filter(transfer -> transfer.status() == status)
                            .toList();
                    return new TransferStatistics.StatusStatistics(status, ofStatus.size(), sumOf(ofStatus));
                })
                .toList();
        return new TransferStatistics(transfers.size(), sumOf(transfers), byStatus);
    }

    // ------------------------------------------------------------------ helpers

    /** Arrays keep their element type through Axon Server with Jackson (see TransferQueryHandler). */
    private List<TransferResponse> queryList(Object query) {
        return Arrays.asList(await(queryGateway.query(query, ResponseTypes.instanceOf(TransferResponse[].class))));
    }

    /** Waits for the query result and surfaces the original error message to the MCP client. */
    private static <T> T await(CompletableFuture<T> result) {
        try {
            return result.join();
        } catch (CompletionException exception) {
            Throwable cause = exception.getCause() == null ? exception : exception.getCause();
            throw new IllegalArgumentException(cause.getMessage(), cause);
        }
    }

    private static BigDecimal sumOf(List<TransferResponse> transfers) {
        return transfers.stream()
                .map(TransferResponse::amount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static TransferStatus parseStatus(String status) {
        try {
            return TransferStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException | NullPointerException exception) {
            throw new IllegalArgumentException("Unknown transfer status '" + status + "', allowed values: "
                    + Arrays.toString(TransferStatus.values()));
        }
    }
}
