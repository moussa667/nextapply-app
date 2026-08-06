import { DatePipe } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';

import {
  AdminActionSnippet,
  ADMIN_ROLE_OPTIONS,
  AdminUserDetail,
  getAdminRoleLabelKey,
} from '../../../../core/models/admin.models';
import {
  getApplicationActionStatusLabel,
  getApplicationActionTypeLabel,
} from '../../../../core/models/application.models';
import { UserRole } from '../../../../core/models/auth.models';
import { AdminService } from '../../../../core/services/admin.service';
import { Badge } from '../../../../shared/ui/badge/badge';
import { PageHeader } from '../../../../shared/ui/page-header/page-header';
import { StatCard } from '../../../../shared/ui/stat-card/stat-card';
import { ApplicationStatusBadge } from '../../../applications/components/application-status-badge/application-status-badge';

@Component({
  selector: 'app-admin-user-detail-page',
  imports: [
    ApplicationStatusBadge,
    Badge,
    DatePipe,
    PageHeader,
    RouterLink,
    StatCard,
    TranslatePipe,
  ],
  templateUrl: './admin-user-detail-page.html',
  styleUrl: './admin-user-detail-page.css',
})
export class AdminUserDetailPage implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly adminService = inject(AdminService);
  private readonly translate = inject(TranslateService);

  readonly user = signal<AdminUserDetail | null>(null);
  readonly loading = signal(true);
  readonly errorMessage = signal('');
  readonly successMessage = signal('');
  readonly changingRole = signal(false);
  readonly togglingStatus = signal(false);
  readonly resendingVerification = signal(false);
  readonly roleDraft = signal<UserRole>('USER');

  readonly usage = computed(() => this.user()?.usage ?? null);
  readonly recentApplications = computed(() => this.user()?.recentApplications ?? []);
  readonly recentActions = computed(() => this.user()?.recentActions ?? []);
  readonly pageTitle = computed(() => {
    const currentUser = this.user();

    return currentUser
      ? `${currentUser.firstName} ${currentUser.lastName}`
      : this.translate.instant('admin.userDetail.title');
  });

  protected readonly roleOptions = ADMIN_ROLE_OPTIONS;
  protected readonly roleLabelKey = getAdminRoleLabelKey;
  protected readonly actionTypeLabel = getApplicationActionTypeLabel;
  protected readonly actionStatusLabel = getApplicationActionStatusLabel;

  ngOnInit(): void {
    const userId = this.route.snapshot.paramMap.get('id');

    if (!userId) {
      this.loading.set(false);
      this.errorMessage.set(this.translate.instant('admin.userDetail.errors.missingUser'));
      return;
    }

    this.loadUser(userId);
  }

  updateRoleDraft(event: Event): void {
    this.roleDraft.set((event.target as HTMLSelectElement).value as UserRole);
  }

  toggleSuspension(): void {
    const currentUser = this.user();

    if (!currentUser) {
      return;
    }

    this.togglingStatus.set(true);
    this.errorMessage.set('');
    this.successMessage.set('');

    const request$ = currentUser.suspended
      ? this.adminService.reactivateUser(currentUser.id)
      : this.adminService.suspendUser(currentUser.id);

    request$.pipe(finalize(() => this.togglingStatus.set(false))).subscribe({
      next: (updatedUser) => {
        this.user.set(updatedUser);
        this.roleDraft.set(updatedUser.role);
        this.successMessage.set(
          this.translate.instant(
            currentUser.suspended
              ? 'admin.userDetail.messages.reactivated'
              : 'admin.userDetail.messages.suspended',
            {
              email: updatedUser.email,
            },
          ),
        );
      },
      error: () => {
        this.errorMessage.set(this.translate.instant('admin.userDetail.messages.statusError'));
      },
    });
  }

  changeRole(): void {
    const currentUser = this.user();

    if (!currentUser || currentUser.role === this.roleDraft()) {
      return;
    }

    this.changingRole.set(true);
    this.errorMessage.set('');
    this.successMessage.set('');

    this.adminService
      .changeUserRole(currentUser.id, this.roleDraft())
      .pipe(finalize(() => this.changingRole.set(false)))
      .subscribe({
        next: (updatedUser) => {
          this.user.set(updatedUser);
          this.roleDraft.set(updatedUser.role);
          this.successMessage.set(
            this.translate.instant('admin.userDetail.messages.roleChanged', {
              email: updatedUser.email,
            }),
          );
        },
        error: () => {
          this.errorMessage.set(this.translate.instant('admin.userDetail.messages.roleError'));
        },
      });
  }

  resendVerification(): void {
    const currentUser = this.user();

    if (!currentUser) {
      return;
    }

    this.resendingVerification.set(true);
    this.errorMessage.set('');
    this.successMessage.set('');

    this.adminService
      .resendVerification(currentUser.id)
      .pipe(finalize(() => this.resendingVerification.set(false)))
      .subscribe({
        next: () => {
          this.successMessage.set(
            this.translate.instant('admin.userDetail.messages.verificationSent', {
              email: currentUser.email,
            }),
          );
        },
        error: () => {
          this.errorMessage.set(
            this.translate.instant('admin.userDetail.messages.verificationError'),
          );
        },
      });
  }

  roleTone(role: UserRole): 'neutral' | 'primary' {
    return role === 'SUPER_ADMIN' ? 'primary' : 'neutral';
  }

  verificationTone(emailVerified: boolean): 'success' | 'warning' {
    return emailVerified ? 'success' : 'warning';
  }

  statusTone(suspended: boolean): 'success' | 'danger' {
    return suspended ? 'danger' : 'success';
  }

  actionStatusTone(action: AdminActionSnippet): 'warning' | 'success' | 'neutral' | 'danger' {
    if (action.status === 'PENDING') {
      return 'warning';
    }

    if (action.status === 'DONE') {
      return 'success';
    }

    if (action.status === 'CANCELED') {
      return 'danger';
    }

    return 'neutral';
  }

  private loadUser(userId: string): void {
    this.loading.set(true);
    this.errorMessage.set('');

    this.adminService
      .getUserDetail(userId)
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (user) => {
          this.user.set(user);
          this.roleDraft.set(user.role);
        },
        error: () => {
          this.errorMessage.set(this.translate.instant('admin.userDetail.errors.load'));
        },
      });
  }
}
