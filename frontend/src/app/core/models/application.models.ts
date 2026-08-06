export type ApplicationStatus =
  | 'DRAFT'
  | 'APPLIED'
  | 'INTERVIEW'
  | 'TECHNICAL_TEST'
  | 'REJECTED'
  | 'HIRED'
  | 'NO_RESPONSE';

export type ApplicationCompanyType =
  | 'STARTUP'
  | 'PME'
  | 'ESN'
  | 'BANK'
  | 'LARGE_COMPANY'
  | 'OTHER';

export type ApplicationChannel =
  | 'DIRECT_EMAIL'
  | 'COMPANY_WEBSITE'
  | 'LINKEDIN_EASY_APPLY'
  | 'WELCOME_TO_THE_JUNGLE'
  | 'JOB_BOARD'
  | 'REFERRAL'
  | 'RECRUITER_OUTREACH'
  | 'OTHER'
  | 'UNKNOWN';

export type ApplicationContactType = 'RECRUITER' | 'HIRING_MANAGER' | 'HR' | 'REFERRER' | 'OTHER';

export type ApplicationActionType = 'NUDGE' | 'FOLLOW_UP_1' | 'FOLLOW_UP_2' | 'NOTE';
export type ApplicationFollowUpState = 'BLOCKED' | 'SCHEDULED' | 'UNSCHEDULED';

export type ApplicationActionChannel = 'EMAIL' | 'LINKEDIN' | 'PHONE' | 'OTHER';
export type MessageTemplateVariantStyle = 'CONCISE' | 'PERSONALIZED';
export type ActionReminderType = 'DAY_BEFORE' | 'SAME_DAY' | 'OVERDUE_NUDGE';
export type ActionReminderChannel = 'IN_APP' | 'EMAIL';
export type FollowUpFeasibility =
  | 'DIRECT_FOLLOW_UP_POSSIBLE'
  | 'FOLLOW_UP_POSSIBLE_IF_CONTACT_KNOWN'
  | 'NO_DIRECT_FOLLOW_UP_CHANNEL'
  | 'PORTAL_ONLY'
  | 'UNKNOWN';
export type RecommendationKind =
  | 'FORMAL_FOLLOW_UP'
  | 'NUDGE'
  | 'FIND_CONTACT_FIRST'
  | 'WAIT'
  | 'NO_ACTION';
export type RecommendationTargetType = 'RECRUITER' | 'HR' | 'HIRING_MANAGER' | 'TEAM_MEMBER';
export type SuggestedMessageApproach =
  | 'FOLLOW_UP_EMAIL'
  | 'LINKEDIN_NUDGE'
  | 'EMAIL_NUDGE'
  | 'FIRST_CONTACT_MESSAGE'
  | 'WAIT_AND_MONITOR';

export type ApplicationActionStatus = 'PENDING' | 'DONE' | 'SKIPPED' | 'CANCELED';
export type ApplicationListSort =
  | 'UPDATED_AT_DESC'
  | 'APPLICATION_DATE_DESC'
  | 'APPLICATION_DATE_ASC'
  | 'COMPANY_NAME_ASC'
  | 'COMPANY_NAME_DESC'
  | 'STATUS_ASC';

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

export const APPLICATION_CHANNEL_OPTIONS: readonly ApplicationOption<
  Exclude<ApplicationChannel, 'UNKNOWN'>
>[] = [
  { value: 'DIRECT_EMAIL', label: 'Email direct', description: 'Candidature envoyée directement par email' },
  { value: 'COMPANY_WEBSITE', label: 'Site entreprise', description: 'Candidature via site carrière' },
  {
    value: 'LINKEDIN_EASY_APPLY',
    label: 'LinkedIn Easy Apply',
    description: 'Candidature déposée via Easy Apply',
  },
  {
    value: 'WELCOME_TO_THE_JUNGLE',
    label: 'Welcome to the Jungle',
    description: 'Candidature via Welcome to the Jungle',
  },
  { value: 'JOB_BOARD', label: 'Job board', description: 'Indeed, Apec, etc.' },
  { value: 'REFERRAL', label: 'Cooptation', description: 'Mise en relation ou recommandation' },
  {
    value: 'RECRUITER_OUTREACH',
    label: 'Prise de contact recruteur',
    description: 'Échange déjà engagé avec un recruteur',
  },
  { value: 'OTHER', label: 'Autre', description: 'Canal volontairement classé à part' },
] as const;

export const APPLICATION_COMPANY_TYPE_VALUES: readonly ApplicationCompanyType[] = [
  'STARTUP',
  'PME',
  'ESN',
  'BANK',
  'LARGE_COMPANY',
  'OTHER',
] as const;

