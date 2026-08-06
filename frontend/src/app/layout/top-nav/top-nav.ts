import { DatePipe } from '@angular/common';
import { Component, computed, effect, EventEmitter, inject, input, Output, signal, untracked } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';

import { AuthUser, isSuperAdmin } from '../../core/models/auth.models';
import { ProfilePhotoService } from '../../core/services/profile-photo.service';
import { RemindersService } from '../../core/services/reminders.service';
import { ThemeService } from '../../core/services/theme.service';
import { LangSwitcher } from '../../shared/ui/lang-switcher/lang-switcher';

@Component({
  selector: 'app-top-nav',
  imports: [DatePipe, RouterLink, RouterLinkActive, TranslatePipe, LangSwitcher],
  templateUrl: './top-nav.html',
  styleUrl: './top-nav.css',
})
export class TopNav {
  private readonly profilePhotoService = inject(ProfilePhotoService);
  private readonly remindersService = inject(RemindersService);
  private lastLoadedRemindersUserId: string | null = null;
  readonly themeService = inject(ThemeService);

  readonly user = input<AuthUser | null>(null);
  readonly remindersOpen = signal(false);
  readonly reminders = this.remindersService.reminders;
  readonly unreadCount = this.remindersService.unreadCount;
  readonly remindersLoading = this.remindersService.loading;
  readonly remindersErrorMessage = this.remindersService.errorMessage;
  readonly reminderMarkingIds = this.remindersService.markingIds;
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
  readonly canAccessAdmin = computed(() => isSuperAdmin(this.user()));

  constructor() {
    effect(() => {
      const currentUser = this.user();
      const userId = currentUser?.id ?? null;

      if (!userId) {
        this.lastLoadedRemindersUserId = null;
        this.remindersOpen.set(false);
        return;
      }

      if (this.lastLoadedRemindersUserId === userId) {
        return;
      }

      this.lastLoadedRemindersUserId = userId;
      untracked(() => this.remindersService.loadUnreadReminders());
    });
  }

  @Output() logoutRequested = new EventEmitter<void>();

  toggleReminders(): void {
    const nextValue = !this.remindersOpen();
    this.remindersOpen.set(nextValue);

    if (nextValue) {
      this.remindersService.loadUnreadReminders();
    }
  }

  refreshReminders(): void {
    this.remindersService.loadUnreadReminders();
  }

  markReminderAsRead(reminderId: string): void {
    this.remindersService.markReminderRead(reminderId);
  }

  openReminder(reminderId: string): void {
    this.remindersService.markReminderRead(reminderId);
    this.remindersOpen.set(false);
  }

  isMarkingReminder(reminderId: string): boolean {
    return this.reminderMarkingIds().includes(reminderId);
  }
}
