import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { API_CONFIG } from '../config/api.config';
import { CvSkill, ProfileCvDetail, ProfileCvSummary } from '../models/profile.models';

@Injectable({ providedIn: 'root' })
export class ProfileCvService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${API_CONFIG.baseUrl}/profile/cvs`;

  listCvs(): Observable<ProfileCvSummary[]> {
    return this.http.get<ProfileCvSummary[]>(this.baseUrl);
  }

  getCv(cvId: string): Observable<ProfileCvDetail> {
    return this.http.get<ProfileCvDetail>(`${this.baseUrl}/${cvId}`);
  }

  uploadCv(file: File, displayName?: string | null): Observable<ProfileCvDetail> {
    const formData = new FormData();
    formData.append('file', file);

    if (displayName?.trim()) {
      formData.append('displayName', displayName.trim());
    }

    return this.http.post<ProfileCvDetail>(this.baseUrl, formData);
  }

  deleteCv(cvId: string): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${cvId}`);
  }

  makeDefault(cvId: string): Observable<ProfileCvDetail> {
    return this.http.patch<ProfileCvDetail>(`${this.baseUrl}/${cvId}/default`, {});
  }

  reanalyze(cvId: string): Observable<ProfileCvDetail> {
    return this.http.post<ProfileCvDetail>(`${this.baseUrl}/${cvId}/reanalyze`, {});
  }

  addManualSkill(cvId: string, displayName: string): Observable<CvSkill> {
    return this.http.post<CvSkill>(`${this.baseUrl}/${cvId}/skills`, {
      displayName,
    });
  }

  updateSkill(
    cvId: string,
    skillId: string,
    request: { displayName?: string | null; verified?: boolean | null },
  ): Observable<CvSkill> {
    return this.http.patch<CvSkill>(`${this.baseUrl}/${cvId}/skills/${skillId}`, request);
  }

  deleteSkill(cvId: string, skillId: string): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${cvId}/skills/${skillId}`);
  }
}
