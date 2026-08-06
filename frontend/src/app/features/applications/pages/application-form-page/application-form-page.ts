import { Component, computed, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import { catchError, finalize, forkJoin, map, of, type Observable } from 'rxjs';

import {
  APPLICATION_CHANNEL_OPTIONS,
  APPLICATION_COMPANY_TYPE_VALUES,
  APPLICATION_STATUS_OPTIONS,
  ApplicationChannel,
  ApplicationCompanyType,
  ApplicationDetail,
  ApplicationStatus,
  CreateApplicationRequest,
  JobOfferAnalysisResponse,
  UpdateApplicationRequest,
} from '../../../../core/models/application.models';
import { CvSkill, ProfileCvDetail, ProfileCvSummary } from '../../../../core/models/profile.models';
import { ApplicationsService } from '../../../../core/services/applications.service';
import { CurrentUserService } from '../../../../core/services/current-user.service';
import { ProfileCvService } from '../../../../core/services/profile-cv.service';
import { RemindersService } from '../../../../core/services/reminders.service';
import { PageHeader } from '../../../../shared/ui/page-header/page-header';

@Component({
  selector: 'app-application-form-page',
  imports: [PageHeader, ReactiveFormsModule, RouterLink, TranslatePipe],
  templateUrl: './application-form-page.html',
  styleUrl: './application-form-page.css',
})
export class ApplicationFormPage implements OnInit {
  private readonly applicationsService = inject(ApplicationsService);
  private readonly currentUserService = inject(CurrentUserService);
  private readonly profileCvService = inject(ProfileCvService);
  private readonly remindersService = inject(RemindersService);
  private readonly translate = inject(TranslateService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);

  readonly loading = signal(false);
  readonly saving = signal(false);
  readonly analyzingOffer = signal(false);
  readonly uploadingCv = signal(false);
  readonly reviewingUploadedCv = signal(false);
  readonly reviewBusy = signal(false);
  readonly errorMessage = signal('');
  readonly analysisError = signal('');
  readonly cvUploadError = signal('');
  readonly cvReviewError = signal('');
  readonly applicationId = signal<string | null>(null);
  readonly legacyUnknownChannel = signal<string | null>(null);
  readonly selectedChannel = signal<ApplicationChannel | ''>('');
  readonly selectedCvIdState = signal('');
  readonly jobDescriptionState = signal('');
  readonly relevantSkills = signal<string[]>([]);
  readonly customRelevantSkill = signal('');
  readonly relevantSkillsHint = signal('');
  readonly offerAnalysis = signal<JobOfferAnalysisResponse | null>(null);
  readonly availableCvs = signal<ProfileCvSummary[]>([]);
  readonly uploadedCvReview = signal<ProfileCvDetail | null>(null);
  readonly loadingCvs = signal(true);
  private readonly lastAnalyzedCvId = signal<string | null>(null);
  private readonly lastAnalyzedJobDescription = signal('');
  readonly cvUploadInputId = 'application-form-cv-upload';
  readonly isEditMode = computed(() => Boolean(this.applicationId()));
  readonly showManualContactSignal = computed(() => this.selectedChannel() !== 'DIRECT_EMAIL');
  readonly showRecruiterEmailSignal = computed(() => this.selectedChannel() !== 'DIRECT_EMAIL');
  readonly availableMainSkills = computed(() =>
    dedupeSkills(this.currentUserService.currentUser()?.mainSkills ?? []),
  );
  readonly selectedCvSummary = computed(() =>
    this.availableCvs().find((cv) => cv.id === this.selectedCvIdState()) ?? null,
  );
  readonly uploadedCvPendingSkills = computed(() =>
    (this.uploadedCvReview()?.skills ?? []).filter((skill) => !skill.verified && !skill.manuallyAdded),
  );
  readonly uploadedCvVerifiedSkills = computed(() =>
    (this.uploadedCvReview()?.skills ?? []).filter((skill) => skill.verified || skill.manuallyAdded),
  );
  readonly visibleOfferAnalysis = computed(() => {
    const analysis = this.offerAnalysis();
    if (!analysis) {
      return null;
    }

    if (
      this.lastAnalyzedCvId() !== this.selectedCvIdState() ||
      this.lastAnalyzedJobDescription() !== normalizeAnalysisText(this.jobDescriptionState())
    ) {
      return null;
    }

    return analysis;
  });
  readonly analysisOutOfDate = computed(() => !!this.offerAnalysis() && !this.visibleOfferAnalysis());
  readonly analysisMatchedSkills = computed(() => this.visibleOfferAnalysis()?.matchedSkills ?? []);
  readonly analysisMissingSkills = computed(() => this.visibleOfferAnalysis()?.missingSkills ?? []);
  readonly analysisSelectedSkills = computed(() => this.visibleOfferAnalysis()?.selectedSkills ?? []);
  readonly manualFallbackMode = computed(
    () =>
      this.availableCvs().length === 0 ||
      !this.visibleOfferAnalysis() ||
      this.visibleOfferAnalysis()?.manualFallbackRecommended === true,
  );
  readonly followUpSignalHintKey = computed(() =>
    this.selectedChannel() === 'DIRECT_EMAIL'
      ? 'appForm.followUpSignals.channelHintDirectEmail'
      : 'appForm.followUpSignals.channelHintDefault',
  );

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
    applicationTime: new FormControl(currentTimeInputValue(), {
      nonNullable: true,
      validators: [Validators.required],
    }),
    applicationChannel: new FormControl<ApplicationChannel | ''>('', { nonNullable: true }),
    location: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(160)] }),
    companyType: new FormControl<ApplicationCompanyType | ''>('', {
      nonNullable: true,
    }),
    jobUrl: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(2048)] }),
    notes: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(5000)] }),
    selectedCvId: new FormControl('', { nonNullable: true }),
    jobDescription: new FormControl('', {
      nonNullable: true,
      validators: [Validators.maxLength(5000)],
    }),
    requiredSkillsText: new FormControl('', {
      nonNullable: true,
      validators: [Validators.maxLength(2000)],
    }),
    fitStatement: new FormControl('', {
      nonNullable: true,
      validators: [Validators.maxLength(300)],
    }),
    hasDirectContact: new FormControl(false, { nonNullable: true }),
    recruiterEmailKnown: new FormControl(false, { nonNullable: true }),
    recruiterLinkedinKnown: new FormControl(false, { nonNullable: true }),
    currentStatus: new FormControl<ApplicationStatus>('APPLIED', {
      nonNullable: true,
      validators: [Validators.required],
    }),
    doNotFollowUp: new FormControl(false, { nonNullable: true }),
  });

  protected readonly statusOptions = APPLICATION_STATUS_OPTIONS;
  protected readonly channelOptions = APPLICATION_CHANNEL_OPTIONS;
  protected readonly companyTypeOptions = APPLICATION_COMPANY_TYPE_VALUES;

  ngOnInit(): void {
    this.currentUserService.hydrate().pipe(takeUntilDestroyed(this.destroyRef)).subscribe();
    this.loadCvOptions();

    this.selectedChannel.set(this.form.controls.applicationChannel.value);
    this.selectedCvIdState.set(this.form.controls.selectedCvId.value);
    this.jobDescriptionState.set(this.form.controls.jobDescription.value);
    this.form.controls.applicationChannel.valueChanges
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((value) => this.selectedChannel.set(value));

    this.form.controls.selectedCvId.valueChanges
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((value) => this.selectedCvIdState.set(value));

    this.form.controls.jobDescription.valueChanges
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((value) => this.jobDescriptionState.set(value));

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
      next: (application) => {
        this.remindersService.loadUnreadReminders();
        void this.router.navigate(['/applications', application.id]);
      },
      error: () => this.errorMessage.set(this.translate.instant('appForm.saveError')),
    });
  }

  analyzeOffer(): void {
    const selectedCvId = this.form.controls.selectedCvId.value;
    const jobDescription = toNullable(this.form.controls.jobDescription.value);

    if (!selectedCvId || !jobDescription) {
      this.analysisError.set(this.translate.instant('appForm.personalization.analysisMissingInput'));
      return;
    }

    this.analyzingOffer.set(true);
    this.analysisError.set('');
    this.relevantSkillsHint.set('');

    this.applicationsService
      .analyzeJobOffer({
        cvId: selectedCvId,
        jobDescription,
        selectedSkills: this.shouldReuseSelectedSkills(selectedCvId, jobDescription) ? this.relevantSkills() : null,
      })
      .pipe(finalize(() => this.analyzingOffer.set(false)))
      .subscribe({
        next: (analysis) => {
          this.offerAnalysis.set(analysis);
          this.relevantSkills.set([...(analysis.selectedSkills ?? [])]);
          this.form.controls.requiredSkillsText.setValue((analysis.requiredSkills ?? []).join(', '));
          this.lastAnalyzedCvId.set(analysis.cvId);
          this.lastAnalyzedJobDescription.set(normalizeAnalysisText(jobDescription));

          if (analysis.manualFallbackRecommended) {
            this.analysisError.set(this.translate.instant('appForm.personalization.analysisNoMatch'));
          }
        },
        error: () => {
          this.offerAnalysis.set(null);
          this.analysisError.set(this.translate.instant('appForm.personalization.analysisError'));
        },
      });
  }

  isRelevantSkillSelected(skill: string): boolean {
    return this.relevantSkills().includes(skill);
  }

  toggleMatchedSkill(skill: string): void {
    const currentSkills = this.relevantSkills();
    if (currentSkills.includes(skill)) {
      const nextSkills = currentSkills.filter((value) => value !== skill);
      this.relevantSkills.set(nextSkills);
      this.syncAnalysisSelection(nextSkills);
      this.relevantSkillsHint.set('');
      return;
    }

    if (currentSkills.length >= 4) {
      const replacedSkill = currentSkills[currentSkills.length - 1];
      const nextSkills = [...currentSkills.slice(0, -1), skill];
      this.relevantSkills.set(nextSkills);
      this.relevantSkillsHint.set(
        this.translate.instant('appForm.personalization.relevantSkillsSwapApplied', {
          added: skill,
          removed: replacedSkill,
        }),
      );
      this.syncAnalysisSelection(nextSkills);
      return;
    }

    const nextSkills = [...currentSkills, skill];
    this.relevantSkills.set(nextSkills);
    this.relevantSkillsHint.set('');
    this.syncAnalysisSelection(nextSkills);
  }

  toggleRelevantSkill(skill: string): void {
    const currentSkills = this.relevantSkills();
    if (currentSkills.includes(skill)) {
      this.relevantSkills.set(currentSkills.filter((value) => value !== skill));
      this.relevantSkillsHint.set('');
      return;
    }

    if (currentSkills.length >= 4) {
      this.relevantSkillsHint.set(this.translate.instant('appForm.personalization.relevantSkillsLimit'));
      return;
    }

    this.relevantSkills.set([...currentSkills, skill]);
    this.relevantSkillsHint.set('');
  }

  updateCustomRelevantSkill(event: Event): void {
    const input = event.target as HTMLInputElement | null;
    this.customRelevantSkill.set(input?.value ?? '');
  }

  addCustomRelevantSkill(): void {
    const normalized = normalizeSkillLabel(this.customRelevantSkill());
    if (!normalized) {
      this.customRelevantSkill.set('');
      return;
    }

    if (this.relevantSkills().includes(normalized)) {
      this.customRelevantSkill.set('');
      this.relevantSkillsHint.set('');
      return;
    }

    if (this.relevantSkills().length >= 4) {
      this.relevantSkillsHint.set(this.translate.instant('appForm.personalization.relevantSkillsLimit'));
      return;
    }

    this.relevantSkills.set([...this.relevantSkills(), normalized]);
    this.customRelevantSkill.set('');
    this.relevantSkillsHint.set('');
  }

  removeRelevantSkill(skill: string): void {
    const nextSkills = this.relevantSkills().filter((value) => value !== skill);
    this.relevantSkills.set(nextSkills);
    this.relevantSkillsHint.set('');
    this.syncAnalysisSelection(nextSkills);
  }

  canReplaceMatchedSkill(skill: string): boolean {
    return !this.isRelevantSkillSelected(skill) && this.relevantSkills().length >= 4;
  }

  onCvUploadSelected(event: Event): void {
    const input = event.target as HTMLInputElement | null;
    const file = input?.files?.[0];

    if (!file) {
      return;
    }

    this.uploadingCv.set(true);
    this.cvUploadError.set('');
    this.cvReviewError.set('');

    this.profileCvService
      .uploadCv(file)
      .pipe(finalize(() => this.uploadingCv.set(false)))
      .subscribe({
        next: (cv) => {
          const uploadedCv = this.withSkillCounts(cv);
          this.upsertAvailableCv(uploadedCv);
          this.form.controls.selectedCvId.setValue(uploadedCv.id);
          this.uploadedCvReview.set(uploadedCv);
          this.reviewingUploadedCv.set(true);
          this.loadCvOptions(uploadedCv.id);

          if (input) {
            input.value = '';
          }
        },
        error: () => {
          this.cvUploadError.set(this.translate.instant('appForm.personalization.importCvError'));
          if (input) {
            input.value = '';
          }
        },
      });
  }

  closeUploadedCvReview(): void {
    this.reviewingUploadedCv.set(false);
    this.cvReviewError.set('');
  }

  confirmUploadedCvSkill(skill: CvSkill): void {
    const review = this.uploadedCvReview();

    if (!review) {
      return;
    }

    this.reviewBusy.set(true);
    this.cvReviewError.set('');

    this.profileCvService
      .updateSkill(review.id, skill.id, { verified: true })
      .pipe(finalize(() => this.reviewBusy.set(false)))
      .subscribe({
        next: (updatedSkill) => this.upsertUploadedCvSkill(updatedSkill),
        error: () => {
          this.cvReviewError.set(this.translate.instant('appForm.personalization.reviewActionError'));
        },
      });
  }

  removeUploadedCvSkill(skillId: string): void {
    const review = this.uploadedCvReview();

    if (!review) {
      return;
    }

    this.reviewBusy.set(true);
    this.cvReviewError.set('');

    this.profileCvService
      .deleteSkill(review.id, skillId)
      .pipe(finalize(() => this.reviewBusy.set(false)))
      .subscribe({
        next: () => this.deleteUploadedCvSkillLocally(skillId),
        error: () => {
          this.cvReviewError.set(this.translate.instant('appForm.personalization.reviewActionError'));
        },
      });
  }

  confirmAllUploadedCvSkills(): void {
    const review = this.uploadedCvReview();
    const pendingSkills = this.uploadedCvPendingSkills();

    if (!review || pendingSkills.length === 0) {
      return;
    }

    this.runUploadedCvBatch(
      pendingSkills.map((skill) =>
        this.profileCvService.updateSkill(review.id, skill.id, { verified: true }).pipe(
          map((updatedSkill) => ({ ok: true as const, skill: updatedSkill })),
          catchError(() => of({ ok: false as const })),
        ),
      ),
      (results) => {
        const updatedSkills = results.flatMap((result) => (result.ok ? [result.skill] : []));
        if (updatedSkills.length > 0) {
          this.applyUploadedCvSkillUpdates(updatedSkills);
        }
      },
    );
  }

  getUploadedCvSkillSource(skill: CvSkill): string | null {
    return skill.sourceSectionLabel
      ? skill.sourceSectionLabel
      : skill.sourceSection
        ? this.translate.instant(`profile.cvSkill.sourceSection.${skill.sourceSection}`)
        : null;
  }

  private loadCvOptions(preferredSelectionId: string | null = null): void {
    this.loadingCvs.set(true);

    this.profileCvService
      .listCvs()
      .pipe(finalize(() => this.loadingCvs.set(false)))
      .subscribe({
        next: (cvs) => {
          this.availableCvs.set(cvs);
          const currentSelection = preferredSelectionId ?? this.form.controls.selectedCvId.value;
          const nextSelection =
            (currentSelection && cvs.some((cv) => cv.id === currentSelection) ? currentSelection : null) ??
            cvs.find((cv) => cv.isDefault)?.id ??
            cvs[0]?.id ??
            '';

          if (this.form.controls.selectedCvId.value !== nextSelection) {
            this.form.controls.selectedCvId.setValue(nextSelection);
          }
        },
        error: () => {
          this.availableCvs.set([]);
        },
      });
  }

  private loadApplication(id: string): void {
    this.loading.set(true);

    this.applicationsService
      .getApplication(id)
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (application) => this.patchForm(application),
        error: () => this.errorMessage.set(this.translate.instant('appForm.loadError')),
      });
  }

  private patchForm(application: ApplicationDetail): void {
    this.legacyUnknownChannel.set(
      application.applicationChannel && application.applicationChannel !== 'UNKNOWN'
        ? null
        : application.channel ?? null,
    );

    this.form.patchValue({
      companyName: application.companyName,
      jobTitle: application.jobTitle,
      applicationDate: toDateInputValue(application.applicationDate),
      applicationTime: toTimeInputValue(application.applicationTime),
      applicationChannel:
        application.applicationChannel && application.applicationChannel !== 'UNKNOWN'
          ? application.applicationChannel
          : '',
      location: application.location ?? '',
      companyType: application.companyType ?? '',
      jobUrl: application.jobUrl ?? '',
      notes: application.notes ?? '',
      selectedCvId: application.selectedCvId ?? '',
      jobDescription: application.jobDescription ?? '',
      requiredSkillsText: (application.requiredSkills ?? []).join(', '),
      fitStatement: application.fitStatement ?? '',
      hasDirectContact: application.hasDirectContact,
      recruiterEmailKnown: application.recruiterEmailKnown,
      recruiterLinkedinKnown: application.recruiterLinkedinKnown,
      currentStatus: application.currentStatus,
      doNotFollowUp: application.doNotFollowUp,
    });
    this.relevantSkills.set([...(application.relevantSkills ?? [])]);
    this.customRelevantSkill.set('');
    this.relevantSkillsHint.set('');
    this.lastAnalyzedCvId.set(application.skillAnalysis?.cvId ?? application.selectedCvId ?? null);
    this.lastAnalyzedJobDescription.set(normalizeAnalysisText(application.jobDescription ?? ''));

    if (application.skillAnalysis) {
      this.offerAnalysis.set({
        cvId: application.skillAnalysis.cvId ?? application.selectedCvId ?? '',
        requiredSkills: application.skillAnalysis.requiredSkills ?? [],
        preferredSkills: application.skillAnalysis.preferredSkills ?? [],
        matchedSkills: application.skillAnalysis.matchedSkills ?? [],
        preferredMatchedSkills: application.skillAnalysis.preferredMatchedSkills ?? [],
        missingSkills: application.skillAnalysis.missingSkills ?? [],
        selectedSkills: application.skillAnalysis.selectedSkills ?? [],
        analysisProvider: application.skillAnalysis.analysisProvider,
        analysisVersion: application.skillAnalysis.analysisVersion,
        experienceRequirement: application.skillAnalysis.experienceRequirement ?? null,
        contractType: application.skillAnalysis.contractType ?? null,
        detectedLocation: application.skillAnalysis.detectedLocation ?? null,
        primaryResponsibilities: application.skillAnalysis.primaryResponsibilities ?? [],
        manualFallbackRecommended: (application.skillAnalysis.matchedSkills ?? []).length === 0,
      });
    } else {
      this.offerAnalysis.set(null);
    }
  }

  private syncAnalysisSelection(nextSkills: string[]): void {
    const currentAnalysis = this.offerAnalysis();

    if (!currentAnalysis) {
      return;
    }

    this.offerAnalysis.set({
      ...currentAnalysis,
      selectedSkills: nextSkills,
    });
  }

  private toCreateRequest(): CreateApplicationRequest {
    const raw = this.form.getRawValue();

    return {
      companyName: raw.companyName.trim(),
      jobTitle: raw.jobTitle.trim(),
      applicationDate: raw.applicationDate,
      applicationTime: raw.applicationTime,
      channel: null,
      applicationChannel: raw.applicationChannel || null,
      location: toNullable(raw.location),
      companyType: raw.companyType || null,
      jobUrl: toNullable(raw.jobUrl),
      notes: toNullable(raw.notes),
      jobDescription: toNullable(raw.jobDescription),
      selectedCvId: raw.selectedCvId || null,
      requiredSkills: toSkillList(raw.requiredSkillsText),
      relevantSkills: this.relevantSkills(),
      fitStatement: toNullable(raw.fitStatement),
      hasDirectContact: raw.hasDirectContact,
      recruiterEmailKnown: raw.recruiterEmailKnown,
      recruiterLinkedinKnown: raw.recruiterLinkedinKnown,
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
      applicationTime: raw.applicationTime,
      channel: raw.applicationChannel ? null : this.legacyUnknownChannel(),
      applicationChannel: raw.applicationChannel || null,
      location: toNullable(raw.location),
      companyType: raw.companyType || null,
      jobUrl: toNullable(raw.jobUrl),
      notes: toNullable(raw.notes),
      jobDescription: toNullable(raw.jobDescription),
      selectedCvId: raw.selectedCvId || null,
      requiredSkills: toSkillList(raw.requiredSkillsText),
      relevantSkills: this.relevantSkills(),
      fitStatement: toNullable(raw.fitStatement),
      hasDirectContact: raw.hasDirectContact,
      recruiterEmailKnown: raw.recruiterEmailKnown,
      recruiterLinkedinKnown: raw.recruiterLinkedinKnown,
      doNotFollowUp: raw.doNotFollowUp,
    };
  }

  private shouldReuseSelectedSkills(selectedCvId: string, jobDescription: string): boolean {
    const currentAnalysis = this.offerAnalysis();
    if (!currentAnalysis || this.analysisOutOfDate() || this.analysisMatchedSkills().length === 0) {
      return false;
    }

    return (
      this.lastAnalyzedCvId() === selectedCvId &&
      this.lastAnalyzedJobDescription() === normalizeAnalysisText(jobDescription)
    );
  }

  private withSkillCounts(cv: ProfileCvDetail): ProfileCvDetail {
    const skills = cv.skills ?? [];

    return {
      ...cv,
      skills,
      detectedSkillsCount: skills.length,
      verifiedSkillsCount: skills.filter((skill) => skill.verified || skill.manuallyAdded).length,
    };
  }

  private upsertAvailableCv(cv: ProfileCvDetail): void {
    const summary = this.toCvSummary(cv);
    const existing = this.availableCvs().filter((item) => item.id !== cv.id);
    this.availableCvs.set([summary, ...existing]);
  }

  private toCvSummary(cv: ProfileCvDetail): ProfileCvSummary {
    return {
      id: cv.id,
      displayName: cv.displayName,
      originalFileName: cv.originalFileName,
      mimeType: cv.mimeType,
      fileSize: cv.fileSize,
      analysisStatus: cv.analysisStatus,
      analysisError: cv.analysisError ?? null,
      isDefault: cv.isDefault,
      createdAt: cv.createdAt,
      updatedAt: cv.updatedAt,
      analyzedAt: cv.analyzedAt ?? null,
      detectedSkillsCount: cv.detectedSkillsCount,
      verifiedSkillsCount: cv.verifiedSkillsCount,
    };
  }

  private runUploadedCvBatch(
    requests: Observable<{ ok: true; skill: CvSkill } | { ok: false }>[],
    onSuccess: (results: Array<{ ok: true; skill: CvSkill } | { ok: false }>) => void,
  ): void {
    if (requests.length === 0) {
      return;
    }

    this.reviewBusy.set(true);
    this.cvReviewError.set('');

    forkJoin(requests)
      .pipe(finalize(() => this.reviewBusy.set(false)))
      .subscribe((results) => {
        onSuccess(results);

        if (results.some((result) => !result.ok)) {
          this.cvReviewError.set(this.translate.instant('appForm.personalization.reviewActionError'));
        }
      });
  }

  private upsertUploadedCvSkill(skill: CvSkill): void {
    const review = this.uploadedCvReview();

    if (!review) {
      return;
    }

    const nextSkills = sortCvSkills(
      review.skills.map((existingSkill) => (existingSkill.id === skill.id ? skill : existingSkill)),
    );

    this.updateUploadedCvReview(review, nextSkills);
  }

  private applyUploadedCvSkillUpdates(skills: CvSkill[]): void {
    const review = this.uploadedCvReview();

    if (!review || skills.length === 0) {
      return;
    }

    const skillMap = new Map(skills.map((skill) => [skill.id, skill]));
    const nextSkills = sortCvSkills(review.skills.map((skill) => skillMap.get(skill.id) ?? skill));

    this.updateUploadedCvReview(review, nextSkills);
  }

  private deleteUploadedCvSkillLocally(skillId: string): void {
    const review = this.uploadedCvReview();

    if (!review) {
      return;
    }

    const nextSkills = review.skills.filter((skill) => skill.id !== skillId);
    this.updateUploadedCvReview(review, nextSkills);
  }

  private updateUploadedCvReview(review: ProfileCvDetail, skills: CvSkill[]): void {
    const nextReview = this.withSkillCounts({
      ...review,
      skills,
    });

    this.uploadedCvReview.set(nextReview);
    this.availableCvs.set(
      this.availableCvs().map((cv) =>
        cv.id === nextReview.id ? this.toCvSummary(nextReview) : cv,
      ),
    );
  }
}

