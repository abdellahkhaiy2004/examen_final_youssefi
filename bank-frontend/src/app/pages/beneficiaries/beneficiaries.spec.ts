import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { Beneficiaries } from './beneficiaries';

const api = 'http://localhost:8080/beneficiary-service/api';

describe('Beneficiaries', () => {
  let fixture: ComponentFixture<Beneficiaries>;
  let http: HttpTestingController;
  let element: HTMLElement;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Beneficiaries],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    fixture = TestBed.createComponent(Beneficiaries);
    http = TestBed.inject(HttpTestingController);
    element = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    http
      .expectOne(`${api}/queries/beneficiaries`)
      .flush([
        {
          id: 'b1',
          firstName: 'Amine',
          lastName: 'Alaoui',
          rib: '011780000012345678901296',
          type: 'PHYSIQUE',
        },
      ]);
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  const button = (title: string) =>
    element.querySelector<HTMLButtonElement>(`tbody button[title="${title}"]`)!;

  it('lists the beneficiaries', () => {
    expect(element.querySelector('tbody')?.textContent).toContain('Amine Alaoui');
  });

  it('asks an inline confirmation before deleting', () => {
    button('Delete').click();
    fixture.detectChanges();
    expect(element.querySelector('tbody')?.textContent).toContain('Delete this beneficiary?');
    http.expectNone(`${api}/commands/beneficiaries/b1`);

    const yes = Array.from(element.querySelectorAll<HTMLButtonElement>('tbody button')).find((b) =>
      b.textContent?.includes('Yes, delete'),
    )!;
    yes.click();
    const req = http.expectOne(`${api}/commands/beneficiaries/b1`);
    expect(req.request.method).toBe('DELETE');
    req.flush({ id: 'b1' });
  });

  it('shows the backend error when the creation is refused', () => {
    const newButton = Array.from(element.querySelectorAll<HTMLButtonElement>('button')).find((b) =>
      b.textContent?.includes('New beneficiary'),
    )!;
    newButton.click();
    fixture.detectChanges();

    const fill = (id: string, value: string) => {
      const input = element.querySelector<HTMLInputElement>(`#${id}`)!;
      input.value = value;
      input.dispatchEvent(new Event('input'));
    };
    fill('firstName', 'Sara');
    fill('lastName', 'Bennani');
    fill('rib', '011780000012345678901200');
    fixture.detectChanges();
    expect(element.textContent).toContain('the server will reject this RIB');

    element.querySelector<HTMLFormElement>('form')!.dispatchEvent(new Event('submit'));
    const req = http.expectOne(`${api}/commands/beneficiaries`);
    req.flush(
      { status: 400, error: 'Bad Request', message: 'Invalid RIB' },
      { status: 400, statusText: 'Bad Request' },
    );
    fixture.detectChanges();
    expect(element.querySelector('form .alert-danger')?.textContent).toContain('Invalid RIB');
  });

  it('loads the event history of a beneficiary', () => {
    button('Event history').click();
    http
      .expectOne(`${api}/commands/beneficiaries/b1/events`)
      .flush([
        {
          sequence: 0,
          type: 'BeneficiaryCreatedEvent',
          timestamp: '2026-12-01T10:00:00Z',
          payload: { id: 'b1' },
        },
      ]);
    fixture.detectChanges();
    expect(element.textContent).toContain('BeneficiaryCreatedEvent');
  });

  it('cancels the history request of a previous click', () => {
    button('Event history').click();
    const first = http.expectOne(`${api}/commands/beneficiaries/b1/events`);
    button('Event history').click();
    const second = http.expectOne(`${api}/commands/beneficiaries/b1/events`);
    expect(first.cancelled).toBe(true);
    second.flush([]);
  });
});
