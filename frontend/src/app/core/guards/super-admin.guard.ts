import { inject } from '@angular/core';
import { CanActivateChildFn, CanActivateFn, Router } from '@angular/router';
import { catchError, map, of } from 'rxjs';

import { isSuperAdmin } from '../models/auth.models';
import { AuthService } from '../services/auth.service';
import { CurrentUserService } from '../services/current-user.service';

export const superAdminGuard: CanActivateFn = (_route, state) =>
  authorizeSuperAdmin(state.url);

export const superAdminChildGuard: CanActivateChildFn = (_route, state) =>
  authorizeSuperAdmin(state.url);

function authorizeSuperAdmin(returnUrl: string) {
  const authService = inject(AuthService);
  const currentUserService = inject(CurrentUserService);
  const router = inject(Router);

  if (!authService.isAuthenticated()) {
    return router.createUrlTree(['/login'], {
      queryParams: { returnUrl },
    });
  }

  const currentUser = authService.getCurrentUserSnapshot();

  if (isSuperAdmin(currentUser)) {
    return true;
  }

  if (currentUser?.role === 'USER') {
    return router.createUrlTree(['/dashboard']);
  }

  return currentUserService.hydrate().pipe(
    map((user) => (isSuperAdmin(user) ? true : router.createUrlTree(['/dashboard']))),
    catchError(() => of(router.createUrlTree(['/dashboard']))),
  );
}
