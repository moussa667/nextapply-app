import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, OnInit, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';

import { CurrentUserService } from '../../../../core/services/current-user.service';
import { AuthService } from '../../../../core/services/auth.service';

@Component({
  selector: 'app-verify-email-page',
  imports: [RouterLink],
  templateUrl: './verify-email-page.html',
  styleUrl: './verify-email-page.css',
})
export class VerifyEmailPage implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly authService = inject(AuthService);
  private readonly currentUserService = inject(CurrentUserService);

  readonly loading = signal(true);
  readonly successMessage = signal('');
  readonly errorMessage = signal('');

  ngOnInit(): void {
    const token = this.route.snapshot.queryParamMap.get('token');

    if (!token) {
      this.loading.set(false);
      this.errorMessage.set('Lien de vérification invalide: token manquant.');
      return;
    }

    this.authService
      .verifyEmail(token)
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (response) => {
          this.successMessage.set(response.message);
          if (this.authService.isAuthenticated()) {
            this.currentUserService.hydrate().subscribe();
          }
        },
        error: (error: unknown) => {
          this.errorMessage.set(readErrorMessage(error, 'Impossible de vérifier cet email.'));
        },
      });
  }

  protected isAuthenticated(): boolean {
    return this.authService.isAuthenticated();
  }
}

function readErrorMessage(error: unknown, fallback: string): string {
  if (error instanceof HttpErrorResponse && typeof error.error?.message === 'string') {
    return error.error.message;
  }

  return fallback;
}
