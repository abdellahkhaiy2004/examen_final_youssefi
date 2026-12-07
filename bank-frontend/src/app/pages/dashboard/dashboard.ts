import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { catchError, forkJoin, of } from 'rxjs';

import { byDateDesc } from '../../core/dates';
import { httpErrorMessage } from '../../core/http-error';
import { Beneficiary } from '../../models/beneficiary.model';
import { TRANSFER_STATUSES, Transfer, TransferStatus } from '../../models/transfer.model';
import { BeneficiaryService } from '../../services/beneficiary.service';
import { TransferService } from '../../services/transfer.service';
import { StatusBadge } from '../../shared/status-badge';

/** Overview computed from the query side of both services. */
@Component({
  selector: 'app-dashboard',
  imports: [DatePipe, DecimalPipe, RouterLink, StatusBadge],
  templateUrl: './dashboard.html',
})
export class Dashboard implements OnInit {
  private readonly beneficiaryService = inject(BeneficiaryService);
  private readonly transferService = inject(TransferService);

  protected readonly beneficiaries = signal<Beneficiary[]>([]);
  protected readonly transfers = signal<Transfer[]>([]);
  protected readonly loading = signal(false);
  protected readonly errors = signal<string[]>([]);

  protected readonly statuses = TRANSFER_STATUSES;

  protected readonly countByStatus = computed(() => {
    const counts: Record<TransferStatus, number> = {
      PENDING: 0,
      EXECUTED: 0,
      REJECTED: 0,
      CANCELED: 0,
    };
    for (const transfer of this.transfers()) {
      counts[transfer.status]++;
    }
    return counts;
  });

  protected readonly executedAmount = computed(() =>
    this.transfers()
      .filter((t) => t.status === 'EXECUTED')
      .reduce((sum, t) => sum + Number(t.amount), 0),
  );

  protected readonly physicalCount = computed(
    () => this.beneficiaries().filter((b) => b.type === 'PHYSIQUE').length,
  );

  protected readonly latestTransfers = computed(() =>
    [...this.transfers()].sort(byDateDesc).slice(0, 5),
  );

  private readonly beneficiaryNames = computed(
    () => new Map(this.beneficiaries().map((b) => [b.id, `${b.firstName} ${b.lastName}`])),
  );

  ngOnInit(): void {
    this.load();
  }

  protected load(): void {
    this.loading.set(true);
    const errors: string[] = [];
    forkJoin({
      beneficiaries: this.beneficiaryService.getAll().pipe(
        catchError((err) => {
          errors.push(`Beneficiaries: ${httpErrorMessage(err)}`);
          return of([] as Beneficiary[]);
        }),
      ),
      transfers: this.transferService.getAll().pipe(
        catchError((err) => {
          errors.push(`Transfers: ${httpErrorMessage(err)}`);
          return of([] as Transfer[]);
        }),
      ),
    }).subscribe(({ beneficiaries, transfers }) => {
      this.beneficiaries.set(beneficiaries);
      this.transfers.set(transfers);
      this.errors.set(errors);
      this.loading.set(false);
    });
  }

  protected beneficiaryName(id: string): string {
    return this.beneficiaryNames().get(id) ?? id.substring(0, 8);
  }
}
