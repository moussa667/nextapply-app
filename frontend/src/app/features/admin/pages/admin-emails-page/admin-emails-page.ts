import { DatePipe } from '@angular/common';
import { Component, computed, inject, OnDestroy, OnInit, signal } from '@angular/core';
import {
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';

import {
  ADMIN_EMAIL_SEGMENT_OPTIONS,
  AdminEmailLog,
  AdminEmailTargetType,
  AdminUserSummary,
  getAdminEmailTargetLabelKey,
  getAdminRoleLabelKey,
} from '../../../../core/models/admin.models';
import { AdminService } from '../../../../core/services/admin.service';
import { Badge } from '../../../../shared/ui/badge/badge';
import { PageHeader } from '../../../../shared/ui/page-header/page-header';

@Component({
  selector: 'app-admin-emails-page',
  imports: [Badge, DatePipe, PageHeader, ReactiveFormsModule, RouterLink, TranslatePipe],
  templateUrl: './admin-emails-page.html',
  styleUrl: './admin-emails-page.css',
})
export class AdminEmailsPage implements OnInit, OnDestroy {
  private readonly route = inject(ActivatedRoute);
  private readonly adminService = inject(AdminService);
  private readonly translate = inject(TranslateService);
  private searchTimer: ReturnType<typeof setTimeout> | null = null;

  readonly emailForm = new FormGroup({
    targetType: new FormControl<AdminEmailTargetType>('USER', {
      nonNullable: true,
      validators: [Validators.required],
    }),
    subject: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.maxLength(180)],
    }),
    body: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.maxLength(5000)],
    }),
  });

  readonly selectedUser = signal<AdminUserSummary | null>(null);
  readonly recipientQuery = signal('');
  readonly searchResults = signal<AdminUserSummary[]>([]);
  readonly searchingUsers = signal(false);
  readonly sending = signal(false);
  readonly loadingLogs = signal(true);
  readonly successMessage = signal('');
  readonly errorMessage = signal('');
  readonly logsResponse = signal<{
    items: AdminEmailLog[];
    totalElements: number;
    totalPages: number;
    page: number;
    size: number;
  } | null>(null);
  readonly logsPage = signal(0);
  readonly logsSize = signal(10);

  readonly logs = computed(() => this.logsResponse()?.items ?? []);
  readonly hasPreviousLogsPage = computed(() => (this.logsResponse()?.page ?? 0) > 0);
  readonly hasNextLogsPage = computed(() => {
    const response = this.logsResponse();
    return !!response && response.page + 1 < response.totalPages;
  });

  protected readonly segmentOptions = ADMIN_EMAIL_SEGMENT_OPTIONS;
  protected readonly roleLabelKey = getAdminRoleLabelKey;
  protected readonly targetLabelKey = getAdminEmailTargetLabelKey;

  ngOnInit(): void {
    const userId = this.route.snapshot.queryParamMap.get('userId');

    if (userId) {
      this.prefillUser(userId);
    }

    this.loadEmailLogs();
  }

  ngOnDestroy(): void {
    if (this.searchTimer) {
      clearTimeout(this.searchTimer);
    }
  }

  selectedTargetType(): AdminEmailTargetType {
    return this.emailForm.controls.targetType.getRawValue();
  }

  setTargetType(targetType: AdminEmailTargetType): void {
    this.emailForm.controls.targetType.setValue(targetType);
    this.errorMessage.set('');

    if (targetType !== 'USER') {
      this.selectedUser.set(null);
      this.recipientQuery.set('');
      this.searchResults.set([]);
    }
  }

  updateRecipientQuery(event: Event): void {
    const value = (event.target as HTMLInputElement).value;
    this.recipientQuery.set(value);
    this.selectedUser.set(null);
    this.errorMessage.set('');
    this.scheduleUserSearch();
  }

  selectRecipient(user: AdminUserSummary): void {
    this.selectedUser.set(user);
    this.recipientQuery.set(`${user.firstName} ${user.lastName} · ${user.email}`);
    this.searchResults.set([]);
  }

  clearRecipient(): void {
    this.selectedUser.set(null);
    this.recipientQuery.set('');
    this.searchResults.set([]);
  }

  sendEmail(): void {
    if (this.emailForm.invalid) {
      this.emailForm.markAllAsTouched();
      return;
    }

    if (this.selectedTargetType() === 'USER' && !this.selectedUser()) {
      this.errorMessage.set(this.translate.instant('admin.emails.messages.recipientRequired'));
      return;
    }

    this.sending.set(true);
    this.errorMessage.set('');
    this.successMessage.set('');

    const formValue = this.emailForm.getRawValue();
    const request$ =
      this.selectedTargetType() === 'USER' && this.selectedUser()
        ? this.adminService.sendEmailToUser({
            userId: this.selectedUser()!.id,
            subject: formValue.subject.trim(),
            body: formValue.body.trim(),
          })
        : this.adminService.sendEmailToSegment({
            targetType: formValue.targetType,
            subject: formValue.subject.trim(),
            body: formValue.body.trim(),
          });

    request$.pipe(finalize(() => this.sending.set(false))).subscribe({
      next: (response) => {
        this.successMessage.set(
          this.translate.instant('admin.emails.messages.sent', {
            sentCount: response.sentCount,
            targetedUsers: response.targetedUsers,
          }),
        );
        this.emailForm.patchValue({
          subject: '',
          body: '',
        });
        this.loadEmailLogs(0);
      },
      error: () => {
        this.errorMessage.set(this.translate.instant('admin.emails.messages.sendError'));
      },
    });
  }

  goToLogsPage(page: number): void {
    const response = this.logsResponse();

    if (!response || page < 0 || page >= response.totalPages || page === response.page) {
      return;
    }

    this.loadEmailLogs(page);
  }

  loadEmailLogs(page = this.logsPage()): void {
    this.loadingLogs.set(true);
    this.logsPage.set(page);

    this.adminService
      .getEmailLogs(page, this.logsSize())
      .pipe(finalize(() => this.loadingLogs.set(false)))
      .subscribe({
        next: (response) => this.logsResponse.set(response),
        error: () => {
          this.errorMessage.set(this.translate.instant('admin.emails.messages.logsError'));
        },
      });
  }

  roleTone(role: AdminUserSummary['role']): 'neutral' | 'primary' {
    return role === 'SUPER_ADMIN' ? 'primary' : 'neutral';
  }

  logStatusTone(log: AdminEmailLog): 'success' | 'danger' {
    return log.status === 'FAILED' ? 'danger' : 'success';
  }

  targetDescriptionKey(targetType: AdminEmailTargetType): string {
    const descriptionKeys: Record<AdminEmailTargetType, string> = {
      USER: 'admin.emails.segmentDescriptions.user',
      ALL_USERS: 'admin.emails.segmentDescriptions.allUsers',
      ACTIVE_USERS: 'admin.emails.segmentDescriptions.activeUsers',
      UNVERIFIED_USERS: 'admin.emails.segmentDescriptions.unverifiedUsers',
    };

    return descriptionKeys[targetType];
  }

  private prefillUser(userId: string): void {
    this.adminService.getUserDetail(userId).subscribe({
      next: (user) => {
        const userSummary: AdminUserSummary = {
          id: user.id,
          email: user.email,
          firstName: user.firstName,
          lastName: user.lastName,
          role: user.role,
          emailVerified: user.emailVerified,
          active: user.active,
          suspended: user.suspended,
          createdAt: user.createdAt,
          lastLoginAt: user.lastLoginAt,
          lastSeenAt: user.lastSeenAt,
          applicationCount: user.usage.applicationCount,
          actionCount: user.usage.actionCount,
        };

        this.setTargetType('USER');
        this.selectRecipient(userSummary);
      },
    });
  }

  private scheduleUserSearch(): void {
    if (this.searchTimer) {
      clearTimeout(this.searchTimer);
    }

    if (this.selectedTargetType() !== 'USER' || this.recipientQuery().trim().length < 2) {
      this.searchResults.set([]);
      return;
    }

    this.searchTimer = setTimeout(() => {
      this.searchUsers();
      this.searchTimer = null;
    }, 250);
  }

  private searchUsers(): void {
    const query = this.recipientQuery().trim();

    if (!query || this.selectedTargetType() !== 'USER') {
      this.searchResults.set([]);
      return;
    }

    this.searchingUsers.set(true);

    this.adminService
      .listUsers({
        query,
        page: 0,
        size: 8,
      })
      .pipe(finalize(() => this.searchingUsers.set(false)))
      .subscribe({
        next: (response) => this.searchResults.set(response.items ?? []),
        error: () => {
          this.errorMessage.set(this.translate.instant('admin.emails.messages.searchError'));
        },
      });
  }
}
