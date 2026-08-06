import { computed, effect, inject, Injectable, signal } from '@angular/core';
import { finalize } from 'rxjs';

import { InAppReminder, InAppRemindersResponse } from '../models/application.models';
import { AuthService } from './auth.service';
import { ApplicationsService } from './applications.service';

@Injectable({ providedIn: 'root' })
export class RemindersService {
  private readonly applicationsService = inject(ApplicationsService);
  private readonly authService = inject(AuthService);

  readonly reminders = signal<InAppReminder[]>([]);
  readonly unreadCountState = signal(0);
  readonly loading = signal(false);
  readonly errorMessage = signal('');
  readonly markingIds = signal<string[]>([]);
  readonly unreadCount = computed(() => this.unreadCountState());

  constructor() {
    effect(() => {
      if (!this.authService.isAuthenticated()) {
        this.reset();
      }
    });
  }

  loadUnreadReminders(): void {
    if (!this.authService.isAuthenticated()) {
      this.reset();
      return;
    }

    if (this.loading()) {
      return;
    }

    const hasSnapshot = this.reminders().length > 0 || this.unreadCountState() > 0;
    this.loading.set(true);
    this.errorMessage.set('');

    this.applicationsService
      .getUnreadInAppReminders()
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (response) => this.applyResponse(response),
        error: () => {
          this.errorMessage.set(
            hasSnapshot
              ? 'Actualisation impossible pour le moment. Les derniers rappels sont conservés.'
              : 'Impossible de charger les rappels pour le moment.',
          );
        },
      });
  }

  markReminderRead(reminderId: string): void {
    if (this.markingIds().includes(reminderId)) {
      return;
    }

    this.markingIds.update((ids) => [...ids, reminderId]);
    this.errorMessage.set('');

    this.applicationsService
      .markReminderRead(reminderId)
      .pipe(finalize(() => this.removeMarkingId(reminderId)))
      .subscribe({
        next: () => {
          this.reminders.update((reminders) =>
            reminders.filter((reminder) => reminder.id !== reminderId),
          );
          this.unreadCountState.update((count) => Math.max(0, count - 1));
        },
        error: () => {
          this.errorMessage.set('Impossible de marquer ce rappel comme lu.');
        },
      });
  }

  private applyResponse(response: InAppRemindersResponse): void {
    this.unreadCountState.set(response.unreadCount ?? 0);
    this.reminders.set(response.reminders ?? []);
  }

  private reset(): void {
    this.reminders.set([]);
    this.unreadCountState.set(0);
    this.loading.set(false);
    this.errorMessage.set('');
    this.markingIds.set([]);
  }

  private removeMarkingId(reminderId: string): void {
    this.markingIds.update((ids) => ids.filter((id) => id !== reminderId));
  }
}
