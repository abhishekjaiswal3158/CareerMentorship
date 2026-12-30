export interface UserProfile {
  id: number;
  subject: string;
  email: string | null;
  displayName: string;
  role: 'USER' | 'ADMIN' | string;
  admin: boolean;
  lastLoginAt: string | null;
}

export interface AuthRuntimeConfig {
  authEnabled: boolean;
  entraConfigured: boolean;
  localEnabled?: boolean;
  authority: string;
  clientId: string;
  apiScope: string;
}

export interface AssessmentHistoryItem {
  token: string;
  fileName: string;
  targetRole: string;
  overallScore: number;
  passing: boolean;
  recommendedProgramTitle: string | null;
  createdAt: string;
}
