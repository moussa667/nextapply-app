import { DatePipe } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import { finalize } from 'rxjs';

import {
  APPLICATION_CONTACT_TYPE_OPTIONS,
  APPLICATION_STATUS_OPTIONS,
  ApplicationAction,
  ApplicationActionChannel,
  ApplicationActionStatus,
  ApplicationActionType,
  ApplicationContact,
  ApplicationContactSuggestion,
  ApplicationContactType,
  ApplicationDetail,
  ApplicationRecommendation,
  ApplicationStatus,
  ApplicationStatusHistory,
  CompleteActionRequest,
  getApplicationChannelLabel,
  getFollowUpFeasibilityTranslationKey,
  getRecommendationKindTranslationKey,
  MessageTemplateSuggestion,
  SuggestedMessageTemplatesResponse,
} from '../../../../core/models/application.models';
import { ApplicationsService } from '../../../../core/services/applications.service';
import { RemindersService } from '../../../../core/services/reminders.service';
import { Badge } from '../../../../shared/ui/badge/badge';
import { Section } from '../../../../shared/ui/section/section';
import { ApplicationStatusBadge } from '../../components/application-status-badge/application-status-badge';

@Component({
  selector: 'app-application-detail-page',
  imports: [ApplicationStatusBadge, Badge, DatePipe, ReactiveFormsModule, RouterLink, Section, TranslatePipe],
  templateUrl: './application-detail-page.html',
  styleUrl: './application-detail-page.css',
})
export class ApplicationDetailPage implements OnInit {
  private readonly applicationsService = inject(ApplicationsService);
  private readonly remindersService = inject(RemindersService);
  private readonly translate = inject(TranslateService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);

