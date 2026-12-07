/** Mirrors `org.sid.commonapi.enums.TransferType`. */
export type TransferType = 'NORMAL' | 'INSTANT';

/** Mirrors `org.sid.commonapi.enums.TransferStatus`. */
export type TransferStatus = 'PENDING' | 'EXECUTED' | 'REJECTED' | 'CANCELED';

export const TRANSFER_TYPES: readonly TransferType[] = ['NORMAL', 'INSTANT'];

export const TRANSFER_STATUSES: readonly TransferStatus[] = [
  'PENDING',
  'EXECUTED',
  'REJECTED',
  'CANCELED',
];

/** Mirrors `TransferResponse` (read model). */
export interface Transfer {
  id: string;
  beneficiaryId: string;
  sourceRib: string;
  amount: number;
  description: string | null;
  date: string;
  type: TransferType;
  status: TransferStatus;
  statusReason: string | null;
  lastUpdate: string | null;
}

/** Body of POST `/api/commands/transfers`. */
export interface TransferRequest {
  beneficiaryId: string;
  sourceRib: string;
  amount: number;
  description: string;
  type: TransferType;
}

/** Body of PUT `/api/commands/transfers/{id}/reject|cancel`. */
export interface ReasonRequest {
  reason: string;
}
