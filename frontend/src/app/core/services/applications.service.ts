import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { map, Observable } from 'rxjs';

import { API_CONFIG } from '../config/api.config';
import {
  ActionSummary,
  ApplicationAction,
  ApplicationContact,
  ApplicationDetail,
  ApplicationRecommendation,
  ApplicationStatusHistory,
  ApplicationSummary,
  ChangeApplicationStatusRequest,
  CreateApplicationRequest,
  OverdueActionsResponse,
  SaveApplicationContactRequest,
  TodayActionsResponse,
  UpdateApplicationRequest,
  UpdateActionStateRequest,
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

  getContacts(applicationId: string): Observable<ApplicationContact[]> {
    return this.http.get<ApplicationContact[]>(`${this.baseUrl}/${applicationId}/contacts`);
  }

  createContact(
    applicationId: string,
    request: SaveApplicationContactRequest,
  ): Observable<ApplicationContact> {
    return this.http.post<ApplicationContact>(`${this.baseUrl}/${applicationId}/contacts`, request);
  }

  updateContact(
    contactId: string,
    request: SaveApplicationContactRequest,
  ): Observable<ApplicationContact> {
    return this.http.put<ApplicationContact>(`${API_CONFIG.baseUrl}/contacts/${contactId}`, request);
  }

  deleteContact(contactId: string): Observable<void> {
    return this.http.delete<void>(`${API_CONFIG.baseUrl}/contacts/${contactId}`);
  }

  getRecommendation(applicationId: string): Observable<ApplicationRecommendation> {
    return this.http.get<ApplicationRecommendation>(`${this.baseUrl}/${applicationId}/recommendation`);
  }

  getApplicationActions(applicationId: string): Observable<ApplicationAction[]> {
    return this.http.get<ApplicationAction[]>(`${this.baseUrl}/${applicationId}/actions`);
  }

  getTodayActions(): Observable<ActionSummary[]> {
    return this.http
      .get<TodayActionsResponse>(`${API_CONFIG.baseUrl}/actions/today`)
      .pipe(map((response) => response.actions ?? []));
  }

  getOverdueActions(): Observable<ActionSummary[]> {
    return this.http
      .get<OverdueActionsResponse>(`${API_CONFIG.baseUrl}/actions/overdue`)
      .pipe(map((response) => response.actions ?? []));
  }

  markActionDone(actionId: string, note?: string | null): Observable<ApplicationAction> {
    return this.http.patch<ApplicationAction>(
      `${API_CONFIG.baseUrl}/actions/${actionId}/done`,
      toActionStateRequest(note),
    );
  }

  markActionSkipped(actionId: string, note?: string | null): Observable<ApplicationAction> {
    return this.http.patch<ApplicationAction>(
      `${API_CONFIG.baseUrl}/actions/${actionId}/skipped`,
      toActionStateRequest(note),
    );
  }

  markActionCanceled(actionId: string, note?: string | null): Observable<ApplicationAction> {
    return this.http.patch<ApplicationAction>(
      `${API_CONFIG.baseUrl}/actions/${actionId}/canceled`,
      toActionStateRequest(note),
    );
  }
}

function toActionStateRequest(note?: string | null): UpdateActionStateRequest {
  const trimmed = note?.trim();

  return trimmed ? { note: trimmed } : {};
}
