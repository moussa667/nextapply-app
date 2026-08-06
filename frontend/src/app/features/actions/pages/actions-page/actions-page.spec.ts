import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { TranslateModule, TranslateService } from '@ngx-translate/core';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';

import { ApplicationsService } from '../../../../core/services/applications.service';
import { RemindersService } from '../../../../core/services/reminders.service';
import { ActionsPage } from './actions-page';

describe('ActionsPage', () => {
  let applicationsService: {
    getActionsBoard: ReturnType<typeof vi.fn>;
    markActionDone: ReturnType<typeof vi.fn>;
    markActionSkipped: ReturnType<typeof vi.fn>;
    markActionCanceled: ReturnType<typeof vi.fn>;
  };
  let remindersService: {
    loadUnreadReminders: ReturnType<typeof vi.fn>;
  };
  let translate: TranslateService;

  beforeEach(async () => {
    applicationsService = {
      getActionsBoard: vi.fn(),
      markActionDone: vi.fn(),
      markActionSkipped: vi.fn(),
      markActionCanceled: vi.fn(),
    };
    remindersService = {
      loadUnreadReminders: vi.fn(),
    };

    await TestBed.configureTestingModule({
      imports: [ActionsPage, TranslateModule.forRoot()],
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
      ],
    }).compileComponents();

    translate = TestBed.inject(TranslateService);
    translate.setTranslation('fr', {
      actions: {
        errorRefresh: 'Actualisation impossible. Les dernières données sont conservées.',
      },
    });
    translate.use('fr');
  });

  it('keeps the last visible actions when a refresh fails', () => {
    applicationsService.getActionsBoard
      .mockReturnValueOnce(
        of({
          todayActions: [
            {
              id: 'action-1',
              applicationId: 'application-1',
              companyName: 'Intelligenticap',
              jobTitle: 'Fullstack Developer',
              actionType: 'NUDGE',
              status: 'PENDING',
              recommendedFor: '2026-05-21',
              channel: 'LINKEDIN',
              reasoningSummary: 'Reach out to the primary contact.',
              isOverdue: false,
            },
          ],
          overdueActions: [],
        }),
      )
      .mockReturnValueOnce(
        throwError(() => new Error('network')),
      );

    const fixture = TestBed.createComponent(ActionsPage);
    const component = fixture.componentInstance;
    fixture.detectChanges();

    expect(component.todayCount()).toBe(1);

    component.loadActions();

    expect(component.todayCount()).toBe(1);
    expect(component.errorMessage()).toContain('Les dernières données sont conservées');
  });
});
