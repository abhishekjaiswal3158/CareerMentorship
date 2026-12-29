import { AfterViewInit, Component, ElementRef, EventEmitter, HostListener, Input, OnDestroy, Output, ViewChild } from '@angular/core';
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
export class ProgramDetailDialogComponent implements AfterViewInit, OnDestroy {
  @ViewChild('closeButton') private closeButton?: ElementRef<HTMLButtonElement>;
  @ViewChild('panel') private panel?: ElementRef<HTMLElement>;
  private readonly openedFrom = document.activeElement as HTMLElement | null;

  @Input({ required: true }) program!: Program;
  @Input() isLoading = false;
  @Input() loadFailed = false;
  @Output() closeDialog = new EventEmitter<void>();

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

  ngAfterViewInit(): void {
    document.body.style.overflow = 'hidden';
    this.closeButton?.nativeElement.focus();
  }

  ngOnDestroy(): void {
    document.body.style.overflow = '';
    this.openedFrom?.focus({ preventScroll: true });
  }

  @HostListener('document:keydown.escape')
  onEscape(): void {
    this.onClose();
  }

  /** Keeps Tab inside the box while it is open. */
  @HostListener('document:keydown.tab', ['$event'])
  @HostListener('document:keydown.shift.tab', ['$event'])
  onTab(event: KeyboardEvent): void {
    const items = this.panel?.nativeElement.querySelectorAll<HTMLElement>('a[href], button:not([disabled])');
    if (!items?.length) {
      return;
    }
    const first = items[0];
    const last = items[items.length - 1];
    if (event.shiftKey && document.activeElement === first) {
      event.preventDefault();
      last.focus();
    } else if (!event.shiftKey && document.activeElement === last) {
      event.preventDefault();
      first.focus();
    }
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

