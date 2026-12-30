import { DatePipe } from '@angular/common';
import { Component, OnInit, inject } from '@angular/core';
import { PlatformService, errorText, label, money } from '../../core/services/platform.service';

interface Row { label: string; total: number; }
interface Report {
  leads: number; counselled: number; counselledAndEnrolled: number; followUpsDue: number; resumeChecks: number; activeEnrollments: number;
  bySource: Row[]; byStatus: Row[]; byProgram: Row[]; payments: { provider: string; status: string; currency: string; total: number; amount: number }[];
}

@Component({
  standalone: true,
  imports: [DatePipe],
  template: `
    @if (error) { <p class="notice bad" role="alert">{{ error }}</p> }
    @if (report; as r) {
      <dl class="numbers">
        <div><dt>Leads</dt><dd>{{ r.leads }}</dd></div>
        <div><dt>Waiting for us</dt><dd>{{ r.followUpsDue }}</dd></div>
        <div><dt>Resume checks</dt><dd>{{ r.resumeChecks }}</dd></div>
        <div><dt>Active students</dt><dd>{{ r.activeEnrollments }}</dd></div>
        <div><dt>Joined after counselling</dt><dd>{{ r.counselledAndEnrolled }} of {{ r.counselled }}</dd></div>
      </dl>
      <div class="grid">
        @for (g of groups(r); track g.title) {
          <section class="panel"><h2>{{ g.title }}</h2>
            <table class="table"><tbody>@for (row of g.rows; track row.label) { <tr><th scope="row">{{ g.raw ? row.label : label(row.label) }}</th><td>{{ row.total }}</td></tr> }
              @empty { <tr><td>Nothing yet.</td></tr> }</tbody></table></section>
        }
      </div>
      <section class="panel"><h2>Orders and money</h2>
        <div class="table-wrap"><table class="table"><thead><tr><th>Paid with</th><th>Status</th><th>Orders</th><th>Amount</th></tr></thead><tbody>
          @for (p of r.payments; track p.provider + p.status + p.currency) {
            <tr><td>{{ p.provider === 'TEST' ? 'Test, no real money' : p.provider === 'MANUAL' ? 'Confirmed by hand' : p.provider }}</td><td>{{ label(p.status) }}</td><td>{{ p.total }}</td><td>{{ money(p.amount / 100, p.currency) }}</td></tr>
          } @empty { <tr><td colspan="4">No orders yet.</td></tr> }
        </tbody></table></div></section>
    }
    <section class="panel"><h2>Recent changes by the team</h2>
      <div class="table-wrap"><table class="table"><thead><tr><th>When</th><th>Who</th><th>What</th><th>Details</th></tr></thead><tbody>
        @for (a of audit; track a.id) { <tr><td>{{ a.createdAt | date: 'd MMM, h:mm a' }}</td><td>{{ a.actor }}</td><td>{{ label(a.action) }}</td><td>{{ a.detail }}</td></tr> }
        @empty { <tr><td colspan="4">Nothing yet.</td></tr> }
      </tbody></table></div></section>
  `,
  styles: [`
    .numbers { display: grid; grid-template-columns: repeat(auto-fit, minmax(9.5rem, 1fr)); gap: 1rem; margin-bottom: 1.5rem; }
    .numbers div { border-top: 2px solid var(--color-navy); padding-top: 0.6rem; }
    dt { color: var(--color-text-light); font-size: 0.9375rem; }
    dd { font-size: 1.75rem; font-weight: 700; color: var(--color-heading); }
    .grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(100%, 18rem), 1fr)); gap: 1.25rem; }
    .grid th { white-space: normal; font-weight: 500; }
  `]
})
export class AdminReportsComponent implements OnInit {
  private readonly api = inject(PlatformService);
  readonly label = label;
  readonly money = money;
  report?: Report;
  audit: { id: number; actor: string; action: string; detail?: string; createdAt: string }[] = [];
  error = '';

  ngOnInit(): void {
    this.api.get<Report>('/admin/reports').subscribe({ next: r => (this.report = r), error: err => (this.error = errorText(err)) });
    this.api.get<typeof this.audit>('/admin/audit').subscribe({ next: a => (this.audit = a), error: err => (this.error = errorText(err)) });
  }

  groups(r: Report): { title: string; rows: Row[]; raw?: boolean }[] {
    return [{ title: 'Leads by source', rows: r.bySource }, { title: 'Leads by status', rows: r.byStatus }, { title: 'Students by program', rows: r.byProgram, raw: true }];
  }
}
