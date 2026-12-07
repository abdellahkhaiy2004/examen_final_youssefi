package org.sid.transferservice.query.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.sid.commonapi.enums.TransferStatus;
import org.sid.commonapi.enums.TransferType;

import java.math.BigDecimal;
import java.time.Instant;

/** Read model of a transfer, kept up to date by the projection from the domain events. */
@Entity
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Transfer {
    @Id
    private String id;
    private String beneficiaryId;
    @Column(length = 24)
    private String sourceRib;
    @Column(precision = 19, scale = 2)
    private BigDecimal amount;
    /** Same limit as {@code TransferAggregate.MAX_TEXT_LENGTH}, enforced on the write side. */
    @Column(length = 255)
    private String description;
    /** Creation date of the transfer. */
    private Instant date;
    @Enumerated(EnumType.STRING)
    private TransferType type;
    @Enumerated(EnumType.STRING)
    private TransferStatus status;
    /** Reason given when the transfer was rejected or canceled (limited like the description). */
    @Column(length = 255)
    private String statusReason;
    /** Date of the last status change. */
    private Instant lastUpdate;
}
