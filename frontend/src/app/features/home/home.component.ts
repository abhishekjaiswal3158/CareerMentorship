import { ChangeDetectorRef, Component, OnInit, AfterViewChecked, ViewChild, ElementRef, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router, RouterLink } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { ProgramService } from '../../core/services/program.service';
import { ResumeAssessmentService } from '../../core/services/resume-assessment.service';
import { ChatbotService } from '../../core/services/chatbot.service';
import { Program } from '../../core/models/program.model';
import { LatestResult } from '../../core/models/resume-assessment.model';
import { ProgramCardComponent } from './components/program-card/program-card.component';
import { ProgramDetailDialogComponent } from './components/program-detail-dialog/program-detail-dialog.component';
import { FooterComponent } from '../../shared/components/footer/footer.component';

interface ChatMessage {
  role: 'user' | 'bot';
  text: string;
}

@Component({
  selector: 'app-home',
  standalone: true,
  imports: [
    CommonModule,
    RouterLink,
    FormsModule,
    ProgramCardComponent,
    ProgramDetailDialogComponent,
    FooterComponent
  ],
  templateUrl: './home.component.html',
  styleUrl: './home.component.scss'
})
export class HomeComponent implements OnInit, AfterViewChecked {
  @ViewChild('chatMessagesContainer') private chatMessagesContainer?: ElementRef<HTMLDivElement>;
  private shouldScrollToBottom = false;

  programs: Program[] = [];
  filteredPrograms: Program[] = [];
  selectedCategory = 'ALL';
  selectedProgram: Program | null = null;
  isLoadingDetail = false;
  detailLoadFailed = false;
  isLoading = true;
  errorMessage = '';

  // Resume Checker state
  targetRole = 'Full Stack Developer';
  customJobDescription = '';
  showCustomJd = false;
  uploadedFileName = '';
  selectedFile: File | null = null;
  isDragging = false;
  isAssessing = false;
  assessmentError = '';
  latestResult: LatestResult | null = null;
  @ViewChild('checker') private checker?: ElementRef<HTMLElement>;
  @ViewChild('fileInput') private fileInput?: ElementRef<HTMLInputElement>;
  private readonly changeDetector = inject(ChangeDetectorRef);
  private readonly maxFileSize = 10 * 1024 * 1024;

  // Chatbot state
  chatOpen = false;
  chatSessionId = `site-${Date.now()}`;
  chatInput = '';
  chatMessages: ChatMessage[] = [
    {
      role: 'bot',
      text: 'Hi! I can help you choose the right mentorship track, understand pricing, or guide you through the resume assessment process.'
    }
  ];
  isChatSending = false;

  // FAQ accordion state
  activeFaqIndex: number | null = 0;

  readonly categories = [
    { key: 'ALL', label: 'All Programs' },
    { key: 'FIRST_IT_JOB', label: 'First IT Job' },
    { key: 'JOB_SWITCH', label: 'Job Switch' },
    { key: 'CAREER_GROWTH', label: 'Career Growth' }
  ];

  /** Same names and order as the first three parts of a real score */
  readonly emptyBars = [
    { name: 'Structure & Readability', percentage: 0 },
    { name: 'Technical Skills & Keywords', percentage: 0 },
    { name: 'Experience & Measurable Impact', percentage: 0 }
  ];

  readonly steps = [
    { title: 'Check your resume', text: 'Upload your resume and see your score, your gaps and what to fix first.' },
    { title: 'Talk to an advisor', text: 'Speak with a counsellor to plan your target companies, skills and timeline.' },
    { title: 'Work with a mentor', text: 'Practise mock interviews, code reviews and system design with experienced tech leads.' },
    { title: 'Go for the role', text: 'Apply with a stronger resume, prepare for interviews and negotiate your offer.' }
  ];

  readonly faqs = [
    {
      q: 'How does the Resume Assessment work?',
      a: 'Our AI assessment parses your resume, evaluates structure, keyword density, measurable accomplishments, and technical depth against current industry standards and target job descriptions to produce a clear, rubric-based score out of 100.'
    },
    {
      q: 'Can I explore and browse programs without signing up?',
      a: 'Yes, absolutely! You can browse all program curricula, mentors, pricing, deliverables, and FAQs freely without creating an account.'
    },
    {
      q: 'What is the difference between counselling and direct enrollment?',
      a: 'If you already know which track fits your career goals, you can enroll directly. If you want personalized advice from a career counsellor before enrolling, you can request a free 30-minute callback.'
    },
    {
      q: 'Who are the mentors conducting the 1-on-1 sessions?',
      a: 'Our mentors are working Senior Engineers, Tech Leads, and Engineering Managers from top tech companies and high-growth product startups with 6+ years of industry experience.'
    },
    {
      q: 'What if I am not satisfied with the mentorship program?',
      a: 'We offer a 100% money-back guarantee within 7 days of your first session if you feel the mentorship program is not the right fit for your career.'
    }
  ];

