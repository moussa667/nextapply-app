import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';

import {
  APPLICATION_STATUS_OPTIONS,
  ApplicationDetail,
  ApplicationStatus,
  CreateApplicationRequest,
  UpdateApplicationRequest,
} from '../../../../core/models/application.models';
import { ApplicationsService } from '../../../../core/services/applications.service';
import { PageHeader } from '../../../../shared/ui/page-header/page-header';

@Component({
  selector: 'app-application-form-page',
  imports: [PageHeader, ReactiveFormsModule, RouterLink],
  templateUrl: './application-form-page.html',
  styleUrl: './application-form-page.css',
})
export class ApplicationFormPage implements OnInit {
  private readonly applicationsService = inject(ApplicationsService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);

  readonly loading = signal(false);
  readonly saving = signal(false);
  readonly errorMessage = signal('');
  readonly applicationId = signal<string | null>(null);
  readonly isEditMode = computed(() => Boolean(this.applicationId()));

  readonly form = new FormGroup({
    companyName: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.maxLength(150)],
    }),
    jobTitle: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.maxLength(150)],
    }),
    applicationDate: new FormControl(todayInputValue(), {
      nonNullable: true,
      validators: [Validators.required],
    }),
    effectiveApplicationDate: new FormControl('', { nonNullable: true }),
    channel: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(120)] }),
    location: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(160)] }),
    companyType: new FormControl('', {
      nonNullable: true,
      validators: [Validators.maxLength(120)],
    }),
    jobUrl: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(2048)] }),
    notes: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(5000)] }),
    currentStatus: new FormControl<ApplicationStatus>('APPLIED', {
      nonNullable: true,
      validators: [Validators.required],
    }),
    doNotFollowUp: new FormControl(false, { nonNullable: true }),
  });

  protected readonly statusOptions = APPLICATION_STATUS_OPTIONS;
  protected readonly channelOptions = [
    'LinkedIn',
    'Welcome to the Jungle',
    'Site entreprise',
    'Cooptation',
    'Email direct',
    'Job board',
    'Autre',
  ] as const;
  protected readonly companyTypeOptions = [
    'Startup',
    'Scale-up',
    'PME',
    'Grand groupe',
    'Cabinet',
    'Remote-first',
    'Autre',
  ] as const;

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id');

    if (!id) {
      return;
    }

    this.applicationId.set(id);
    this.loadApplication(id);
  }

  submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.saving.set(true);
    this.errorMessage.set('');

    const id = this.applicationId();
    const request$ = id
      ? this.applicationsService.updateApplication(id, this.toUpdateRequest())
      : this.applicationsService.createApplication(this.toCreateRequest());

    request$.pipe(finalize(() => this.saving.set(false))).subscribe({
      next: (application) => void this.router.navigate(['/applications', application.id]),
      error: () => this.errorMessage.set('Impossible d’enregistrer cette candidature.'),
    });
  }

  private loadApplication(id: string): void {
    this.loading.set(true);

    this.applicationsService
      .getApplication(id)
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (application) => this.patchForm(application),
        error: () => this.errorMessage.set('Impossible de charger cette candidature.'),
      });
  }

  private patchForm(application: ApplicationDetail): void {
    this.form.patchValue({
      companyName: application.companyName,
      jobTitle: application.jobTitle,
      applicationDate: toDateInputValue(application.applicationDate),
      effectiveApplicationDate: toDateInputValue(application.effectiveApplicationDate),
      channel: application.channel ?? '',
      location: application.location ?? '',
      companyType: application.companyType ?? '',
      jobUrl: application.jobUrl ?? '',
      notes: application.notes ?? '',
      currentStatus: application.currentStatus,
      doNotFollowUp: application.doNotFollowUp,
    });
  }

  private toCreateRequest(): CreateApplicationRequest {
    const raw = this.form.getRawValue();

    return {
      companyName: raw.companyName.trim(),
      jobTitle: raw.jobTitle.trim(),
      applicationDate: raw.applicationDate,
      effectiveApplicationDate: toNullable(raw.effectiveApplicationDate),
      channel: toNullable(raw.channel),
      location: toNullable(raw.location),
      companyType: toNullable(raw.companyType),
      jobUrl: toNullable(raw.jobUrl),
      notes: toNullable(raw.notes),
      currentStatus: raw.currentStatus,
      doNotFollowUp: raw.doNotFollowUp,
    };
  }

  private toUpdateRequest(): UpdateApplicationRequest {
    const raw = this.form.getRawValue();

    return {
      companyName: raw.companyName.trim(),
      jobTitle: raw.jobTitle.trim(),
      applicationDate: raw.applicationDate,
      effectiveApplicationDate: toNullable(raw.effectiveApplicationDate),
      channel: toNullable(raw.channel),
      location: toNullable(raw.location),
      companyType: toNullable(raw.companyType),
      jobUrl: toNullable(raw.jobUrl),
      notes: toNullable(raw.notes),
      doNotFollowUp: raw.doNotFollowUp,
    };
  }
}

function todayInputValue(): string {
  return new Date().toISOString().slice(0, 10);
}

function toDateInputValue(value?: string | null): string {
  return value ? value.slice(0, 10) : '';
}

function toNullable(value: string): string | null {
  const trimmed = value.trim();

  return trimmed ? trimmed : null;
}
