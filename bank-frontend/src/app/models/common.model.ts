/** `{"id": "..."}` returned by every command endpoint. */
export interface IdResponse {
  id: string;
}

/** Error body produced by the backend exception handlers. */
export interface ApiError {
  status: number;
  error: string;
  message: string;
  timestamp: string;
}

/** One domain event read back from the Axon Event Store. */
export interface StoredEvent {
  sequence: number;
  /** Simple class name of the event, e.g. `BeneficiaryCreatedEvent`. */
  type: string;
  timestamp: string;
  payload: unknown;
}
