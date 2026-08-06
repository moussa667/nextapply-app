import { DatePipe, DOCUMENT } from '@angular/common';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Component, computed, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import { Observable, catchError, finalize, forkJoin, map, of } from 'rxjs';

import { AuthService } from '../../../../core/services/auth.service';
import { CurrentUserService } from '../../../../core/services/current-user.service';
import { ProfilePhotoService } from '../../../../core/services/profile-photo.service';
import { ProfileCvService } from '../../../../core/services/profile-cv.service';
import { CvSkill, ProfileCvDetail, ProfileCvSummary } from '../../../../core/models/profile.models';
import { PageHeader } from '../../../../shared/ui/page-header/page-header';

const EVIDENCE_URL_PATTERN = /(?:https?:\/\/|www\.|linkedin\.com|github\.com|gitlab\.com|\b\S+@\S+\b)/i;
const NOISY_EVIDENCE_PREFIX_PATTERN =
  /^(?:developpeur|developer|ingenieur|engineer|consultant|architecte|architect|full stack|frontend|front end|backend|back end|avec|experience|experienced|experimente|concu|migre|developpe|developed)\b/i;

@Component({
  selector: 'app-profile-page',
  imports: [DatePipe, PageHeader, ReactiveFormsModule, RouterLink, TranslatePipe],
  templateUrl: './profile-page.html',
  styleUrl: './profile-page.css',
})
export class ProfilePage implements OnInit {
  private readonly currentUserService = inject(CurrentUserService);
  private readonly profilePhotoService = inject(ProfilePhotoService);
  private readonly profileCvService = inject(ProfileCvService);
  private readonly authService = inject(AuthService);
  private readonly translate = inject(TranslateService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly document = inject(DOCUMENT);
  private cvLibraryStateInitialized = false;

  readonly user = this.currentUserService.currentUser;
  readonly loadingUser = signal(true);
  readonly loadingCvs = signal(true);
  readonly loadingCvDetail = signal(false);
  readonly savingProfile = signal(false);
  readonly uploadingCv = signal(false);
  readonly busyCvId = signal<string | null>(null);
  readonly busySkillActions = signal(false);
  readonly errorMessage = signal('');
  readonly successMessage = signal('');
  readonly skillErrorMessage = signal('');
  readonly cvLibraryExpanded = signal(true);
  readonly cvs = signal<ProfileCvSummary[]>([]);
  readonly selectedCvId = signal<string | null>(null);
  readonly selectedCvDetail = signal<ProfileCvDetail | null>(null);
  readonly pendingSelectedSkillIds = signal<string[]>([]);
  readonly mainSkills = signal<string[]>([]);
  readonly skillDraft = signal('');
  readonly cvSkillDraft = signal('');
  readonly cvDisplayNameDraft = signal('');
  readonly uploadInputId = 'profile-cv-upload';
  readonly skillWorkbenchId = 'profile-cv-skill-workbench';

  readonly loading = computed(() => this.loadingUser() || this.loadingCvs());
  readonly avatarUrl = computed(() => {
    const currentUser = this.user();

    if (!currentUser) {
      return null;
    }

    return this.profilePhotoService.photos()[currentUser.id] ?? null;
  });
  readonly initials = computed(() => {
    const currentUser = this.user();

    if (!currentUser) {
      return '';
    }

    return `${currentUser.firstName.charAt(0)}${currentUser.lastName.charAt(0)}`.toUpperCase();
  });
  readonly selectedCvSummary = computed(() =>
    this.cvs().find((cv) => cv.id === this.selectedCvId()) ?? null,
  );
  readonly defaultCv = computed(() => this.cvs().find((cv) => cv.isDefault) ?? null);
  readonly lastAnalyzedAt = computed(() => {
    const analyzedDates = this.cvs()
      .map((cv) => cv.analyzedAt ?? null)
      .filter((value): value is string => !!value)
      .sort((left, right) => right.localeCompare(left));

    return analyzedDates[0] ?? null;
  });
  readonly verifiedCvSkills = computed(() =>
    (this.selectedCvDetail()?.skills ?? []).filter((skill) => skill.verified || skill.manuallyAdded),
  );
  readonly pendingCvSkills = computed(() =>
    (this.selectedCvDetail()?.skills ?? []).filter((skill) => !skill.verified && !skill.manuallyAdded),
  );
  readonly pendingSelectedCount = computed(() => this.pendingSelectedSkillIds().length);
  readonly allPendingSelected = computed(() => {
    const pendingSkills = this.pendingCvSkills();
    return pendingSkills.length > 0 && this.pendingSelectedCount() === pendingSkills.length;
  });

  readonly professionalForm = new FormGroup({
    professionalTitle: new FormControl('', {
      nonNullable: true,
      validators: [Validators.maxLength(150)],
    }),
    professionalSummary: new FormControl('', {
      nonNullable: true,
      validators: [Validators.maxLength(500)],
    }),
  });

  ngOnInit(): void {
    this.currentUserService
      .hydrate()
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.loadingUser.set(false)),
      )
      .subscribe({
        next: (user) => {
          if (!user) {
            return;
          }

          this.mainSkills.set([...(user.mainSkills ?? [])]);
          this.professionalForm.reset({
            professionalTitle: user.professionalTitle ?? '',
            professionalSummary: user.professionalSummary ?? '',
          });
        },
        error: () => this.errorMessage.set(this.translate.instant('profile.loadError')),
      });

