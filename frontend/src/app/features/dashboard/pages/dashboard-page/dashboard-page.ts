import { DatePipe } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';

import {
  ActionSummary,
  DashboardSummary,
  getApplicationActionChannelLabel,
  getApplicationActionTypeLabel,
  getApplicationStatusLabel,
} from '../../../../core/models/application.models';
import { ApplicationsService } from '../../../../core/services/applications.service';
import { Badge } from '../../../../shared/ui/badge/badge';
import { EmptyState } from '../../../../shared/ui/empty-state/empty-state';
import { PageHeader } from '../../../../shared/ui/page-header/page-header';
import { StatCard } from '../../../../shared/ui/stat-card/stat-card';
import { ApplicationStatusBadge } from '../../../applications/components/application-status-badge/application-status-badge';

@Component({
  selector: 'app-dashboard-page',
  imports: [
    ApplicationStatusBadge,
    Badge,
    DatePipe,
    EmptyState,
    PageHeader,
    RouterLink,
    StatCard,
    TranslatePipe,
  ],
  templateUrl: './dashboard-page.html',
  styleUrl: './dashboard-page.css',
})
export class DashboardPage implements OnInit {
  private readonly applicationsService = inject(ApplicationsService);
  private readonly translate = inject(TranslateService);

  readonly summary = signal<DashboardSummary | null>(null);
  readonly loading = signal(true);
  readonly refreshing = signal(false);
  readonly hasLoadedOnce = signal(false);
  readonly errorMessage = signal('');

  readonly priorityActions = computed(() => this.summary()?.priorityActions ?? []);
  readonly recentApplications = computed(() => this.summary()?.recentApplications ?? []);
  readonly statusBreakdown = computed(() => this.summary()?.statusBreakdown ?? []);

  protected readonly actionTypeLabel = getApplicationActionTypeLabel;
  protected readonly actionChannelLabel = getApplicationActionChannelLabel;
  protected readonly statusLabel = getApplicationStatusLabel;

  ngOnInit(): void {
    this.loadSummary();
  }

  loadSummary(showLoading = true): void {
    const hasSnapshot = this.hasLoadedOnce();

    if (showLoading && !hasSnapshot) {
      this.loading.set(true);
    } else if (showLoading) {
      this.refreshing.set(true);
    }

    this.errorMessage.set('');

    this.applicationsService
      .getDashboardSummary()
      .pipe(
        finalize(() => {
          this.loading.set(false);
          this.refreshing.set(false);
        }),
      )
      .subscribe({
        next: (summary) => {
          this.summary.set(summary);
          this.hasLoadedOnce.set(true);
        },
        error: () => {
          this.errorMessage.set(
            hasSnapshot
              ? this.translate.instant('dashboard.errorRefresh')
              : this.translate.instant('dashboard.errorLoad'),
          );
        },
      });
  }

  protected priorityTone(action: ActionSummary): 'warning' | 'info' {
    return action.isOverdue ? 'warning' : 'info';
  }
}
