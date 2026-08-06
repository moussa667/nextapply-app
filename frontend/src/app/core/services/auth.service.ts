import { HttpClient } from '@angular/common/http';
import { computed, inject, Injectable, signal } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, EMPTY, finalize, Observable, tap, throwError } from 'rxjs';

import { API_CONFIG } from '../config/api.config';
import {
  AuthOperationResponse,
  AuthResponse,
  AuthUser,
  ChangePasswordRequest,
  CurrentUser,
  ForgotPasswordRequest,
  LoginRequest,
  RefreshRequest,
  RegisterRequest,
  ResetPasswordRequest,
  UpdateCurrentUserRequest,
} from '../models/auth.models';

const ACCESS_TOKEN_KEY = 'nextapply.accessToken';
const REFRESH_TOKEN_KEY = 'nextapply.refreshToken';
const SESSION_USER_KEY = 'nextapply.user';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

  private readonly accessTokenState = signal<string | null>(this.readStorage(ACCESS_TOKEN_KEY));
  private readonly refreshTokenState = signal<string | null>(this.readStorage(REFRESH_TOKEN_KEY));
  private readonly userState = signal<AuthUser | null>(this.readJson<AuthUser>(SESSION_USER_KEY));

  readonly accessToken = this.accessTokenState.asReadonly();
  readonly refreshToken = this.refreshTokenState.asReadonly();
  readonly currentUser = this.userState.asReadonly();
  readonly isAuthenticated = computed(() =>
    Boolean(this.accessTokenState() && this.refreshTokenState()),
  );

  login(request: LoginRequest): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${API_CONFIG.baseUrl}/auth/login`, request).pipe(
      tap((response) => this.storeSession(response)),
    );
  }

  register(request: RegisterRequest): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${API_CONFIG.baseUrl}/auth/register`, request).pipe(
      tap((response) => this.storeSession(response)),
    );
  }

  forgotPassword(request: ForgotPasswordRequest): Observable<AuthOperationResponse> {
    return this.http.post<AuthOperationResponse>(`${API_CONFIG.baseUrl}/auth/forgot-password`, request);
  }

  resetPassword(request: ResetPasswordRequest): Observable<AuthOperationResponse> {
    return this.http.post<AuthOperationResponse>(`${API_CONFIG.baseUrl}/auth/reset-password`, request);
  }

  verifyEmail(token: string): Observable<AuthOperationResponse> {
    return this.http.get<AuthOperationResponse>(`${API_CONFIG.baseUrl}/auth/verify-email`, {
      params: { token },
    });
  }

  resendVerificationEmail(): Observable<AuthOperationResponse> {
    return this.http.post<AuthOperationResponse>(
      `${API_CONFIG.baseUrl}/auth/resend-verification-email`,
      {},
    );
  }

  updateCurrentUser(request: UpdateCurrentUserRequest): Observable<CurrentUser> {
    return this.http.patch<CurrentUser>(`${API_CONFIG.baseUrl}/users/me`, request).pipe(
      tap((user) => this.setCurrentUser(user)),
    );
  }

  changePassword(request: ChangePasswordRequest): Observable<AuthOperationResponse> {
    return this.http.post<AuthOperationResponse>(
      `${API_CONFIG.baseUrl}/users/me/change-password`,
      request,
    );
  }

  deleteCurrentUser(): Observable<AuthOperationResponse> {
    return this.http.delete<AuthOperationResponse>(`${API_CONFIG.baseUrl}/users/me`);
  }

  refreshSession(): Observable<AuthResponse> {
    const refreshToken = this.getRefreshToken();

    if (!refreshToken) {
      return throwError(() => new Error('Missing refresh token.'));
    }

    const request: RefreshRequest = { refreshToken };

    return this.http.post<AuthResponse>(`${API_CONFIG.baseUrl}/auth/refresh`, request).pipe(
      tap((response) => this.storeSession(response)),
    );
  }

  logout(): void {
    const refreshToken = this.getRefreshToken();

    if (!refreshToken) {
      this.finishLogout();
      return;
    }

    const request: RefreshRequest = { refreshToken };

    this.http
      .post<void>(`${API_CONFIG.baseUrl}/auth/logout`, request)
      .pipe(
        catchError(() => EMPTY),
        finalize(() => this.finishLogout()),
      )
      .subscribe();
  }

  setCurrentUser(user: AuthUser | null): void {
    this.userState.set(user);

    if (user) {
      this.writeStorage(SESSION_USER_KEY, JSON.stringify(user));
      return;
    }

    this.removeStorage(SESSION_USER_KEY);
  }

  clearSession(): void {
    this.accessTokenState.set(null);
    this.refreshTokenState.set(null);
    this.userState.set(null);
    this.removeStorage(ACCESS_TOKEN_KEY);
    this.removeStorage(REFRESH_TOKEN_KEY);
    this.removeStorage(SESSION_USER_KEY);
  }

  getAccessToken(): string | null {
    return this.accessTokenState();
  }

  getRefreshToken(): string | null {
    return this.refreshTokenState();
  }

  getCurrentUserSnapshot(): AuthUser | null {
    return this.userState();
  }

  private storeSession(response: AuthResponse): void {
    this.accessTokenState.set(response.accessToken);
    this.refreshTokenState.set(response.refreshToken);
    this.userState.set(response.user);

    this.writeStorage(ACCESS_TOKEN_KEY, response.accessToken);
    this.writeStorage(REFRESH_TOKEN_KEY, response.refreshToken);
    this.writeStorage(SESSION_USER_KEY, JSON.stringify(response.user));
  }

  private finishLogout(): void {
    this.clearSession();
    void this.router.navigate(['/login']);
  }

  private readStorage(key: string): string | null {
    try {
      return localStorage.getItem(key);
    } catch {
      return null;
    }
  }

  private writeStorage(key: string, value: string): void {
    try {
      localStorage.setItem(key, value);
    } catch {
      // Storage can be unavailable in private browsing or tests.
    }
  }

  private removeStorage(key: string): void {
    try {
      localStorage.removeItem(key);
    } catch {
      // Storage can be unavailable in private browsing or tests.
    }
  }

  private readJson<T>(key: string): T | null {
    const value = this.readStorage(key);

    if (!value) {
      return null;
    }

    try {
      return JSON.parse(value) as T;
    } catch {
      this.removeStorage(key);
      return null;
    }
  }
}
