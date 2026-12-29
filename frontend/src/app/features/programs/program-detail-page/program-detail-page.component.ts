import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { ProgramService } from '../../../core/services/program.service';
import { Program } from '../../../core/models/program.model';
import { FooterComponent } from '../../../shared/components/footer/footer.component';

@Component({
  selector: 'app-program-detail-page',
  standalone: true,
  imports: [CommonModule, RouterLink, FooterComponent],
  templateUrl: './program-detail-page.component.html',
  styleUrl: './program-detail-page.component.scss'
})
export class ProgramDetailPageComponent implements OnInit {
  program: Program | null = null;
  isLoading = true;
  errorMessage = '';

  constructor(
    private route: ActivatedRoute,
    private programService: ProgramService
  ) {}

  ngOnInit(): void {
    const idParam = this.route.snapshot.paramMap.get('id');
    if (idParam) {
      const id = Number(idParam);
      if (!isNaN(id)) {
        this.fetchProgram(id);
        return;
      }
    }
    this.isLoading = false;
    this.errorMessage = 'Invalid Program ID';
  }

  fetchProgram(id: number): void {
    this.isLoading = true;
    this.errorMessage = '';
    this.programService.getProgramById(id).subscribe({
      next: (data) => {
        this.program = data;
        this.isLoading = false;
      },
      error: (err) => {
        console.error('Error fetching program:', err);
        this.errorMessage = 'Unable to find or load the requested mentorship program.';
        this.isLoading = false;
      }
    });
  }

  get categoryLabel(): string {
    return (this.program?.category ?? '')
      .split('_')
      .map(word => (word === 'IT' ? word : word.charAt(0) + word.slice(1).toLowerCase()))
      .join(' ');
  }

  get formattedPrice(): string {
    return new Intl.NumberFormat('en-IN', {
      style: 'currency',
      currency: this.program?.currency || 'INR',
      minimumFractionDigits: 0,
      maximumFractionDigits: 0
    }).format(this.program?.price || 0);
  }

  get parsedDeliverables(): string[] {
    if (!this.program?.deliverables) return [];
    try {
      const parsed = JSON.parse(this.program.deliverables);
      if (Array.isArray(parsed)) return parsed;
    } catch {
      // fallback
    }
    return this.program.deliverables
      .split('\n')
      .map(item => item.trim())
      .filter(item => item.length > 0);
  }

  get parsedFaqs(): { question: string; answer: string }[] {
    if (!this.program?.faqs) return [];
    try {
      const parsed = JSON.parse(this.program.faqs);
      if (Array.isArray(parsed)) return parsed;
    } catch {
      // fallback
    }
    return [];
  }
}