  // Default fallback seed programs in case backend is starting or offline
  private readonly fallbackPrograms: Program[] = [
    {
      id: 1,
      title: 'First IT Job Accelerator',
      category: 'FIRST_IT_JOB',
      description: 'Master resume fundamentals, portfolio development, core data structures, algorithms, system design basics, and live mock interview practice to land your first IT engineering role.',
      price: 4999,
      currency: 'INR',
      durationInWeeks: 8,
      deliverables: JSON.stringify([
        'Complete ATS-Optimized Resume Rewrite',
        '2 Full-Stack Capstone Project Code Reviews',
        '4 Live 1-on-1 Mock Interview Sessions',
        'GitHub & LinkedIn Profile Makeover',
        'Curated 500+ Top Tech Interview Questions Bank'
      ]),
      faqs: JSON.stringify([
        { question: 'Is this suitable for non-CS graduates?', answer: 'Yes! We begin from foundational software engineering best practices and tailor the roadmap to your existing skills.' },
        { question: 'Will I get recorded sessions?', answer: 'All 1-on-1 sessions are recorded and made available in your private dashboard.' }
      ]),
      directEnrollmentEnabled: true
    },
    {
      id: 2,
      title: 'Job Switch & Transition Masterclass',
      category: 'JOB_SWITCH',
      description: 'Designed for working software engineers looking to switch companies, transition from service to product companies, or target senior engineering roles with substantial compensation growth.',
      price: 7999,
      currency: 'INR',
      durationInWeeks: 10,
      deliverables: JSON.stringify([
        'Target-Role Tailored Executive Resume',
        'High-Level & Low-Level System Design Mentorship',
        '6 Live Mock Technical & Behavioral Interviews',
        'Salary Negotiation & Counter-Offer Strategy Call',
        'Direct Referrals to Hiring Managers at Product Companies'
      ]),
      faqs: JSON.stringify([
        { question: 'Can I schedule sessions on weekends?', answer: 'Yes, sessions are flexibly scheduled according to your working hours.' },
        { question: 'How is mentor matching done?', answer: 'We match you with a mentor currently working in your target tier of companies.' }
      ]),
      directEnrollmentEnabled: true
    },
    {
      id: 3,
      title: 'Tech Leadership & Career Growth Executive Track',
      category: 'CAREER_GROWTH',
      description: 'Advanced technical interview preparation, staff/principal engineer pathways, engineering management transition, and strategic communication for senior practitioners.',
      price: 12999,
      currency: 'INR',
      durationInWeeks: 12,
      deliverables: JSON.stringify([
        'Executive Biography & Thought Leadership Strategy',
        'Large-scale Distributed Systems Architecture Review',
        '8 Comprehensive Executive Mock Interviews & Debriefs',
        'Continuous Async Mentor Support via Dedicated Channel',
        'Customized 1-Year Career Progression Blueprint'
      ]),
      faqs: JSON.stringify([
        { question: 'Who is the ideal candidate for this track?', answer: 'Senior Engineers, Tech Leads, and Engineering Managers with 5+ years of experience.' },
        { question: 'Are payment installments available?', answer: 'Yes, EMI and split payment options are available upon checkout.' }
      ]),
      directEnrollmentEnabled: true
    }
  ];

  constructor(
    private programService: ProgramService,
    private resumeAssessmentService: ResumeAssessmentService,
    private chatbotService: ChatbotService,
    private router: Router
  ) {}

  ngOnInit(): void {
    this.fetchPrograms();
    this.latestResult = this.resumeAssessmentService.getLatestResult();
  }

  ngAfterViewChecked(): void {
    this.scrollToBottomIfNeeded();
  }

  private scrollToBottomIfNeeded(): void {
    if (!this.shouldScrollToBottom || !this.chatMessagesContainer) {
      return;
    }

    const element = this.chatMessagesContainer.nativeElement;
    element.scrollTop = element.scrollHeight;
    this.shouldScrollToBottom = false;
  }

