import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { API_CONFIG } from '../config/api.config';
import {
  ApplicationDetail,
  ApplicationStatusHistory,
  ApplicationSummary,
  ChangeApplicationStatusRequest,
  CreateApplicationRequest,
  UpdateApplicationRequest,
} from '../models/application.models';

@Injectable({ providedIn: 'root' })
export class ApplicationsService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${API_CONFIG.baseUrl}/applications`;

  listApplications(archived = false): Observable<ApplicationSummary[]> {
    const params = new HttpParams().set('archived', archived);

    return this.http.get<ApplicationSummary[]>(this.baseUrl, { params });
  }

  getApplication(id: string): Observable<ApplicationDetail> {
    return this.http.get<ApplicationDetail>(`${this.baseUrl}/${id}`);
  }

  createApplication(request: CreateApplicationRequest): Observable<ApplicationDetail> {
    return this.http.post<ApplicationDetail>(this.baseUrl, request);
  }

  updateApplication(id: string, request: UpdateApplicationRequest): Observable<ApplicationDetail> {
    return this.http.put<ApplicationDetail>(`${this.baseUrl}/${id}`, request);
  }

  archiveApplication(id: string): Observable<void> {
    return this.http.patch<void>(`${this.baseUrl}/${id}/archive`, {});
  }

  unarchiveApplication(id: string): Observable<void> {
    return this.http.patch<void>(`${this.baseUrl}/${id}/unarchive`, {});
  }

  changeStatus(
    id: string,
    request: ChangeApplicationStatusRequest,
  ): Observable<ApplicationDetail> {
    return this.http.patch<ApplicationDetail>(`${this.baseUrl}/${id}/status`, request);
  }

  getStatusHistory(id: string): Observable<ApplicationStatusHistory[]> {
    return this.http.get<ApplicationStatusHistory[]>(`${this.baseUrl}/${id}/status-history`);
  }
}
