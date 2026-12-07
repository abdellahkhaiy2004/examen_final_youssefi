package org.sid.transferservice.mcp;

import org.sid.commonapi.enums.TransferStatus;

import java.math.BigDecimal;
import java.util.List;

/** Aggregated figures returned by the {@code getTransferStatistics} MCP tool. */
public record TransferStatistics(
        long totalTransfers,
        BigDecimal totalAmount,
        List<StatusStatistics> byStatus
) {
    /** Number of transfers and total amount (DH) for one status. */
    public record StatusStatistics(TransferStatus status, long count, BigDecimal totalAmount) {}
}
