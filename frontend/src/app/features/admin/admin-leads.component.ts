import { DatePipe } from '@angular/common';
import { Component, OnInit, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { Lead } from '../../core/models/platform.model';
import { Program } from '../../core/models/program.model';
import { PlatformService, errorText, label } from '../../core/services/platform.service';

@Component({
  standalone: true,
  imports: [DatePipe, FormsModule],
  template: `
    <form class="panel" (ngSubmit)="load(0)">
      <div class="filters">
        <div class="field"><label for="q">Search</label><input id="q" name="q" [(ngModel)]="filter.q" placeholder="Name, email, phone or goal"></div>
        <div class="field"><label for="st">Status</label>
          <select id="st" name="status" [(ngModel)]="filter.status"><option value="">All</option>
            @for (s of statuses; track s) { <option [value]="s">{{ label(s) }}</option> }</select></div>
        <div class="field"><label for="so">Source</label>
          <select id="so" name="source" [(ngModel)]="filter.source"><option value="">All</option>
            @for (s of sources; track s) { <option [value]="s">{{ label(s) }}</option> }</select></div>
        <div class="field"><label for="pr">Program</label>
          <select id="pr" name="program" [(ngModel)]="filter.programId"><option value="">All</option>
            @for (p of programs; track p.id) { <option [value]="p.id">{{ p.title }}</option> }</select></div>
        <div class="field"><label for="ow">Owner</label><input id="ow" name="owner" [(ngModel)]="filter.assignedTo"></div>
        <div class="field"><label for="fr">From</label><input id="fr" name="from" type="date" [(ngModel)]="filter.from"></div>
        <div class="field"><label for="to">To</label><input id="to" name="to" type="date" [(ngModel)]="filter.to"></div>
      </div>
      <div class="row row-between" style="margin-top: 1rem">
        <label class="check"><input type="checkbox" name="due" [(ngModel)]="filter.due"> Only leads waiting for us</label>
        <div class="row">
          <button type="button" class="btn btn-outline btn-sm" (click)="reset()">Clear</button>
          <button type="button" class="btn btn-outline btn-sm" (click)="exportCsv()">Export</button>
          <button type="submit" class="btn btn-primary btn-sm">Search</button>
        </div>
      </div>
    </form>

    @if (error) { <p class="notice bad" role="alert">{{ error }}</p> }

    @if (open; as l) {
      <section class="panel" aria-labelledby="lead-name" id="lead">
        <div class="row row-between">
          <h2 id="lead-name">{{ l.name }}</h2>
          <button type="button" class="btn btn-outline btn-sm" (click)="open = undefined">Close</button>
        </div>
        <dl class="facts">
          <div><dt>Email</dt><dd>{{ l.email || 'Not given' }}</dd></div>
          <div><dt>Phone</dt><dd>{{ l.phone || 'Not given' }}</dd></div>
          <div><dt>Contact by</dt><dd>{{ label(l.preferredMethod) }}{{ l.preferredTime ? ', ' + l.preferredTime : '' }}</dd></div>
          <div><dt>Goal</dt><dd>{{ l.careerGoal }}</dd></div>
          <div><dt>Program</dt><dd>{{ l.programTitle || 'Not sure yet' }}</dd></div>
          <div><dt>Experience</dt><dd>{{ l.experienceLevel || 'Not given' }}</dd></div>
          <div><dt>Permission</dt><dd>{{ l.contactConsent ? 'May be contacted' : 'Not recorded' }}. {{ l.marketingConsent ? 'Tips and offers allowed' : 'No tips or offers' }}</dd></div>
          @if (l.enrollments?.length) { <div><dt>Enrolled</dt><dd>{{ l.enrollments?.join(', ') }}</dd></div> }
          @if (l.message) { <div><dt>Message</dt><dd>{{ l.message }}</dd></div> }
        </dl>
        <form (ngSubmit)="save()">
          <div class="form-grid">
            <div class="field"><label for="ls">Status</label>
              <select id="ls" name="ls" [(ngModel)]="edit.status">@for (s of statuses; track s) { <option [value]="s">{{ label(s) }}</option> }</select></div>
            <div class="field"><label for="lo">Owner</label><input id="lo" name="lo" [(ngModel)]="edit.assignedTo" maxlength="200"></div>
            <div class="field"><label for="lf">Next follow-up</label><input id="lf" name="lf" type="datetime-local" [(ngModel)]="edit.followUpAt"></div>
            <div class="field"><label for="lc">Counselling time</label><input id="lc" name="lc" type="datetime-local" [(ngModel)]="edit.counsellingAt"></div>
            <div class="field wide"><label for="ln">Add a note</label><textarea id="ln" name="ln" rows="2" [(ngModel)]="edit.note" maxlength="4000"></textarea></div>
          </div>
          <button type="submit" class="btn btn-primary" style="margin: 1rem 0" [disabled]="busy">Save</button>
          @if (saved) { <span class="tag good" role="status" style="margin-left: 0.75rem">Saved</span> }
        </form>
        <h3>History</h3>
        <ul class="history">
          @for (a of l.activities; track a.id) {
            <li><strong>{{ label(a.type) }}</strong> {{ readable(a.detail) }}<span class="muted"> {{ a.actor }}, {{ a.createdAt | date: 'd MMM y, h:mm a' }}</span></li>
          }
        </ul>
      </section>
    }

    <p class="muted" role="status">{{ total }} {{ total === 1 ? 'lead' : 'leads' }}</p>
    <div class="table-wrap">
      <table class="table">
        <thead><tr><th>Name</th><th>Contact</th><th>Goal</th><th>Source</th><th>Status</th><th>Owner</th><th>Follow-up</th><th>Created</th></tr></thead>
        <tbody>
          @for (l of leads; track l.id) {
            <tr>
              <td><button type="button" class="text-link" (click)="show(l.id)">{{ l.name }}</button></td>
              <td>{{ l.email }}@if (l.email && l.phone) { <br> }{{ l.phone }}</td>
              <td>{{ l.programTitle || l.careerGoal }}</td>
              <td>{{ label(l.source) }}</td>
              <td><span class="tag" [class.good]="l.status === 'ENROLLED'" [class.busy]="l.status === 'NEW'">{{ label(l.status) }}</span></td>
              <td>{{ l.assignedTo || 'Nobody' }}</td>
              <td>{{ l.followUpAt ? (l.followUpAt | date: 'd MMM, h:mm a') : '' }}</td>
              <td>{{ l.createdAt | date: 'd MMM y' }}</td>
            </tr>
          } @empty { <tr><td colspan="8">No leads match.</td></tr> }
        </tbody>
      </table>
    </div>
    @if (pages > 1) {
      <div class="row" style="margin-top: 1rem">
        <button type="button" class="btn btn-outline btn-sm" [disabled]="page === 0" (click)="load(page - 1)">Previous</button>
        <span>Page {{ page + 1 }} of {{ pages }}</span>
        <button type="button" class="btn btn-outline btn-sm" [disabled]="page + 1 >= pages" (click)="load(page + 1)">Next</button>
      </div>
    }
  `,
  styles: [`
    .filters { display: grid; grid-template-columns: repeat(auto-fit, minmax(10.5rem, 1fr)); gap: 0.85rem; }
    .facts { display: grid; grid-template-columns: repeat(auto-fit, minmax(14rem, 1fr)); gap: 0.85rem; margin: 1rem 0 1.5rem; }
    dt { font-size: 0.875rem; color: var(--color-text-light); }
    dd { overflow-wrap: anywhere; }
    .history li { padding: 0.6rem 0; border-bottom: 1px solid var(--color-border); overflow-wrap: anywhere; }
  `]
})
export class AdminLeadsComponent implements OnInit {
  private readonly api = inject(PlatformService);
  readonly label = label;
  readonly statuses = ['NEW', 'CONTACTED', 'COUNSELLING_SCHEDULED', 'PROGRAM_RECOMMENDED', 'PAYMENT_PENDING', 'ENROLLED', 'FOLLOW_UP_LATER', 'NOT_INTERESTED', 'CLOSED'];
  readonly sources = ['CHATBOT', 'PROGRAM_PAGE', 'PROGRAM_FINDER', 'RESUME_REPORT', 'DASHBOARD', 'WEBSITE'];
  filter = this.emptyFilter();
  programs: Program[] = [];
  leads: Lead[] = [];
  total = 0;
  page = 0;
  pages = 0;
  open?: Lead;
  edit = { status: '', assignedTo: '', followUpAt: '', counsellingAt: '', note: '' };
  busy = false;
  saved = false;
  error = '';

  ngOnInit(): void {
    this.load(0);
    this.api.get<Program[]>('/admin/programs').subscribe({ next: p => (this.programs = p), error: () => {} });
  }

  /** The history stores codes and exact times; show them in plain words. */
  readable(detail = ''): string {
    return detail
      .replace(/\b[A-Z]+(_[A-Z]+)*\b(?= to [A-Z])|(?<= to )[A-Z]+(_[A-Z]+)*$/g, code => label(code))
      .replace(/\d{4}-\d\d-\d\dT\d\d:\d\d(:\d\d)?/g, time => new Date(time).toLocaleString('en-IN', { dateStyle: 'medium', timeStyle: 'short' }));
  }

  reset(): void {
    this.filter = this.emptyFilter();
    this.load(0);
  }

  load(page: number): void {
    this.error = '';
    this.api.get<{ items: Lead[]; total: number; page: number; pages: number }>('/admin/leads', { ...this.params(), page }).subscribe({
      next: r => { this.leads = r.items; this.total = r.total; this.page = r.page; this.pages = r.pages; },
      error: err => (this.error = errorText(err))
    });
  }

  show(id: number): void {
    this.saved = false;
    this.api.get<Lead>(`/admin/leads/${id}`).subscribe({
      next: l => {
        this.setOpen(l);
        setTimeout(() => document.getElementById('lead')?.scrollIntoView({ block: 'start' }));
      },
      error: err => (this.error = errorText(err))
    });
  }

  async save(): Promise<void> {
    this.busy = true;
    this.error = '';
    this.saved = false;
    try {
      this.setOpen(await firstValueFrom(this.api.send<Lead>('PATCH', `/admin/leads/${this.open!.id}`, {
        ...this.edit, followUpAt: this.edit.followUpAt || null, clearFollowUp: !this.edit.followUpAt,
        counsellingAt: this.edit.counsellingAt || null
      })));
      this.load(this.page);
      this.saved = true;
    } catch (err) {
      this.error = errorText(err);
    }
    this.busy = false;
  }

  exportCsv(): void {
    this.api.download('/admin/leads/export', this.params()).subscribe({
      next: blob => {
        const url = URL.createObjectURL(blob);
        const link = Object.assign(document.createElement('a'), { href: url, download: 'leads.csv' });
        link.click();
        setTimeout(() => URL.revokeObjectURL(url));
      },
      error: err => (this.error = errorText(err))
    });
  }

  private setOpen(l: Lead): void {
    this.open = l;
    this.edit = { status: l.status, assignedTo: l.assignedTo ?? '', followUpAt: l.followUpAt?.slice(0, 16) ?? '', counsellingAt: l.counsellingAt?.slice(0, 16) ?? '', note: '' };
  }

  private emptyFilter() {
    return { q: '', status: '', source: '', programId: '', assignedTo: '', from: '', to: '', due: false };
  }

  /** Leaves out the empty filters. */
  private params(): Record<string, string | boolean> {
    return Object.fromEntries(Object.entries(this.filter).filter(([, v]) => v !== '' && v !== false));
  }
}
