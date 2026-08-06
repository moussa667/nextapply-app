import {
  ApplicationActionStatus,
  ApplicationActionType,
  ApplicationStatus,
} from './application.models';
import { UserRole } from './auth.models';

export type AdminUserSort =
  | 'CREATED_AT_DESC'
  | 'LAST_LOGIN_DESC'
  | 'LAST_SEEN_DESC'
  | 'EMAIL_ASC';

export type AdminEmailTargetType = 'USER' | 'ALL_USERS' | 'ACTIVE_USERS' | 'UNVERIFIED_USERS';
export type AdminEmailLogStatus = 'SENT' | 'FAILED';
export type AdminTargetType = 'USER' | 'EMAIL_SEGMENT';
export type AdminAuditActionType =
  | 'USER_SUSPENDED'
  | 'USER_REACTIVATED'
  | 'USER_ROLE_CHANGED'
  | 'USER_VERIFICATION_RESEND'
  | 'ADMIN_EMAIL_SENT_TO_USER'
  | 'ADMIN_EMAIL_SENT_TO_SEGMENT';

export interface AdminOption<TValue extends string> {
  value: TValue;
  labelKey: string;
  descriptionKey?: string;
}

export interface AdminPageResponse<T> {
  items: T[];
  totalElements: number;
  totalPages: number;
  page: number;
  size: number;
}

export interface AdminDashboardKpi {
  totalUsers: number;
  newUsersToday: number;
  newUsersThisWeek: number;
  activeUsersToday: number;
  activeUsersSevenDays: number;
  unverifiedUsers: number;
  suspendedUsers: number;
  totalApplications: number;
  totalActions: number;
  actionsDueToday: number;
  overdueActions: number;
}

export interface AdminCvAnalysisInsights {
  analyzedCvCount: number;
  averageSuggestedSkills: number;
  confirmedSkillRate: number;
  rejectedSkillRate: number;
  manualSkillsAddedAfterAnalysis: number;
  zeroSkillAnalyses: number;
  usersWhoReanalyzed: number;
}

export interface AdminRecentUser {
  id: string;
  email: string;
  firstName: string;
  lastName: string;
  role: UserRole;
  emailVerified: boolean;
  suspended: boolean;
  createdAt: string;
  emailVerifiedAt?: string | null;
  lastLoginAt?: string | null;
  lastSeenAt?: string | null;
}

export interface AdminRecentEmailLog {
  id: string;
  sentByUserId?: string | null;
  sentByEmail?: string | null;
  targetType: AdminEmailTargetType;
  targetUserId?: string | null;
  recipientEmail?: string | null;
  segmentName?: string | null;
  subject: string;
  status: AdminEmailLogStatus;
  sentAt: string;
}

export interface AdminDashboardSummary {
  generatedAt: string;
  kpis: AdminDashboardKpi;
  cvAnalysis: AdminCvAnalysisInsights;
  recentRegistrations: AdminRecentUser[];
  recentVerifiedUsers: AdminRecentUser[];
  recentActiveUsers: AdminRecentUser[];
  recentAdminEmails: AdminRecentEmailLog[];
}

export interface AdminDailyMetricPoint {
  date: string;
  count: number;
}

export interface AdminDashboardActivity {
  generatedAt: string;
  days: number;
  registrations: AdminDailyMetricPoint[];
  activeUsers: AdminDailyMetricPoint[];
}

export interface AdminUserSummary {
  id: string;
  email: string;
  firstName: string;
  lastName: string;
  role: UserRole;
  emailVerified: boolean;
  active: boolean;
  suspended: boolean;
  createdAt: string;
  lastLoginAt?: string | null;
  lastSeenAt?: string | null;
  applicationCount: number;
  actionCount: number;
}

export interface AdminUserUsageStats {
  applicationCount: number;
  contactCount: number;
  actionCount: number;
  pendingActionCount: number;
  doneActionCount: number;
  skippedActionCount: number;
  canceledActionCount: number;
}

export interface AdminApplicationSnippet {
  id: string;
  companyName: string;
  jobTitle: string;
  currentStatus: ApplicationStatus;
  archived: boolean;
  applicationDate: string;
  updatedAt: string;
}

export interface AdminActionSnippet {
  id: string;
  applicationId: string;
  companyName: string;
  actionType: ApplicationActionType;
  status: ApplicationActionStatus;
  recommendedFor?: string | null;
  updatedAt: string;
}

export interface AdminUserDetail {
  id: string;
  email: string;
  firstName: string;
  lastName: string;
  role: UserRole;
  emailVerified: boolean;
  emailVerifiedAt?: string | null;
  active: boolean;
  suspended: boolean;
  suspendedAt?: string | null;
  createdAt: string;
  updatedAt: string;
  lastLoginAt?: string | null;
  lastSeenAt?: string | null;
  usage: AdminUserUsageStats;
  recentApplications: AdminApplicationSnippet[];
  recentActions: AdminActionSnippet[];
}

