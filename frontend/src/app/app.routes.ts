import { Routes } from '@angular/router';

import { authGuard } from './core/guards/auth.guard';
import { superAdminChildGuard, superAdminGuard } from './core/guards/super-admin.guard';

export const routes: Routes = [
  {
    path: 'dashboard',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./features/dashboard/pages/dashboard-page/dashboard-page').then(
        (m) => m.DashboardPage,
      ),
    title: 'Dashboard - NextApply',
  },
  {
    path: 'login',
    loadComponent: () =>
      import('./features/auth/pages/login-page/login-page').then((m) => m.LoginPage),
    title: 'Login - NextApply',
  },
  {
    path: 'forgot-password',
    loadComponent: () =>
      import('./features/auth/pages/forgot-password-page/forgot-password-page').then(
        (m) => m.ForgotPasswordPage,
      ),
    title: 'Forgot password - NextApply',
  },
  {
    path: 'reset-password',
    loadComponent: () =>
      import('./features/auth/pages/reset-password-page/reset-password-page').then(
        (m) => m.ResetPasswordPage,
      ),
    title: 'Reset password - NextApply',
  },
  {
    path: 'verify-email',
    loadComponent: () =>
      import('./features/auth/pages/verify-email-page/verify-email-page').then(
        (m) => m.VerifyEmailPage,
      ),
    title: 'Verify email - NextApply',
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
    path: 'settings',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./features/settings/pages/settings-page/settings-page').then(
        (m) => m.SettingsPage,
      ),
    title: 'Settings - NextApply',
  },
  {
    path: 'admin',
    canActivate: [authGuard, superAdminGuard],
    canActivateChild: [superAdminChildGuard],
    loadComponent: () =>
      import('./features/admin/layout/admin-layout/admin-layout').then((m) => m.AdminLayout),
    children: [
      {
        path: '',
        pathMatch: 'full',
        redirectTo: 'dashboard',
      },
      {
        path: 'dashboard',
        loadComponent: () =>
          import('./features/admin/pages/admin-dashboard-page/admin-dashboard-page').then(
            (m) => m.AdminDashboardPage,
          ),
        title: 'Admin Dashboard - NextApply',
      },
      {
        path: 'users',
        loadComponent: () =>
          import('./features/admin/pages/admin-users-page/admin-users-page').then(
            (m) => m.AdminUsersPage,
          ),
        title: 'Admin Users - NextApply',
      },
      {
        path: 'users/:id',
        loadComponent: () =>
          import('./features/admin/pages/admin-user-detail-page/admin-user-detail-page').then(
            (m) => m.AdminUserDetailPage,
          ),
        title: 'Admin User Detail - NextApply',
      },
      {
        path: 'emails',
        loadComponent: () =>
          import('./features/admin/pages/admin-emails-page/admin-emails-page').then(
            (m) => m.AdminEmailsPage,
          ),
        title: 'Admin Emails - NextApply',
      },
    ],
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
    redirectTo: 'dashboard',
  },
  {
    path: '**',
    redirectTo: 'dashboard',
  },
];
