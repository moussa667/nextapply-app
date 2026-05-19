import { Routes } from '@angular/router';

import { authGuard } from './core/guards/auth.guard';

export const routes: Routes = [
  {
    path: 'login',
    loadComponent: () =>
      import('./features/auth/pages/login-page/login-page').then((m) => m.LoginPage),
    title: 'Login - NextApply',
  },
  {
    path: 'register',
    loadComponent: () =>
      import('./features/auth/pages/register-page/register-page').then((m) => m.RegisterPage),
    title: 'Register - NextApply',
  },
  {
    path: 'profile',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./features/profile/pages/profile-page/profile-page').then((m) => m.ProfilePage),
    title: 'Profile - NextApply',
  },
  {
    path: 'actions',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./features/actions/pages/actions-page/actions-page').then((m) => m.ActionsPage),
    title: 'Actions - NextApply',
  },
  {
    path: 'applications',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./features/applications/pages/applications-list-page/applications-list-page').then(
        (m) => m.ApplicationsListPage,
      ),
    title: 'Applications - NextApply',
  },
  {
    path: 'applications/new',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./features/applications/pages/application-form-page/application-form-page').then(
        (m) => m.ApplicationFormPage,
      ),
    title: 'New application - NextApply',
  },
  {
    path: 'applications/:id/edit',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./features/applications/pages/application-form-page/application-form-page').then(
        (m) => m.ApplicationFormPage,
      ),
    title: 'Edit application - NextApply',
  },
  {
    path: 'applications/:id',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./features/applications/pages/application-detail-page/application-detail-page').then(
        (m) => m.ApplicationDetailPage,
      ),
    title: 'Application detail - NextApply',
  },
  {
    path: '',
    pathMatch: 'full',
    redirectTo: 'applications',
  },
  {
    path: '**',
    redirectTo: 'applications',
  },
];
