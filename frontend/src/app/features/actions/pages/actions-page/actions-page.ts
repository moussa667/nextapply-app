import { DatePipe } from '@angular/common';
import { Component, computed, HostListener, inject, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';

import {
  ActionSummary,
  ApplicationActionChannel,
} from '../../../../core/models/application.models';
import { ApplicationsService } from '../../../../core/services/applications.service';
import { RemindersService } from '../../../../core/services/reminders.service';
import { Badge } from '../../../../shared/ui/badge/badge';
import { EmptyState } from '../../../../shared/ui/empty-state/empty-state';
import { PageHeader } from '../../../../shared/ui/page-header/page-header';
import { StatCard } from '../../../../shared/ui/stat-card/stat-card';

@Component({
  selector: 'app-actions-page',
  imports: [Badge, DatePipe, EmptyState, PageHeader, RouterLink, StatCard, TranslatePipe],
  templateUrl: './actions-page.html',
  styleUrl: './actions-page.css',
})
export class ActionsPage implements OnInit {
  private readonly applicationsService = inject(ApplicationsService);
  private readonly remindersService = inject(RemindersService);
  private readonly translate = inject(TranslateService);

  readonly todayActions = signal<ActionSummary[]>([]);
  readonly overdueActions = signal<ActionSummary[]>([]);
  readonly loading = signal(true);
  readonly refreshing = signal(false);
  readonly hasLoadedOnce = signal(false);
  readonly busyId = signal<string | null>(null);
  readonly errorMessage = signal('');
  readonly successMessage = signal('');

  readonly totalVisible = computed(() => this.todayActions().length + this.overdueActions().length);
  readonly todayCount = computed(() => this.todayActions().length);
  readonly overdueCount = computed(() => this.overdueActions().length);

  protected actionTypeLabel(type: import('../../../../core/models/application.models').ApplicationActionType): string {
    return this.translate.instant(`actionType.${type}`);
  }

  ngOnInit(): void {
    this.loadActions();
  }

  @HostListener('document:visibilitychange')
  handleVisibilityChange(): void {
    if (
      typeof document !== 'undefined' &&
      document.visibilityState === 'visible' &&
      this.hasLoadedOnce() &&
      !this.loading() &&
      !this.refreshing() &&
      !this.busyId()
    ) {
      this.loadActions(false);
    }
  }

  loadActions(showLoading = true): void {
    const hasSnapshot = this.hasLoadedOnce();

    if (showLoading && !hasSnapshot) {
      this.loading.set(true);
    } else if (showLoading) {
      this.refreshing.set(true);
    }

    this.errorMessage.set('');

    this.applicationsService
      .getActionsBoard()
      .pipe(
        finalize(() => {
          this.loading.set(false);
          this.refreshing.set(false);
        }),
      )
      .subscribe({
        next: (board) => {
          this.todayActions.set(sortActionSummaries(board.todayActions ?? []));
          this.overdueActions.set(sortActionSummaries(board.overdueActions ?? []));
          this.hasLoadedOnce.set(true);
        },
        error: () => {
          this.errorMessage.set(
            hasSnapshot
              ? this.translate.instant('actions.errorRefresh')
              : this.translate.instant('actions.errorLoad'),
          );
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
        const keyMap = {
          done: 'actions.row.markedDone',
          skipped: 'actions.row.markedSkipped',
          canceled: 'actions.row.markedCanceled',
        } as const;

        this.successMessage.set(this.translate.instant(keyMap[nextState]));
        this.remindersService.loadUnreadReminders();
        this.loadActions(false);
      },
      error: () => this.errorMessage.set(this.translate.instant('actions.errorUpdate')),
    });
  }

  protected formatActionChannel(channel: ApplicationActionChannel | null | undefined): string {
    return channel
      ? this.translate.instant(`actionChannel.${channel}`)
      : this.translate.instant('actions.row.noChannel');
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
