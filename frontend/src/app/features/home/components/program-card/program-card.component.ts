import { Component, Input, Output, EventEmitter } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Program } from '../../../../core/models/program.model';

@Component({
  selector: 'app-program-card',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './program-card.component.html',
  styleUrl: './program-card.component.scss'
})
export class ProgramCardComponent {
  @Input({ required: true }) program!: Program;
  @Output() viewDetails = new EventEmitter<Program>();

  get formattedPrice(): string {
    return new Intl.NumberFormat('en-IN', {
      style: 'currency',
      currency: this.program.currency || 'INR',
      minimumFractionDigits: 0,
      maximumFractionDigits: 0
    }).format(this.program.price);
  }

  get truncatedDescription(): string {
    if (this.program.description.length > 120) {
      return this.program.description.substring(0, 120) + '...';
    }
    return this.program.description;
  }

  get durationLabel(): string {
    const weeks = this.program.durationInWeeks;
    if (weeks >= 4) {
      const months = Math.round(weeks / 4);
      return months === 1 ? '1 Month' : `${months} Months`;
    }
    return weeks === 1 ? '1 Week' : `${weeks} Weeks`;
  }

  onViewDetails(): void {
    this.viewDetails.emit(this.program);
  }
}