  readonly application = signal<ApplicationDetail | null>(null);
  readonly history = signal<ApplicationStatusHistory[]>([]);
  readonly contacts = signal<ApplicationContact[]>([]);
  readonly companyContactSuggestions = signal<ApplicationContactSuggestion[]>([]);
  readonly actions = signal<ApplicationAction[]>([]);
  readonly recommendation = signal<ApplicationRecommendation | null>(null);
  readonly loading = signal(true);
  readonly historyLoading = signal(false);
  readonly contactsLoading = signal(false);
  readonly contactSuggestionsLoading = signal(false);
  readonly actionsLoading = signal(false);
  readonly templatesLoading = signal(false);
  readonly savingStatus = signal(false);
  readonly savingContact = signal(false);
  readonly archiving = signal(false);
  readonly messageCompleting = signal(false);
  readonly deletingContactId = signal<string | null>(null);
  readonly actionBusyId = signal<string | null>(null);
  readonly editingContactId = signal<string | null>(null);
  readonly contactFormOpen = signal(false);
  readonly actionsErrorMessage = signal('');
  readonly contactSuggestionsErrorMessage = signal('');
  readonly templateErrorMessage = signal('');
  readonly templateCopyMessage = signal('');
  readonly errorMessage = signal('');
  readonly successMessage = signal('');
  readonly showActionHistory = signal(false);
  readonly showStatusHistory = signal(false);
  readonly templateContext = signal<SuggestedMessageTemplatesResponse | null>(null);
  readonly templateSuggestions = signal<MessageTemplateSuggestion[]>([]);
  readonly selectedActionId = signal<string | null>(null);
  readonly selectedTemplateId = signal<string | null>(null);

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
    city: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(120)] }),
    roleOrTitle: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(150)] }),
    contactType: new FormControl<ApplicationContactType>('RECRUITER', {
      nonNullable: true,
      validators: [Validators.required],
    }),
    notes: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(5000)] }),
    primaryContact: new FormControl(false, { nonNullable: true }),
  });

  readonly messageDraftForm = new FormGroup({
    subject: new FormControl('', {
      nonNullable: true,
      validators: [Validators.maxLength(255)],
    }),
    body: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.maxLength(10000)],
    }),
    note: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(1000)] }),
  });

  protected readonly statusOptions = APPLICATION_STATUS_OPTIONS;
  protected readonly contactTypeOptions = APPLICATION_CONTACT_TYPE_OPTIONS;

  protected readonly activeActions = computed(() => sortPendingActions(this.actions()));
  protected readonly actionHistory = computed(() => sortHistoricalActions(this.actions()));
  protected readonly composerAction = computed(
    () => this.activeActions().find((action) => action.id === this.selectedActionId()) ?? null,
  );
  protected readonly selectedTemplate = computed(
    () => this.templateSuggestions().find((template) => template.id === this.selectedTemplateId()) ?? null,
  );
  protected readonly showMessageSubject = computed(() => {
    const action = this.composerAction();

    if (!action) {
      return false;
    }

    return action.channel === 'EMAIL' || !!this.selectedTemplate()?.subject;
  });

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
    this.loadActionPlan();
  }

  protected t(key: string): string {
    return this.translate.instant(key);
  }

  protected formatActionType(actionType: ApplicationActionType | null | undefined): string {
    return actionType
      ? this.translate.instant(`actionType.${actionType}`)
      : this.translate.instant('actionType.none');
  }

  protected formatActionChannel(channel: ApplicationActionChannel | null | undefined): string {
    return channel
      ? this.translate.instant(`actionChannel.${channel}`)
      : this.translate.instant('actionChannel.none');
  }

  protected formatVariantStyle(variant?: 'CONCISE' | 'PERSONALIZED' | null): string {
    if (!variant) {
      return '';
    }

    return this.translate.instant(`appDetail.workbench.variant.${variant}`);
  }

  protected formatApplicationChannel(application: ApplicationDetail): string {
    return getApplicationChannelLabel(application.applicationChannel, application.channel);
  }

  protected formatRecommendationKind(recommendation: ApplicationRecommendation): string {
    return this.translate.instant(
      getRecommendationKindTranslationKey(recommendation.recommendationKind),
    );
  }

  protected recommendationKindFallbackKey(recommendation: ApplicationRecommendation): string {
    return getRecommendationKindTranslationKey(recommendation.recommendationKind);
  }

  protected formatFollowUpFeasibility(recommendation: ApplicationRecommendation): string {
    return this.translate.instant(
      getFollowUpFeasibilityTranslationKey(recommendation.followUpFeasibility),
    );
  }

  protected translateRecommendationKey(
    key?: string | null,
    fallbackKey = 'appDetail.recommendation.blockedDefault',
  ): string {
    return this.translate.instant(key || fallbackKey);
  }

  protected actionStatusLabel(status: ApplicationActionStatus): string {
    return this.translate.instant(`actionStatus.${status}`);
  }

  protected statusLabel(status: ApplicationStatus): string {
    return this.translate.instant(`status.${status}`);
  }

  protected contactTypeLabel(contactType: ApplicationContactType): string {
    return this.translate.instant(`contactType.${contactType}`);
  }

  canToggleArchive(application: Pick<ApplicationDetail, 'archived' | 'currentStatus'>): boolean {
    return !application.archived || !this.isTerminalArchivedStatus(application.currentStatus);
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
          this.successMessage.set(this.t('appDetail.changeStatus.success'));
          this.remindersService.loadUnreadReminders();
          this.loadApplication(false);
          this.loadHistory();
          this.loadActionPlan();
        },
        error: () => this.errorMessage.set(this.t('appDetail.changeStatus.error')),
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
        this.successMessage.set(
          current.archived
            ? this.t('appDetail.reactivateSuccess')
            : this.t('appDetail.archiveSuccess'),
        );
        this.remindersService.loadUnreadReminders();
        this.loadApplication(false);
        this.loadActionPlan();
      },
      error: () => this.errorMessage.set(this.t('appDetail.archiveError')),
    });
  }

  openCreateContact(): void {
    this.editingContactId.set(null);
    this.contactForm.reset({
      fullName: '',
      email: '',
      linkedinUrl: '',
      city: '',
      roleOrTitle: '',
      contactType: 'RECRUITER',
      notes: '',
      primaryContact: this.contacts().length === 0,
    });
    this.contactFormOpen.set(true);
    this.loadCompanyContactSuggestions();
  }

  private isTerminalArchivedStatus(status: ApplicationStatus): boolean {
    return status === 'REJECTED' || status === 'HIRED';
  }

  editContact(contact: ApplicationContact): void {
    this.editingContactId.set(contact.id);
    this.contactForm.reset({
      fullName: contact.fullName,
      email: contact.email ?? '',
      linkedinUrl: contact.linkedinUrl ?? '',
      city: contact.city ?? '',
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
      city: '',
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
      city: toNullable(raw.city),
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
        this.successMessage.set(
          contactId ? this.t('appDetail.contacts.saved') : this.t('appDetail.contacts.added'),
        );
        this.cancelContactForm();
        this.remindersService.loadUnreadReminders();
        this.loadContacts();
        this.loadActionPlan();
      },
      error: () => this.errorMessage.set(this.t('appDetail.contacts.saveError')),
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
          this.successMessage.set(this.t('appDetail.contacts.deleted'));
          if (this.editingContactId() === contact.id) {
            this.cancelContactForm();
          }
          this.remindersService.loadUnreadReminders();
          this.loadContacts();
          this.loadActionPlan();
        },
        error: () => this.errorMessage.set(this.t('appDetail.contacts.deleteError')),
      });
  }

  useContactSuggestion(suggestion: ApplicationContactSuggestion): void {
    this.contactForm.patchValue({
      fullName: suggestion.fullName,
      email: suggestion.email ?? '',
      linkedinUrl: suggestion.linkedinUrl ?? '',
      city: suggestion.city ?? '',
      roleOrTitle: suggestion.roleOrTitle ?? '',
      contactType: suggestion.contactType,
      notes: suggestion.notes ?? '',
      primaryContact: this.contactForm.controls.primaryContact.value,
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
        const keyMap = {
          done: 'appDetail.actions.markedDone',
          skipped: 'appDetail.actions.markedSkipped',
          canceled: 'appDetail.actions.markedCanceled',
        } as const;

        this.successMessage.set(this.t(keyMap[nextState]));
        this.remindersService.loadUnreadReminders();
        this.loadActionPlan();
      },
      error: () => this.errorMessage.set(this.t('appDetail.actions.actionError')),
    });
  }

  selectComposerAction(actionId: string): void {
    if (!actionId || this.selectedActionId() === actionId) {
      return;
    }

    this.selectedActionId.set(actionId);
    this.selectedTemplateId.set(null);
    this.templateCopyMessage.set('');
    this.loadSuggestedTemplates();
  }

  updateComposerAction(event: Event): void {
    this.selectComposerAction((event.target as HTMLSelectElement).value);
  }

  updateSelectedTemplate(event: Event): void {
    this.selectSuggestedTemplate((event.target as HTMLSelectElement).value);
  }

  selectSuggestedTemplate(templateId: string): void {
    this.selectedTemplateId.set(templateId || null);
    this.applySelectedTemplate();
  }

  copyMessageDraft(): void {
    const raw = this.messageDraftForm.getRawValue();
    const body = raw.body.trim();

    if (!body) {
      this.messageDraftForm.controls.body.markAsTouched();
      this.templateCopyMessage.set('');
      return;
    }

    const subject = raw.subject.trim();
    const subjectPrefix = subject ? `${this.translate.instant('appDetail.workbench.subject').replace(' (optionnel)', '').replace(' (optional)', '')}: ${subject}` : null;
    const payload = [subjectPrefix, body].filter(Boolean).join('\n\n');

    this.templateCopyMessage.set('');
    this.errorMessage.set('');

    if (!globalThis.navigator?.clipboard?.writeText) {
      this.errorMessage.set(this.t('appDetail.workbench.clipboardUnavailable'));
      return;
    }

    void globalThis.navigator.clipboard
      .writeText(payload)
      .then(() => this.templateCopyMessage.set(this.t('appDetail.workbench.copied')))
      .catch(() => this.errorMessage.set(this.t('appDetail.workbench.clipboardError')));
  }

  markActionDoneFromDraft(): void {
    const action = this.composerAction();

    if (!action) {
      return;
    }

    if (this.messageDraftForm.invalid) {
      this.messageDraftForm.markAllAsTouched();
      return;
    }

    const raw = this.messageDraftForm.getRawValue();
    const selectedTemplate = this.selectedTemplate();
    const request: CompleteActionRequest = {
      note: toNullable(raw.note),
      messageTemplateId: this.selectedTemplateId(),
      messageSubject: toNullable(raw.subject),
      messageBody: toNullable(raw.body),
      messageVariant: selectedTemplate?.variantStyle ?? null,
      messagePersonalizationSkills: selectedTemplate?.personalizationSkills ?? [],
      usedFitStatement: selectedTemplate?.usedFitStatement ?? null,
    };

    this.messageCompleting.set(true);
    this.actionBusyId.set(action.id);
    this.errorMessage.set('');
    this.successMessage.set('');

    this.applicationsService
      .markActionDone(action.id, request)
      .pipe(
        finalize(() => {
          this.messageCompleting.set(false);
          this.actionBusyId.set(null);
        }),
      )
      .subscribe({
        next: () => {
          this.messageDraftForm.controls.note.reset('');
          this.templateCopyMessage.set('');
          this.successMessage.set(this.t('appDetail.actions.markedDoneWithSnapshot'));
          this.remindersService.loadUnreadReminders();
          this.loadActionPlan();
        },
        error: () => {
          this.errorMessage.set(this.t('appDetail.actions.actionWithSnapshotError'));
        },
      });
  }

  toggleActionHistory(): void {
    this.showActionHistory.update((v) => !v);
  }

  toggleStatusHistory(): void {
    this.showStatusHistory.update((v) => !v);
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
        error: () => this.errorMessage.set(this.t('appDetail.loadError')),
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

  private loadCompanyContactSuggestions(): void {
    this.contactSuggestionsLoading.set(true);
    this.contactSuggestionsErrorMessage.set('');

    this.applicationsService
      .getCompanyContactSuggestions(this.applicationId)
      .pipe(finalize(() => this.contactSuggestionsLoading.set(false)))
      .subscribe({
        next: (suggestions) => this.companyContactSuggestions.set(suggestions),
        error: () => {
          this.companyContactSuggestions.set([]);
          this.contactSuggestionsErrorMessage.set(this.t('appDetail.contacts.suggestions.error'));
        },
      });
  }

  private loadActionPlan(): void {
    this.actionsLoading.set(true);
    this.actionsErrorMessage.set('');

    this.applicationsService
      .getApplicationActionPlan(this.applicationId)
      .pipe(finalize(() => this.actionsLoading.set(false)))
      .subscribe({
        next: (plan) => {
          const actions = plan.actions ?? [];
          this.actions.set(actions);
          this.recommendation.set(plan.recommendation ?? null);
          this.syncMessageWorkbench(actions);
        },
        error: () => {
          this.actions.set([]);
          this.recommendation.set(null);
          this.actionsErrorMessage.set(this.t('appDetail.actions.loadError'));
          this.resetMessageWorkbench();
        },
      });
  }

  protected formatActionSnapshot(): string {
    const activeCount = this.activeActions().length;
    const historyCount = this.actionHistory().length;

    if (activeCount === 0 && historyCount === 0) {
      return this.t('appDetail.snapshot.none');
    }

    const activeLabel = `${activeCount} ${activeCount > 1 ? this.t('appDetail.snapshot.activePlural') : this.t('appDetail.snapshot.activeSingular')}`;

    if (historyCount === 0) {
      return activeLabel;
    }

    const historyLabel = `${historyCount} ${historyCount > 1 ? this.t('appDetail.snapshot.historyPlural') : this.t('appDetail.snapshot.historySingular')}`;

    if (activeCount === 0) {
      return historyLabel;
    }

    return `${activeLabel} • ${historyLabel}`;
  }

  protected resolvedAt(action: ApplicationAction): string | null {
    return action.completedAt ?? action.skippedAt ?? action.canceledAt ?? null;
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

  private syncMessageWorkbench(actions: ApplicationAction[]): void {
    const pendingActions = sortPendingActions(actions);

    if (pendingActions.length === 0) {
      this.resetMessageWorkbench();
      return;
    }

    const selectedActionId = pendingActions.some((action) => action.id === this.selectedActionId())
      ? this.selectedActionId()
      : pendingActions[0].id;

    this.selectedActionId.set(selectedActionId);
    this.loadSuggestedTemplates();
  }

  private loadSuggestedTemplates(): void {
    const actionId = this.selectedActionId();

    if (!actionId) {
      this.resetMessageWorkbench();
      return;
    }

    this.templatesLoading.set(true);
    this.templateErrorMessage.set('');
    this.templateCopyMessage.set('');

    this.applicationsService
      .getSuggestedMessageTemplates(this.applicationId, actionId)
      .pipe(finalize(() => this.templatesLoading.set(false)))
      .subscribe({
        next: (response) => {
          this.templateContext.set(response);
          this.templateSuggestions.set(response.templates ?? []);
          this.syncSelectedTemplate();
        },
        error: () => {
          this.templateContext.set(null);
          this.templateSuggestions.set([]);
          this.selectedTemplateId.set(null);
          this.messageDraftForm.patchValue({ subject: '', body: '' });
          this.templateErrorMessage.set(this.t('appDetail.workbench.loadError'));
        },
      });
  }

  private syncSelectedTemplate(): void {
    const suggestions = this.templateSuggestions();
    const currentTemplateId = this.selectedTemplateId();
    const nextTemplateId = suggestions.some((template) => template.id === currentTemplateId)
      ? currentTemplateId
      : suggestions[0]?.id ?? null;

    this.selectedTemplateId.set(nextTemplateId);
    this.applySelectedTemplate();
  }

  private applySelectedTemplate(): void {
    const template = this.selectedTemplate();

    this.messageDraftForm.patchValue({
      subject: normalizeDraftText(template?.subject ?? ''),
      body: normalizeDraftText(template?.body ?? ''),
    });
  }

  private resetMessageWorkbench(): void {
    this.selectedActionId.set(null);
    this.selectedTemplateId.set(null);
    this.templateContext.set(null);
    this.templateSuggestions.set([]);
    this.templateErrorMessage.set('');
    this.templateCopyMessage.set('');
    this.messageDraftForm.reset({ subject: '', body: '', note: '' });
  }
}

function toNullable(value: string): string | null {
  const trimmed = value.trim();

  return trimmed ? trimmed : null;
}

function normalizeDraftText(value: string): string {
  return value.replace(/\r\n/g, '\n').replace(/\r/g, '\n');
}

function sortPendingActions(actions: ApplicationAction[]): ApplicationAction[] {
  return actions
    .filter((action) => action.status === 'PENDING')
    .sort((left, right) => {
      const leftDate = left.recommendedFor ?? '9999-12-31';
      const rightDate = right.recommendedFor ?? '9999-12-31';

      if (leftDate !== rightDate) {
        return leftDate.localeCompare(rightDate);
      }

      const leftPriority = recommendationPriority(left.actionType);
      const rightPriority = recommendationPriority(right.actionType);

      if (leftPriority !== rightPriority) {
        return leftPriority - rightPriority;
      }

      return new Date(left.createdAt).getTime() - new Date(right.createdAt).getTime();
    });
}

function sortHistoricalActions(actions: ApplicationAction[]): ApplicationAction[] {
  return actions
    .filter((action) => action.status !== 'PENDING' && !action.canceledByRule)
    .sort((left, right) => new Date(right.updatedAt).getTime() - new Date(left.updatedAt).getTime());
}

function recommendationPriority(actionType: ApplicationActionType): number {
  switch (actionType) {
    case 'FOLLOW_UP_1':
      return 0;
    case 'FOLLOW_UP_2':
      return 1;
    case 'NUDGE':
      return 2;
    case 'NOTE':
      return 3;
  }
}
