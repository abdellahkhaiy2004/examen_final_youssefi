import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';

import { Transfer } from '../../models/transfer.model';
import { Transfers } from './transfers';

const gateway = 'http://localhost:8080';

function transfer(id: string, status: Transfer['status'], date = '2026-12-01T10:00:00Z'): Transfer {
  return {
    id,
    beneficiaryId: 'b1',
    sourceRib: '181010000009876543210958',
    amount: 500,
    description: 'Rent',
    date,
    type: 'NORMAL',
    status,
    statusReason: null,
    lastUpdate: null,
  };
}

describe('Transfers', () => {
  let fixture: ComponentFixture<Transfers>;
  let http: HttpTestingController;
  let element: HTMLElement;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Transfers],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    fixture = TestBed.createComponent(Transfers);
    http = TestBed.inject(HttpTestingController);
    element = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    http
      .expectOne(`${gateway}/beneficiary-service/api/queries/beneficiaries`)
      .flush([
        {
          id: 'b1',
          firstName: 'Amine',
          lastName: 'Alaoui',
          rib: '011780000012345678901296',
          type: 'PHYSIQUE',
        },
      ]);
    http
      .expectOne(`${gateway}/transfer-service/api/queries/transfers`)
      .flush([transfer('t-pending', 'PENDING'), transfer('t-executed', 'EXECUTED')]);
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  const rows = () => Array.from(element.querySelectorAll('tbody tr'));

  it('shows the actions only for PENDING transfers', () => {
    const [pending, executed] = rows();
    expect(pending.textContent).toContain('Amine Alaoui');
    expect(pending.textContent).toContain('Execute');
    expect(pending.textContent).toContain('Reject');
    expect(pending.textContent).toContain('Cancel');
    expect(executed.textContent).not.toContain('Execute');
    expect(executed.textContent).not.toContain('Reject');
    expect(executed.querySelector('.badge.text-bg-success')).toBeTruthy();
  });

  it('asks the reject reason inline and sends it', () => {
    const rejectButton = Array.from(rows()[0].querySelectorAll('button')).find((b) =>
      b.textContent?.includes('Reject'),
    )!;
    rejectButton.click();
    fixture.detectChanges();

    const input = element.querySelector<HTMLInputElement>('tbody input')!;
    input.value = 'Suspicious operation';
    input.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    const confirm = Array.from(element.querySelectorAll<HTMLButtonElement>('tbody button')).find(
      (b) => b.textContent?.includes('Confirm'),
    )!;
    confirm.click();

    const req = http.expectOne(
      `${gateway}/transfer-service/api/commands/transfers/t-pending/reject`,
    );
    expect(req.request.body).toEqual({ reason: 'Suspicious operation' });
    req.flush({ id: 't-pending' });
  });

  it('filters by status with the dedicated query endpoint', () => {
    const executedFilter = Array.from(
      element.querySelectorAll<HTMLButtonElement>('.btn-group button'),
    ).find((b) => b.textContent?.trim() === 'EXECUTED')!;
    executedFilter.click();
    fixture.detectChanges();
    http.expectOne(`${gateway}/transfer-service/api/queries/transfers/status/EXECUTED`).flush([]);
  });

  it('displays the backend error message of a failed command', () => {
    const execute = Array.from(rows()[0].querySelectorAll('button')).find((b) =>
      b.textContent?.includes('Execute'),
    )!;
    execute.click();
    http
      .expectOne(`${gateway}/transfer-service/api/commands/transfers/t-pending/execute`)
      .flush(
        {
          status: 400,
          error: 'Bad Request',
          message: 'Transition EXECUTED -> EXECUTED is not allowed',
        },
        { status: 400, statusText: 'Bad Request' },
      );
    fixture.detectChanges();
    expect(element.querySelector('.alert-danger')?.textContent).toContain('is not allowed');
  });

  const button = (row: Element, label: string) =>
    Array.from(row.querySelectorAll<HTMLButtonElement>('button')).find((b) =>
      b.textContent?.includes(label),
    )!;

  it('hides the actions of an executed transfer as soon as the command is accepted', () => {
    button(rows()[0], 'Execute').click();
    http
      .expectOne(`${gateway}/transfer-service/api/commands/transfers/t-pending/execute`)
      .flush({ id: 't-pending' });
    fixture.detectChanges();
    const [first] = rows();
    expect(first.textContent).not.toContain('Execute');
    expect(first.querySelector('.badge.text-bg-success')).toBeTruthy();
  });

  it('offers every action in demo mode to show the aggregate refusing an illegal transition', () => {
    const toggle = element.querySelector<HTMLInputElement>('#allActions')!;
    toggle.checked = true;
    toggle.dispatchEvent(new Event('change'));
    fixture.detectChanges();

    button(rows()[1], 'Cancel').click();
    fixture.detectChanges();
    button(element.querySelector('tbody')!, 'Confirm').click();
    http
      .expectOne(`${gateway}/transfer-service/api/commands/transfers/t-executed/cancel`)
      .flush(
        {
          status: 400,
          error: 'Bad Request',
          message: 'Transition EXECUTED -> CANCELED is not allowed',
        },
        { status: 400, statusText: 'Bad Request' },
      );
    fixture.detectChanges();
    expect(element.querySelector('.alert-danger')?.textContent).toContain(
      'EXECUTED -> CANCELED is not allowed',
    );
  });

  it('sends a reject without reason in demo mode', () => {
    const toggle = element.querySelector<HTMLInputElement>('#allActions')!;
    toggle.checked = true;
    toggle.dispatchEvent(new Event('change'));
    fixture.detectChanges();

    button(rows()[0], 'Reject').click();
    fixture.detectChanges();
    const confirm = button(element.querySelector('tbody')!, 'Confirm');
    expect(confirm.disabled).toBe(false);
    confirm.click();
    const req = http.expectOne(
      `${gateway}/transfer-service/api/commands/transfers/t-pending/reject`,
    );
    expect(req.request.body).toEqual({ reason: '' });
    req.flush(
      { status: 400, error: 'Bad Request', message: 'A reason is required to reject a transfer' },
      { status: 400, statusText: 'Bad Request' },
    );
  });

  it('writes the beneficiary filter in the URL', async () => {
    const select = element.querySelector<HTMLSelectElement>(
      'select[aria-label="Filter by beneficiary"]',
    )!;
    select.value = 'b1';
    select.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    http.expectOne(`${gateway}/transfer-service/api/queries/transfers/beneficiary/b1`).flush([]);
    await fixture.whenStable();
    expect(TestBed.inject(Router).url).toContain('beneficiaryId=b1');
  });

  it('shows only the history of the last clicked transfer', () => {
    const historyButtons = element.querySelectorAll<HTMLButtonElement>(
      'button[title="Event history"]',
    );
    historyButtons[0].click();
    historyButtons[1].click();
    const first = http.expectOne(
      `${gateway}/transfer-service/api/commands/transfers/t-pending/events`,
    );
    const second = http.expectOne(
      `${gateway}/transfer-service/api/commands/transfers/t-executed/events`,
    );
    expect(first.cancelled).toBe(true);
    second.flush([]);
    fixture.detectChanges();
    expect(element.textContent).toContain('Transfer t-execut');
  });

  it('sorts by instant, not by text', () => {
    // '...:00Z' is after '...:00.5Z' as text but before it in time.
    const list = [
      transfer('t-a', 'PENDING', '2026-12-01T10:00:00Z'),
      transfer('t-b', 'PENDING', '2026-12-01T10:00:00.5Z'),
    ];
    element.querySelector<HTMLButtonElement>('button .bi-arrow-clockwise')!.parentElement!.click();
    http.expectOne(`${gateway}/transfer-service/api/queries/transfers`).flush(list);
    fixture.detectChanges();
    expect(rows()[0].textContent).toContain('t-b');
  });
});
