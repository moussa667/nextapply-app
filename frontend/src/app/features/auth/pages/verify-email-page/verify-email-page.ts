import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import { finalize } from 'rxjs';

import { CurrentUserService } from '../../../../core/services/current-user.service';
import { AuthService } from '../../../../core/services/auth.service';

@Component({
  selector: 'app-verify-email-page',
  imports: [RouterLink, TranslatePipe],
  templateUrl: './verify-email-page.html',
  styleUrl: './verify-email-page.css',
})
export class VerifyEmailPage implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly authService = inject(AuthService);
  private readonly currentUserService = inject(CurrentUserService);
  private readonly translate = inject(TranslateService);

  readonly user = this.currentUserService.currentUser;
  readonly loading = signal(true);
  readonly view = signal<'loading' | 'pending' | 'success' | 'alreadyVerified' | 'error'>('loading');
  readonly successMessage = signal('');
  readonly errorMessage = signal('');
  readonly infoMessage = signal('');
  readonly resendingVerification = signal(false);
  readonly canResendVerification = computed(() => {
    const currentUser = this.user();
    return Boolean(currentUser && !currentUser.emailVerified && this.authService.isAuthenticated());
  });

  ngOnInit(): void {
    const token = this.route.snapshot.queryParamMap.get('token');

    if (token) {
      this.verifyToken(token);
      return;
    }

    if (!this.authService.isAuthenticated()) {
      this.loading.set(false);
      this.view.set('error');
      this.errorMessage.set(this.translate.instant('auth.verify.missingToken'));
      return;
    }

    this.currentUserService
      .hydrate()
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (user) => {
          if (!user) {
            this.view.set('error');
            this.errorMessage.set(this.translate.instant('auth.verify.loadError'));
            return;
          }

          if (user.emailVerified) {
            this.view.set('alreadyVerified');
            this.infoMessage.set(this.translate.instant('auth.verify.alreadyVerifiedDescription'));
            return;
          }

          this.view.set('pending');
          this.infoMessage.set('');
        },
        error: () => {
          this.view.set('error');
          this.errorMessage.set(this.translate.instant('auth.verify.loadError'));
        },
      });
  }

  resendVerificationEmail(): void {
    if (!this.canResendVerification()) {
      return;
    }

    this.resendingVerification.set(true);
    this.errorMessage.set('');

    this.authService
      .resendVerificationEmail()
      .pipe(finalize(() => this.resendingVerification.set(false)))
      .subscribe({
        next: () => {
          this.view.set('pending');
          this.infoMessage.set(this.translate.instant('auth.verify.resentSuccess'));
        },
        error: (error: unknown) => {
          this.errorMessage.set(
            readErrorMessage(error, this.translate.instant('auth.verify.resendError')),
          );
        },
      });
  }

  protected isAuthenticated(): boolean {
    return this.authService.isAuthenticated();
  }

  private verifyToken(token: string): void {
    this.authService
      .verifyEmail(token)
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: () => {
          this.view.set('success');
          this.successMessage.set(this.translate.instant('auth.verify.successDescription'));
          if (this.authService.isAuthenticated()) {
            this.currentUserService.hydrate().subscribe();
          }
        },
        error: (error: unknown) => {
          this.view.set('error');
          this.errorMessage.set(
            readErrorMessage(error, this.translate.instant('auth.verify.errorFallback')),
          );
        },
      });
  }
}

function readErrorMessage(error: unknown, fallback: string): string {
  if (error instanceof HttpErrorResponse && typeof error.error?.message === 'string') {
    return error.error.message;
  }

  return fallback;
}
