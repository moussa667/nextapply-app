import { DatePipe } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { finalize } from 'rxjs';

import { CurrentUserService } from '../../../../core/services/current-user.service';
import { PageHeader } from '../../../../shared/ui/page-header/page-header';

@Component({
  selector: 'app-profile-page',
  imports: [DatePipe, PageHeader],
  templateUrl: './profile-page.html',
  styleUrl: './profile-page.css',
})
export class ProfilePage implements OnInit {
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
}
