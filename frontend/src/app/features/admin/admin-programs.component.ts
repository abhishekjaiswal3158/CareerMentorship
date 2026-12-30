import { Component, OnInit, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { Program } from '../../core/models/program.model';
import { ProgramService } from '../../core/services/program.service';
import { errorText, label, money, toList } from '../../core/services/platform.service';

const EMPTY = {
  title: '', category: 'JOB_SWITCH', description: '', price: 4999, currency: 'INR', durationInWeeks: 8, audience: '', eligibility: '',
  programFormat: '', sessionsInfo: '', outcomes: '', deliverables: '', weeklyPlan: '', refundTerms: '', studyResources: '', faqs: '',
  directEnrollmentEnabled: true, published: false
};

@Component({
  standalone: true,
  imports: [FormsModule],
  template: `
    @if (error) { <p class="notice bad" role="alert">{{ error }}</p> }
    @if (message) { <p class="notice good" role="status">{{ message }}</p> }

    @if (form) {
      <form class="panel" (ngSubmit)="save()">
        <h2>{{ editingId ? 'Edit program' : 'New program' }}</h2>
        <div class="form-grid">
          <div class="field wide"><label for="t">Title</label><input id="t" name="title" [(ngModel)]="form.title" maxlength="200" required></div>
          <div class="field"><label for="c">Career stage</label><select id="c" name="category" [(ngModel)]="form.category">
            @for (c of categories; track c) { <option [value]="c">{{ label(c) }}</option> }</select></div>
          <div class="field"><label for="p">Fee (₹)</label><input id="p" name="price" type="number" min="0" [(ngModel)]="form.price"></div>
          <div class="field"><label for="w">Length in weeks</label><input id="w" name="weeks" type="number" min="1" [(ngModel)]="form.durationInWeeks"></div>
          <div class="field"><label for="s">Sessions</label><input id="s" name="sessions" [(ngModel)]="form.sessionsInfo"></div>
          <div class="field wide"><label for="d">Description</label><textarea id="d" name="description" rows="4" [(ngModel)]="form.description"></textarea></div>
          <div class="field"><label for="a">Who it is for</label><textarea id="a" name="audience" rows="3" [(ngModel)]="form.audience"></textarea></div>
          <div class="field"><label for="e">Who can join</label><textarea id="e" name="eligibility" rows="3" [(ngModel)]="form.eligibility"></textarea></div>
          <div class="field"><label for="f">Format</label><textarea id="f" name="format" rows="3" [(ngModel)]="form.programFormat"></textarea></div>
          <div class="field"><label for="r">Refund terms</label><textarea id="r" name="refund" rows="3" [(ngModel)]="form.refundTerms"></textarea></div>
          <div class="field"><label for="g">What you get</label><textarea id="g" name="deliverables" rows="6" [(ngModel)]="form.deliverables"></textarea><small>One item on each line</small></div>
          <div class="field"><label for="o">Outcomes</label><textarea id="o" name="outcomes" rows="6" [(ngModel)]="form.outcomes"></textarea><small>One item on each line</small></div>
          <div class="field"><label for="wp">Week by week plan</label><textarea id="wp" name="plan" rows="5" [(ngModel)]="form.weeklyPlan"></textarea><small>One item on each line. Leave empty to hide it</small></div>
          <div class="field"><label for="sr">Study material</label><textarea id="sr" name="resources" rows="5" [(ngModel)]="form.studyResources"></textarea><small>One link or task on each line. Shown to enrolled students</small></div>
          <div class="field wide"><label for="q">Questions and answers</label><textarea id="q" name="faqs" rows="6" [(ngModel)]="form.faqs"></textarea><small>Question on one line, answer on the next line, then an empty line</small></div>
          <label class="check wide"><input type="checkbox" name="direct" [(ngModel)]="form.directEnrollmentEnabled"> Students can enroll online without a call</label>
          <label class="check wide"><input type="checkbox" name="published" [(ngModel)]="form.published"> Show on the website</label>
        </div>
        <div class="row" style="margin-top: 1.25rem">
          <button type="submit" class="btn btn-primary">Save program</button>
          <button type="button" class="btn btn-outline" (click)="form = undefined">Cancel</button>
        </div>
      </form>
    } @else {
      <button type="button" class="btn btn-primary" style="margin-bottom: 1.25rem" (click)="create()">Add a program</button>
      @for (p of programs; track p.id) {
        <div class="panel row row-between">
          <div><h3>{{ p.title }}</h3><p class="muted">{{ label(p.category) }}, {{ p.durationInWeeks }} weeks, {{ money(p.price, p.currency) }}</p></div>
          <div class="row">
            <span class="tag" [class.good]="p.published">{{ p.published ? 'On the website' : 'Hidden' }}</span>
            <button type="button" class="btn btn-outline btn-sm" (click)="edit(p.id)">Edit<span class="sr"> {{ p.title }}</span></button>
            <button type="button" class="btn btn-outline btn-sm" (click)="toggle(p)">{{ p.published ? 'Hide' : 'Show' }}<span class="sr"> {{ p.title }}</span></button>
            <button type="button" class="btn btn-outline btn-sm" (click)="remove(p)">Delete<span class="sr"> {{ p.title }}</span></button>
          </div>
        </div>
      }
    }
  `,
  styles: [`.sr { position: absolute; width: 1px; height: 1px; overflow: hidden; clip-path: inset(50%); }`]
})
export class AdminProgramsComponent implements OnInit {
  private readonly service = inject(ProgramService);
  readonly label = label;
  readonly money = money;
  readonly categories = ['FIRST_IT_JOB', 'JOB_SWITCH', 'CAREER_GROWTH'];
  programs: Program[] = [];
  form?: typeof EMPTY;
  editingId: number | null = null;
  error = '';
  message = '';

  ngOnInit(): void { this.load(); }

  load(): void {
    this.service.getAllAdminPrograms().subscribe({ next: p => (this.programs = p), error: err => (this.error = errorText(err)) });
  }

  create(): void {
    this.editingId = null;
    this.form = { ...EMPTY };
    this.message = this.error = '';
  }

  edit(id: number): void {
    this.message = this.error = '';
    this.service.getAdminProgram(id).subscribe({
      next: p => {
        const lines = (v?: string) => toList(v).join('\n');
        let faqs = '';
        try {
          faqs = (JSON.parse(p.faqs || '[]') as { question: string; answer: string }[]).map(f => `${f.question}\n${f.answer}`).join('\n\n');
        } catch { /* Not in the expected form: start empty */ }
        this.editingId = id;
        this.form = {
          title: p.title, category: p.category, description: p.description, price: p.price, currency: p.currency,
          durationInWeeks: p.durationInWeeks, audience: p.audience ?? '', eligibility: p.eligibility ?? '',
          programFormat: p.programFormat ?? '', sessionsInfo: p.sessionsInfo ?? '', refundTerms: p.refundTerms ?? '',
          deliverables: lines(p.deliverables), outcomes: lines(p.outcomes), weeklyPlan: lines(p.weeklyPlan),
          studyResources: lines(p.studyResources), faqs, directEnrollmentEnabled: p.directEnrollmentEnabled, published: !!p.published
        };
        window.scrollTo(0, 0);
      },
      error: err => (this.error = errorText(err))
    });
  }

  async save(): Promise<void> {
    const f = this.form!;
    const list = (v: string) => JSON.stringify(toList(v));
    const payload = {
      ...f, deliverables: list(f.deliverables), outcomes: list(f.outcomes), weeklyPlan: list(f.weeklyPlan), studyResources: list(f.studyResources),
      faqs: JSON.stringify(f.faqs.split(/\n\s*\n/).map(block => block.trim().split('\n'))
        .filter(b => b[0]).map(([question, ...answer]) => ({ question, answer: answer.join(' ') })))
    };
    await this.run(async () => {
      await firstValueFrom(this.editingId ? this.service.updateProgram(this.editingId, payload) : this.service.createProgram(payload));
      this.form = undefined;
      return 'Program saved.';
    });
  }

  toggle(p: Program): Promise<void> {
    return this.run(async () => {
      await firstValueFrom(this.service.togglePublishStatus(p.id));
      return `${p.title} is now ${p.published ? 'hidden' : 'on the website'}.`;
    });
  }

  async remove(p: Program): Promise<void> {
    if (confirm(`Delete ${p.title}? This cannot be undone.`)) {
      await this.run(async () => {
        await firstValueFrom(this.service.deleteProgram(p.id));
        return `${p.title} was deleted.`;
      });
    }
  }

  private async run(work: () => Promise<string>): Promise<void> {
    this.error = this.message = '';
    try {
      this.message = await work();
      this.load();
    } catch (err) {
      this.error = errorText(err);
    }
    window.scrollTo(0, 0);
  }
}
