import { DatePipe } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';

import {
  APPLICATION_STATUS_OPTIONS,
  ApplicationDetail,
  ApplicationStatus,
  ApplicationStatusHistory,
  getApplicationStatusLabel,
} from '../../../../core/models/application.models';
import { ApplicationsService } from '../../../../core/services/applications.service';
import { Badge } from '../../../../shared/ui/badge/badge';
import { ApplicationStatusBadge } from '../../components/application-status-badge/application-status-badge';

@Component({
  selector: 'app-application-detail-page',
  imports: [ApplicationStatusBadge, Badge, DatePipe, ReactiveFormsModule, RouterLink],
  templateUrl: './application-detail-page.html',
  styleUrl: './application-detail-page.css',
})
export class ApplicationDetailPage implements OnInit {
  private readonly applicationsService = inject(ApplicationsService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);

  readonly application = signal<ApplicationDetail | null>(null);
  readonly history = signal<ApplicationStatusHistory[]>([]);
  readonly loading = signal(true);
  readonly historyLoading = signal(false);
  readonly savingStatus = signal(false);
  readonly archiving = signal(false);
  readonly errorMessage = signal('');
  readonly successMessage = signal('');

  readonly statusForm = new FormGroup({
    newStatus: new FormControl<ApplicationStatus>('APPLIED', {
      nonNullable: true,
      validators: [Validators.required],
    }),
    note: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(1000)] }),
  });

  protected readonly statusOptions = APPLICATION_STATUS_OPTIONS;
  protected readonly statusLabel = getApplicationStatusLabel;

  private applicationId = '';

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id');

    if (!id) {
      void this.router.navigate(['/applications']);
      return;
    }

    this.applicationId = id;
    this.loadApplication();
    this.loadHistory();
  }

  changeStatus(): void {
    if (this.statusForm.invalid) {
      this.statusForm.markAllAsTouched();
      return;
    }

    const raw = this.statusForm.getRawValue();
    this.savingStatus.set(true);
    this.errorMessage.set('');
    this.successMessage.set('');

    this.applicationsService
      .changeStatus(this.applicationId, {
        status: raw.newStatus,
        note: toNullable(raw.note),
      })
      .pipe(finalize(() => this.savingStatus.set(false)))
      .subscribe({
        next: () => {
          this.statusForm.controls.note.reset('');
          this.successMessage.set('Statut mis à jour et historique synchronisé.');
          this.loadApplication(false);
          this.loadHistory();
        },
        error: () => this.errorMessage.set('Impossible de changer le statut.'),
      });
  }

  toggleArchive(): void {
    const current = this.application();

    if (!current) {
      return;
    }

    this.archiving.set(true);
    this.errorMessage.set('');
    this.successMessage.set('');

    const request$ = current.archived
      ? this.applicationsService.unarchiveApplication(current.id)
      : this.applicationsService.archiveApplication(current.id);

    request$.pipe(finalize(() => this.archiving.set(false))).subscribe({
      next: () => {
        this.successMessage.set(current.archived ? 'Candidature réactivée.' : 'Candidature archivée.');
        this.loadApplication(false);
      },
      error: () => this.errorMessage.set('Impossible de mettre à jour l’archive.'),
    });
  }

  private loadApplication(showLoading = true): void {
    if (showLoading) {
      this.loading.set(true);
    }

    this.errorMessage.set('');

    this.applicationsService
      .getApplication(this.applicationId)
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (application) => {
          this.application.set(application);
          this.statusForm.controls.newStatus.setValue(application.currentStatus);
        },
        error: () => this.errorMessage.set('Impossible de charger cette candidature.'),
      });
  }

  private loadHistory(): void {
    this.historyLoading.set(true);

    this.applicationsService
      .getStatusHistory(this.applicationId)
      .pipe(finalize(() => this.historyLoading.set(false)))
      .subscribe({
        next: (history) => this.history.set(history),
        error: () => this.history.set([]),
      });
  }
}

function toNullable(value: string): string | null {
  const trimmed = value.trim();

  return trimmed ? trimmed : null;
}
