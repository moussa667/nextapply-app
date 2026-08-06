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

import { AuthService } from '../../../../core/services/auth.service';
import { CurrentUserService } from '../../../../core/services/current-user.service';
import { ProfilePhotoService } from '../../../../core/services/profile-photo.service';
import { PageHeader } from '../../../../shared/ui/page-header/page-header';

@Component({
  selector: 'app-settings-page',
  imports: [DatePipe, PageHeader, ReactiveFormsModule, RouterLink],
  templateUrl: './settings-page.html',
  styleUrl: './settings-page.css',
})
export class SettingsPage implements OnInit {
  private readonly currentUserService = inject(CurrentUserService);
  private readonly authService = inject(AuthService);
  private readonly profilePhotoService = inject(ProfilePhotoService);
  private readonly router = inject(Router);

  readonly user = this.currentUserService.currentUser;
  readonly loading = signal(true);
  readonly errorMessage = signal('');
  readonly successMessage = signal('');
  readonly verificationMessage = signal('');
  readonly photoMessage = signal('');
  readonly savingProfile = signal(false);
  readonly changingPassword = signal(false);
  readonly resendingVerification = signal(false);
  readonly passwordVisible = signal(false);
  readonly newPasswordVisible = signal(false);
  readonly confirmPasswordVisible = signal(false);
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
        error: () => this.errorMessage.set('Impossible de charger les paramètres du compte.'),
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
      .updateCurrentUser(this.profileForm.getRawValue())
      .pipe(finalize(() => this.savingProfile.set(false)))
      .subscribe({
        next: (user) => {
          this.patchProfileForm(user);
          this.successMessage.set('Paramètres du compte mis à jour.');

          if (previousEmail.toLowerCase() !== user.email.toLowerCase() && !user.emailVerified) {
            this.verificationMessage.set('Nouvel email enregistré. Vérifie cette adresse pour la valider.');
          }
        },
        error: (error: unknown) => {
          this.errorMessage.set(readErrorMessage(error, 'Impossible de mettre à jour le compte.'));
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
        next: (response) => this.verificationMessage.set(response.message),
        error: (error: unknown) => {
          this.errorMessage.set(
            readErrorMessage(error, 'Impossible de renvoyer l’email de vérification.'),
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
            readErrorMessage(error, 'Impossible de changer le mot de passe.'),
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
      this.errorMessage.set('Choisis un fichier image valide.');
      if (input) {
        input.value = '';
      }
      return;
    }

    if (file.size > 1_500_000) {
      this.errorMessage.set('La photo doit rester sous 1,5 Mo.');
      if (input) {
        input.value = '';
      }
      return;
    }

    const reader = new FileReader();

    reader.onload = () => {
      if (typeof reader.result !== 'string') {
        this.errorMessage.set('Impossible de lire cette image.');
        return;
      }

      this.profilePhotoService.savePhoto(currentUser.id, reader.result);
      this.photoMessage.set('Photo de profil mise à jour.');

      if (input) {
        input.value = '';
      }
    };

    reader.onerror = () => {
      this.errorMessage.set('Impossible de charger cette image.');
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
    this.photoMessage.set('Photo de profil supprimée.');
    this.errorMessage.set('');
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

  private patchProfileForm(user: {
    firstName: string;
    lastName: string;
    email: string;
  }): void {
    this.profileForm.reset({
      firstName: user.firstName,
      lastName: user.lastName,
      email: user.email,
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
