import { HttpErrorResponse } from '@angular/common/http';

import { environment } from '../../environments/environment';
import { ApiError } from '../models/common.model';

/** Longest plain-text error body shown as is (longer bodies are rarely meant for a user). */
const MAX_TEXT_BODY_LENGTH = 300;

/** Extracts a human readable message from any HTTP error (backend `ApiError`, gateway error, network failure). */
export function httpErrorMessage(err: unknown): string {
  if (!(err instanceof HttpErrorResponse)) {
    return err instanceof Error ? err.message : 'Unexpected error';
  }
  if (err.status === 0) {
    return `Cannot reach the API gateway (${environment.apiUrl}). Is it running?`;
  }
  const body = err.error as Partial<ApiError> | string | null;
  if (typeof body === 'string') {
    const text = body.trim();
    // Short plain text only: an HTML error page (proxy, misrouted request) is never dumped in an alert.
    if (text.length > 0 && text.length <= MAX_TEXT_BODY_LENGTH && !text.startsWith('<')) {
      return text;
    }
  }
  if (body && typeof body === 'object') {
    if (body.message) {
      return body.message;
    }
    if (body.error) {
      return `${err.status} ${body.error}`;
    }
  }
  return `${err.status} ${err.statusText || 'Error'}`;
}
