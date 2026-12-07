package org.sid.beneficiaryservice.command.dto;

/** Returned by every command endpoint: the identifier of the targeted aggregate. */
public record CommandResponseDTO(String id) {}
