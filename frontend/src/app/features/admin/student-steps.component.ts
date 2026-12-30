import { DatePipe } from '@angular/common';
import { Component, EventEmitter, Input, OnChanges, Output, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { Enrollment, Step } from '../../core/models/platform.model';
import { PlatformService, errorText, label } from '../../core/services/platform.service';

/** One student's five steps, for an admin or the assigned mentor. The server checks the order and the rights again. */
@Component({
  selector: 'app-student-steps',
  standalone: true,
  imports: [DatePipe, FormsModule],
  template: `
    @if (error) { <p class="notice bad" role="alert">{{ error }}</p> }
    @for (s of enrollment.steps; track s.code) {
      <details class="step">
        <summary>
          <strong>{{ s.sequence }}. {{ s.title }}</strong>
          <span>
            @if (s.submittedAt && s.status === 'IN_PROGRESS') { <span class="tag busy">Waiting for review</span> }
            <span class="tag" [class.good]="s.status === 'COMPLETED'">{{ label(s.status) }}</span>
          </span>
        </summary>
        <div class="stack body">
          @if (s.studentNote) { <p class="note"><strong>Student:</strong> {{ s.studentNote }}</p> }
          @if (s.studentLink) { <p><a class="text-link" [href]="s.studentLink" target="_blank" rel="noopener noreferrer">{{ s.studentLink }}</a></p> }
          @if (s.completedAt) { <p class="muted">Completed {{ s.completedAt | date: 'd MMM y, h:mm a' }} by {{ s.completedBy }}</p> }
          @if (!s.actionable) { <p class="muted">Finish the earlier steps first.</p> }
          <div class="form-grid">
            <div class="field wide"><label [for]="'f' + s.code + enrollment.id">Feedback{{ s.interview ? ' (needed to complete)' : '' }}</label>
              <textarea [id]="'f' + s.code + enrollment.id" rows="3" maxlength="8000" [(ngModel)]="edits[s.code].feedback"></textarea></div>
            <div class="field"><label [for]="'t' + s.code + enrollment.id">Session time</label>
              <input [id]="'t' + s.code + enrollment.id" type="datetime-local" [(ngModel)]="edits[s.code].sessionAt"></div>
            <div class="field"><label [for]="'m' + s.code + enrollment.id">Meeting link</label>
              <input [id]="'m' + s.code + enrollment.id" type="url" placeholder="https://" maxlength="500" [(ngModel)]="edits[s.code].meetingLink"></div>
          </div>
          <div class="row">
            <button type="button" class="btn btn-outline btn-sm" [disabled]="busy" (click)="save(s)">Save</button>
            @if (s.actionable && s.status !== 'COMPLETED') {
              <button type="button" class="btn btn-primary btn-sm" [disabled]="busy" (click)="save(s, 'COMPLETED')">Mark complete</button>
            }
            @if (s.status === 'COMPLETED') {
              <button type="button" class="btn btn-outline btn-sm" [disabled]="busy" (click)="save(s, 'IN_PROGRESS')">Reopen</button>
            }
          </div>
        </div>
      </details>
    }
  `,
  styles: [`
    .step { border-bottom: 1px solid var(--color-border); }
    summary { cursor: pointer; display: flex; flex-wrap: wrap; justify-content: space-between; gap: 0.5rem; padding: 0.8rem 0; }
    .tag { margin-left: 0.4rem; }
    .body { padding-bottom: 1.25rem; }
    .note { white-space: pre-line; overflow-wrap: anywhere; }
  `]
})
export class StudentStepsComponent implements OnChanges {
  private readonly api = inject(PlatformService);
  readonly label = label;
  @Input({ required: true }) enrollment!: Enrollment;
  @Input() area: 'admin' | 'mentor' = 'mentor';
  @Output() changed = new EventEmitter<Enrollment>();
  edits: Record<string, { feedback: string; sessionAt: string; meetingLink: string }> = {};
  busy = false;
  error = '';

  ngOnChanges(): void {
    for (const s of this.enrollment.steps) {
      this.edits[s.code] = { feedback: s.feedback ?? '', sessionAt: s.sessionAt?.slice(0, 16) ?? '', meetingLink: s.meetingLink ?? '' };
    }
  }

  async save(s: Step, status?: string): Promise<void> {
    this.busy = true;
    this.error = '';
    const e = this.edits[s.code];
    try {
      this.changed.emit(await firstValueFrom(this.api.send<Enrollment>('PATCH',
        `/${this.area}/enrollments/${this.enrollment.id}/milestones/${s.code}`,
        { feedback: e.feedback, meetingLink: e.meetingLink, sessionAt: e.sessionAt || null, status })));
    } catch (err) {
      this.error = errorText(err);
    }
    this.busy = false;
  }
}
