import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { BeneficiaryService } from './beneficiary.service';

describe('BeneficiaryService', () => {
  const base = 'http://localhost:8080/beneficiary-service/api';
  let service: BeneficiaryService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(BeneficiaryService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('creates a beneficiary through the gateway', () => {
    const body = { firstName: 'Amine', lastName: 'Alaoui', rib: '011780000012345678901296', type: 'PHYSIQUE' as const };
    service.create(body).subscribe((res) => expect(res.id).toBe('b1'));
    const req = http.expectOne(`${base}/commands/beneficiaries`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual(body);
    req.flush({ id: 'b1' });
  });

  it('updates and deletes on the command side', () => {
    service.update('b1', { firstName: 'A', lastName: 'B', rib: 'r', type: 'MORALE' }).subscribe();
    expect(http.expectOne(`${base}/commands/beneficiaries/b1`).request.method).toBe('PUT');
    service.delete('b1').subscribe();
    expect(http.expectOne(`${base}/commands/beneficiaries/b1`).request.method).toBe('DELETE');
  });

  it('reads the event history', () => {
    service.events('b1').subscribe((events) => expect(events.length).toBe(1));
    http
      .expectOne(`${base}/commands/beneficiaries/b1/events`)
      .flush([{ sequence: 0, type: 'BeneficiaryCreatedEvent', timestamp: '', payload: {} }]);
  });

  it('queries all, by id and by keyword', () => {
    service.getAll().subscribe();
    http.expectOne(`${base}/queries/beneficiaries`).flush([]);
    service.getById('b1').subscribe();
    http.expectOne(`${base}/queries/beneficiaries/b1`).flush({});
    service.search('ala').subscribe();
    const req = http.expectOne((r) => r.url === `${base}/queries/beneficiaries/search`);
    expect(req.request.params.get('keyword')).toBe('ala');
    req.flush([]);
  });
});
