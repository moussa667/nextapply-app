import { DatePipe } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { forkJoin, finalize } from 'rxjs';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';

import {
  AdminAuditLog,
  AdminDashboardSummary,
  AdminRecentUser,
  getAdminAuditActionLabelKey,
  getAdminEmailTargetLabelKey,
  getAdminRoleLabelKey,
} from '../../../../core/models/admin.models';
import { AdminService } from '../../../../core/services/admin.service';
import { Badge } from '../../../../shared/ui/badge/badge';
import { PageHeader } from '../../../../shared/ui/page-header/page-header';
import { StatCard } from '../../../../shared/ui/stat-card/stat-card';

interface DecoratedActivityRow {
  date: string;
  registrations: number;
  activeUsers: number;
  registrationsWidth: string;
  activeUsersWidth: string;
}

@Component({
  selector: 'app-admin-dashboard-page',
  imports: [Badge, DatePipe, PageHeader, RouterLink, StatCard, TranslatePipe],
  templateUrl: './admin-dashboard-page.html',
  styleUrl: './admin-dashboard-page.css',
})
export class AdminDashboardPage implements OnInit {
  private readonly adminService = inject(AdminService);
  private readonly translate = inject(TranslateService);

  readonly summary = signal<AdminDashboardSummary | null>(null);
  readonly auditEntries = signal<AdminAuditLog[]>([]);
  readonly loading = signal(true);
  readonly refreshing = signal(false);
  readonly hasLoadedOnce = signal(false);
  readonly errorMessage = signal('');

  readonly activityRows = computed<DecoratedActivityRow[]>(() => {
    const summary = this.summary();

    if (!summary) {
      return [];
    }

    const registrations = new Map(
      this.activityRegistrations().map((point) => [point.date, point.count] as const),
    );
    const activeUsers = new Map(
      this.activityActiveUsers().map((point) => [point.date, point.count] as const),
    );
    const maxCount = Math.max(
      1,
      ...this.activityRegistrations().map((point) => point.count),
      ...this.activityActiveUsers().map((point) => point.count),
    );
    const dates = Array.from(new Set([...registrations.keys(), ...activeUsers.keys()])).sort();

    return dates.map((date) => {
      const registrationCount = registrations.get(date) ?? 0;
      const activeUserCount = activeUsers.get(date) ?? 0;

      return {
        date,
        registrations: registrationCount,
        activeUsers: activeUserCount,
        registrationsWidth: `${(registrationCount / maxCount) * 100}%`,
        activeUsersWidth: `${(activeUserCount / maxCount) * 100}%`,
      };
    });
  });

  readonly problemAccounts = computed(() => {
    const currentSummary = this.summary();

    if (!currentSummary) {
      return [];
    }

    const candidates = [
      ...currentSummary.recentRegistrations,
      ...currentSummary.recentVerifiedUsers,
      ...currentSummary.recentActiveUsers,
    ];
    const uniqueAccounts = new Map<string, AdminRecentUser>();

    for (const user of candidates) {
      if (!user.emailVerified || user.suspended) {
        uniqueAccounts.set(user.id, user);
      }
    }

    return Array.from(uniqueAccounts.values())
      .sort((left, right) => Number(right.suspended) - Number(left.suspended))
      .slice(0, 6);
  });

  private readonly activityRegistrations = signal<{ date: string; count: number }[]>([]);
  private readonly activityActiveUsers = signal<{ date: string; count: number }[]>([]);

  protected readonly roleLabelKey = getAdminRoleLabelKey;
  protected readonly auditLabelKey = getAdminAuditActionLabelKey;
  protected readonly emailTargetLabelKey = getAdminEmailTargetLabelKey;

  ngOnInit(): void {
    this.loadDashboard();
  }

  loadDashboard(showLoading = true): void {
    const hasSnapshot = this.hasLoadedOnce();

    if (showLoading && !hasSnapshot) {
      this.loading.set(true);
    } else if (showLoading) {
      this.refreshing.set(true);
    }

    this.errorMessage.set('');

    forkJoin({
      summary: this.adminService.getDashboardSummary(),
      activity: this.adminService.getDashboardActivity(14),
      auditLogs: this.adminService.getAuditLogs(0, 6),
    })
      .pipe(
        finalize(() => {
          this.loading.set(false);
          this.refreshing.set(false);
        }),
      )
      .subscribe({
        next: ({ summary, activity, auditLogs }) => {
          this.summary.set(summary);
          this.activityRegistrations.set(activity.registrations ?? []);
          this.activityActiveUsers.set(activity.activeUsers ?? []);
          this.auditEntries.set(auditLogs.items ?? []);
          this.hasLoadedOnce.set(true);
        },
        error: () => {
          this.errorMessage.set(
            hasSnapshot
              ? this.translate.instant('admin.dashboard.errors.refresh')
              : this.translate.instant('admin.dashboard.errors.load'),
          );
        },
      });
  }

  roleTone(role: AdminRecentUser['role']): 'neutral' | 'primary' {
    return role === 'SUPER_ADMIN' ? 'primary' : 'neutral';
  }

  verificationTone(emailVerified: boolean): 'success' | 'warning' {
    return emailVerified ? 'success' : 'warning';
  }

  statusTone(suspended: boolean): 'neutral' | 'danger' {
    return suspended ? 'danger' : 'neutral';
  }

  auditTone(entry: AdminAuditLog): 'warning' | 'info' | 'primary' {
    if (entry.actionType === 'USER_SUSPENDED') {
      return 'warning';
    }

    if (entry.actionType.startsWith('ADMIN_EMAIL_SENT')) {
      return 'info';
    }

    return 'primary';
  }

  formatDecimal(value: number, maximumFractionDigits = 1): string {
    return new Intl.NumberFormat(this.translate.currentLang === 'fr' ? 'fr-FR' : 'en-US', {
      minimumFractionDigits: 0,
      maximumFractionDigits,
    }).format(value ?? 0);
  }

  formatPercent(value: number): string {
    return new Intl.NumberFormat(this.translate.currentLang === 'fr' ? 'fr-FR' : 'en-US', {
      style: 'percent',
      minimumFractionDigits: 0,
      maximumFractionDigits: 0,
    }).format(value ?? 0);
  }
}
