import { DatePipe } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { finalize, forkJoin } from 'rxjs';

import {
  ActionSummary,
  ApplicationActionChannel,
  getApplicationActionChannelLabel,
  getApplicationActionTypeLabel,
} from '../../../../core/models/application.models';
import { ApplicationsService } from '../../../../core/services/applications.service';
import { Badge } from '../../../../shared/ui/badge/badge';
import { EmptyState } from '../../../../shared/ui/empty-state/empty-state';
import { PageHeader } from '../../../../shared/ui/page-header/page-header';
import { StatCard } from '../../../../shared/ui/stat-card/stat-card';

@Component({
  selector: 'app-actions-page',
  imports: [Badge, DatePipe, EmptyState, PageHeader, RouterLink, StatCard],
  templateUrl: './actions-page.html',
  styleUrl: './actions-page.css',
})
export class ActionsPage implements OnInit {
  private readonly applicationsService = inject(ApplicationsService);

  readonly todayActions = signal<ActionSummary[]>([]);
  readonly overdueActions = signal<ActionSummary[]>([]);
  readonly loading = signal(true);
  readonly busyId = signal<string | null>(null);
  readonly errorMessage = signal('');
  readonly successMessage = signal('');

  readonly totalVisible = computed(() => this.todayActions().length + this.overdueActions().length);
  readonly todayCount = computed(() => this.todayActions().length);
  readonly overdueCount = computed(() => this.overdueActions().length);

  protected readonly actionTypeLabel = getApplicationActionTypeLabel;
  protected readonly actionChannelLabel = getApplicationActionChannelLabel;

  ngOnInit(): void {
    this.loadActions();
  }

  loadActions(showLoading = true): void {
    if (showLoading) {
      this.loading.set(true);
    }

    this.errorMessage.set('');

    forkJoin({
      today: this.applicationsService.getTodayActions(),
      overdue: this.applicationsService.getOverdueActions(),
    })
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: ({ today, overdue }) => {
          this.todayActions.set(sortActionSummaries(today));
          this.overdueActions.set(sortActionSummaries(overdue));
        },
        error: () => {
          this.todayActions.set([]);
          this.overdueActions.set([]);
          this.errorMessage.set('Impossible de charger les actions du moment.');
        },
      });
  }

  updateAction(action: ActionSummary, nextState: 'done' | 'skipped' | 'canceled'): void {
    this.busyId.set(action.id);
    this.errorMessage.set('');
    this.successMessage.set('');

    const request$ =
      nextState === 'done'
        ? this.applicationsService.markActionDone(action.id)
        : nextState === 'skipped'
          ? this.applicationsService.markActionSkipped(action.id)
          : this.applicationsService.markActionCanceled(action.id);

    request$.pipe(finalize(() => this.busyId.set(null))).subscribe({
      next: () => {
        const messages = {
          done: 'Action marquée comme faite.',
          skipped: 'Action ignorée.',
          canceled: 'Action annulée.',
        } as const;

        this.successMessage.set(messages[nextState]);
        this.loadActions(false);
      },
      error: () => this.errorMessage.set('Impossible de mettre à jour cette action.'),
    });
  }

  protected formatActionChannel(channel: ApplicationActionChannel | null | undefined): string {
    return channel ? this.actionChannelLabel(channel) : 'Non défini';
  }
}

function sortActionSummaries(actions: ActionSummary[]): ActionSummary[] {
  return [...actions].sort((left, right) => {
    const leftDate = left.recommendedFor ? new Date(left.recommendedFor).getTime() : Number.MAX_SAFE_INTEGER;
    const rightDate = right.recommendedFor
      ? new Date(right.recommendedFor).getTime()
      : Number.MAX_SAFE_INTEGER;

    if (leftDate !== rightDate) {
      return leftDate - rightDate;
    }

    return left.companyName.localeCompare(right.companyName);
  });
}
