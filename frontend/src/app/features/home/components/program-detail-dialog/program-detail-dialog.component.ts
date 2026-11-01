import { Component, Input, Output, EventEmitter } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { Program } from '../../../../core/models/program.model';

@Component({
  selector: 'app-program-detail-dialog',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './program-detail-dialog.component.html',
  styleUrl: './program-detail-dialog.component.scss'
})
export class ProgramDetailDialogComponent {
  @Input({ required: true }) program!: Program;
  @Output() closeDialog = new EventEmitter<void>();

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
      // Not JSON, split by lines or commas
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

  onClose(): void {
    this.closeDialog.emit();
  }

  onBackdropClick(event: MouseEvent): void {
    if ((event.target as HTMLElement).classList.contains('dialog-backdrop')) {
      this.onClose();
    }
  }
}