    this.loadCvs();
  }

  saveProfessionalProfile(): void {
    const currentUser = this.user();

    if (!currentUser) {
      return;
    }

    this.savingProfile.set(true);
    this.errorMessage.set('');
    this.successMessage.set('');

    this.authService
      .updateCurrentUser({
        firstName: currentUser.firstName,
        lastName: currentUser.lastName,
        email: currentUser.email,
        mainSkills: this.mainSkills(),
        professionalTitle: toNullable(this.professionalForm.controls.professionalTitle.value),
        professionalSummary: toNullable(this.professionalForm.controls.professionalSummary.value),
      })
      .pipe(finalize(() => this.savingProfile.set(false)))
      .subscribe({
        next: (user) => {
          this.currentUserService.hydrate().pipe(takeUntilDestroyed(this.destroyRef)).subscribe();
          this.mainSkills.set([...(user.mainSkills ?? [])]);
          this.professionalForm.reset({
            professionalTitle: user.professionalTitle ?? '',
            professionalSummary: user.professionalSummary ?? '',
          });
          this.successMessage.set(this.translate.instant('profile.professional.saved'));
        },
        error: (error: unknown) => {
          this.errorMessage.set(readErrorMessage(error, this.translate.instant('profile.professional.saveError')));
        },
      });
  }

  loadCvs(
    options: {
      preserveSelection?: boolean;
      preferredSelectionId?: string | null;
      collapseLibrary?: boolean;
    } = {},
  ): void {
    const {
      preserveSelection = true,
      preferredSelectionId = null,
      collapseLibrary = false,
    } = options;
    const previousSelection = preferredSelectionId ?? (preserveSelection ? this.selectedCvId() : null);
    this.loadingCvs.set(true);

    this.profileCvService
      .listCvs()
      .pipe(finalize(() => this.loadingCvs.set(false)))
      .subscribe({
        next: (cvs) => {
          this.cvs.set(cvs);

          if (!this.cvLibraryStateInitialized) {
            this.cvLibraryExpanded.set(cvs.length < 3);
            this.cvLibraryStateInitialized = true;
          } else if (cvs.length <= 1) {
            this.cvLibraryExpanded.set(true);
          } else if (collapseLibrary) {
            this.cvLibraryExpanded.set(false);
          }

          if (cvs.length === 0) {
            this.selectedCvId.set(null);
            this.selectedCvDetail.set(null);
            this.clearSkillSelections();
            return;
          }

          const nextSelectedId =
            (previousSelection && cvs.some((cv) => cv.id === previousSelection) ? previousSelection : null) ??
            cvs.find((cv) => cv.isDefault)?.id ??
            cvs[0]?.id ??
            null;

          if (!nextSelectedId) {
            this.selectedCvId.set(null);
            this.selectedCvDetail.set(null);
            this.clearSkillSelections();
            return;
          }

          this.selectedCvId.set(nextSelectedId);
          this.loadCvDetail(nextSelectedId);
        },
        error: () => this.errorMessage.set(this.translate.instant('profile.cv.loadError')),
      });
  }

  selectCv(cvId: string): void {
    this.skillErrorMessage.set('');
    this.clearSkillSelections();
    this.selectedCvId.set(cvId);
    this.collapseCvLibrary();
    this.loadCvDetail(cvId, true);
  }

  toggleCvLibraryExpanded(): void {
    this.cvLibraryExpanded.update((expanded) => !expanded);
  }

  onCvSelected(event: Event): void {
    const input = event.target as HTMLInputElement | null;
    const file = input?.files?.[0];

    if (!file) {
      return;
    }

    this.uploadingCv.set(true);
    this.errorMessage.set('');
    this.successMessage.set('');
    this.skillErrorMessage.set('');

    this.profileCvService
      .uploadCv(file, toNullable(this.cvDisplayNameDraft()))
      .pipe(finalize(() => this.uploadingCv.set(false)))
      .subscribe({
        next: (cv) => {
          const uploadedCv = this.withSkillCounts(cv);

          this.cvDisplayNameDraft.set('');
          if (input) {
            input.value = '';
          }
          this.successMessage.set(this.translate.instant('profile.cv.uploaded'));
          this.selectedCvId.set(uploadedCv.id);
          this.selectedCvDetail.set(uploadedCv);
          this.clearSkillSelections();
          this.scheduleScrollToSkillWorkbench();
          this.loadCvs({
            preferredSelectionId: uploadedCv.id,
            collapseLibrary: true,
          });
        },
        error: (error: unknown) => {
          this.errorMessage.set(readErrorMessage(error, this.translate.instant('profile.cv.uploadError')));
          if (input) {
            input.value = '';
          }
        },
      });
  }

  makeDefaultCv(cvId: string): void {
    this.busyCvId.set(cvId);
    this.profileCvService
      .makeDefault(cvId)
      .pipe(finalize(() => this.busyCvId.set(null)))
      .subscribe({
        next: (cv) => {
          this.successMessage.set(this.translate.instant('profile.cv.defaultSaved'));
          this.selectedCvId.set(cv.id);
          this.selectedCvDetail.set(this.withSkillCounts(cv));
          this.loadCvs({
            preferredSelectionId: cv.id,
          });
        },
        error: (error: unknown) => {
          this.errorMessage.set(readErrorMessage(error, this.translate.instant('profile.cv.defaultError')));
        },
      });
  }

  reanalyzeCv(cvId: string): void {
    this.busyCvId.set(cvId);
    this.profileCvService
      .reanalyze(cvId)
      .pipe(finalize(() => this.busyCvId.set(null)))
      .subscribe({
        next: (cv) => {
          const reanalyzedCv = this.withSkillCounts(cv);

          this.successMessage.set(this.translate.instant('profile.cv.reanalyzed'));
          this.selectedCvId.set(reanalyzedCv.id);
          this.selectedCvDetail.set(reanalyzedCv);
          this.clearSkillSelections();
          this.scheduleScrollToSkillWorkbench();
          this.loadCvs({
            preferredSelectionId: reanalyzedCv.id,
            collapseLibrary: true,
          });
        },
        error: (error: unknown) => {
          this.errorMessage.set(readErrorMessage(error, this.translate.instant('profile.cv.reanalyzeError')));
        },
      });
  }

  deleteCv(cvId: string): void {
    this.busyCvId.set(cvId);
    this.profileCvService
      .deleteCv(cvId)
      .pipe(finalize(() => this.busyCvId.set(null)))
      .subscribe({
        next: () => {
          this.successMessage.set(this.translate.instant('profile.cv.deleted'));
          if (this.selectedCvId() === cvId) {
            this.selectedCvId.set(null);
            this.selectedCvDetail.set(null);
            this.clearSkillSelections();
          }
          this.loadCvs({ preserveSelection: false });
        },
        error: (error: unknown) => {
          this.errorMessage.set(readErrorMessage(error, this.translate.instant('profile.cv.deleteError')));
        },
      });
  }

  addMainSkill(): void {
    const normalized = normalizeSkillLabel(this.skillDraft());
    if (!normalized) {
      this.skillDraft.set('');
      return;
    }

    if (
      this.mainSkills().length >= 20 ||
      this.mainSkills().some((skill) => skill.toLowerCase() === normalized.toLowerCase())
    ) {
      this.skillDraft.set('');
      return;
    }

    this.mainSkills.set([...this.mainSkills(), normalized]);
    this.skillDraft.set('');
  }

  removeMainSkill(skill: string): void {
    this.mainSkills.set(this.mainSkills().filter((value) => value !== skill));
  }

  addManualCvSkill(): void {
    const selectedCvId = this.selectedCvId();
    const normalized = normalizeSkillLabel(this.cvSkillDraft());

    if (!selectedCvId || !normalized) {
      this.cvSkillDraft.set('');
      return;
    }

    this.busyCvId.set(selectedCvId);
    this.skillErrorMessage.set('');
    this.profileCvService
      .addManualSkill(selectedCvId, normalized)
      .pipe(finalize(() => this.busyCvId.set(null)))
      .subscribe({
        next: (skill) => {
          this.cvSkillDraft.set('');
          this.upsertSkill(skill);
        },
        error: (error: unknown) => {
          this.skillErrorMessage.set(readErrorMessage(error, this.translate.instant('profile.cvSkill.addError')));
        },
      });
  }

  toggleSkillVerification(skill: CvSkill, verified: boolean): void {
    const selectedCvId = this.selectedCvId();

    if (!selectedCvId) {
      return;
    }

    this.busyCvId.set(selectedCvId);
    this.skillErrorMessage.set('');
    this.profileCvService
      .updateSkill(selectedCvId, skill.id, { verified })
      .pipe(finalize(() => this.busyCvId.set(null)))
      .subscribe({
        next: (updatedSkill) => {
          this.upsertSkill(updatedSkill);
        },
        error: (error: unknown) => {
          this.skillErrorMessage.set(readErrorMessage(error, this.translate.instant('profile.cvSkill.updateError')));
        },
      });
  }

  deleteCvSkill(skillId: string): void {
    const selectedCvId = this.selectedCvId();

    if (!selectedCvId) {
      return;
    }

    this.busyCvId.set(selectedCvId);
    this.skillErrorMessage.set('');
    this.profileCvService
      .deleteSkill(selectedCvId, skillId)
      .pipe(finalize(() => this.busyCvId.set(null)))
      .subscribe({
        next: () => {
          this.removeSkill(skillId);
        },
        error: (error: unknown) => {
          this.skillErrorMessage.set(readErrorMessage(error, this.translate.instant('profile.cvSkill.deleteError')));
        },
      });
  }

  isPendingSkillSelected(skillId: string): boolean {
    return this.pendingSelectedSkillIds().includes(skillId);
  }

  togglePendingSkillSelection(skillId: string): void {
    const current = this.pendingSelectedSkillIds();

    if (!current.includes(skillId)) {
      this.pendingSelectedSkillIds.set([...current, skillId]);
      return;
    }

    this.pendingSelectedSkillIds.set(current.filter((id) => id !== skillId));
  }

  toggleAllPendingSkillSelections(): void {
    if (this.allPendingSelected()) {
      this.pendingSelectedSkillIds.set([]);
      return;
    }

    this.pendingSelectedSkillIds.set(this.pendingCvSkills().map((skill) => skill.id));
  }

  clearPendingSkillSelection(): void {
    this.pendingSelectedSkillIds.set([]);
  }

  confirmSelectedPendingSkills(): void {
    const selectedCvId = this.selectedCvId();
    const selectedSkills = this.pendingCvSkills().filter((skill) => this.pendingSelectedSkillIds().includes(skill.id));

    if (!selectedCvId || selectedSkills.length === 0) {
      return;
    }

    this.runSkillBatch(
      selectedSkills.map((skill) =>
        this.profileCvService.updateSkill(selectedCvId, skill.id, { verified: true }).pipe(
          map((updatedSkill) => ({ ok: true as const, skillId: skill.id, skill: updatedSkill })),
          catchError(() => of({ ok: false as const, skillId: skill.id })),
        ),
      ),
      (results) => {
        const updatedSkills = results
          .flatMap((result) => (result.ok ? [result.skill] : []))
          .filter((skill): skill is CvSkill => !!skill);
        if (updatedSkills.length > 0) {
          this.applySkillUpdates(updatedSkills);
        }
        this.pendingSelectedSkillIds.set([]);
      },
    );
  }

  deleteSelectedPendingSkills(): void {
    const selectedCvId = this.selectedCvId();
    const selectedIds = this.pendingSelectedSkillIds();

    if (!selectedCvId || selectedIds.length === 0) {
      return;
    }

    this.runSkillBatch(
      selectedIds.map((skillId) =>
        this.profileCvService.deleteSkill(selectedCvId, skillId).pipe(
          map(() => ({ ok: true as const, skillId })),
          catchError(() => of({ ok: false as const, skillId })),
        ),
      ),
      (results) => {
        const deletedIds = results.flatMap((result) => (result.ok ? [result.skillId] : []));
        if (deletedIds.length > 0) {
          this.removeSkills(deletedIds);
        }
        this.pendingSelectedSkillIds.set([]);
      },
    );
  }

  updateSkillDraft(event: Event): void {
    const input = event.target as HTMLInputElement | null;
    this.skillDraft.set(input?.value ?? '');
  }

  updateCvSkillDraft(event: Event): void {
    const input = event.target as HTMLInputElement | null;
    this.cvSkillDraft.set(input?.value ?? '');
  }

  updateCvDisplayNameDraft(event: Event): void {
    const input = event.target as HTMLInputElement | null;
    this.cvDisplayNameDraft.set(input?.value ?? '');
  }

  formatFileSize(bytes: number): string {
    if (bytes < 1024) {
      return `${bytes} B`;
    }

    if (bytes < 1024 * 1024) {
      return `${(bytes / 1024).toFixed(1)} KB`;
    }

    return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
  }

  getSkillEvidence(skill: CvSkill): string | null {
    const evidence = normalizeEvidenceExcerpt(skill.evidenceExcerpt);

    if (!evidence) {
      return null;
    }

    if (normalizeEvidenceKey(evidence) === normalizeEvidenceKey(skill.displayName)) {
      return null;
    }

    if (EVIDENCE_URL_PATTERN.test(evidence) || evidence.includes('|') || (evidence.match(/\//g)?.length ?? 0) > 1) {
      return null;
    }

    const wordCount = evidence.split(/\s+/).length;
    const delimiterCount = (evidence.match(/[,:;]/g)?.length ?? 0) + (evidence.match(/\//g)?.length ?? 0);
    const evidenceKey = normalizeEvidenceKey(evidence);

    if (wordCount > 12 || evidence.length > 90) {
      return null;
    }

    if (delimiterCount >= 3) {
      return null;
    }

    if (NOISY_EVIDENCE_PREFIX_PATTERN.test(evidenceKey)) {
      return null;
    }

    return evidence;
  }

  getSkillSource(skill: CvSkill): string | null {
    const sourceLabel = normalizeEvidenceExcerpt(skill.sourceSectionLabel);
    if (sourceLabel) {
      return sourceLabel;
    }

    if (!skill.sourceSection) {
      return null;
    }

    return this.translate.instant(`profile.cvSkill.sourceSection.${skill.sourceSection}`);
  }

  getSkillStatusKey(skill: CvSkill): string {
    if (skill.manuallyAdded) {
      return 'profile.cvSkill.status.manual';
    }

    if (skill.verified) {
      return 'profile.cvSkill.status.verified';
    }

    return 'profile.cvSkill.status.pending';
  }

  getSkillStatusTone(skill: CvSkill): 'manual' | 'verified' | 'pending' {
    if (skill.manuallyAdded) {
      return 'manual';
    }

    if (skill.verified) {
      return 'verified';
    }

    return 'pending';
  }

  private loadCvDetail(cvId: string, scrollToWorkbench = false): void {
    this.loadingCvDetail.set(true);

    this.profileCvService
      .getCv(cvId)
      .pipe(finalize(() => this.loadingCvDetail.set(false)))
      .subscribe({
        next: (cv) => {
          this.selectedCvDetail.set(this.withSkillCounts(cv));
          this.syncSkillSelections(this.selectedCvDetail()?.skills ?? []);
          if (scrollToWorkbench) {
            this.scheduleScrollToSkillWorkbench();
          }
        },
        error: () => this.errorMessage.set(this.translate.instant('profile.cv.detailError')),
      });
  }

  private scheduleScrollToSkillWorkbench(): void {
    const view = this.document.defaultView;

    if (!view) {
      return;
    }

    view.setTimeout(() => {
      const workbench = this.document.getElementById(this.skillWorkbenchId);
      workbench?.scrollIntoView({
        behavior: 'smooth',
        block: 'start',
      });
    }, 0);
  }

  private runSkillBatch(
    requests: Observable<SkillBatchResult>[],
    onSuccess: (results: SkillBatchResult[]) => void,
  ): void {
    if (requests.length === 0) {
      return;
    }

    this.busySkillActions.set(true);
    this.skillErrorMessage.set('');

    forkJoin(requests)
      .pipe(finalize(() => this.busySkillActions.set(false)))
      .subscribe((results) => {
        onSuccess(results);

        const failedCount = results.filter((result) => !result.ok).length;
        if (failedCount > 0) {
          this.skillErrorMessage.set(
            this.translate.instant('profile.cvSkill.batchError', {
              failedCount,
            }),
          );
        }
      });
  }

  private upsertSkill(skill: CvSkill): void {
    const detail = this.selectedCvDetail();

    if (!detail) {
      return;
    }

    const nextSkills = sortCvSkills(
      detail.skills.some((existingSkill) => existingSkill.id === skill.id)
        ? detail.skills.map((existingSkill) => (existingSkill.id === skill.id ? skill : existingSkill))
        : [...detail.skills, skill],
    );

    this.selectedCvDetail.set({
      ...detail,
      skills: nextSkills,
    });
    this.syncCvSummaryCounts(detail.id, nextSkills);
    this.syncSkillSelections(nextSkills);
  }

  private applySkillUpdates(updatedSkills: CvSkill[]): void {
    const detail = this.selectedCvDetail();

    if (!detail || updatedSkills.length === 0) {
      return;
    }

    const skillMap = new Map(updatedSkills.map((skill) => [skill.id, skill]));
    const nextSkills = sortCvSkills(
      detail.skills.map((skill) => skillMap.get(skill.id) ?? skill),
    );

    this.selectedCvDetail.set({
      ...detail,
      skills: nextSkills,
    });
    this.syncCvSummaryCounts(detail.id, nextSkills);
    this.syncSkillSelections(nextSkills);
  }

  private removeSkill(skillId: string): void {
    this.removeSkills([skillId]);
  }

  private removeSkills(skillIds: string[]): void {
    const detail = this.selectedCvDetail();

    if (!detail || skillIds.length === 0) {
      return;
    }

    const skillIdSet = new Set(skillIds);
    const nextSkills = detail.skills.filter((skill) => !skillIdSet.has(skill.id));

    this.selectedCvDetail.set({
      ...detail,
      skills: nextSkills,
    });
    this.syncCvSummaryCounts(detail.id, nextSkills);
    this.syncSkillSelections(nextSkills);
  }

  private syncCvSummaryCounts(cvId: string, skills: CvSkill[]): void {
    const detectedSkillsCount = skills.length;
    const verifiedSkillsCount = skills.filter((skill) => skill.verified || skill.manuallyAdded).length;

    this.cvs.set(
      this.cvs().map((cv) =>
        cv.id === cvId
          ? {
              ...cv,
              detectedSkillsCount,
              verifiedSkillsCount,
            }
          : cv,
      ),
    );
  }

  private syncSkillSelections(skills: CvSkill[]): void {
    const pendingIds = new Set(
      skills.filter((skill) => !skill.verified && !skill.manuallyAdded).map((skill) => skill.id),
    );

    this.pendingSelectedSkillIds.set(this.pendingSelectedSkillIds().filter((skillId) => pendingIds.has(skillId)));
  }

  private clearSkillSelections(): void {
    this.pendingSelectedSkillIds.set([]);
  }

  private collapseCvLibrary(): void {
    if (this.cvs().length > 1) {
      this.cvLibraryExpanded.set(false);
    }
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
}

type SkillBatchResult =
  | { ok: true; skillId: string; skill?: CvSkill }
  | { ok: false; skillId: string };

function normalizeSkillLabel(value: string): string {
  return value
    .trim()
    .replace(/\s+/g, ' ')
    .replace(/\basp\s*\.?\s*net\s*core\b/gi, 'ASP.NET Core')
    .replace(/(?:^|\s)\.\s*net\b/gi, (match) => match.replace(/\.?\s*net/i, '.NET'))
    .replace(/\bpostgres(?:ql)?\b/gi, 'PostgreSQL')
    .replace(/\bspring\s*boot\b|\bspringboot\b/gi, 'Spring Boot');
}

function normalizeEvidenceExcerpt(value: string | null | undefined): string | null {
  const normalized = value?.replace(/\s+/g, ' ').trim();
  return normalized ? normalized : null;
}

function normalizeEvidenceKey(value: string): string {
  return value
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
    .replace(/[^a-z0-9#+. ]+/g, ' ')
    .replace(/\s+/g, ' ')
    .trim();
}

function toNullable(value: string): string | null {
  const trimmed = value.trim();
  return trimmed ? trimmed : null;
}

function readErrorMessage(error: unknown, fallback: string): string {
  if (typeof error === 'object' && error && 'error' in error) {
    const httpError = error as { error?: { message?: string } };
    if (typeof httpError.error?.message === 'string') {
      return httpError.error.message;
    }
  }

  return fallback;
}

function sortCvSkills(skills: CvSkill[]): CvSkill[] {
  return [...skills].sort((left, right) => {
    if (left.manuallyAdded !== right.manuallyAdded) {
      return left.manuallyAdded ? -1 : 1;
    }

    if (left.verified !== right.verified) {
      return left.verified ? -1 : 1;
    }

    return left.displayName.localeCompare(right.displayName, undefined, { sensitivity: 'base' });
  });
}
