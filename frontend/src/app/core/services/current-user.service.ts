import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { catchError, Observable, of, tap } from 'rxjs';

import { API_CONFIG } from '../config/api.config';
import { AuthUser, CurrentUser } from '../models/auth.models';
import { AuthService } from './auth.service';

@Injectable({ providedIn: 'root' })
export class CurrentUserService {
  private readonly http = inject(HttpClient);
  private readonly authService = inject(AuthService);

  readonly currentUser = this.authService.currentUser;

  hydrate(): Observable<AuthUser | null> {
    if (!this.authService.isAuthenticated()) {
      this.authService.setCurrentUser(null);
      return of(null);
    }

    return this.http.get<CurrentUser>(`${API_CONFIG.baseUrl}/users/me`).pipe(
      tap((user) => this.authService.setCurrentUser(user)),
      catchError(() => of(this.authService.getCurrentUserSnapshot())),
    );
  }
}
