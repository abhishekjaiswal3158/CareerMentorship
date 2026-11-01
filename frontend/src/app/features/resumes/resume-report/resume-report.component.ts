import { Component, Input, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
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

  constructor(
    private route: ActivatedRoute,
    private assessmentService: ResumeAssessmentService
  ) {}

  ngOnInit(): void {
    if (!this.assessment) {
      const idParam = this.route.snapshot.paramMap.get('id');
      if (idParam) {
        const id = Number(idParam);
        if (!isNaN(id)) {
          this.loadAssessment(id);
        }
      }
    }
  }

  loadAssessment(id: number): void {
    this.isLoading = true;
    this.errorMessage = '';
    this.assessmentService.getAssessmentById(id).subscribe({
      next: (data) => {
        this.assessment = data;
        this.isLoading = false;
      },
      error: (err) => {
        console.error('Failed to load assessment:', err);
        this.errorMessage = 'Unable to find or load the requested resume assessment report.';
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

  printReport(): void {
    window.print();
  }
}

