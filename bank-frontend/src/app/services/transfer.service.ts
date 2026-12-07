import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { API } from '../core/api';
import { IdResponse, StoredEvent } from '../models/common.model';
import { Transfer, TransferRequest, TransferStatus } from '../models/transfer.model';

/** Client of transfer-service: command side (write) and query side (read). */
@Injectable({ providedIn: 'root' })
export class TransferService {
  private readonly http = inject(HttpClient);
  private readonly commandsUrl = `${API.transfer}/commands/transfers`;
  private readonly queriesUrl = `${API.transfer}/queries/transfers`;

  // ---- Command side ----

  create(request: TransferRequest): Observable<IdResponse> {
    return this.http.post<IdResponse>(this.commandsUrl, request);
  }

  execute(id: string): Observable<IdResponse> {
    return this.http.put<IdResponse>(`${this.commandsUrl}/${id}/execute`, {});
  }

  reject(id: string, reason: string): Observable<IdResponse> {
    return this.http.put<IdResponse>(`${this.commandsUrl}/${id}/reject`, { reason });
  }

  cancel(id: string, reason: string): Observable<IdResponse> {
    return this.http.put<IdResponse>(`${this.commandsUrl}/${id}/cancel`, { reason });
  }

  /** Events of the aggregate, read from the Event Store. */
  events(id: string): Observable<StoredEvent[]> {
    return this.http.get<StoredEvent[]>(`${this.commandsUrl}/${id}/events`);
  }

  // ---- Query side ----

  getAll(): Observable<Transfer[]> {
    return this.http.get<Transfer[]>(this.queriesUrl);
  }

  getById(id: string): Observable<Transfer> {
    return this.http.get<Transfer>(`${this.queriesUrl}/${id}`);
  }

  byStatus(status: TransferStatus): Observable<Transfer[]> {
    return this.http.get<Transfer[]>(`${this.queriesUrl}/status/${status}`);
  }

  byBeneficiary(beneficiaryId: string): Observable<Transfer[]> {
    return this.http.get<Transfer[]>(`${this.queriesUrl}/beneficiary/${beneficiaryId}`);
  }
}