function todayInputValue(): string {
  return new Date().toISOString().slice(0, 10);
}

function currentTimeInputValue(): string {
  return new Date().toTimeString().slice(0, 5);
}

function toDateInputValue(value?: string | null): string {
  return value ? value.slice(0, 10) : '';
}

function toTimeInputValue(value?: string | null): string {
  return value ? value.slice(0, 5) : currentTimeInputValue();
}

function toNullable(value: string): string | null {
  const trimmed = value.trim();

  return trimmed ? trimmed : null;
}

function toSkillList(value: string): string[] {
  const parsed = value
    .split(/[\n,;]+/)
    .map((entry) => normalizeSkillLabel(entry))
    .filter((entry) => !!entry);

  return dedupeSkills(parsed);
}

function dedupeSkills(skills: string[]): string[] {
  const seen = new Set<string>();
  const values: string[] = [];

  for (const rawSkill of skills) {
    const normalized = normalizeSkillLabel(rawSkill);
    if (!normalized) {
      continue;
    }

    const key = normalized.toLowerCase();
    if (seen.has(key)) {
      continue;
    }

    seen.add(key);
    values.push(normalized);
  }

  return values;
}

function normalizeSkillLabel(value: string): string {
  return value
    .trim()
    .replace(/\s+/g, ' ')
    .replace(/\basp\s*\.?\s*net\s*core\b/gi, 'ASP.NET Core')
    .replace(/(?:^|\s)\.\s*net\b/gi, (match) => match.replace(/\.?\s*net/i, '.NET'))
    .replace(/\bpostgres(?:ql)?\b/gi, 'PostgreSQL')
    .replace(/\bspring\s*boot\b|\bspringboot\b/gi, 'Spring Boot');
}

function normalizeAnalysisText(value: string): string {
  return value.trim().replace(/\s+/g, ' ').toLowerCase();
}

function sortCvSkills(skills: CvSkill[]): CvSkill[] {
  return [...skills].sort((left, right) => {
    const leftPending = !left.verified && !left.manuallyAdded;
    const rightPending = !right.verified && !right.manuallyAdded;

    if (leftPending !== rightPending) {
      return leftPending ? -1 : 1;
    }

    return left.displayName.localeCompare(right.displayName, undefined, { sensitivity: 'base' });
  });
}
