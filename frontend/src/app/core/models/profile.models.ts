export type CvAnalysisStatus = 'PENDING' | 'ANALYZING' | 'ANALYZED' | 'FAILED';

export interface CvSkill {
  id: string;
  canonicalName: string;
  displayName: string;
  rawName?: string | null;
  evidenceExcerpt?: string | null;
  confidence?: number | null;
  category?:
    | 'LANGUAGE'
    | 'FRAMEWORK'
    | 'DATABASE'
    | 'CLOUD'
    | 'TOOL'
    | 'PLATFORM'
    | 'ARCHITECTURE'
    | 'METHODOLOGY'
    | 'DOMAIN'
    | 'CERTIFICATION'
    | 'OTHER'
    | null;
  sourceSection?:
    | 'HEADER'
    | 'SUMMARY'
    | 'SKILLS'
    | 'EXPERIENCE'
    | 'PROJECTS'
    | 'EDUCATION'
    | 'CERTIFICATIONS'
    | 'LANGUAGES'
    | 'OTHER'
    | null;
  sourceSectionLabel?: string | null;
  extractionProvider?: string | null;
  verified: boolean;
  manuallyAdded: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface ProfileCvSummary {
  id: string;
  displayName: string;
  originalFileName: string;
  mimeType: string;
  fileSize: number;
  analysisStatus: CvAnalysisStatus;
  analysisError?: string | null;
  isDefault: boolean;
  createdAt: string;
  updatedAt: string;
  analyzedAt?: string | null;
  detectedSkillsCount: number;
  verifiedSkillsCount: number;
}

export interface ProfileCvDetail extends ProfileCvSummary {
  skills: CvSkill[];
}
