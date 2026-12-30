import { Component, OnInit, inject } from '@angular/core';
import { Enrollment } from '../../core/models/platform.model';
import { PlatformService, errorText } from '../../core/services/platform.service';
import { StudentStepsComponent } from '../admin/student-steps.component';

@Component({
  standalone: true,
  imports: [StudentStepsComponent],
  template: `
    <div class="page"><div class="container">
      <div class="page-head"><h1>My students</h1><p>Review their work, plan sessions and complete each step in order.</p></div>
      @if (error) { <p class="notice bad" role="alert">{{ error }}</p> }
      @for (e of students; track e.id) {
        <section class="panel">
          <div class="row row-between"><h2>{{ e.student?.name }}</h2><span class="tag" [class.good]="e.completedSteps === 5">{{ e.completedSteps }} of 5 steps</span></div>
          <p class="muted" style="margin-bottom: 0.75rem">{{ e.programTitle }}, {{ e.student?.email }}</p>
          <app-student-steps [enrollment]="e" area="mentor" (changed)="replace($event)"></app-student-steps>
        </section>
      } @empty {
        @if (loaded) { <p class="panel">No students are assigned to you yet. An admin adds them using your account email.</p> }
      }
    </div></div>
  `
})
export class MentorComponent implements OnInit {
  private readonly api = inject(PlatformService);
  students: Enrollment[] = [];
  loaded = false;
  error = '';

  ngOnInit(): void {
    this.api.get<Enrollment[]>('/mentor/enrollments').subscribe({
      next: list => { this.students = list; this.loaded = true; },
      error: err => (this.error = errorText(err))
    });
  }

  replace(e: Enrollment): void {
    this.students = this.students.map(x => (x.id === e.id ? e : x));
  }
}