export interface AdminChangeUserRoleRequest {
  role: UserRole;
}

export interface AdminSendEmailToUserRequest {
  userId: string;
  subject: string;
  body: string;
}

export interface AdminSendEmailToSegmentRequest {
  targetType: AdminEmailTargetType;
  subject: string;
  body: string;
}

export interface AdminEmailSendResponse {
  targetType: AdminEmailTargetType;
  targetedUsers: number;
  sentCount: number;
  failedCount: number;
}

export interface AdminEmailLog {
  id: string;
  sentByUserId?: string | null;
  sentByEmail?: string | null;
  targetType: AdminEmailTargetType;
  targetUserId?: string | null;
  recipientEmail?: string | null;
  segmentName?: string | null;
  subject: string;
  body: string;
  status: AdminEmailLogStatus;
  failureReason?: string | null;
  sentAt: string;
}

export interface AdminAuditLog {
  id: string;
  adminUserId?: string | null;
  adminEmail?: string | null;
  actionType: AdminAuditActionType;
  targetType: AdminTargetType;
  targetId?: string | null;
  metadataJson?: string | null;
  createdAt: string;
}

export interface AdminUsersQuery {
  query?: string | null;
  role?: UserRole | null;
  emailVerified?: boolean | null;
  suspended?: boolean | null;
  active?: boolean | null;
  sort?: AdminUserSort | null;
  page?: number;
  size?: number;
}

export const ADMIN_USER_SORT_OPTIONS: readonly AdminOption<AdminUserSort>[] = [
  { value: 'CREATED_AT_DESC', labelKey: 'admin.users.sort.createdAtDesc' },
  { value: 'LAST_LOGIN_DESC', labelKey: 'admin.users.sort.lastLoginDesc' },
  { value: 'LAST_SEEN_DESC', labelKey: 'admin.users.sort.lastSeenDesc' },
  { value: 'EMAIL_ASC', labelKey: 'admin.users.sort.emailAsc' },
] as const;

export const ADMIN_ROLE_OPTIONS: readonly AdminOption<UserRole>[] = [
  { value: 'USER', labelKey: 'admin.roles.user' },
  { value: 'SUPER_ADMIN', labelKey: 'admin.roles.superAdmin' },
] as const;

export const ADMIN_EMAIL_SEGMENT_OPTIONS: readonly AdminOption<
  Exclude<AdminEmailTargetType, 'USER'>
>[] = [
  {
    value: 'ALL_USERS',
    labelKey: 'admin.emails.targets.allUsers',
    descriptionKey: 'admin.emails.segmentDescriptions.allUsers',
  },
  {
    value: 'ACTIVE_USERS',
    labelKey: 'admin.emails.targets.activeUsers',
    descriptionKey: 'admin.emails.segmentDescriptions.activeUsers',
  },
  {
    value: 'UNVERIFIED_USERS',
    labelKey: 'admin.emails.targets.unverifiedUsers',
    descriptionKey: 'admin.emails.segmentDescriptions.unverifiedUsers',
  },
] as const;

export function getAdminRoleLabelKey(role: UserRole): string {
  return role === 'SUPER_ADMIN' ? 'admin.roles.superAdmin' : 'admin.roles.user';
}

export function getAdminEmailTargetLabelKey(targetType: AdminEmailTargetType): string {
  const labelKeys: Record<AdminEmailTargetType, string> = {
    USER: 'admin.emails.targets.user',
    ALL_USERS: 'admin.emails.targets.allUsers',
    ACTIVE_USERS: 'admin.emails.targets.activeUsers',
    UNVERIFIED_USERS: 'admin.emails.targets.unverifiedUsers',
  };

  return labelKeys[targetType];
}

export function getAdminAuditActionLabelKey(actionType: AdminAuditActionType): string {
  const labelKeys: Record<AdminAuditActionType, string> = {
    USER_SUSPENDED: 'admin.audit.actions.userSuspended',
    USER_REACTIVATED: 'admin.audit.actions.userReactivated',
    USER_ROLE_CHANGED: 'admin.audit.actions.userRoleChanged',
    USER_VERIFICATION_RESEND: 'admin.audit.actions.userVerificationResend',
    ADMIN_EMAIL_SENT_TO_USER: 'admin.audit.actions.emailSentToUser',
    ADMIN_EMAIL_SENT_TO_SEGMENT: 'admin.audit.actions.emailSentToSegment',
  };

  return labelKeys[actionType];
}