export interface ApplicationSummary {
  id: string;
  companyName: string;
  jobTitle: string;
  applicationDate: string;
  applicationTime?: string | null;
  effectiveApplicationDate?: string | null;
  channel?: string | null;
  applicationChannel?: ApplicationChannel | null;
  location?: string | null;
  companyType?: ApplicationCompanyType | null;
  currentStatus: ApplicationStatus;
  doNotFollowUp: boolean;
  followUpState?: ApplicationFollowUpState | null;
  nextFollowUpDate?: string | null;
  nextFollowUpActionType?: ApplicationActionType | null;
  archived: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface ApplicationDetail extends ApplicationSummary {
  jobUrl?: string | null;
  notes?: string | null;
  jobDescription?: string | null;
  selectedCvId?: string | null;
  requiredSkills: string[];
  relevantSkills: string[];
  fitStatement?: string | null;
  skillAnalysis?: ApplicationSkillAnalysis | null;
  hasDirectContact: boolean;
  recruiterEmailKnown: boolean;
  recruiterLinkedinKnown: boolean;
}

export interface ApplicationSkillAnalysis {
  id: string;
  cvId?: string | null;
  requiredSkills: string[];
  preferredSkills: string[];
  matchedSkills: string[];
  preferredMatchedSkills: string[];
  missingSkills: string[];
  selectedSkills: string[];
  analysisProvider: string;
  analysisVersion: string;
  experienceRequirement?: string | null;
  contractType?: string | null;
  detectedLocation?: string | null;
  primaryResponsibilities: string[];
  createdAt: string;
  updatedAt: string;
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
  city?: string | null;
  roleOrTitle?: string | null;
  contactType: ApplicationContactType;
  notes?: string | null;
  primaryContact: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface ApplicationContactSuggestion {
  contactId: string;
  sourceApplicationId: string;
  fullName: string;
  email?: string | null;
  linkedinUrl?: string | null;
  city?: string | null;
  roleOrTitle?: string | null;
  contactType: ApplicationContactType;
  notes?: string | null;
  primaryContact: boolean;
  sourceJobTitle: string;
  sourceApplicationLocation?: string | null;
  sourceApplicationDate: string;
  usageCount: number;
  sameCityAsCurrentApplication: boolean;
  lastUsedAt: string;
}

export interface ApplicationRecommendation {
  recommendationKind?: RecommendationKind | null;
  recommendedActionType?: ApplicationActionType | null;
  recommendedFor?: string | null;
  channel?: ApplicationActionChannel | null;
  followUpFeasibility?: FollowUpFeasibility | null;
  reasoningKey?: string | null;
  blocked: boolean;
  blockingReasonKey?: string | null;
  guidanceTitleKey?: string | null;
  guidanceStepKeys?: string[] | null;
  suggestedTargetType?: RecommendationTargetType | null;
  suggestedMessageApproach?: SuggestedMessageApproach | null;
}

export interface ApplicationActionPlan {
  actions: ApplicationAction[];
  recommendation: ApplicationRecommendation;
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

export interface ActionsBoardResponse {
  todayActions: ActionSummary[];
  overdueActions: ActionSummary[];
}

export interface InAppReminder {
  id: string;
  actionId: string;
  applicationId: string;
  reminderType: ActionReminderType;
  channel: ActionReminderChannel;
  actionType: ApplicationActionType;
  recommendedFor?: string | null;
  companyName: string;
  jobTitle: string;
  sentAt?: string | null;
  readAt?: string | null;
  title: string;
  message: string;
  deepLink: string;
}

export interface InAppRemindersResponse {
  unreadCount: number;
  reminders: InAppReminder[];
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
  usedMessageTemplateId?: string | null;
  usedMessageTemplateNameSnapshot?: string | null;
  messageSubjectSnapshot?: string | null;
  messageBodySnapshot?: string | null;
  messageVariantSnapshot?: MessageTemplateVariantStyle | null;
  messagePersonalizationSkillsSnapshot?: string[] | null;
  usedFitStatementSnapshot?: string | null;
  createdAt: string;
  updatedAt: string;
  isOverdue: boolean;
  canceledByRule: boolean;
}

export interface UpdateActionStateRequest {
  note?: string | null;
}

export interface CompleteActionRequest extends UpdateActionStateRequest {
  messageTemplateId?: string | null;
  messageSubject?: string | null;
  messageBody?: string | null;
  messageVariant?: MessageTemplateVariantStyle | null;
  messagePersonalizationSkills?: string[] | null;
  usedFitStatement?: string | null;
}

export interface ApplicationsQuery {
  archived?: boolean;
  q?: string | null;
  status?: ApplicationStatus | null;
  doNotFollowUp?: boolean | null;
  sort?: ApplicationListSort;
}

export interface MessageTemplateSuggestion {
  id: string;
  name: string;
  actionType: ApplicationActionType;
  channel: ApplicationActionChannel;
  systemTemplate: boolean;
  templateKey?: string | null;
  categoryLabel?: string | null;
  description?: string | null;
  variantStyle?: MessageTemplateVariantStyle | null;
  personalizationSkills?: string[] | null;
  usedFitStatement?: string | null;
  subject?: string | null;
  body: string;
}

export interface SuggestedMessageTemplatesResponse {
  actionId: string;
  actionType: ApplicationActionType;
  channel?: ApplicationActionChannel | null;
  targetContactId?: string | null;
  targetContactName?: string | null;
  emptyStateTitle?: string | null;
  emptyStateDescription?: string | null;
  templates: MessageTemplateSuggestion[];
}

export interface DashboardStatusCount {
  status: ApplicationStatus;
  count: number;
}

export interface DashboardSummary {
  activeApplications: number;
  archivedApplications: number;
  interviewPipelineCount: number;
  followUpBlockedCount: number;
  todayActionsCount: number;
  overdueActionsCount: number;
  statusBreakdown: DashboardStatusCount[];
  priorityActions: ActionSummary[];
  recentApplications: ApplicationSummary[];
}

export interface CreateApplicationRequest {
  companyName: string;
  jobTitle: string;
  applicationDate: string;
  applicationTime?: string | null;
  channel?: string | null;
  applicationChannel?: ApplicationChannel | null;
  location?: string | null;
  companyType?: ApplicationCompanyType | null;
  jobUrl?: string | null;
  notes?: string | null;
  jobDescription?: string | null;
  selectedCvId?: string | null;
  requiredSkills?: string[] | null;
  relevantSkills?: string[] | null;
  fitStatement?: string | null;
  hasDirectContact: boolean;
  recruiterEmailKnown: boolean;
  recruiterLinkedinKnown: boolean;
  currentStatus: ApplicationStatus;
  doNotFollowUp: boolean;
}

export interface UpdateApplicationRequest {
  companyName: string;
  jobTitle: string;
  applicationDate: string;
  applicationTime?: string | null;
  channel?: string | null;
  applicationChannel?: ApplicationChannel | null;
  location?: string | null;
  companyType?: ApplicationCompanyType | null;
  jobUrl?: string | null;
  notes?: string | null;
  jobDescription?: string | null;
  selectedCvId?: string | null;
  requiredSkills?: string[] | null;
  relevantSkills?: string[] | null;
  fitStatement?: string | null;
  hasDirectContact: boolean;
  recruiterEmailKnown: boolean;
  recruiterLinkedinKnown: boolean;
  doNotFollowUp: boolean;
}

export interface ChangeApplicationStatusRequest {
  status: ApplicationStatus;
  note?: string | null;
}

export interface AnalyzeJobOfferRequest {
  cvId: string;
  jobDescription?: string | null;
  selectedSkills?: string[] | null;
}

export interface JobOfferAnalysisResponse {
  cvId: string;
  requiredSkills: string[];
  preferredSkills: string[];
  matchedSkills: string[];
  preferredMatchedSkills: string[];
  missingSkills: string[];
  selectedSkills: string[];
  analysisProvider: string;
  analysisVersion: string;
  experienceRequirement?: string | null;
  contractType?: string | null;
  detectedLocation?: string | null;
  primaryResponsibilities: string[];
  manualFallbackRecommended: boolean;
}

export interface SaveApplicationContactRequest {
  fullName: string;
  email?: string | null;
  linkedinUrl?: string | null;
  city?: string | null;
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

export function getApplicationChannelLabel(
  channel?: ApplicationChannel | null,
  fallback?: string | null,
): string {
  if (channel && channel !== 'UNKNOWN') {
    return APPLICATION_CHANNEL_OPTIONS.find((option) => option.value === channel)?.label ?? channel;
  }

  return fallback?.trim() || 'Non précisé';
}

export function getFollowUpFeasibilityTranslationKey(
  feasibility?: FollowUpFeasibility | null,
): string {
  return `appDetail.recommendation.feasibility.${feasibility ?? 'UNKNOWN'}`;
}

export function getRecommendationKindTranslationKey(kind?: RecommendationKind | null): string {
  return `appDetail.recommendation.kind.${kind ?? 'NO_ACTION'}`;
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
