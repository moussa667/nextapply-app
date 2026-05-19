import { DatePipe } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';

import {
  APPLICATION_CONTACT_TYPE_OPTIONS,
  APPLICATION_STATUS_OPTIONS,
  ApplicationAction,
  ApplicationActionChannel,
  ApplicationActionStatus,
  ApplicationActionType,
  ApplicationContact,
  ApplicationContactType,
  ApplicationDetail,
  ApplicationRecommendation,
  ApplicationStatus,
  ApplicationStatusHistory,
  getApplicationActionChannelLabel,
  getApplicationActionStatusLabel,
  getApplicationActionTypeLabel,
  getApplicationContactTypeLabel,
  getApplicationStatusLabel,
} from '../../../../core/models/application.models';
import { ApplicationsService } from '../../../../core/services/applications.service';
import { Badge } from '../../../../shared/ui/badge/badge';
import { Section } from '../../../../shared/ui/section/section';
import { ApplicationStatusBadge } from '../../components/application-status-badge/application-status-badge';

@Component({
  selector: 'app-application-detail-page',
  imports: [ApplicationStatusBadge, Badge, DatePipe, ReactiveFormsModule, RouterLink, Section],
  templateUrl: './application-detail-page.html',
  styleUrl: './application-detail-page.css',
})
export class ApplicationDetailPage implements OnInit {
  private readonly applicationsService = inject(ApplicationsService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);

  readonly application = signal<ApplicationDetail | null>(null);
  readonly history = signal<ApplicationStatusHistory[]>([]);
  readonly contacts = signal<ApplicationContact[]>([]);
  readonly recommendation = signal<ApplicationRecommendation | null>(null);
  readonly actions = signal<ApplicationAction[]>([]);
  readonly loading = signal(true);
  readonly historyLoading = signal(false);
  readonly contactsLoading = signal(false);
  readonly recommendationLoading = signal(false);
  readonly actionsLoading = signal(false);
  readonly savingStatus = signal(false);
  readonly savingContact = signal(false);
  readonly archiving = signal(false);
  readonly deletingContactId = signal<string | null>(null);
  readonly actionBusyId = signal<string | null>(null);
  readonly editingContactId = signal<string | null>(null);
  readonly contactFormOpen = signal(false);
  readonly actionsErrorMessage = signal('');
  readonly errorMessage = signal('');
  readonly successMessage = signal('');

