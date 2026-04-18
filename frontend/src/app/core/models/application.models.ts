export type ApplicationStatus =
  | 'DRAFT'
  | 'APPLIED'
  | 'INTERVIEW'
  | 'TECHNICAL_TEST'
  | 'REJECTED'
  | 'HIRED'
  | 'NO_RESPONSE';

export interface ApplicationStatusOption {
  value: ApplicationStatus;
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
  newStatus: ApplicationStatus;
  note?: string | null;
}

export function getApplicationStatusLabel(status: ApplicationStatus): string {
  return APPLICATION_STATUS_OPTIONS.find((option) => option.value === status)?.label ?? status;
}
