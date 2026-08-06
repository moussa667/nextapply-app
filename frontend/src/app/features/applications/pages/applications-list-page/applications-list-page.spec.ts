import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { TranslateService } from '@ngx-translate/core';
import { of, Subject, throwError } from 'rxjs';
import { vi } from 'vitest';

import { ApplicationsService } from '../../../../core/services/applications.service';
import { RemindersService } from '../../../../core/services/reminders.service';
import { ApplicationsListPage } from './applications-list-page';

describe('ApplicationsListPage', () => {
  let applicationsService: {
    listApplications: ReturnType<typeof vi.fn>;
    archiveApplication: ReturnType<typeof vi.fn>;
    unarchiveApplication: ReturnType<typeof vi.fn>;
  };
  let remindersService: {
    loadUnreadReminders: ReturnType<typeof vi.fn>;
  };
  let translateService: {
    instant: ReturnType<typeof vi.fn>;
    get: ReturnType<typeof vi.fn>;
    stream: ReturnType<typeof vi.fn>;
    getCurrentLang: ReturnType<typeof vi.fn>;
    getFallbackLang: ReturnType<typeof vi.fn>;
    onLangChange: Subject<unknown>;
    onTranslationChange: Subject<unknown>;
    onFallbackLangChange: Subject<unknown>;
  };

  beforeEach(async () => {
    vi.useFakeTimers();
    vi.setSystemTime(new Date('2026-07-30T12:00:00Z'));

    applicationsService = {
      listApplications: vi.fn(),
      archiveApplication: vi.fn(),
      unarchiveApplication: vi.fn(),
    };
    remindersService = {
      loadUnreadReminders: vi.fn(),
    };
    translateService = {
      instant: vi.fn((key: string) => {
        if (key === 'applications.errorRefresh') {
          return 'Les dernières candidatures sont conservées';
        }

        return key;
      }),
      get: vi.fn((key: string) => of(key)),
      stream: vi.fn((key: string) => of(key)),
      getCurrentLang: vi.fn(() => 'fr'),
      getFallbackLang: vi.fn(() => 'fr'),
      onLangChange: new Subject(),
      onTranslationChange: new Subject(),
      onFallbackLangChange: new Subject(),
    };

    await TestBed.configureTestingModule({
      imports: [ApplicationsListPage],
      providers: [
        provideRouter([]),
        {
          provide: ApplicationsService,
          useValue: applicationsService,
        },
        {
          provide: RemindersService,
          useValue: remindersService,
        },
        {
          provide: TranslateService,
          useValue: translateService,
        },
      ],
    }).compileComponents();
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it('keeps the previous list when a refresh fails', () => {
    applicationsService.listApplications
      .mockReturnValueOnce(
        of([
          {
            id: 'app-1',
            companyName: 'Intelligenticap',
            jobTitle: 'Fullstack Developer',
            applicationDate: '2026-05-21',
            effectiveApplicationDate: '2026-05-21',
            channel: 'LinkedIn',
            location: 'Paris',
            companyType: 'STARTUP',
            currentStatus: 'APPLIED',
            doNotFollowUp: false,
            archived: false,
            createdAt: '2026-05-21T09:00:00Z',
            updatedAt: '2026-05-21T09:00:00Z',
          },
        ]),
      )
      .mockReturnValueOnce(
        throwError(() => new Error('network')),
      );

    const fixture = TestBed.createComponent(ApplicationsListPage);
    const component = fixture.componentInstance;
    fixture.detectChanges();

    expect(component.applications().length).toBe(1);

    component.loadApplications();

    expect(component.applications().length).toBe(1);
    expect(component.errorMessage()).toContain('Les dernières candidatures sont conservées');
  });

  it('marks rows with overdue follow-ups using the overdue styling', () => {
    applicationsService.listApplications.mockReturnValue(
      of([
        {
          id: 'app-overdue',
          companyName: 'Workwide',
          jobTitle: 'Developpeur .net',
          applicationDate: '2026-07-21',
          effectiveApplicationDate: '2026-07-21',
          channel: 'Email direct',
          location: 'Casablanca',
          companyType: 'ESN',
          currentStatus: 'APPLIED',
          doNotFollowUp: false,
          followUpState: 'SCHEDULED',
          nextFollowUpDate: '2026-07-29',
          nextFollowUpActionType: 'FOLLOW_UP_1',
          archived: false,
          createdAt: '2026-07-21T09:00:00Z',
          updatedAt: '2026-07-21T09:00:00Z',
        },
      ]),
    );

    const fixture = TestBed.createComponent(ApplicationsListPage);
    fixture.detectChanges();

    const row: HTMLElement | null = fixture.nativeElement.querySelector('.application-row');
    const followUpPrimary: HTMLElement | null = fixture.nativeElement.querySelector('.follow-up-primary');

    expect(row?.classList.contains('application-row--overdue')).toBe(true);
    expect(followUpPrimary?.classList.contains('follow-up-primary--overdue')).toBe(true);
  });
});
