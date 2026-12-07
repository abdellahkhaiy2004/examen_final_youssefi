import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { TransferService } from './transfer.service';

describe('TransferService', () => {
  const base = 'http://localhost:8080/transfer-service/api';
  let service: TransferService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(TransferService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('creates a transfer', () => {
    const body = {
      beneficiaryId: 'b1',
      sourceRib: '181010000009876543210958',
      amount: 500,
      description: 'Rent',
      type: 'NORMAL' as const,
    };
    service.create(body).subscribe();
    const req = http.expectOne(`${base}/commands/transfers`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual(body);
    req.flush({ id: 't1' });
  });

  it('sends the status transition commands', () => {
    service.execute('t1').subscribe();
    expect(http.expectOne(`${base}/commands/transfers/t1/execute`).request.method).toBe('PUT');

    service.reject('t1', 'Suspicious').subscribe();
    const reject = http.expectOne(`${base}/commands/transfers/t1/reject`);
    expect(reject.request.body).toEqual({ reason: 'Suspicious' });

    service.cancel('t1', 'Duplicate').subscribe();
    const cancel = http.expectOne(`${base}/commands/transfers/t1/cancel`);
    expect(cancel.request.body).toEqual({ reason: 'Duplicate' });
  });

  it('uses the query endpoints', () => {
    service.getAll().subscribe();
    http.expectOne(`${base}/queries/transfers`).flush([]);
    service.byStatus('PENDING').subscribe();
    http.expectOne(`${base}/queries/transfers/status/PENDING`).flush([]);
    service.byBeneficiary('b1').subscribe();
    http.expectOne(`${base}/queries/transfers/beneficiary/b1`).flush([]);
    service.events('t1').subscribe();
    http.expectOne(`${base}/commands/transfers/t1/events`).flush([]);
  });
});
