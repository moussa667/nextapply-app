import { DatePipe } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';

import { AuthService } from '../../../../core/services/auth.service';
import { CurrentUserService } from '../../../../core/services/current-user.service';

@Component({
  selector: 'app-profile-page',
  imports: [DatePipe, RouterLink],
  templateUrl: './profile-page.html',
  styleUrl: './profile-page.css',
})
export class ProfilePage implements OnInit {
  private readonly authService = inject(AuthService);
  private readonly currentUserService = inject(CurrentUserService);

  readonly user = this.currentUserService.currentUser;
  readonly loading = signal(true);
  readonly errorMessage = signal('');

  ngOnInit(): void {
    this.currentUserService
      .hydrate()
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        error: () => this.errorMessage.set('Impossible de charger le profil courant.'),
      });
  }

  logout(): void {
    this.authService.logout();
  }
}
