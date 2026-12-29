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

  get categoryLabel(): string {
    return (this.program?.category ?? '')
      .split('_')
      .map(word => (word === 'IT' ? word : word.charAt(0) + word.slice(1).toLowerCase()))
      .join(' ');
  }

  get formattedPrice(): string {
    return new Intl.NumberFormat('en-IN', {
      style: 'currency',
      currency: this.program.currency || 'INR',
      minimumFractionDigits: 0,
      maximumFractionDigits: 0
    }).format(this.program.price);
  }

  /** Ends the text at a natural pause. The list from the server may already be cut mid-word. */
  get truncatedDescription(): string {
    const text = this.program.description;
    if (text.length <= 120 && !text.endsWith('...')) {
      return text;
    }
    const short = text.slice(0, 120);
    const pause = Math.max(short.lastIndexOf('. '), short.lastIndexOf(', '));
    return pause > 60 ? short.slice(0, pause) + '.' : short.replace(/[\s,.]+\S*$/, '') + '…';
  }

  get durationLabel(): string {
    const weeks = this.program.durationInWeeks;
    return weeks === 1 ? '1 week' : `${weeks} weeks`;
  }

  onViewDetails(): void {
    this.viewDetails.emit(this.program);
  }
}
