import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, inject, input, linkedSignal, signal } from '@angular/core';
import { takeUntilDestroyed, toObservable, toSignal } from '@angular/core/rxjs-interop';
import {
  FormControl,
  NonNullableFormBuilder,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { Observable, Subject, catchError, map, merge, of, switchMap, tap } from 'rxjs';

import { afterReadModelUpdate } from '../../core/api';
import { byDateDesc } from '../../core/dates';
import { httpErrorMessage } from '../../core/http-error';
import { ribHint } from '../../core/rib';
import { Beneficiary } from '../../models/beneficiary.model';
import { IdResponse, StoredEvent } from '../../models/common.model';
import {
  TRANSFER_STATUSES,
  TRANSFER_TYPES,
  Transfer,
  TransferRequest,
  TransferStatus,
  TransferType,
} from '../../models/transfer.model';
import { BeneficiaryService } from '../../services/beneficiary.service';
import { TransferService } from '../../services/transfer.service';
import { EventHistory } from '../../shared/event-history';
import { StatusBadge } from '../../shared/status-badge';

/** Business limits enforced by the transfer aggregate (displayed as hints). */
export const MIN_TRANSFER_AMOUNT_EXCLUSIVE = 100;
export const SIMULATED_BALANCE = 10_000;
/** Reloads tried while the read model still shows the status before a command. */
const MAX_STALE_RELOADS = 3;

type ReasonAction = 'reject' | 'cancel';

/** Status expected in the read model after a successful command. */
interface ExpectedStatus {
  status: TransferStatus;
  statusReason: string | null;
  reloads: number;
}

interface HistoryState {
  title: string;
  events: StoredEvent[];
  loading: boolean;
  error: string | null;
}

/** Transfers: list / filter (query side), create and status transitions (command side). */
@Component({
  selector: 'app-transfers',
  imports: [DatePipe, DecimalPipe, ReactiveFormsModule, EventHistory, StatusBadge],
  templateUrl: './transfers.html',
})
export class Transfers {
  private readonly transferService = inject(TransferService);
  private readonly beneficiaryService = inject(BeneficiaryService);
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  /** Optional `?beneficiaryId=` query parameter (bound by the router). */
  readonly beneficiaryId = input<string | undefined>();

  protected readonly statuses = TRANSFER_STATUSES;
  protected readonly transferTypes = TRANSFER_TYPES;
  protected readonly minAmount = MIN_TRANSFER_AMOUNT_EXCLUSIVE;
  protected readonly balance = SIMULATED_BALANCE;

  protected readonly transfers = signal<Transfer[]>([]);
  protected readonly beneficiaries = signal<Beneficiary[]>([]);
  protected readonly loading = signal(false);
  protected readonly listError = signal<string | null>(null);
  protected readonly beneficiariesError = signal<string | null>(null);

  protected readonly statusFilter = signal<TransferStatus | ''>('');
  protected readonly beneficiaryFilter = linkedSignal(() => this.beneficiaryId() ?? '');

  protected readonly formVisible = signal(false);
  protected readonly saving = signal(false);
  protected readonly formError = signal<string | null>(null);
  protected readonly success = signal<string | null>(null);
  protected readonly actionError = signal<string | null>(null);

  /** Transfer currently being processed by a command. */
  protected readonly busyId = signal<string | null>(null);
  /** Inline reason form opened for a reject / cancel. */
  protected readonly reasonAction = signal<{ id: string; kind: ReasonAction } | null>(null);
  protected readonly reason = new FormControl('', { nonNullable: true });
  /**
   * Demo mode: offers every action on every transfer and allows an empty reject reason,
   * so the aggregate's refusals (illegal transition, missing reason) can be shown.
   */
  protected readonly allActions = signal(false);
  /** Commands accepted but not yet visible in the read model (eventual consistency). */
  private readonly expected = new Map<string, ExpectedStatus>();

  protected readonly history = signal<HistoryState | null>(null);

  protected readonly form = this.fb.group({
    beneficiaryId: ['', Validators.required],
    sourceRib: ['', Validators.required],
    amount: [null as number | null, [Validators.required, Validators.min(0.01)]],
    description: [''],
    type: ['NORMAL' as TransferType, Validators.required],
  });

  private readonly sourceRib = toSignal(this.form.controls.sourceRib.valueChanges, {
    initialValue: '',
  });
  protected readonly ribHint = computed(() => ribHint(this.sourceRib()));

  private readonly amount = toSignal(this.form.controls.amount.valueChanges, {
    initialValue: null,
  });
  protected readonly amountHint = computed(() => {
    const amount = this.amount();
    if (amount === null || amount === undefined) {
      return { warning: false, text: `Must be strictly greater than ${this.minAmount} DH` };
    }
    if (amount <= this.minAmount) {
      return {
        warning: true,
        text: `Must be strictly greater than ${this.minAmount} DH: the server will reject it`,
      };
    }
    if (amount > this.balance) {
      return {
        warning: true,
        text: `Above the simulated balance (${this.balance} DH): the server will reject it`,
      };
    }
    return { warning: false, text: `OK (simulated balance: ${this.balance} DH)` };
  });

  private readonly beneficiaryNames = computed(
    () => new Map(this.beneficiaries().map((b) => [b.id, `${b.firstName} ${b.lastName}`])),
  );

  private readonly filters = computed(() => ({
    status: this.statusFilter(),
    beneficiaryId: this.beneficiaryFilter(),
  }));

  private readonly reload$ = new Subject<void>();
  private readonly historyRequest$ = new Subject<Transfer>();

  constructor() {
    merge(toObservable(this.filters), this.reload$)
      .pipe(
        tap(() => {
          this.loading.set(true);
          this.listError.set(null);
        }),
        switchMap(() => this.fetch()),
        takeUntilDestroyed(),
      )
      .subscribe((list) => {
        this.transfers.set(this.applyExpected(list));
        this.loading.set(false);
      });
    this.loadBeneficiaries();

    this.historyRequest$
      .pipe(
        switchMap((transfer) => {
          const title = `Transfer ${transfer.id.substring(0, 8)}`;
          this.history.set({ title, events: [], loading: true, error: null });
          return this.transferService.events(transfer.id).pipe(
            map((events): HistoryState => ({ title, events, loading: false, error: null })),
            catchError((err) =>
              of<HistoryState>({ title, events: [], loading: false, error: httpErrorMessage(err) }),
            ),
          );
        }),
        takeUntilDestroyed(),
      )
      // switchMap drops the answer of an older click; a closed panel stays closed.
      .subscribe((state) => this.history.update((current) => (current ? state : null)));
  }

  /**
   * Keeps showing the status set by an accepted command while the projection catches up,
   * and reloads again (a few times) until the read model shows it.
   */
  private applyExpected(list: Transfer[]): Transfer[] {
    const shown = new Set(list.map((t) => t.id));
    for (const id of [...this.expected.keys()]) {
      if (!shown.has(id)) {
        this.expected.delete(id); // filtered out of the current list
      }
    }
    let stale = false;
    const result = list.map((t) => {
      const expected = this.expected.get(t.id);
      if (!expected) {
        return t;
      }
      if (t.status === expected.status || expected.reloads >= MAX_STALE_RELOADS) {
        this.expected.delete(t.id);
        return t;
      }
      expected.reloads++;
      stale = true;
      return { ...t, status: expected.status, statusReason: expected.statusReason };
    });
    if (stale) {
      afterReadModelUpdate(() => this.reload());
    }
    return result;
  }

  /** Uses the most specific query endpoint for the selected filters. */
  private fetch(): Observable<Transfer[]> {
    const { status, beneficiaryId } = this.filters();
    const request = beneficiaryId
      ? this.transferService.byBeneficiary(beneficiaryId)
      : status
        ? this.transferService.byStatus(status)
        : this.transferService.getAll();
    return request.pipe(
      map((list) => (beneficiaryId && status ? list.filter((t) => t.status === status) : list)),
      map((list) => [...list].sort(byDateDesc)),
      catchError((err) => {
        this.listError.set(httpErrorMessage(err));
        return of([] as Transfer[]);
      }),
    );
  }

  private loadBeneficiaries(): void {
    this.beneficiaryService.getAll().subscribe({
      next: (list) => {
        this.beneficiaries.set(list);
        this.beneficiariesError.set(null);
        // A ?beneficiaryId= of a deleted beneficiary would silently filter everything out.
        const filter = this.beneficiaryFilter();
        if (filter && !list.some((b) => b.id === filter)) {
          this.filterByBeneficiary('');
        }
      },
      error: (err) => this.beneficiariesError.set(`Beneficiaries: ${httpErrorMessage(err)}`),
    });
  }

  protected reload(): void {
    this.reload$.next();
  }

  /** Applies the beneficiary filter and writes it in the URL (refresh and sharing keep it). */
  protected filterByBeneficiary(beneficiaryId: string): void {
    this.beneficiaryFilter.set(beneficiaryId);
    this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { beneficiaryId: beneficiaryId || null },
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
  }

  protected beneficiaryName(id: string): string {
    return this.beneficiaryNames().get(id) ?? 'Unknown beneficiary';
  }

  // ---- Create ----

  protected openCreate(): void {
    this.form.reset({
      beneficiaryId: this.beneficiaryFilter(),
      sourceRib: '',
      amount: null,
      description: '',
      type: 'NORMAL',
    });
    this.formError.set(null);
    this.formVisible.set(true);
    this.loadBeneficiaries();
  }

  protected isInvalid(control: 'beneficiaryId' | 'sourceRib' | 'amount'): boolean {
    const c = this.form.controls[control];
    return c.invalid && (c.touched || c.dirty);
  }

  protected save(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const raw = this.form.getRawValue();
    const request: TransferRequest = {
      beneficiaryId: raw.beneficiaryId,
      sourceRib: raw.sourceRib.trim(),
      amount: Number(raw.amount),
      description: raw.description.trim(),
      type: raw.type,
    };
    this.saving.set(true);
    this.formError.set(null);
    this.transferService.create(request).subscribe({
      next: () => {
        this.saving.set(false);
        this.formVisible.set(false);
        this.success.set(
          `${request.type} transfer of ${request.amount} DH to ${this.beneficiaryName(request.beneficiaryId)} created.`,
        );
        afterReadModelUpdate(() => this.reload());
      },
      error: (err) => {
        this.saving.set(false);
        this.formError.set(httpErrorMessage(err));
      },
    });
  }

  // ---- Status transitions (offered while PENDING, or always in demo mode) ----

  protected execute(transfer: Transfer): void {
    this.run(transfer, this.transferService.execute(transfer.id), 'EXECUTED', null);
  }

  protected openReason(transfer: Transfer, kind: ReasonAction): void {
    this.actionError.set(null);
    this.reason.reset('');
    this.reasonAction.set({ id: transfer.id, kind });
  }

  protected confirmReason(transfer: Transfer): void {
    const action = this.reasonAction();
    if (!action) {
      return;
    }
    const reason = this.reason.value.trim();
    if (action.kind === 'reject' && reason.length === 0 && !this.allActions()) {
      return; // the aggregate refuses a rejection without a reason (sent anyway in demo mode)
    }
    const command$ =
      action.kind === 'reject'
        ? this.transferService.reject(transfer.id, reason)
        : this.transferService.cancel(transfer.id, reason);
    this.reasonAction.set(null);
    this.run(
      transfer,
      command$,
      action.kind === 'reject' ? 'REJECTED' : 'CANCELED',
      reason || null,
    );
  }

  private run(
    transfer: Transfer,
    command$: Observable<IdResponse>,
    target: TransferStatus,
    reason: string | null,
  ): void {
    this.busyId.set(transfer.id);
    this.actionError.set(null);
    command$.subscribe({
      next: () => {
        // The command is accepted: show the new status now, so the row no longer offers
        // actions the aggregate would refuse, then re-read the projection.
        const expected: ExpectedStatus = { status: target, statusReason: reason, reloads: 0 };
        this.expected.set(transfer.id, expected);
        this.transfers.update((list) =>
          list.map((t) =>
            t.id === transfer.id ? { ...t, status: target, statusReason: reason } : t,
          ),
        );
        this.busyId.set(null);
        this.success.set(`Transfer ${transfer.id.substring(0, 8)} ${target.toLowerCase()}.`);
        afterReadModelUpdate(() => this.reload());
      },
      error: (err) => {
        this.busyId.set(null);
        this.actionError.set(httpErrorMessage(err));
      },
    });
  }

  // ---- Event Store history ----

  protected showHistory(transfer: Transfer): void {
    this.historyRequest$.next(transfer);
  }
}
