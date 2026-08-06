import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { API_CONFIG } from '../config/api.config';
import {
  AdminAuditLog,
  AdminChangeUserRoleRequest,
  AdminDashboardActivity,
  AdminDashboardSummary,
  AdminEmailLog,
  AdminEmailSendResponse,
  AdminPageResponse,
  AdminSendEmailToSegmentRequest,
  AdminSendEmailToUserRequest,
  AdminUserDetail,
  AdminUserSummary,
  AdminUsersQuery,
} from '../models/admin.models';
import { AuthOperationResponse, UserRole } from '../models/auth.models';

@Injectable({ providedIn: 'root' })
export class AdminService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${API_CONFIG.baseUrl}/admin`;

  getDashboardSummary(): Observable<AdminDashboardSummary> {
    return this.http.get<AdminDashboardSummary>(`${this.baseUrl}/dashboard/summary`);
  }

  getDashboardActivity(days = 14): Observable<AdminDashboardActivity> {
    const params = new HttpParams().set('days', days);

    return this.http.get<AdminDashboardActivity>(`${this.baseUrl}/dashboard/activity`, { params });
  }

  listUsers(query: AdminUsersQuery = {}): Observable<AdminPageResponse<AdminUserSummary>> {
    let params = new HttpParams()
      .set('page', query.page ?? 0)
      .set('size', query.size ?? 20);

    if (query.query?.trim()) {
      params = params.set('query', query.query.trim());
    }

    if (query.role) {
      params = params.set('role', query.role);
    }

    if (query.emailVerified !== null && query.emailVerified !== undefined) {
      params = params.set('emailVerified', query.emailVerified);
    }

    if (query.suspended !== null && query.suspended !== undefined) {
      params = params.set('suspended', query.suspended);
    }

    if (query.active !== null && query.active !== undefined) {
      params = params.set('active', query.active);
    }

    if (query.sort) {
      params = params.set('sort', query.sort);
    }

    return this.http.get<AdminPageResponse<AdminUserSummary>>(`${this.baseUrl}/users`, { params });
  }

  getUserDetail(userId: string): Observable<AdminUserDetail> {
    return this.http.get<AdminUserDetail>(`${this.baseUrl}/users/${userId}`);
  }

  suspendUser(userId: string): Observable<AdminUserDetail> {
    return this.http.patch<AdminUserDetail>(`${this.baseUrl}/users/${userId}/suspend`, {});
  }

  reactivateUser(userId: string): Observable<AdminUserDetail> {
    return this.http.patch<AdminUserDetail>(`${this.baseUrl}/users/${userId}/reactivate`, {});
  }

  changeUserRole(userId: string, role: UserRole): Observable<AdminUserDetail> {
    const request: AdminChangeUserRoleRequest = { role };

    return this.http.patch<AdminUserDetail>(`${this.baseUrl}/users/${userId}/role`, request);
  }

  resendVerification(userId: string): Observable<AuthOperationResponse> {
    return this.http.post<AuthOperationResponse>(
      `${this.baseUrl}/users/${userId}/resend-verification`,
      {},
    );
  }

  sendEmailToUser(request: AdminSendEmailToUserRequest): Observable<AdminEmailSendResponse> {
    return this.http.post<AdminEmailSendResponse>(`${this.baseUrl}/emails/send-to-user`, request);
  }

  sendEmailToSegment(
    request: AdminSendEmailToSegmentRequest,
  ): Observable<AdminEmailSendResponse> {
    return this.http.post<AdminEmailSendResponse>(
      `${this.baseUrl}/emails/send-to-segment`,
      request,
    );
  }

  getEmailLogs(page = 0, size = 20): Observable<AdminPageResponse<AdminEmailLog>> {
    const params = new HttpParams().set('page', page).set('size', size);

    return this.http.get<AdminPageResponse<AdminEmailLog>>(`${this.baseUrl}/emails/logs`, {
      params,
    });
  }

  getAuditLogs(page = 0, size = 20): Observable<AdminPageResponse<AdminAuditLog>> {
    const params = new HttpParams().set('page', page).set('size', size);

    return this.http.get<AdminPageResponse<AdminAuditLog>>(`${this.baseUrl}/audit-logs`, {
      params,
    });
  }
}
