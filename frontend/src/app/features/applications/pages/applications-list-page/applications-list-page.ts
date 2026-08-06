import { DatePipe } from '@angular/common';
import { Component, computed, inject, OnDestroy, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';

import {
  APPLICATION_STATUS_OPTIONS,
  ApplicationActionType,
  ApplicationFollowUpState,
  ApplicationListSort,
  ApplicationStatus,
  ApplicationSummary,
  getApplicationStatusLabel,
} from '../../../../core/models/application.models';
import { ApplicationsService } from '../../../../core/services/applications.service';
import { RemindersService } from '../../../../core/services/reminders.service';
import { EmptyState } from '../../../../shared/ui/empty-state/empty-state';
import { PageHeader } from '../../../../shared/ui/page-header/page-header';
import { StatCard } from '../../../../shared/ui/stat-card/stat-card';
import { ApplicationStatusBadge } from '../../components/application-status-badge/application-status-badge';

@Component({
  selector: 'app-applications-list-page',
  imports: [ApplicationStatusBadge, DatePipe, EmptyState, PageHeader, RouterLink, StatCard, TranslatePipe],
  templateUrl: './applications-list-page.html',
  styleUrl: './applications-list-page.css',
})
export class ApplicationsListPage implements OnInit, OnDestroy {
  private readonly applicationsService = inject(ApplicationsService);
  private readonly remindersService = inject(RemindersService);
  private readonly translate = inject(TranslateService);
  private reloadTimer: ReturnType<typeof setTimeout> | null = null;

  readonly applications = signal<ApplicationSummary[]>([]);
  readonly archivedView = signal(false);
  readonly loading = signal(true);
  readonly refreshing = signal(false);
  readonly hasLoadedOnce = signal(false);
  readonly busyId = signal<string | null>(null);
  readonly errorMessage = signal('');
  readonly successMessage = signal('');
  readonly searchTerm = signal('');
  readonly statusFilter = signal<ApplicationStatus | 'ALL'>('ALL');
  readonly followUpFilter = signal<'ALL' | 'ALLOWED' | 'BLOCKED'>('ALL');
  readonly sort = signal<ApplicationListSort>('UPDATED_AT_DESC');

  readonly visibleApplications = computed(() => this.applications());
  readonly blockedFollowUpCount = computed(
    () => this.applications().filter((application) => this.resolveFollowUpState(application) === 'BLOCKED').length,
  );
  readonly unscheduledFollowUpCount = computed(
    () => this.applications().filter((application) => this.resolveFollowUpState(application) === 'UNSCHEDULED').length,
  );
  readonly hasActiveFilters = computed(
    () =>
      !!this.searchTerm().trim() ||
      this.statusFilter() !== 'ALL' ||
      this.followUpFilter() !== 'ALL' ||
      this.sort() !== 'UPDATED_AT_DESC',
  );

  readonly interviewCount = computed(
    () =>
      this.applications().filter((application) =>
        ['INTERVIEW', 'TECHNICAL_TEST'].includes(application.currentStatus),
      ).length,
  );

  protected readonly statusOptions = APPLICATION_STATUS_OPTIONS;
  protected readonly statusLabel = getApplicationStatusLabel;

  ngOnInit(): void {
    this.loadApplications();
  }

  ngOnDestroy(): void {
    if (this.reloadTimer) {
      clearTimeout(this.reloadTimer);
    }
  }

  setArchivedView(archived: boolean): void {
    if (this.archivedView() === archived) {
      return;
    }

    this.archivedView.set(archived);
    this.loadApplications();
  }

  updateSearch(event: Event): void {
    this.searchTerm.set((event.target as HTMLInputElement).value);
    this.scheduleReload();
  }

  updateStatusFilter(event: Event): void {
    const value = (event.target as HTMLSelectElement).value;
    this.statusFilter.set(value === 'ALL' ? 'ALL' : (value as ApplicationStatus));
    this.loadApplications(false);
  }

  updateFollowUpFilter(event: Event): void {
    this.followUpFilter.set((event.target as HTMLSelectElement).value as 'ALL' | 'ALLOWED' | 'BLOCKED');
    this.loadApplications(false);
  }

  updateSort(event: Event): void {
    this.sort.set((event.target as HTMLSelectElement).value as ApplicationListSort);
    this.loadApplications(false);
  }

  resetFilters(): void {
    if (!this.hasActiveFilters()) {
      return;
    }

    this.searchTerm.set('');
    this.statusFilter.set('ALL');
    this.followUpFilter.set('ALL');
    this.sort.set('UPDATED_AT_DESC');
    this.loadApplications(false);
  }

  toggleArchive(application: ApplicationSummary): void {
    this.busyId.set(application.id);
    this.errorMessage.set('');
    this.successMessage.set('');

    const request$ = application.archived
      ? this.applicationsService.unarchiveApplication(application.id)
      : this.applicationsService.archiveApplication(application.id);

    request$.pipe(finalize(() => this.busyId.set(null))).subscribe({
      next: () => {
        this.successMessage.set(
          application.archived
            ? this.translate.instant('applications.table.reactivated')
            : this.translate.instant('applications.table.archived'),
        );
        this.remindersService.loadUnreadReminders();
        this.loadApplications(false);
      },
      error: () => {
        this.errorMessage.set(this.translate.instant('applications.table.archiveError'));
      },
    });
  }

  canToggleArchive(application: Pick<ApplicationSummary, 'archived' | 'currentStatus'>): boolean {
    return !application.archived || !this.isTerminalArchivedStatus(application.currentStatus);
  }

  loadApplications(showLoading = true): void {
    const hasSnapshot = this.hasLoadedOnce();

    if (showLoading && !hasSnapshot) {
      this.loading.set(true);
    } else if (showLoading) {
      this.refreshing.set(true);
    }

    this.errorMessage.set('');
    const statusFilter = this.statusFilter();
    const followUpFilter = this.followUpFilter();

    this.applicationsService
      .listApplications({
        archived: this.archivedView(),
        q: this.searchTerm().trim() || null,
        status: statusFilter === 'ALL' ? null : statusFilter,
        doNotFollowUp:
          followUpFilter === 'ALL'
            ? null
            : followUpFilter === 'BLOCKED',
        sort: this.sort(),
      })
      .pipe(
        finalize(() => {
          this.loading.set(false);
          this.refreshing.set(false);
        }),
      )
      .subscribe({
        next: (applications) => {
          this.applications.set(applications);
          this.hasLoadedOnce.set(true);
        },
        error: () => {
          this.errorMessage.set(
            hasSnapshot
              ? this.translate.instant('applications.errorRefresh')
              : this.translate.instant('applications.errorLoad'),
          );
        },
      });
  }

  private scheduleReload(): void {
    if (this.reloadTimer) {
      clearTimeout(this.reloadTimer);
    }

    this.reloadTimer = setTimeout(() => {
      this.loadApplications(false);
      this.reloadTimer = null;
    }, 250);
  }

  private isTerminalArchivedStatus(status: ApplicationStatus): boolean {
    return status === 'REJECTED' || status === 'HIRED';
  }

  protected resolveFollowUpState(application: ApplicationSummary): ApplicationFollowUpState {
    if (application.followUpState) {
      return application.followUpState;
    }

    if (application.doNotFollowUp) {
      return 'BLOCKED';
    }

    return application.nextFollowUpDate ? 'SCHEDULED' : 'UNSCHEDULED';
  }

  protected formatFollowUpAction(actionType: ApplicationActionType | null | undefined): string {
    return actionType
      ? this.translate.instant(`actionType.${actionType}`)
      : this.translate.instant('applications.table.followUp');
  }

  protected hasOverdueFollowUp(application: ApplicationSummary): boolean {
    return (
      this.resolveFollowUpState(application) === 'SCHEDULED' &&
      !!application.nextFollowUpDate &&
      diffInDaysFromToday(application.nextFollowUpDate) < 0
    );
  }

  protected followUpTimingLabel(nextFollowUpDate?: string | null): string {
    if (!nextFollowUpDate) {
      return this.translate.instant('applications.table.followUpUnscheduled');
    }

    const diff = diffInDaysFromToday(nextFollowUpDate);

    if (diff === 0) {
      return this.translate.instant('applications.table.followUpToday');
    }

    if (diff === 1) {
      return this.translate.instant('applications.table.followUpInOneDay');
    }

    if (diff > 1) {
      return this.translate.instant('applications.table.followUpInManyDays', { count: diff });
    }

    if (diff === -1) {
      return this.translate.instant('applications.table.followUpOverdueOneDay');
    }

    return this.translate.instant('applications.table.followUpOverdueManyDays', { count: Math.abs(diff) });
  }
}

function diffInDaysFromToday(targetDate: string): number {
  const target = parseLocalDate(targetDate);
  const today = startOfLocalDay(new Date());

  return Math.round((target.getTime() - today.getTime()) / 86_400_000);
}

function parseLocalDate(value: string): Date {
  const [year, month, day] = value.split('-').map(Number);

  return new Date(year, month - 1, day);
}

function startOfLocalDay(value: Date): Date {
  return new Date(value.getFullYear(), value.getMonth(), value.getDate());
}
