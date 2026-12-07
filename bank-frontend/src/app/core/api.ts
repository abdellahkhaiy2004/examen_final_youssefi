import { environment } from '../../environments/environment';

/** Base URLs of each microservice, always reached through the gateway. */
export const API = {
  beneficiary: `${environment.apiUrl}/beneficiary-service/api`,
  transfer: `${environment.apiUrl}/transfer-service/api`,
  chatBot: `${environment.apiUrl}/chat-bot-service/api`,
} as const;

/**
 * Delay before re-reading the query side after a command.
 * The read model is updated asynchronously by event handlers (eventual consistency).
 */
export const READ_MODEL_REFRESH_DELAY_MS = 600;

/** Runs `action` once the read model has had time to project the new events. */
export function afterReadModelUpdate(action: () => void): void {
  setTimeout(action, READ_MODEL_REFRESH_DELAY_MS);
}
