import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import {
  AbstractControl,
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';

import { AuthService } from '../../../../core/services/auth.service';
import { CurrentUserService } from '../../../../core/services/current-user.service';
import { LanguageService } from '../../../../core/services/language.service';
import { ProfilePhotoService } from '../../../../core/services/profile-photo.service';
import { ThemeService, Theme } from '../../../../core/services/theme.service';
import { PageHeader } from '../../../../shared/ui/page-header/page-header';

@Component({
  selector: 'app-settings-page',
  imports: [DatePipe, PageHeader, ReactiveFormsModule, RouterLink, TranslatePipe],
  templateUrl: './settings-page.html',
  styleUrl: './settings-page.css',
})
export class SettingsPage implements OnInit {
  private readonly currentUserService = inject(CurrentUserService);
  private readonly authService = inject(AuthService);
  private readonly profilePhotoService = inject(ProfilePhotoService);
  private readonly router = inject(Router);
  private readonly translate = inject(TranslateService);
  readonly languageService = inject(LanguageService);
  readonly themeService = inject(ThemeService);

  readonly user = this.currentUserService.currentUser;
  readonly loading = signal(true);
  readonly errorMessage = signal('');
  readonly successMessage = signal('');
  readonly verificationMessage = signal('');
  readonly photoMessage = signal('');
  readonly savingProfile = signal(false);
  readonly changingPassword = signal(false);
  readonly resendingVerification = signal(false);
  readonly deletingAccount = signal(false);
  readonly passwordVisible = signal(false);
  readonly newPasswordVisible = signal(false);
  readonly confirmPasswordVisible = signal(false);
  readonly deleteConfirmation = signal('');
  readonly deleteConfirmationTouched = signal(false);
  readonly mainSkills = signal<string[]>([]);
  readonly skillDraft = signal('');
  readonly photoInputId = 'settings-profile-photo';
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
  readonly deleteConfirmationMatchesEmail = computed(() => {
    const currentUser = this.user();

    if (!currentUser) {
      return false;
    }

    return this.deleteConfirmation().trim().toLowerCase() === currentUser.email.toLowerCase();
  });

  readonly profileForm = new FormGroup({
    firstName: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.maxLength(100)],
    }),
    lastName: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.maxLength(100)],
    }),
    email: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.email, Validators.maxLength(255)],
    }),
    professionalSummary: new FormControl('', {
      nonNullable: true,
      validators: [Validators.maxLength(500)],
    }),
  });

  readonly passwordForm = new FormGroup(
    {
      currentPassword: new FormControl('', {
        nonNullable: true,
        validators: [Validators.required, Validators.maxLength(100)],
      }),
      newPassword: new FormControl('', {
        nonNullable: true,
        validators: [Validators.required, Validators.minLength(8), Validators.maxLength(100)],
      }),
      confirmPassword: new FormControl('', {
        nonNullable: true,
        validators: [Validators.required, Validators.minLength(8), Validators.maxLength(100)],
      }),
    },
    { validators: passwordMatchValidator },
  );

  ngOnInit(): void {
    this.currentUserService
      .hydrate()
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (user) => {
          if (user) {
            this.patchProfileForm(user);
          }
        },
        error: () => this.errorMessage.set(this.translate.instant('settings.loading')),
      });
  }

  saveProfile(): void {
    if (this.profileForm.invalid) {
      this.profileForm.markAllAsTouched();
      return;
    }

    this.savingProfile.set(true);
    this.errorMessage.set('');
    this.successMessage.set('');
    this.verificationMessage.set('');

    const previousEmail = this.user()?.email ?? '';

    this.authService
      .updateCurrentUser({
        ...this.profileForm.getRawValue(),
        professionalSummary: toNullable(this.profileForm.controls.professionalSummary.value),
        mainSkills: this.mainSkills(),
        professionalTitle: this.user()?.professionalTitle ?? null,
      })
      .pipe(finalize(() => this.savingProfile.set(false)))
      .subscribe({
        next: (user) => {
          this.patchProfileForm(user);
          this.successMessage.set(this.translate.instant('settings.profile.savedSuccess'));

          if (previousEmail.toLowerCase() !== user.email.toLowerCase() && !user.emailVerified) {
            this.verificationMessage.set(this.translate.instant('settings.account.emailChanged'));
          }
        },
        error: (error: unknown) => {
          this.errorMessage.set(readErrorMessage(error, this.translate.instant('settings.profile.saveError')));
        },
      });
  }

  resendVerificationEmail(): void {
    this.resendingVerification.set(true);
    this.errorMessage.set('');
    this.successMessage.set('');
    this.verificationMessage.set('');

    this.authService
      .resendVerificationEmail()
      .pipe(finalize(() => this.resendingVerification.set(false)))
      .subscribe({
        next: () =>
          this.verificationMessage.set(this.translate.instant('settings.account.resendSuccess')),
        error: (error: unknown) => {
          this.errorMessage.set(
            readErrorMessage(error, this.translate.instant('settings.account.resendError')),
          );
        },
      });
  }

  changePassword(): void {
    if (this.passwordForm.invalid) {
      this.passwordForm.markAllAsTouched();
      return;
    }

    this.changingPassword.set(true);
    this.errorMessage.set('');
    this.successMessage.set('');
    this.verificationMessage.set('');

    this.authService
      .changePassword(this.passwordForm.getRawValue())
      .pipe(finalize(() => this.changingPassword.set(false)))
      .subscribe({
        next: () => {
          this.authService.clearSession();
          void this.router.navigate(['/login'], {
            queryParams: { notice: 'password-change-success' },
          });
        },
        error: (error: unknown) => {
          this.errorMessage.set(
            readErrorMessage(error, this.translate.instant('settings.password.changeError')),
          );
        },
      });
  }

  onPhotoSelected(event: Event): void {
    const currentUser = this.user();
    const input = event.target as HTMLInputElement | null;
    const file = input?.files?.[0];

    if (!currentUser || !file) {
      return;
    }

    this.errorMessage.set('');
    this.photoMessage.set('');

    if (!file.type.startsWith('image/')) {
      this.errorMessage.set(this.translate.instant('settings.account.invalidPhotoType'));
      if (input) {
        input.value = '';
      }
      return;
    }

    if (file.size > 1_500_000) {
      this.errorMessage.set(this.translate.instant('settings.account.photoTooLarge'));
      if (input) {
        input.value = '';
      }
      return;
    }

    const reader = new FileReader();

    reader.onload = () => {
      if (typeof reader.result !== 'string') {
        this.errorMessage.set(this.translate.instant('settings.account.photoReadError'));
        return;
      }

      this.profilePhotoService.savePhoto(currentUser.id, reader.result);
      this.photoMessage.set(this.translate.instant('settings.account.photoUpdated'));

      if (input) {
        input.value = '';
      }
    };

    reader.onerror = () => {
      this.errorMessage.set(this.translate.instant('settings.account.photoLoadError'));
      if (input) {
        input.value = '';
      }
    };

    reader.readAsDataURL(file);
  }

  removeProfilePhoto(): void {
    const currentUser = this.user();

    if (!currentUser) {
      return;
    }

    this.profilePhotoService.removePhoto(currentUser.id);
    this.photoMessage.set(this.translate.instant('settings.account.photoRemoved'));
    this.errorMessage.set('');
  }

  updateDeleteConfirmation(event: Event): void {
    const input = event.target as HTMLInputElement | null;
    this.deleteConfirmation.set(input?.value ?? '');
  }

  deleteAccount(): void {
    const currentUser = this.user();

    if (!currentUser) {
      return;
    }

    this.deleteConfirmationTouched.set(true);

    if (!this.deleteConfirmationMatchesEmail()) {
      return;
    }

    this.deletingAccount.set(true);
    this.errorMessage.set('');
    this.successMessage.set('');
    this.verificationMessage.set('');
    this.photoMessage.set('');

    this.authService
      .deleteCurrentUser()
      .pipe(finalize(() => this.deletingAccount.set(false)))
      .subscribe({
        next: () => {
          this.profilePhotoService.removePhoto(currentUser.id);
          this.deleteConfirmation.set('');
          this.authService.clearSession();
          void this.router.navigate(['/login'], {
            queryParams: { notice: 'account-deleted' },
          });
        },
        error: (error: unknown) => {
          this.errorMessage.set(
            readErrorMessage(error, this.translate.instant('settings.danger.deleteError')),
          );
        },
      });
  }

  togglePasswordVisibility(field: 'current' | 'new' | 'confirm'): void {
    if (field === 'current') {
      this.passwordVisible.update((value) => !value);
      return;
    }

    if (field === 'new') {
      this.newPasswordVisible.update((value) => !value);
      return;
    }

    this.confirmPasswordVisible.update((value) => !value);
  }

  setTheme(theme: Theme): void {
    this.themeService.setTheme(theme);
  }

  setLang(lang: 'fr' | 'en'): void {
    this.languageService.setLang(lang);
  }

  updateSkillDraft(event: Event): void {
    const input = event.target as HTMLInputElement | null;
    this.skillDraft.set(input?.value ?? '');
  }

  addMainSkill(): void {
    const normalized = normalizeSkillLabel(this.skillDraft());
    if (!normalized) {
      this.skillDraft.set('');
      return;
    }

    const currentSkills = this.mainSkills();
    if (currentSkills.length >= 20 || currentSkills.some((skill) => skill.toLowerCase() === normalized.toLowerCase())) {
      this.skillDraft.set('');
      return;
    }

    this.mainSkills.set([...currentSkills, normalized]);
    this.skillDraft.set('');
  }

  removeMainSkill(skillToRemove: string): void {
    this.mainSkills.set(this.mainSkills().filter((skill) => skill !== skillToRemove));
  }

  private patchProfileForm(user: {
    firstName: string;
    lastName: string;
    email: string;
    mainSkills?: string[];
    professionalSummary?: string | null;
  }): void {
    this.mainSkills.set([...(user.mainSkills ?? [])]);
    this.skillDraft.set('');
    this.profileForm.reset({
      firstName: user.firstName,
      lastName: user.lastName,
      email: user.email,
      professionalSummary: user.professionalSummary ?? '',
    });
  }
}

function passwordMatchValidator(control: AbstractControl): ValidationErrors | null {
  const password = control.get('newPassword')?.value;
  const confirmPassword = control.get('confirmPassword')?.value;

  if (!password || !confirmPassword || password === confirmPassword) {
    return null;
  }

  return { passwordMismatch: true };
}

function readErrorMessage(error: unknown, fallback: string): string {
  if (error instanceof HttpErrorResponse && typeof error.error?.message === 'string') {
    return error.error.message;
  }

  return fallback;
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

function toNullable(value: string): string | null {
  const trimmed = value.trim();
  return trimmed ? trimmed : null;
}
