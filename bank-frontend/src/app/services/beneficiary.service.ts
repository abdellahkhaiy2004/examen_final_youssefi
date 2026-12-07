import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { API } from '../core/api';
import { Beneficiary, BeneficiaryRequest } from '../models/beneficiary.model';
import { IdResponse, StoredEvent } from '../models/common.model';

/** Client of beneficiary-service: command side (write) and query side (read). */
@Injectable({ providedIn: 'root' })
export class BeneficiaryService {
  private readonly http = inject(HttpClient);
  private readonly commandsUrl = `${API.beneficiary}/commands/beneficiaries`;
  private readonly queriesUrl = `${API.beneficiary}/queries/beneficiaries`;

  // ---- Command side ----

  create(request: BeneficiaryRequest): Observable<IdResponse> {
    return this.http.post<IdResponse>(this.commandsUrl, request);
  }

  update(id: string, request: BeneficiaryRequest): Observable<IdResponse> {
    return this.http.put<IdResponse>(`${this.commandsUrl}/${id}`, request);
  }

  delete(id: string): Observable<IdResponse> {
    return this.http.delete<IdResponse>(`${this.commandsUrl}/${id}`);
  }

  /** Events of the aggregate, read from the Event Store. */
  events(id: string): Observable<StoredEvent[]> {
    return this.http.get<StoredEvent[]>(`${this.commandsUrl}/${id}/events`);
  }

  // ---- Query side ----

  getAll(): Observable<Beneficiary[]> {
    return this.http.get<Beneficiary[]>(this.queriesUrl);
  }

  getById(id: string): Observable<Beneficiary> {
    return this.http.get<Beneficiary>(`${this.queriesUrl}/${id}`);
  }

  search(keyword: string): Observable<Beneficiary[]> {
    const params = new HttpParams().set('keyword', keyword);
    return this.http.get<Beneficiary[]>(`${this.queriesUrl}/search`, { params });
  }
}
