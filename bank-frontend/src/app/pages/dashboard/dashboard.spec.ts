import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { Dashboard } from './dashboard';

describe('Dashboard', () => {
  it('computes the counters from the read models', async () => {
    await TestBed.configureTestingModule({
      imports: [Dashboard],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    const fixture = TestBed.createComponent(Dashboard);
    const http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();

    http
      .expectOne('http://localhost:8080/beneficiary-service/api/queries/beneficiaries')
      .flush([{ id: 'b1', firstName: 'Amine', lastName: 'Alaoui', rib: 'r', type: 'PHYSIQUE' }]);
    const base = { beneficiaryId: 'b1', sourceRib: 'r', description: '', type: 'NORMAL', statusReason: null, lastUpdate: null };
    http.expectOne('http://localhost:8080/transfer-service/api/queries/transfers').flush([
      { ...base, id: 't1', amount: 500, date: '2026-12-01T10:00:00Z', status: 'EXECUTED' },
      { ...base, id: 't2', amount: 250.5, date: '2026-12-02T10:00:00Z', status: 'EXECUTED' },
      { ...base, id: 't3', amount: 300, date: '2026-12-03T10:00:00Z', status: 'PENDING' },
    ]);
    fixture.detectChanges();

    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('750.50 DH');
    expect(text).toContain('1 pending');
    expect(text).toContain('Amine Alaoui');
    http.verify();
  });
});
