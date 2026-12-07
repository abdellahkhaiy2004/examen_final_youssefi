import { Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toObservable, toSignal } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import {
  Observable,
  Subject,
  catchError,
  debounceTime,
  map,
  merge,
  of,
  skip,
  startWith,
  switchMap,
  tap,
} from 'rxjs';

import { afterReadModelUpdate } from '../../core/api';
import { httpErrorMessage } from '../../core/http-error';
import { ribHint } from '../../core/rib';
import {
  Beneficiary,
  BeneficiaryRequest,
  PERSON_TYPES,
  PersonType,
} from '../../models/beneficiary.model';
import { IdResponse, StoredEvent } from '../../models/common.model';
import { BeneficiaryService } from '../../services/beneficiary.service';
import { EventHistory } from '../../shared/event-history';

/** State of the event history panel. */
interface HistoryState {
  title: string;
  events: StoredEvent[];
  loading: boolean;
  error: string | null;
}

/** Beneficiaries: list / search (query side) and create / update / delete (command side). */
@Component({
  selector: 'app-beneficiaries',
  imports: [ReactiveFormsModule, RouterLink, EventHistory],
  templateUrl: './beneficiaries.html',
})
export class Beneficiaries {
  private readonly service = inject(BeneficiaryService);
  private readonly fb = inject(NonNullableFormBuilder);

  protected readonly personTypes = PERSON_TYPES;

  protected readonly beneficiaries = signal<Beneficiary[]>([]);
  protected readonly loading = signal(false);
  protected readonly listError = signal<string | null>(null);
  protected readonly keyword = signal('');

  protected readonly formVisible = signal(false);
  protected readonly editingId = signal<string | null>(null);
  protected readonly saving = signal(false);
  protected readonly formError = signal<string | null>(null);
  protected readonly success = signal<string | null>(null);

  /** Id of the row waiting for an inline delete confirmation. */
  protected readonly confirmDeleteId = signal<string | null>(null);
  protected readonly deletingId = signal<string | null>(null);
  protected readonly actionError = signal<string | null>(null);

  protected readonly history = signal<HistoryState | null>(null);

  protected readonly form = this.fb.group({
    firstName: ['', Validators.required],
    lastName: ['', Validators.required],
    rib: ['', Validators.required],
    type: ['PHYSIQUE' as PersonType, Validators.required],
  });

  private readonly ribValue = toSignal(this.form.controls.rib.valueChanges, { initialValue: '' });
  protected readonly ribHint = computed(() => ribHint(this.ribValue()));

  /** Manual reloads (initial load and after each command). */
  private readonly reload$ = new Subject<void>();
  /** Beneficiary whose history is requested: switchMap drops the answer of an older click. */
  private readonly historyRequest$ = new Subject<Beneficiary>();

  constructor() {
    const keywordChanges = toObservable(this.keyword).pipe(skip(1), debounceTime(300));
    merge(keywordChanges, this.reload$.pipe(startWith(undefined)))
      .pipe(
        tap(() => {
          this.loading.set(true);
          this.listError.set(null);
        }),
        switchMap(() => this.fetch()),
        takeUntilDestroyed(),
      )
      .subscribe((list) => {
        this.beneficiaries.set(list);
        this.loading.set(false);
      });

    this.historyRequest$
      .pipe(
        switchMap((beneficiary) => {
          const title = `${beneficiary.firstName} ${beneficiary.lastName}`;
          this.history.set({ title, events: [], loading: true, error: null });
          return this.service.events(beneficiary.id).pipe(
            map((events): HistoryState => ({ title, events, loading: false, error: null })),
            catchError((err) =>
              of<HistoryState>({ title, events: [], loading: false, error: httpErrorMessage(err) }),
            ),
          );
        }),
        takeUntilDestroyed(),
      )
      // A closed panel stays closed even if a late answer arrives.
      .subscribe((state) => this.history.update((current) => (current ? state : null)));
  }

  private fetch(): Observable<Beneficiary[]> {
    const keyword = this.keyword().trim();
    const request = keyword ? this.service.search(keyword) : this.service.getAll();
    return request.pipe(
      catchError((err) => {
        this.listError.set(httpErrorMessage(err));
        return of([] as Beneficiary[]);
      }),
    );
  }

  protected reload(): void {
    this.reload$.next();
  }

  protected onSearch(value: string): void {
    this.keyword.set(value);
  }

  // ---- Create / update form ----

  protected openCreate(): void {
    this.editingId.set(null);
    this.form.reset({ firstName: '', lastName: '', rib: '', type: 'PHYSIQUE' });
    this.formError.set(null);
    this.formVisible.set(true);
  }

  protected openEdit(beneficiary: Beneficiary): void {
    this.editingId.set(beneficiary.id);
    this.form.reset({
      firstName: beneficiary.firstName,
      lastName: beneficiary.lastName,
      rib: beneficiary.rib,
      type: beneficiary.type,
    });
    this.formError.set(null);
    this.formVisible.set(true);
  }

  protected closeForm(): void {
    this.formVisible.set(false);
    this.editingId.set(null);
  }

  protected save(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const raw = this.form.getRawValue();
    const request: BeneficiaryRequest = {
      firstName: raw.firstName.trim(),
      lastName: raw.lastName.trim(),
      rib: raw.rib.trim(),
      type: raw.type,
    };
    const id = this.editingId();
    const command$: Observable<IdResponse> = id
      ? this.service.update(id, request)
      : this.service.create(request);

    this.saving.set(true);
    this.formError.set(null);
    command$.subscribe({
      next: () => {
        this.saving.set(false);
        this.success.set(
          id
            ? `Beneficiary ${request.firstName} ${request.lastName} updated.`
            : `Beneficiary ${request.firstName} ${request.lastName} created.`,
        );
        this.closeForm();
        afterReadModelUpdate(() => this.reload());
      },
      error: (err) => {
        this.saving.set(false);
        this.formError.set(httpErrorMessage(err));
      },
    });
  }

  protected isInvalid(control: 'firstName' | 'lastName' | 'rib'): boolean {
    const c = this.form.controls[control];
    return c.invalid && (c.touched || c.dirty);
  }

  // ---- Delete with inline confirmation ----

  protected askDelete(id: string): void {
    this.actionError.set(null);
    this.confirmDeleteId.set(id);
  }

  protected confirmDelete(beneficiary: Beneficiary): void {
    this.confirmDeleteId.set(null);
    this.deletingId.set(beneficiary.id);
    this.service.delete(beneficiary.id).subscribe({
      next: () => {
        this.deletingId.set(null);
        this.success.set(`Beneficiary ${beneficiary.firstName} ${beneficiary.lastName} deleted.`);
        if (this.editingId() === beneficiary.id) {
          this.closeForm();
        }
        afterReadModelUpdate(() => this.reload());
      },
      error: (err) => {
        this.deletingId.set(null);
        this.actionError.set(httpErrorMessage(err));
      },
    });
  }

  // ---- Event Store history ----

  protected showHistory(beneficiary: Beneficiary): void {
    this.historyRequest$.next(beneficiary);
  }
}
