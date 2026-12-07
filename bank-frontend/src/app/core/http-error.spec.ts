import { HttpErrorResponse } from '@angular/common/http';

import { httpErrorMessage } from './http-error';

describe('httpErrorMessage', () => {
  it('returns the backend message', () => {
    const err = new HttpErrorResponse({
      status: 400,
      error: { status: 400, error: 'Bad Request', message: 'Invalid RIB', timestamp: '' },
    });
    expect(httpErrorMessage(err)).toBe('Invalid RIB');
  });

  it('falls back to the error label when there is no message', () => {
    const err = new HttpErrorResponse({ status: 503, error: { error: 'Service Unavailable' } });
    expect(httpErrorMessage(err)).toBe('503 Service Unavailable');
  });

  it('explains a network failure', () => {
    const err = new HttpErrorResponse({ status: 0 });
    expect(httpErrorMessage(err)).toContain('Cannot reach the API gateway');
  });

  it('returns a short plain-text body', () => {
    const err = new HttpErrorResponse({ status: 502, error: 'Upstream unavailable' });
    expect(httpErrorMessage(err)).toBe('Upstream unavailable');
  });

  it('never shows an HTML error page', () => {
    const err = new HttpErrorResponse({
      status: 502,
      statusText: 'Bad Gateway',
      error: '<html><body><h1>502 Bad Gateway</h1></body></html>',
    });
    expect(httpErrorMessage(err)).toBe('502 Bad Gateway');
  });

  it('handles plain errors', () => {
    expect(httpErrorMessage(new Error('boom'))).toBe('boom');
  });
});