  fetchPrograms(): void {
    this.isLoading = true;
    this.errorMessage = '';
    this.programService.getAllPrograms().subscribe({
      next: (data) => {
        if (data && data.length > 0) {
          this.programs = data;
        } else {
          this.programs = this.fallbackPrograms;
        }
        this.filterPrograms();
        this.isLoading = false;
      },
      error: (err) => {
        console.warn('API fetch failed, utilizing fallback data for presentation:', err);
        this.programs = this.fallbackPrograms;
        this.filterPrograms();
        this.isLoading = false;
      }
    });
  }

  selectCategory(categoryKey: string): void {
    this.selectedCategory = categoryKey;
    this.filterPrograms();
  }

  filterPrograms(): void {
    if (this.selectedCategory === 'ALL') {
      this.filteredPrograms = [...this.programs];
    } else {
      this.filteredPrograms = this.programs.filter(
        p => p.category.toUpperCase() === this.selectedCategory.toUpperCase()
      );
    }
  }

  openProgramDetail(program: Program): void {
    this.selectedProgram = program;
    this.isLoadingDetail = true;
    this.detailLoadFailed = false;

    // The list has only a summary, so load deliverables, FAQs and the full description
    this.programService.getProgramById(program.id).subscribe({
      next: (detail) => {
        if (this.selectedProgram?.id === program.id) {
          this.selectedProgram = detail;
          this.isLoadingDetail = false;
        }
      },
      error: () => {
        if (this.selectedProgram?.id === program.id) {
          this.isLoadingDetail = false;
          this.detailLoadFailed = true;
        }
      }
    });
  }

  closeProgramDetail(): void {
    this.selectedProgram = null;
  }

  toggleFaq(index: number): void {
    this.activeFaqIndex = this.activeFaqIndex === index ? null : index;
  }

  /** The last real score, hidden while a new file is being checked. */
  get shownResult(): LatestResult | null {
    return this.uploadedFileName ? null : this.latestResult;
  }

  get diagnosticStatus(): string {
    if (this.isAssessing) {
      return 'Checking your resume';
    }
    if (this.uploadedFileName) {
      return 'Ready to check';
    }
    if (this.latestResult) {
      return this.latestResult.passing ? 'Interview ready' : 'Needs improvement';
    }
    return 'No resume uploaded yet';
  }

  openFilePicker(): void {
    this.checker?.nativeElement.scrollIntoView({ block: 'nearest' });
    this.fileInput?.nativeElement.click();
  }

  onFileSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    if (input.files && input.files.length > 0) {
      this.setResumeFile(input.files[0]);
      input.value = '';
    }
  }

  onDragOver(event: DragEvent): void {
    event.preventDefault();
    this.isDragging = true;
  }

  onDragLeave(event: DragEvent): void {
    event.preventDefault();
    this.isDragging = false;
  }

  onDrop(event: DragEvent): void {
    event.preventDefault();
    this.isDragging = false;
    if (event.dataTransfer?.files && event.dataTransfer.files.length > 0) {
      this.setResumeFile(event.dataTransfer.files[0]);
    }
  }

  private setResumeFile(file: File): void {
    this.selectedFile = null;
    this.uploadedFileName = '';

    if (!/\.(pdf|docx)$/i.test(file.name)) {
      this.assessmentError = 'This file type is not supported. Please choose a PDF or DOCX file.';
    } else if (file.size === 0) {
      this.assessmentError = 'This file is empty. Please choose another file.';
    } else if (file.size > this.maxFileSize) {
      this.assessmentError = 'This file is too big. Please choose a file smaller than 10 MB.';
    } else {
      this.selectedFile = file;
      this.uploadedFileName = file.name;
      this.assessmentError = '';
      // The role and score button appear now, so bring them into view on small screens
      this.changeDetector.detectChanges();
      this.checker?.nativeElement.scrollIntoView({ block: 'nearest' });
    }
  }

  toggleCustomJd(): void {
    this.showCustomJd = !this.showCustomJd;
    if (!this.showCustomJd) {
      this.customJobDescription = '';
    }
  }

  analyzeResume(): void {
    if (!this.selectedFile) {
      this.assessmentError = 'Please upload a PDF or DOCX resume to analyze.';
      return;
    }

    this.isAssessing = true;
    this.assessmentError = '';

    this.resumeAssessmentService.submitAssessment(
      this.selectedFile,
      this.targetRole,
      this.customJobDescription
    ).subscribe({
      next: (result) => {
        this.isAssessing = false;
        if (result && result.id) {
          this.router.navigate(['/assessments', result.id]);
        }
      },
      error: (err) => {
        this.isAssessing = false;
        console.error('Resume assessment failed:', err);
        if (err.status === 0) {
          this.assessmentError = 'We could not reach the server. Please check your internet and try again.';
        } else if (err.error && err.error.message) {
          this.assessmentError = err.error.message;
        } else if (err.status === 422) {
          this.assessmentError = 'Scanned or unreadable document detected. Please upload a standard text-based PDF or DOCX file.';
        } else {
          this.assessmentError = 'An error occurred while analyzing the resume. Please check your connection and try again.';
        }
      }
    });
  }

  toggleChat(): void {
    this.chatOpen = !this.chatOpen;
    if (this.chatOpen) {
      setTimeout(() => {
        this.shouldScrollToBottom = true;
        this.scrollToBottomIfNeeded();
      }, 0);
    }
  }

  sendChatMessage(): void {
    const message = this.chatInput.trim();
    if (!message || this.isChatSending) {
      return;
    }

    this.chatMessages.push({ role: 'user', text: message });
    this.shouldScrollToBottom = true;
    const currentMessage = message;
    this.chatInput = '';
    this.isChatSending = true;

    this.chatbotService.sendMessage(currentMessage, this.chatSessionId).subscribe({
      next: (response) => {
        this.chatMessages.push({ role: 'bot', text: response.reply });
        if (response.sessionId) {
          this.chatSessionId = response.sessionId;
        }
        this.shouldScrollToBottom = true;
        this.isChatSending = false;
      },
      error: () => {
        this.chatMessages.push({
          role: 'bot',
          text: 'I am temporarily unavailable. Please try again in a moment or use the resume checker to continue.'
        });
        this.shouldScrollToBottom = true;
        this.isChatSending = false;
      }
    });
  }

  sendSuggestedMessage(message: string): void {
    this.chatInput = message;
    this.sendChatMessage();
  }

  formatChatText(text: string): string {
    let formattedText = (text || '')
      .replace(/```(?:json)?/gi, '')
      .replace(/\\r\\n/g, '\n')
      .replace(/\\n/g, '\n')
      .replace(/\\t/g, '\t')
      .trim();

    if (formattedText.startsWith('{') || formattedText.startsWith('[')) {
      try {
        const parsed: unknown = JSON.parse(formattedText);
        formattedText = this.formatJsonForChat(parsed);
      } catch {
        // Keep malformed responses visible as plain text rather than hiding them.
      }
    }

    return formattedText
      .replace(/\*\*(.*?)\*\*/g, '$1')
      .replace(/\*(.*?)\*/g, '$1')
      .replace(/__(.*?)__/g, '$1')
      .replace(/_(.*?)_/g, '$1')
      .replace(/\r\n/g, '\n')
      .replace(/\n\s*[-*+]\s+/g, '\n')
      .trim();
  }

  private formatJsonForChat(value: unknown, depth = 0, fieldName?: string): string {
    if (Array.isArray(value)) {
      return value
        .map(item => this.formatJsonForChat(item, depth, fieldName))
        .filter(Boolean)
        .join('\n');
    }

    if (value !== null && typeof value === 'object') {
      return Object.entries(value as Record<string, unknown>)
        .map(([key, child]) => {
          if (['response', 'suggestion', 'data', 'result'].includes(key.toLowerCase())) {
            return this.formatJsonForChat(child, depth, fieldName);
          }

          if (child !== null && typeof child === 'object') {
            const heading = this.readableChatLabel(key);
            const content = this.formatJsonForChat(child, depth + 1, key);
            return content ? `${heading}\n${content}` : '';
          }

          if (child === null || child === undefined) {
            return '';
          }

          const label = this.readableChatLabel(key || fieldName || 'Option');
          const displayValue = typeof child === 'boolean' ? (child ? 'Yes' : 'No') : String(child);
          return `${'  '.repeat(depth)}- ${label}: ${displayValue}`;
        })
        .filter(Boolean)
        .join('\n');
    }

    return value === null || value === undefined ? '' : String(value);
  }

  private readableChatLabel(key: string): string {
    const knownLabels: Record<string, string> = {
      ifswitchingcompaniesorroles: 'If switching companies or roles',
      ifseekinghigherlevelroles: 'If seeking higher-level roles',
      iffirstit_job: 'If this is your first IT job',
      next_step: 'Next step',
      for_clarification: 'To confirm the best fit'
    };
    const knownLabel = knownLabels[key.toLowerCase()];
    if (knownLabel) {
      return knownLabel;
    }

    return key
      .replace(/([a-z])([A-Z])/g, '$1 $2')
      .replace(/[_-]+/g, ' ')
      .replace(/\s+/g, ' ')
      .trim()
      .replace(/\b\w/g, character => character.toUpperCase());
  }
}

