import { DatePipe } from '@angular/common';
import { Component, OnInit, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { Enrollment, Notice, Order } from '../../core/models/platform.model';
import { Program } from '../../core/models/program.model';
import { PlatformService, errorText, label, money } from '../../core/services/platform.service';
import { StudentStepsComponent } from './student-steps.component';

@Component({
  standalone: true,
  imports: [DatePipe, FormsModule, StudentStepsComponent],
  template: `
    @if (error) { <p class="notice bad" role="alert">{{ error }}</p> }
    @if (message) { <p class="notice good" role="status">{{ message }}</p> }

    @if (notices.length) {
      <details class="panel">
        <summary><strong>Team updates</strong> ({{ unread }} new)</summary>
        <ul>@for (n of notices; track n.id) { <li class="line">{{ n.title }}. <span class="muted">{{ n.body }} {{ n.createdAt | date: 'd MMM, h:mm a' }}</span></li> }</ul>
        @if (unread) { <button type="button" class="btn btn-outline btn-sm" style="margin-top: 1rem" (click)="readAll()">Mark all as read</button> }
      </details>
    }

    <h2 class="gap">Students</h2>
    @for (e of enrollments; track e.id) {
      <details class="panel">
        <summary class="row row-between">
          <span><strong>{{ e.student?.name }}</strong> <span class="muted">{{ e.programTitle }}</span></span>
          <span class="tag" [class.good]="e.completedSteps === 5">{{ e.completedSteps }} of 5 steps</span>
        </summary>
        <p class="muted" style="margin: 0.75rem 0">{{ e.student?.email }}, joined {{ e.activatedAt | date: 'mediumDate' }}</p>
        <form class="row" (ngSubmit)="assign(e, mentorBox.value)">
          <div class="field"><label [for]="'mentor' + e.id">Mentor's account email</label>
            <input #mentorBox [id]="'mentor' + e.id" type="email" [value]="e.mentorEmail ?? ''"></div>
          <button type="submit" class="btn btn-outline btn-sm" style="align-self: flex-end; min-height: 44px">Save mentor</button>
        </form>
        <app-student-steps [enrollment]="e" area="admin" (changed)="replace($event)"></app-student-steps>
      </details>
    } @empty { <p class="muted">No students yet.</p> }

    <h2 class="gap">Add a student by hand</h2>
    <form class="panel" (ngSubmit)="enroll()">
      <p class="muted" style="margin-bottom: 1rem">Use this only after you have checked the payment yourself. The student needs an account first.</p>
      <div class="form-grid">
        <div class="field"><label for="me">Student's account email</label><input id="me" name="me" type="email" [(ngModel)]="manual.email" required></div>
        <div class="field"><label for="mp">Program</label><select id="mp" name="mp" [(ngModel)]="manual.programId">
          @for (p of programs; track p.id) { <option [ngValue]="p.id">{{ p.title }}</option> }</select></div>
        <div class="field wide"><label for="mn">How was the payment confirmed?</label><input id="mn" name="mn" [(ngModel)]="manual.note" maxlength="1000" placeholder="Bank transfer number and date"></div>
      </div>
      <button type="submit" class="btn btn-primary" style="margin-top: 1rem">Add student</button>
    </form>

    <h2 class="gap">Orders</h2>
    <div class="table-wrap"><table class="table">
      <thead><tr><th>Order</th><th>Buyer</th><th>Item</th><th>Amount</th><th>Paid with</th><th>Status</th><th>Date</th></tr></thead>
      <tbody>
        @for (o of orders; track o.ref) {
          <tr><td>{{ o.ref.slice(0, 8) }}</td><td>{{ o.buyer }}</td><td>{{ o.title }}</td><td>{{ money(o.amountMinor / 100, o.currency) }}</td>
            <td>{{ o.provider === 'TEST' ? 'Test, no real money' : o.provider === 'MANUAL' ? 'Confirmed by hand' : o.provider }}</td>
            <td><span class="tag" [class.good]="o.status === 'PAID'" [class.bad]="o.status === 'FAILED'">{{ label(o.status) }}</span></td>
            <td>{{ o.createdAt | date: 'd MMM y' }}</td></tr>
        } @empty { <tr><td colspan="7">No orders yet.</td></tr> }
      </tbody></table></div>
  `,
  styles: [`
    summary { cursor: pointer; }
    .gap { margin: 1.75rem 0 1rem; }
    .line { padding: 0.5rem 0; border-bottom: 1px solid var(--color-border); }
  `]
})
export class AdminEnrollmentsComponent implements OnInit {
  private readonly api = inject(PlatformService);
  readonly label = label;
  readonly money = money;
  enrollments: Enrollment[] = [];
  orders: Order[] = [];
  notices: Notice[] = [];
  programs: Program[] = [];
  manual = { email: '', programId: null as number | null, note: '' };
  message = '';
  error = '';

  get unread(): number { return this.notices.filter(n => !n.readAt).length; }

  ngOnInit(): void {
    const fail = (err: unknown) => (this.error = errorText(err));
    this.loadStudents();
    this.api.get<Notice[]>('/admin/notifications').subscribe({ next: n => (this.notices = n), error: fail });
    this.api.get<Program[]>('/admin/programs').subscribe({ next: p => (this.programs = p), error: fail });
  }

  replace(e: Enrollment): void {
    this.enrollments = this.enrollments.map(x => (x.id === e.id ? e : x));
  }

  async assign(e: Enrollment, email: string): Promise<void> {
    await this.run(async () => {
      this.replace(await firstValueFrom(this.api.send<Enrollment>('PUT', `/admin/enrollments/${e.id}/mentor`, { email })));
      return email ? 'Mentor saved.' : 'Mentor removed.';
    });
  }

  async enroll(): Promise<void> {
    await this.run(async () => {
      await firstValueFrom(this.api.send('POST', '/admin/enrollments', this.manual));
      this.manual = { email: '', programId: null, note: '' };
      this.loadStudents();
      return 'Student added.';
    });
  }

  async readAll(): Promise<void> {
    await this.run(async () => {
      await firstValueFrom(this.api.send('POST', '/admin/notifications/read'));
      this.notices = this.notices.map(n => ({ ...n, readAt: n.readAt ?? 'read' }));
      return '';
    });
  }

  private loadStudents(): void {
    this.api.get<Enrollment[]>('/admin/enrollments').subscribe({ next: e => (this.enrollments = e), error: err => (this.error = errorText(err)) });
    this.api.get<Order[]>('/admin/orders').subscribe({ next: o => (this.orders = o), error: err => (this.error = errorText(err)) });
  }

  private async run(work: () => Promise<string>): Promise<void> {
    this.error = this.message = '';
    try {
      this.message = await work();
    } catch (err) {
      this.error = errorText(err);
      window.scrollTo(0, 0);
    }
  }
}
