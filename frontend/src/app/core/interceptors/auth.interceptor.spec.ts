import {
  HttpClient,
  HttpErrorResponse,
  provideHttpClient,
  withInterceptors,
} from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';

import { AuthResponse } from '../models/auth.models';
import { AuthService } from '../services/auth.service';
import { authInterceptor } from './auth.interceptor';

describe('authInterceptor', () => {
  let http: HttpClient;
  let httpTestingController: HttpTestingController;
  let authService: {
    getAccessToken: ReturnType<typeof vi.fn>;
    getRefreshToken: ReturnType<typeof vi.fn>;
    refreshSession: ReturnType<typeof vi.fn>;
    clearSession: ReturnType<typeof vi.fn>;
  };
  let router: {
    navigate: ReturnType<typeof vi.fn>;
  };

  beforeEach(() => {
    authService = {
      getAccessToken: vi.fn(() => 'stale-access-token'),
      getRefreshToken: vi.fn(() => 'refresh-token'),
      refreshSession: vi.fn(),
      clearSession: vi.fn(),
    };
    router = {
      navigate: vi.fn().mockResolvedValue(true),
    };

    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        {
          provide: AuthService,
          useValue: authService,
        },
        {
          provide: Router,
          useValue: router,
        },
      ],
    });

    http = TestBed.inject(HttpClient);
    httpTestingController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpTestingController.verify();
  });

  it('keeps the session when the retried request still fails after a successful refresh', () => {
    const refreshResponse: AuthResponse = {
      accessToken: 'fresh-access-token',
      refreshToken: 'fresh-refresh-token',
      user: {
        id: 'user-id',
        email: 'demo@nextapply.app',
        firstName: 'Demo',
        lastName: 'Candidate',
        emailVerified: true,
      },
    };
    authService.refreshSession.mockReturnValue(of(refreshResponse));

    let actualError: HttpErrorResponse | undefined;
    http.post('/api/v1/profile/cvs', new FormData()).subscribe({
      error: (error) => {
        actualError = error;
      },
    });

    const initialRequest = httpTestingController.expectOne('/api/v1/profile/cvs');
    expect(initialRequest.request.headers.get('Authorization')).toBe('Bearer stale-access-token');
    initialRequest.flush({}, { status: 403, statusText: 'Forbidden' });

    const retriedRequest = httpTestingController.expectOne('/api/v1/profile/cvs');
    expect(retriedRequest.request.headers.get('Authorization')).toBe('Bearer fresh-access-token');
    retriedRequest.flush({}, { status: 403, statusText: 'Forbidden' });

    expect(authService.refreshSession).toHaveBeenCalledTimes(1);
    expect(authService.clearSession).not.toHaveBeenCalled();
    expect(router.navigate).not.toHaveBeenCalled();
    expect(actualError?.status).toBe(403);
  });

  it('clears the session when the refresh attempt itself fails', () => {
    authService.refreshSession.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 401, statusText: 'Unauthorized' })),
    );

    let actualError: HttpErrorResponse | undefined;
    http.get('/api/v1/users/me').subscribe({
      error: (error) => {
        actualError = error;
      },
    });

    const initialRequest = httpTestingController.expectOne('/api/v1/users/me');
    initialRequest.flush({}, { status: 403, statusText: 'Forbidden' });

    expect(authService.clearSession).toHaveBeenCalledTimes(1);
    expect(router.navigate).toHaveBeenCalledWith(['/login']);
    expect(actualError?.status).toBe(401);
  });
});
