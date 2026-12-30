export interface Program {
  id: number;
  title: string;
  category: string;
  description: string;
  price: number;
  currency: string;
  durationInWeeks: number;
  deliverables: string;
  faqs: string;
  directEnrollmentEnabled: boolean;
  published?: boolean;
  audience?: string;
  eligibility?: string;
  programFormat?: string;
  sessionsInfo?: string;
  outcomes?: string;
  weeklyPlan?: string;
  refundTerms?: string;
  studyResources?: string;
}
