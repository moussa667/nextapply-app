import { DatePipe } from '@angular/common';
import { Component, computed, inject, OnDestroy, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';

import {
  ADMIN_ROLE_OPTIONS,
  ADMIN_USER_SORT_OPTIONS,
  AdminUserSort,
  AdminUserSummary,
  getAdminRoleLabelKey,
} from '../../../../core/models/admin.models';
import { UserRole } from '../../../../core/models/auth.models';
import { AdminService } from '../../../../core/services/admin.service';
import { Badge } from '../../../../shared/ui/badge/badge';
import { EmptyState } from '../../../../shared/ui/empty-state/empty-state';
import { PageHeader } from '../../../../shared/ui/page-header/page-header';
import { StatCard } from '../../../../shared/ui/stat-card/stat-card';

@Component({
  selector: 'app-admin-users-page',
  imports: [Badge, DatePipe, EmptyState, PageHeader, RouterLink, StatCard, TranslatePipe],
  templateUrl: './admin-users-page.html',
  styleUrl: './admin-users-page.css',
})
export class AdminUsersPage implements OnInit, OnDestroy {
  private readonly adminService = inject(AdminService);
  private readonly translate = inject(TranslateService);
  private reloadTimer: ReturnType<typeof setTimeout> | null = null;

  readonly usersResponse = signal<{
    items: AdminUserSummary[];
    totalElements: number;
    totalPages: number;
    page: number;
    size: number;
  } | null>(null);
  readonly loading = signal(true);
  readonly refreshing = signal(false);
  readonly hasLoadedOnce = signal(false);
  readonly errorMessage = signal('');
  readonly successMessage = signal('');
  readonly busyActionKey = signal<string | null>(null);
  readonly searchTerm = signal('');
  readonly roleFilter = signal<UserRole | 'ALL'>('ALL');
  readonly verificationFilter = signal<'ALL' | 'VERIFIED' | 'UNVERIFIED'>('ALL');
  readonly accountStateFilter = signal<'ALL' | 'ACTIVE' | 'SUSPENDED'>('ALL');
  readonly sort = signal<AdminUserSort>('CREATED_AT_DESC');
  readonly page = signal(0);
  readonly size = signal(20);

  readonly users = computed(() => this.usersResponse()?.items ?? []);
  readonly verifiedCount = computed(() => this.users().filter((user) => user.emailVerified).length);
  readonly suspendedCount = computed(() => this.users().filter((user) => user.suspended).length);
  readonly hasNextPage = computed(() => {
    const response = this.usersResponse();
    return !!response && response.page + 1 < response.totalPages;
  });
  readonly hasPreviousPage = computed(() => (this.usersResponse()?.page ?? 0) > 0);
  readonly hasActiveFilters = computed(
    () =>
      !!this.searchTerm().trim() ||
      this.roleFilter() !== 'ALL' ||
      this.verificationFilter() !== 'ALL' ||
      this.accountStateFilter() !== 'ALL' ||
      this.sort() !== 'CREATED_AT_DESC' ||
      this.size() !== 20,
  );
  readonly pageStart = computed(() => {
    const response = this.usersResponse();

    if (!response || response.totalElements === 0) {
      return 0;
    }

    return response.page * response.size + 1;
  });
  readonly pageEnd = computed(() => {
    const response = this.usersResponse();

    if (!response) {
      return 0;
    }

    return Math.min((response.page + 1) * response.size, response.totalElements);
  });

  protected readonly roleOptions = ADMIN_ROLE_OPTIONS;
  protected readonly sortOptions = ADMIN_USER_SORT_OPTIONS;
  protected readonly roleLabelKey = getAdminRoleLabelKey;

  ngOnInit(): void {
    this.loadUsers();
  }

  ngOnDestroy(): void {
    if (this.reloadTimer) {
      clearTimeout(this.reloadTimer);
    }
  }

  updateSearch(event: Event): void {
    this.searchTerm.set((event.target as HTMLInputElement).value);
    this.page.set(0);
    this.scheduleReload();
  }

  updateRoleFilter(event: Event): void {
    const value = (event.target as HTMLSelectElement).value as UserRole | 'ALL';
    this.roleFilter.set(value);
    this.page.set(0);
    this.loadUsers(false);
  }

  updateVerificationFilter(event: Event): void {
    this.verificationFilter.set(
      (event.target as HTMLSelectElement).value as 'ALL' | 'VERIFIED' | 'UNVERIFIED',
    );
    this.page.set(0);
    this.loadUsers(false);
  }

  updateAccountStateFilter(event: Event): void {
    this.accountStateFilter.set(
      (event.target as HTMLSelectElement).value as 'ALL' | 'ACTIVE' | 'SUSPENDED',
    );
    this.page.set(0);
    this.loadUsers(false);
  }

  updateSort(event: Event): void {
    this.sort.set((event.target as HTMLSelectElement).value as AdminUserSort);
    this.page.set(0);
    this.loadUsers(false);
  }

  updateSize(event: Event): void {
    this.size.set(Number((event.target as HTMLSelectElement).value));
    this.page.set(0);
    this.loadUsers(false);
  }

  goToPage(nextPage: number): void {
    const response = this.usersResponse();

    if (!response || nextPage < 0 || nextPage >= response.totalPages || nextPage === response.page) {
      return;
    }

    this.page.set(nextPage);
    this.loadUsers(false);
  }

  resetFilters(): void {
    if (!this.hasActiveFilters()) {
      return;
    }

    this.searchTerm.set('');
    this.roleFilter.set('ALL');
    this.verificationFilter.set('ALL');
    this.accountStateFilter.set('ALL');
    this.sort.set('CREATED_AT_DESC');
    this.page.set(0);
    this.size.set(20);
    this.loadUsers(false);
  }

  toggleSuspension(user: AdminUserSummary): void {
    const actionKey = `status:${user.id}`;
    this.busyActionKey.set(actionKey);
    this.errorMessage.set('');
    this.successMessage.set('');

    const request$ = user.suspended
      ? this.adminService.reactivateUser(user.id)
      : this.adminService.suspendUser(user.id);

    request$.pipe(finalize(() => this.busyActionKey.set(null))).subscribe({
      next: () => {
        this.successMessage.set(
          this.translate.instant(
            user.suspended ? 'admin.users.messages.reactivated' : 'admin.users.messages.suspended',
            { email: user.email },
          ),
        );
        this.loadUsers(false);
      },
      error: () => {
        this.errorMessage.set(this.translate.instant('admin.users.messages.statusError'));
      },
    });
  }

  resendVerification(user: AdminUserSummary): void {
    const actionKey = `verify:${user.id}`;
    this.busyActionKey.set(actionKey);
    this.errorMessage.set('');
    this.successMessage.set('');

    this.adminService
      .resendVerification(user.id)
      .pipe(finalize(() => this.busyActionKey.set(null)))
      .subscribe({
        next: () => {
          this.successMessage.set(
            this.translate.instant('admin.users.messages.verificationSent', {
              email: user.email,
            }),
          );
        },
        error: () => {
          this.errorMessage.set(this.translate.instant('admin.users.messages.verificationError'));
        },
      });
  }

  loadUsers(showLoading = true): void {
    const hasSnapshot = this.hasLoadedOnce();
    const roleFilter = this.roleFilter();
    const verificationFilter = this.verificationFilter();
    const accountStateFilter = this.accountStateFilter();

    if (showLoading && !hasSnapshot) {
      this.loading.set(true);
    } else if (showLoading) {
      this.refreshing.set(true);
    }

    this.errorMessage.set('');

    this.adminService
      .listUsers({
        query: this.searchTerm().trim() || null,
        role: roleFilter === 'ALL' ? null : roleFilter,
        emailVerified: verificationFilter === 'ALL' ? null : verificationFilter === 'VERIFIED',
        suspended:
          accountStateFilter === 'SUSPENDED'
            ? true
            : accountStateFilter === 'ALL'
              ? null
              : false,
        active: accountStateFilter === 'ACTIVE' ? true : null,
        sort: this.sort(),
        page: this.page(),
        size: this.size(),
      })
      .pipe(
        finalize(() => {
          this.loading.set(false);
          this.refreshing.set(false);
        }),
      )
      .subscribe({
        next: (response) => {
          this.usersResponse.set(response);
          this.hasLoadedOnce.set(true);
        },
        error: () => {
          this.errorMessage.set(
            hasSnapshot
              ? this.translate.instant('admin.users.messages.refreshError')
              : this.translate.instant('admin.users.messages.loadError'),
          );
        },
      });
  }

  isBusy(actionKey: string): boolean {
    return this.busyActionKey() === actionKey;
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

  private scheduleReload(): void {
    if (this.reloadTimer) {
      clearTimeout(this.reloadTimer);
    }

    this.reloadTimer = setTimeout(() => {
      this.loadUsers(false);
      this.reloadTimer = null;
    }, 250);
  }
}
