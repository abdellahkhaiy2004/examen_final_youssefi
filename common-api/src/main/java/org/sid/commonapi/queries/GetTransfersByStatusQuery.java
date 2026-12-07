package org.sid.commonapi.queries;

import org.sid.commonapi.enums.TransferStatus;

public record GetTransfersByStatusQuery(TransferStatus status) {}
