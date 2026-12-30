export interface Step {
  code: string; title: string; description: string; interview: boolean; sequence: number;
  status: 'NOT_STARTED' | 'IN_PROGRESS' | 'COMPLETED'; actionable: boolean;
  startedAt?: string; completedAt?: string; completedBy?: string;
  studentNote?: string; studentLink?: string; submittedAt?: string;
  feedback?: string; sessionAt?: string; meetingLink?: string;
}

export interface Premium {
  code: string; title: string; description: string; price: number; currency: string;
  accessDays?: number; unlocked: boolean; expiresAt?: string;
}

export interface Enrollment {
  id: number; programId: number; programTitle: string; programCategory: string; studyResources?: string;
  status: string; activatedAt: string; completedSteps: number; progressPercent: number;
  steps: Step[]; premium: Premium[];
  student?: { id: number; name: string; email: string }; mentorEmail?: string;
}

export interface Notice { id: number; title: string; body?: string; link?: string; readAt?: string; createdAt: string; }

export interface Dashboard { name: string; enrollments: Enrollment[]; notifications: Notice[]; }

export interface Order {
  id?: number; ref: string; programId?: number; title: string; amountMinor: number; currency: string;
  status: 'PENDING' | 'PAID' | 'FAILED' | 'CANCELLED'; type: string; provider: string;
  checkoutUrl?: string; createdAt: string; buyer?: string;
}

export interface Mentor {
  id?: number; name: string; jobTitle: string; company?: string; expertise?: string; experienceYears?: number | null;
  bio?: string; photoUrl?: string; linkedinUrl?: string; published: boolean;
}

export interface Lead {
  id: number; name: string; email?: string; phone?: string; careerGoal: string; targetRole?: string;
  experienceLevel?: string; preferredMethod: string; preferredTime?: string; message?: string; source: string;
  status: string; programTitle?: string; contactConsent: boolean; marketingConsent: boolean; assignedTo?: string;
  followUpAt?: string; counsellingAt?: string; lastContactAt?: string; createdAt: string;
  activities?: { id: number; actor: string; type: string; detail?: string; createdAt: string }[]; enrollments?: string[];
}
