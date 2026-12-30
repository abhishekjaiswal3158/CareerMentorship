import { Component, Input, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ResumeAssessment } from '../../../core/models/resume-assessment.model';
import { ResumeAssessmentService } from '../../../core/services/resume-assessment.service';
import { FooterComponent } from '../../../shared/components/footer/footer.component';

@Component({
  selector: 'app-resume-report',
  standalone: true,
  imports: [CommonModule, RouterLink, FooterComponent],
  templateUrl: './resume-report.component.html',
  styleUrl: './resume-report.component.scss'
})
export class ResumeReportComponent implements OnInit {
  @Input() assessment: ResumeAssessment | null = null;
  isLoading = false;
  errorMessage = '';
  deleteFailed = false;

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    private assessmentService: ResumeAssessmentService
  ) {}

  ngOnInit(): void {
    if (!this.assessment) {
      const token = this.route.snapshot.paramMap.get('token');
      if (token) {
        this.loadAssessment(token);
      }
    }
  }

  loadAssessment(token: string): void {
    this.isLoading = true;
    this.errorMessage = '';
    this.assessmentService.getAssessment(token).subscribe({
      next: (data) => {
        this.assessment = data;
        this.isLoading = false;
      },
      error: (err) => {
        console.error('Failed to load assessment:', err);
        this.errorMessage = 'The link may be wrong, or the report belongs to an account. Log in to see your own reports.';
        this.isLoading = false;
      }
    });
  }

  get formattedPrice(): string {
    const price = this.assessment?.recommendedProgram?.price || 0;
    const currency = this.assessment?.recommendedProgram?.currency || 'INR';
    return new Intl.NumberFormat('en-IN', {
      style: 'currency',
      currency: currency,
      minimumFractionDigits: 0
    }).format(price);
  }

  deleteReport(): void {
    const token = this.assessment?.token;
    if (!token || !confirm('Delete this report and the resume behind it? This cannot be undone.')) {
      return;
    }
    this.assessmentService.deleteAssessment(token).subscribe({
      next: () => this.router.navigateByUrl('/'),
      error: () => (this.deleteFailed = true)
    });
  }

  printReport(): void {
    window.print();
  }
}