  readonly statusForm = new FormGroup({
    newStatus: new FormControl<ApplicationStatus>('APPLIED', {
      nonNullable: true,
      validators: [Validators.required],
    }),
    note: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(1000)] }),
  });

  readonly contactForm = new FormGroup({
    fullName: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.maxLength(150)],
    }),
    email: new FormControl('', {
      nonNullable: true,
      validators: [Validators.email, Validators.maxLength(255)],
    }),
    linkedinUrl: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(2048)] }),
    roleOrTitle: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(150)] }),
    contactType: new FormControl<ApplicationContactType>('RECRUITER', {
      nonNullable: true,
      validators: [Validators.required],
    }),
    notes: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(5000)] }),
    primaryContact: new FormControl(false, { nonNullable: true }),
  });

  protected readonly statusOptions = APPLICATION_STATUS_OPTIONS;
  protected readonly contactTypeOptions = APPLICATION_CONTACT_TYPE_OPTIONS;
  protected readonly statusLabel = getApplicationStatusLabel;
  protected readonly contactTypeLabel = getApplicationContactTypeLabel;
  protected readonly actionTypeLabel = getApplicationActionTypeLabel;
  protected readonly actionChannelLabel = getApplicationActionChannelLabel;
  protected readonly actionStatusLabel = getApplicationActionStatusLabel;

  protected readonly orderedActions = computed(() => sortApplicationActions(this.actions()));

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
    this.loadContacts();
    this.loadRecommendation();
    this.loadActions();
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
          this.loadActions();
          this.loadRecommendation();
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

  openCreateContact(): void {
    this.editingContactId.set(null);
    this.contactForm.reset({
      fullName: '',
      email: '',
      linkedinUrl: '',
      roleOrTitle: '',
      contactType: 'RECRUITER',
      notes: '',
      primaryContact: this.contacts().length === 0,
    });
    this.contactFormOpen.set(true);
  }

  editContact(contact: ApplicationContact): void {
    this.editingContactId.set(contact.id);
    this.contactForm.reset({
      fullName: contact.fullName,
      email: contact.email ?? '',
      linkedinUrl: contact.linkedinUrl ?? '',
      roleOrTitle: contact.roleOrTitle ?? '',
      contactType: contact.contactType,
      notes: contact.notes ?? '',
      primaryContact: contact.primaryContact,
    });
    this.contactFormOpen.set(true);
  }

  cancelContactForm(): void {
    this.contactFormOpen.set(false);
    this.editingContactId.set(null);
    this.contactForm.reset({
      fullName: '',
      email: '',
      linkedinUrl: '',
      roleOrTitle: '',
      contactType: 'RECRUITER',
      notes: '',
      primaryContact: false,
    });
  }

  saveContact(): void {
    if (this.contactForm.invalid) {
      this.contactForm.markAllAsTouched();
      return;
    }

    const contactId = this.editingContactId();
    const raw = this.contactForm.getRawValue();
    const request = {
      fullName: raw.fullName.trim(),
      email: toNullable(raw.email),
      linkedinUrl: toNullable(raw.linkedinUrl),
      roleOrTitle: toNullable(raw.roleOrTitle),
      contactType: raw.contactType,
      notes: toNullable(raw.notes),
      primaryContact: raw.primaryContact,
    };

    this.savingContact.set(true);
    this.errorMessage.set('');
    this.successMessage.set('');

    const request$ = contactId
      ? this.applicationsService.updateContact(contactId, request)
      : this.applicationsService.createContact(this.applicationId, request);

    request$.pipe(finalize(() => this.savingContact.set(false))).subscribe({
      next: () => {
        this.successMessage.set(contactId ? 'Contact mis à jour.' : 'Contact ajouté.');
        this.cancelContactForm();
        this.loadContacts();
        this.loadActions();
        this.loadRecommendation();
      },
      error: () => this.errorMessage.set('Impossible d’enregistrer ce contact.'),
    });
  }

  deleteContact(contact: ApplicationContact): void {
    this.deletingContactId.set(contact.id);
    this.errorMessage.set('');
    this.successMessage.set('');

    this.applicationsService
      .deleteContact(contact.id)
      .pipe(finalize(() => this.deletingContactId.set(null)))
      .subscribe({
        next: () => {
          this.successMessage.set('Contact supprimé.');
          if (this.editingContactId() === contact.id) {
            this.cancelContactForm();
          }
          this.loadContacts();
          this.loadActions();
          this.loadRecommendation();
        },
        error: () => this.errorMessage.set('Impossible de supprimer ce contact.'),
      });
  }

  updateActionState(action: ApplicationAction, nextState: 'done' | 'skipped' | 'canceled'): void {
    this.actionBusyId.set(action.id);
    this.errorMessage.set('');
    this.successMessage.set('');

    const request$ =
      nextState === 'done'
        ? this.applicationsService.markActionDone(action.id)
        : nextState === 'skipped'
          ? this.applicationsService.markActionSkipped(action.id)
          : this.applicationsService.markActionCanceled(action.id);

    request$.pipe(finalize(() => this.actionBusyId.set(null))).subscribe({
      next: () => {
        const messages = {
          done: 'Action marquée comme faite.',
          skipped: 'Action ignorée.',
          canceled: 'Action annulée.',
        } as const;

        this.successMessage.set(messages[nextState]);
        this.loadActions();
        this.loadRecommendation();
      },
      error: () => this.errorMessage.set('Impossible de mettre à jour cette action.'),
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

  private loadContacts(): void {
    this.contactsLoading.set(true);

    this.applicationsService
      .getContacts(this.applicationId)
      .pipe(finalize(() => this.contactsLoading.set(false)))
      .subscribe({
        next: (contacts) => this.contacts.set(contacts),
        error: () => this.contacts.set([]),
      });
  }

  private loadRecommendation(): void {
    this.recommendationLoading.set(true);

    this.applicationsService
      .getRecommendation(this.applicationId)
      .pipe(finalize(() => this.recommendationLoading.set(false)))
      .subscribe({
        next: (recommendation) => this.recommendation.set(recommendation),
        error: () => this.recommendation.set(null),
      });
  }

  private loadActions(): void {
    this.actionsLoading.set(true);
    this.actionsErrorMessage.set('');

    this.applicationsService
      .getApplicationActions(this.applicationId)
      .pipe(finalize(() => this.actionsLoading.set(false)))
      .subscribe({
        next: (actions) => this.actions.set(actions),
        error: () => {
          this.actions.set([]);
          this.actionsErrorMessage.set('Impossible de charger les actions liées.');
        },
      });
  }

  protected formatActionType(actionType: ApplicationActionType | null | undefined): string {
    return actionType ? this.actionTypeLabel(actionType) : 'Aucune action';
  }

  protected formatActionChannel(channel: ApplicationActionChannel | null | undefined): string {
    return channel ? this.actionChannelLabel(channel) : 'Non défini';
  }

  protected actionStatusTone(
    status: ApplicationActionStatus,
    isOverdue = false,
  ): 'neutral' | 'info' | 'success' | 'warning' | 'danger' | 'primary' {
    if (status === 'DONE') {
      return 'success';
    }

    if (status === 'CANCELED') {
      return 'danger';
    }

    if (status === 'SKIPPED') {
      return 'neutral';
    }

    if (isOverdue) {
      return 'warning';
    }

    return 'primary';
  }
}

function toNullable(value: string): string | null {
  const trimmed = value.trim();

  return trimmed ? trimmed : null;
}

function sortApplicationActions(actions: ApplicationAction[]): ApplicationAction[] {
  return [...actions].sort((left, right) => {
    if (left.status !== right.status) {
      return left.status === 'PENDING' ? -1 : 1;
    }

    const leftDate = left.recommendedFor ? new Date(left.recommendedFor).getTime() : Number.MAX_SAFE_INTEGER;
    const rightDate = right.recommendedFor
      ? new Date(right.recommendedFor).getTime()
      : Number.MAX_SAFE_INTEGER;

    if (leftDate !== rightDate) {
      return leftDate - rightDate;
    }

    return new Date(right.updatedAt).getTime() - new Date(left.updatedAt).getTime();
  });
}
