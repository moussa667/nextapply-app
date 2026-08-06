import { provideRouter } from '@angular/router';
import { TestBed } from '@angular/core/testing';
import { computed, signal } from '@angular/core';
import { TranslateModule } from '@ngx-translate/core';
import { vi } from 'vitest';

import { LanguageService } from '../../core/services/language.service';
import { ProfilePhotoService } from '../../core/services/profile-photo.service';
import { RemindersService } from '../../core/services/reminders.service';
import { ThemeService } from '../../core/services/theme.service';
import { TopNav } from './top-nav';

describe('TopNav', () => {
  let remindersService: {
    reminders: ReturnType<typeof signal<any[]>>;
    unreadCountState: ReturnType<typeof signal<number>>;
    unreadCount: ReturnType<typeof computed<number>>;
    loading: ReturnType<typeof signal<boolean>>;
    errorMessage: ReturnType<typeof signal<string>>;
    markingIds: ReturnType<typeof signal<string[]>>;
    probe: ReturnType<typeof signal<number>>;
    loadUnreadReminders: ReturnType<typeof vi.fn>;
    markReminderRead: ReturnType<typeof vi.fn>;
  };

  beforeEach(async () => {
    remindersService = {
      reminders: signal([]),
      unreadCountState: signal(0),
      unreadCount: computed(() => remindersService.unreadCountState()),
      loading: signal(false),
      errorMessage: signal(''),
      markingIds: signal([]),
      probe: signal(0),
      loadUnreadReminders: vi.fn(() => {
        void remindersService.probe();
      }),
      markReminderRead: vi.fn(),
    };

    await TestBed.configureTestingModule({
      imports: [TopNav, TranslateModule.forRoot()],
      providers: [
        provideRouter([]),
        {
          provide: RemindersService,
          useValue: remindersService,
        },
        {
          provide: ProfilePhotoService,
          useValue: {
            photos: signal({}),
          },
        },
        {
          provide: ThemeService,
          useValue: {
            current: signal<'light' | 'dark'>('light'),
            toggle: vi.fn(),
          },
        },
        {
          provide: LanguageService,
          useValue: {
            supportedLangs: ['fr', 'en'],
            currentLang: () => 'fr',
            setLang: vi.fn(),
          },
        },
      ],
    }).compileComponents();
  });

  it('loads reminders once for the current user and does not loop on reminder signals', () => {
    const fixture = TestBed.createComponent(TopNav);

    fixture.componentRef.setInput('user', {
      id: 'user-1',
      firstName: 'Moussa',
      lastName: 'Bouare',
      email: 'moussa@example.com',
      emailVerified: true,
    });
    fixture.detectChanges();

    expect(remindersService.loadUnreadReminders).toHaveBeenCalledTimes(1);

    remindersService.probe.set(1);
    fixture.detectChanges();

    expect(remindersService.loadUnreadReminders).toHaveBeenCalledTimes(1);
  });
});
