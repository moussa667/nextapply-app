import { DatePipe } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';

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
  ],
  templateUrl: './dashboard-page.html',
  styleUrl: './dashboard-page.css',
})
export class DashboardPage implements OnInit {
  private readonly applicationsService = inject(ApplicationsService);

  readonly summary = signal<DashboardSummary | null>(null);
  readonly loading = signal(true);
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
    if (showLoading) {
      this.loading.set(true);
    }

    this.errorMessage.set('');

    this.applicationsService
      .getDashboardSummary()
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (summary) => this.summary.set(summary),
        error: () => {
          this.summary.set(null);
          this.errorMessage.set('Impossible de charger le dashboard pour le moment.');
        },
      });
  }

  protected priorityTone(action: ActionSummary): 'warning' | 'info' {
    return action.isOverdue ? 'warning' : 'info';
  }
}
