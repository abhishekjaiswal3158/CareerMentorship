import { Program } from './program.model';

export interface CategoryScore {
  categoryName: string;
  score: number;
  maxScore: number;
  percentage: number;
  status: 'STRONG' | 'AVERAGE' | 'NEEDS_IMPROVEMENT';
  feedback: string;
}

export interface BulletRewrite {
  original: string;
  improved: string;
  explanation: string;
}

export interface ResumeFeedback {
  executiveSummary?: string;
  roleFitSummary?: string;
  strengths: string[];
  gaps: string[];
  prioritizedSuggestions: string[];
  matchedKeywords: string[];
  missingKeywords: string[];
  wordCount: number;
  estimatedYearsExperience: number;
  thresholdGuidance: string;
  rubricDisclaimer: string;
  bulletRewrites?: BulletRewrite[];
  aiPowered?: boolean;
  aiProvider?: string;
  aiModel?: string;
  aiNotice?: string;
}

export interface ResumeAssessment {
  /** Private address of the report */
  token: string;
  fileName: string;
  targetRole: string;
  overallScore: number;
  passing: boolean;
  categoryScores: CategoryScore[];
  feedback: ResumeFeedback;
  recommendedProgram?: Partial<Program>;
  createdAt: string;
}

/** The few details of the last result that the home page card shows. */
export interface LatestResult {
  token: string;
  fileName: string;
  overallScore: number;
  passing: boolean;
  bars: { name: string; percentage: number }[];
  recommendedTitle?: string;
}
