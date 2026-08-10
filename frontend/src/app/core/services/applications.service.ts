import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { map, Observable } from 'rxjs';

import { API_CONFIG } from '../config/api.config';
import {
  ActionsBoardResponse,
  ActionSummary,
  ApplicationsQuery,
  AnalyzeJobOfferRequest,
  ApplicationAction,
  ApplicationActionPlan,
  ApplicationContact,
  ApplicationContactSuggestion,
  ApplicationDetail,
  ApplicationListSort,
  ApplicationRecommendation,
  ApplicationStatusHistory,
  ApplicationSummary,
  InAppReminder,
  InAppRemindersResponse,
  JobOfferAnalysisResponse,
  ChangeApplicationStatusRequest,
  CompleteActionRequest,
  CreateApplicationRequest,
  DashboardSummary,
  OverdueActionsResponse,
  RescheduleActionRequest,
  SaveApplicationContactRequest,
  SuggestedMessageTemplatesResponse,
  TodayActionsResponse,
  UpdateApplicationRequest,
  UpdateActionStateRequest,
} from '../models/application.models';

@Injectable({ providedIn: 'root' })
export class ApplicationsService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${API_CONFIG.baseUrl}/applications`;

  listApplications(query: ApplicationsQuery = {}): Observable<ApplicationSummary[]> {
    let params = new HttpParams().set('archived', query.archived ?? false);

    if (query.q?.trim()) {
      params = params.set('q', query.q.trim());
    }

    if (query.status) {
      params = params.set('status', query.status);
    }

    if (query.doNotFollowUp !== null && query.doNotFollowUp !== undefined) {
      params = params.set('doNotFollowUp', query.doNotFollowUp);
    }

    if (query.sort) {
      params = params.set('sort', query.sort);
    }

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

  getCompanyContactSuggestions(applicationId: string): Observable<ApplicationContactSuggestion[]> {
    return this.http.get<ApplicationContactSuggestion[]>(
      `${this.baseUrl}/${applicationId}/contact-suggestions`,
    );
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

  getApplicationActionPlan(applicationId: string): Observable<ApplicationActionPlan> {
    return this.http.get<ApplicationActionPlan>(`${this.baseUrl}/${applicationId}/action-plan`);
  }

  getApplicationActions(applicationId: string): Observable<ApplicationAction[]> {
    return this.http.get<ApplicationAction[]>(`${this.baseUrl}/${applicationId}/actions`);
  }

  getActionsBoard(): Observable<ActionsBoardResponse> {
    return this.http.get<ActionsBoardResponse>(`${API_CONFIG.baseUrl}/actions/board`);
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

  getDashboardSummary(): Observable<DashboardSummary> {
    return this.http.get<DashboardSummary>(`${API_CONFIG.baseUrl}/dashboard/summary`);
  }

  getUnreadInAppReminders(): Observable<InAppRemindersResponse> {
    return this.http.get<InAppRemindersResponse>(`${API_CONFIG.baseUrl}/reminders/in-app`);
  }

  markReminderRead(reminderId: string): Observable<InAppReminder> {
    return this.http.patch<InAppReminder>(`${API_CONFIG.baseUrl}/reminders/${reminderId}/read`, {});
  }

  getSuggestedMessageTemplates(
    applicationId: string,
    actionId: string,
  ): Observable<SuggestedMessageTemplatesResponse> {
    const params = new HttpParams().set('actionId', actionId);

    return this.http.get<SuggestedMessageTemplatesResponse>(
      `${this.baseUrl}/${applicationId}/suggested-templates`,
      { params },
    );
  }

  analyzeJobOffer(request: AnalyzeJobOfferRequest): Observable<JobOfferAnalysisResponse> {
    return this.http.post<JobOfferAnalysisResponse>(`${this.baseUrl}/offer-analysis`, request);
  }

  markActionDone(
    actionId: string,
    request?: CompleteActionRequest | null,
  ): Observable<ApplicationAction> {
    return this.http.patch<ApplicationAction>(
      `${API_CONFIG.baseUrl}/actions/${actionId}/done`,
      toCompleteActionRequest(request),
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

  rescheduleAction(
    actionId: string,
    request: RescheduleActionRequest,
  ): Observable<ApplicationAction> {
    return this.http.patch<ApplicationAction>(
      `${API_CONFIG.baseUrl}/actions/${actionId}/reschedule`,
      request,
    );
  }
}

function toActionStateRequest(note?: string | null): UpdateActionStateRequest {
  const trimmed = note?.trim();

  return trimmed ? { note: trimmed } : {};
}

function toCompleteActionRequest(
  request?: CompleteActionRequest | null,
): CompleteActionRequest | UpdateActionStateRequest {
  const note = request?.note?.trim();
  const messageSubject = request?.messageSubject?.trim();
  const messageBody = request?.messageBody?.trim();
  const messageTemplateId = request?.messageTemplateId?.trim();
  const usedFitStatement = request?.usedFitStatement?.trim();
  const messagePersonalizationSkills = request?.messagePersonalizationSkills?.filter((skill) => skill.trim());

  return {
    ...(note ? { note } : {}),
    ...(messageTemplateId ? { messageTemplateId } : {}),
    ...(messageSubject ? { messageSubject } : {}),
    ...(messageBody ? { messageBody } : {}),
    ...(request?.messageVariant ? { messageVariant: request.messageVariant } : {}),
    ...(messagePersonalizationSkills?.length
      ? { messagePersonalizationSkills }
      : {}),
    ...(usedFitStatement ? { usedFitStatement } : {}),
  };
}
