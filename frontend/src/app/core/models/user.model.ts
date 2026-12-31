export interface UserProfile {
  id: number;
  subject: string;
  email: string | null;
  displayName: string;
  role: 'USER' | 'ADMIN' | string;
  admin: boolean;
  lastLoginAt: string | null;
}

/** Ways to sign in that the server has settings for. */
export interface AuthConfig {
  /** Public ID of our site at Google. Empty until Google login is set up. */
  googleClientId: string | null;
  providers: { id: string; name: string }[];
}

export interface SignedInAccount {
  username: string;
  name?: string;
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
