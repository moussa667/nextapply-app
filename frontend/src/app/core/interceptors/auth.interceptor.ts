import {
  HttpContextToken,
  HttpErrorResponse,
  HttpInterceptorFn,
  HttpRequest,
} from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, finalize, Observable, shareReplay, switchMap, throwError } from 'rxjs';

import { AuthResponse } from '../models/auth.models';
import { AuthService } from '../services/auth.service';

const AUTH_RETRY = new HttpContextToken<boolean>(() => false);

let refreshRequest$: Observable<AuthResponse> | null = null;

export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const authService = inject(AuthService);
  const router = inject(Router);
  const accessToken = authService.getAccessToken();
  const authenticatedRequest =
    accessToken && shouldAttachToken(request)
      ? withAccessToken(request, accessToken, request.context.get(AUTH_RETRY))
      : request;

  return next(authenticatedRequest).pipe(
    catchError((error: unknown) => {
      if (!canRefreshAfter(error, request)) {
        return throwError(() => error);
      }

      if (!authService.getRefreshToken()) {
        authService.clearSession();
        void router.navigate(['/login']);
        return throwError(() => error);
      }

      refreshRequest$ ??= authService.refreshSession().pipe(
        finalize(() => {
          refreshRequest$ = null;
        }),
        shareReplay(1),
      );

      return refreshRequest$.pipe(
        switchMap((response) => next(withAccessToken(request, response.accessToken, true))),
        catchError((refreshError: unknown) => {
          authService.clearSession();
          void router.navigate(['/login']);
          return throwError(() => refreshError);
        }),
      );
    }),
  );
};

function withAccessToken(
  request: HttpRequest<unknown>,
  accessToken: string,
  isRetry: boolean,
): HttpRequest<unknown> {
  return request.clone({
    context: request.context.set(AUTH_RETRY, isRetry),
    setHeaders: {
      Authorization: `Bearer ${accessToken}`,
    },
  });
}

function canRefreshAfter(error: unknown, request: HttpRequest<unknown>): error is HttpErrorResponse {
  return (
    error instanceof HttpErrorResponse &&
    [401, 403].includes(error.status) &&
    !request.context.get(AUTH_RETRY) &&
    !isAuthEndpoint(request.url)
  );
}

function shouldAttachToken(request: HttpRequest<unknown>): boolean {
  return (
    !request.url.includes('/auth/login') &&
    !request.url.includes('/auth/register') &&
    !request.url.includes('/auth/refresh')
  );
}

function isAuthEndpoint(url: string): boolean {
  return (
    url.includes('/auth/login') ||
    url.includes('/auth/register') ||
    url.includes('/auth/refresh') ||
    url.includes('/auth/logout')
  );
}
