import { DatePipe } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';

import {
  ApplicationSummary,
  getApplicationStatusLabel,
} from '../../../../core/models/application.models';
import { ApplicationsService } from '../../../../core/services/applications.service';
import { EmptyState } from '../../../../shared/ui/empty-state/empty-state';
import { PageHeader } from '../../../../shared/ui/page-header/page-header';
import { StatCard } from '../../../../shared/ui/stat-card/stat-card';
import { ApplicationStatusBadge } from '../../components/application-status-badge/application-status-badge';

@Component({
  selector: 'app-applications-list-page',
  imports: [ApplicationStatusBadge, DatePipe, EmptyState, PageHeader, RouterLink, StatCard],
  templateUrl: './applications-list-page.html',
  styleUrl: './applications-list-page.css',
})
export class ApplicationsListPage implements OnInit {
  private readonly applicationsService = inject(ApplicationsService);

  readonly applications = signal<ApplicationSummary[]>([]);
  readonly archivedView = signal(false);
  readonly loading = signal(true);
  readonly busyId = signal<string | null>(null);
  readonly errorMessage = signal('');
  readonly successMessage = signal('');
  readonly searchTerm = signal('');

  readonly visibleApplications = computed(() => {
    const term = this.searchTerm().trim().toLowerCase();

    if (!term) {
      return this.applications();
    }

    return this.applications().filter((application) =>
      [
        application.companyName,
        application.jobTitle,
        application.channel ?? '',
        application.location ?? '',
        application.companyType ?? '',
        getApplicationStatusLabel(application.currentStatus),
      ]
        .join(' ')
        .toLowerCase()
        .includes(term),
    );
  });

  readonly activeCount = computed(
    () => this.applications().filter((application) => !application.archived).length,
  );
  readonly archivedCount = computed(
    () => this.applications().filter((application) => application.archived).length,
  );
  readonly interviewCount = computed(
    () =>
      this.applications().filter((application) =>
        ['INTERVIEW', 'TECHNICAL_TEST'].includes(application.currentStatus),
      ).length,
  );

  protected readonly statusLabel = getApplicationStatusLabel;

  ngOnInit(): void {
    this.loadApplications();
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
          application.archived ? 'Candidature réactivée.' : 'Candidature archivée.',
        );
        this.loadApplications(false);
      },
      error: () => {
        this.errorMessage.set('Impossible de mettre à jour l’archivage de cette candidature.');
      },
    });
  }

  loadApplications(showLoading = true): void {
    if (showLoading) {
      this.loading.set(true);
    }

    this.errorMessage.set('');

    this.applicationsService
      .listApplications(this.archivedView())
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (applications) => this.applications.set(applications),
        error: () => {
          this.applications.set([]);
          this.errorMessage.set('Impossible de charger les candidatures pour le moment.');
        },
      });
  }
}
