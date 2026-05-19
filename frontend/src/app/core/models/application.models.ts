export type ApplicationStatus =
  | 'DRAFT'
  | 'APPLIED'
  | 'INTERVIEW'
  | 'TECHNICAL_TEST'
  | 'REJECTED'
  | 'HIRED'
  | 'NO_RESPONSE';

export type ApplicationContactType = 'RECRUITER' | 'HIRING_MANAGER' | 'HR' | 'REFERRER' | 'OTHER';

export type ApplicationActionType = 'NUDGE' | 'FOLLOW_UP_1' | 'FOLLOW_UP_2' | 'NOTE';

export type ApplicationActionChannel = 'EMAIL' | 'LINKEDIN' | 'PHONE' | 'OTHER';

export type ApplicationActionStatus = 'PENDING' | 'DONE' | 'SKIPPED' | 'CANCELED';

export interface ApplicationStatusOption {
  value: ApplicationStatus;
  label: string;
  description: string;
}

export interface ApplicationOption<TValue extends string> {
  value: TValue;
  label: string;
  description: string;
}

export const APPLICATION_STATUS_OPTIONS: readonly ApplicationStatusOption[] = [
  { value: 'DRAFT', label: 'Brouillon', description: 'Pas encore envoyée' },
  { value: 'APPLIED', label: 'Envoyée', description: 'Candidature déposée' },
  { value: 'INTERVIEW', label: 'Entretien', description: 'Process en discussion' },
  { value: 'TECHNICAL_TEST', label: 'Test technique', description: 'Exercice ou assessment' },
  { value: 'REJECTED', label: 'Refusée', description: 'Process terminé' },
  { value: 'HIRED', label: 'Acceptée', description: 'Offre gagnée' },
  { value: 'NO_RESPONSE', label: 'Sans réponse', description: 'Pas de retour' },
] as const;

export const APPLICATION_CONTACT_TYPE_OPTIONS: readonly ApplicationOption<ApplicationContactType>[] = [
  { value: 'RECRUITER', label: 'Recruteur', description: 'Talent acquisition ou cabinet' },
  { value: 'HIRING_MANAGER', label: 'Manager', description: 'Responsable métier ou équipe' },
  { value: 'HR', label: 'RH', description: 'Ressources humaines' },
  { value: 'REFERRER', label: 'Référent', description: 'Contact interne ou recommandation' },
  { value: 'OTHER', label: 'Autre', description: 'Contact utile au dossier' },
] as const;

export interface ApplicationSummary {
  id: string;
  companyName: string;
  jobTitle: string;
  applicationDate: string;
  effectiveApplicationDate?: string | null;
  channel?: string | null;
  location?: string | null;
  companyType?: string | null;
  currentStatus: ApplicationStatus;
  doNotFollowUp: boolean;
  archived: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface ApplicationDetail extends ApplicationSummary {
  jobUrl?: string | null;
  notes?: string | null;
}

export interface ApplicationStatusHistory {
  id: string;
  applicationId: string;
  previousStatus?: ApplicationStatus | null;
  newStatus: ApplicationStatus;
  changedAt: string;
  changedByUserId?: string | null;
  note?: string | null;
}

export interface ApplicationContact {
  id: string;
  applicationId: string;
  fullName: string;
  email?: string | null;
  linkedinUrl?: string | null;
  roleOrTitle?: string | null;
  contactType: ApplicationContactType;
  notes?: string | null;
  primaryContact: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface ApplicationRecommendation {
  recommendedActionType?: ApplicationActionType | null;
  recommendedFor?: string | null;
  channel?: ApplicationActionChannel | null;
  reasoningSummary?: string | null;
  blocked: boolean;
  blockingReason?: string | null;
}

export interface ActionSummary {
  id: string;
  applicationId: string;
  companyName: string;
  jobTitle: string;
  actionType: ApplicationActionType;
  status: ApplicationActionStatus;
  recommendedFor?: string | null;
  channel?: ApplicationActionChannel | null;
  reasoningSummary?: string | null;
  isOverdue: boolean;
}

export interface TodayActionsResponse {
  actions: ActionSummary[];
}

export interface OverdueActionsResponse {
  actions: ActionSummary[];
}

export interface ApplicationAction {
  id: string;
  applicationId: string;
  actionType: ApplicationActionType;
  status: ApplicationActionStatus;
  recommendedFor?: string | null;
  completedAt?: string | null;
  skippedAt?: string | null;
  canceledAt?: string | null;
  channel?: ApplicationActionChannel | null;
  reasoningSummary?: string | null;
  targetContactId?: string | null;
  targetContactName?: string | null;
  createdAt: string;
  updatedAt: string;
  isOverdue: boolean;
}

export interface UpdateActionStateRequest {
  note?: string | null;
}

export interface CreateApplicationRequest {
  companyName: string;
  jobTitle: string;
  applicationDate: string;
  effectiveApplicationDate?: string | null;
  channel?: string | null;
  location?: string | null;
  companyType?: string | null;
  jobUrl?: string | null;
  notes?: string | null;
  currentStatus: ApplicationStatus;
  doNotFollowUp: boolean;
}

export interface UpdateApplicationRequest {
  companyName: string;
  jobTitle: string;
  applicationDate: string;
  effectiveApplicationDate?: string | null;
  channel?: string | null;
  location?: string | null;
  companyType?: string | null;
  jobUrl?: string | null;
  notes?: string | null;
  doNotFollowUp: boolean;
}

export interface ChangeApplicationStatusRequest {
  status: ApplicationStatus;
  note?: string | null;
}

export interface SaveApplicationContactRequest {
  fullName: string;
  email?: string | null;
  linkedinUrl?: string | null;
  roleOrTitle?: string | null;
  contactType: ApplicationContactType;
  notes?: string | null;
  primaryContact: boolean;
}

export function getApplicationStatusLabel(status: ApplicationStatus): string {
  return APPLICATION_STATUS_OPTIONS.find((option) => option.value === status)?.label ?? status;
}

export function getApplicationContactTypeLabel(contactType: ApplicationContactType): string {
  return (
    APPLICATION_CONTACT_TYPE_OPTIONS.find((option) => option.value === contactType)?.label ??
    contactType
  );
}

export function getApplicationActionTypeLabel(actionType: ApplicationActionType): string {
  const labels: Record<ApplicationActionType, string> = {
    NUDGE: 'Nudge léger',
    FOLLOW_UP_1: 'Relance 1',
    FOLLOW_UP_2: 'Relance 2',
    NOTE: 'Note',
  };

  return labels[actionType];
}

export function getApplicationActionChannelLabel(channel: ApplicationActionChannel): string {
  const labels: Record<ApplicationActionChannel, string> = {
    EMAIL: 'Email',
    LINKEDIN: 'LinkedIn',
    PHONE: 'Téléphone',
    OTHER: 'Autre',
  };

  return labels[channel];
}

export function getApplicationActionStatusLabel(status: ApplicationActionStatus): string {
  const labels: Record<ApplicationActionStatus, string> = {
    PENDING: 'En attente',
    DONE: 'Faite',
    SKIPPED: 'Ignorée',
    CANCELED: 'Annulée',
  };

  return labels[status];
}
