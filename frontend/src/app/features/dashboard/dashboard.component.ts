import { DatePipe } from '@angular/common';
import { Component, OnInit, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Dashboard, Enrollment, Premium, Step } from '../../core/models/platform.model';
import { PlatformService, errorText, label, money, toList } from '../../core/services/platform.service';

@Component({
  standalone: true,
  imports: [DatePipe, FormsModule, RouterLink],
  templateUrl: './dashboard.component.html',
  styleUrl: './dashboard.component.scss'
})
export class DashboardComponent implements OnInit {
  private readonly api = inject(PlatformService);
  readonly money = money;
  readonly label = label;
  readonly toList = toList;

  data?: Dashboard;
  error = '';
  studentCount = 0;
  busy = false;
  /** What the student is typing, kept for each step */
  drafts: Record<string, { note: string; link: string }> = {};
  stepErrors: Record<string, string> = {};
  premiumText: Record<string, string> = {};

  ngOnInit(): void {
    this.api.get<Dashboard>('/student/dashboard').subscribe({
      next: d => {
        this.data = d;
        d.enrollments.forEach(e => this.fillDrafts(e));
      },
      error: err => (this.error = errorText(err))
    });
    this.api.get<Enrollment[]>('/mentor/enrollments').subscribe({
      next: list => (this.studentCount = list.length),
      error: () => {} // Only mentors need this link
    });
  }

  key(e: Enrollment, s: Step): string { return `${e.id}-${s.code}`; }

  statusText(s: Step): string {
    if (s.status === 'COMPLETED') { return 'Completed'; }
    if (!s.actionable) { return 'Locked'; }
    return s.status === 'IN_PROGRESS' ? 'In progress' : 'Ready to start';
  }

  nextStep(e: Enrollment): Step | undefined { return e.steps.find(s => s.status !== 'COMPLETED'); }

  hasUnread(): boolean { return !!this.data?.notifications.some(n => !n.readAt); }

  isWebLink(text: string): boolean { return /^https?:\/\//.test(text); }

  async markRead(): Promise<void> {
    await firstValueFrom(this.api.send('POST', '/student/notifications/read')).catch(() => {});
    this.data?.notifications.forEach(n => (n.readAt = n.readAt ?? new Date().toISOString()));
  }

  async submit(e: Enrollment, s: Step): Promise<void> {
    const key = this.key(e, s);
    const draft = this.drafts[key];
    this.stepErrors[key] = '';
    if (s.status === 'IN_PROGRESS' && !draft.note.trim() && !draft.link.trim()) {
      this.stepErrors[key] = 'Write a note or add a link first.';
      return;
    }
    this.busy = true;
    try {
      this.replace(await firstValueFrom(
        this.api.send<Enrollment>('POST', `/enrollments/${e.id}/milestones/${s.code}/submit`, draft)));
    } catch (err) {
      this.stepErrors[key] = errorText(err);
    }
    this.busy = false;
  }

  async openPremium(e: Enrollment, p: Premium): Promise<void> {
    try {
      const { content } = await firstValueFrom(this.api.get<{ content: string }>(`/enrollments/${e.id}/premium/${p.code}`));
      this.premiumText[`${e.id}-${p.code}`] = content;
    } catch (err) {
      this.premiumText[`${e.id}-${p.code}`] = errorText(err);
    }
  }

  private fillDrafts(e: Enrollment): void {
    e.steps.forEach(s => (this.drafts[this.key(e, s)] = { note: s.studentNote ?? '', link: s.studentLink ?? '' }));
  }

  private replace(e: Enrollment): void {
    this.data!.enrollments = this.data!.enrollments.map(x => (x.id === e.id ? e : x));
    this.fillDrafts(e);
  }
}
