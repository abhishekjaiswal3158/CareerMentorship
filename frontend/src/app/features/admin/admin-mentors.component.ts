import { Component, OnInit, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { Mentor } from '../../core/models/platform.model';
import { PlatformService, errorText } from '../../core/services/platform.service';

@Component({
  standalone: true,
  imports: [FormsModule],
  template: `
    @if (error) { <p class="notice bad" role="alert">{{ error }}</p> }
    <form class="panel" (ngSubmit)="save()">
      <h2>{{ form.id ? 'Edit ' + form.name : 'Add a mentor' }}</h2>
      <p class="muted" style="margin-bottom: 1rem">Add only real mentors who agreed to be shown on the website.</p>
      <div class="form-grid">
        <div class="field"><label for="n">Name</label><input id="n" name="n" [(ngModel)]="form.name" maxlength="150" required></div>
        <div class="field"><label for="j">Job title</label><input id="j" name="j" [(ngModel)]="form.jobTitle" maxlength="150" required></div>
        <div class="field"><label for="c">Company</label><input id="c" name="c" [(ngModel)]="form.company" maxlength="150"></div>
        <div class="field"><label for="y">Years of experience</label><input id="y" name="y" type="number" min="0" max="60" [(ngModel)]="form.experienceYears"></div>
        <div class="field wide"><label for="e">Helps with</label><input id="e" name="e" [(ngModel)]="form.expertise" maxlength="500"></div>
        <div class="field wide"><label for="b">About</label><textarea id="b" name="b" rows="3" [(ngModel)]="form.bio" maxlength="2000"></textarea></div>
        <div class="field"><label for="p">Photo link</label><input id="p" name="p" type="url" placeholder="https://" [(ngModel)]="form.photoUrl" maxlength="500"></div>
        <div class="field"><label for="l">LinkedIn link</label><input id="l" name="l" type="url" placeholder="https://" [(ngModel)]="form.linkedinUrl" maxlength="500"></div>
        <label class="check wide"><input type="checkbox" name="pub" [(ngModel)]="form.published"> Show on the website</label>
      </div>
      <div class="row" style="margin-top: 1.25rem"><button type="submit" class="btn btn-primary">Save mentor</button>
        @if (form.id) { <button type="button" class="btn btn-outline" (click)="form = empty()">Cancel</button> }</div>
    </form>
    @for (m of mentors; track m.id) {
      <div class="panel row row-between"><div><h3>{{ m.name }}</h3><p class="muted">{{ m.jobTitle }}{{ m.company ? ', ' + m.company : '' }}</p></div>
        <div class="row"><span class="tag" [class.good]="m.published">{{ m.published ? 'On the website' : 'Hidden' }}</span>
          <button type="button" class="btn btn-outline btn-sm" (click)="edit(m)">Edit</button>
          <button type="button" class="btn btn-outline btn-sm" (click)="remove(m)">Delete</button></div></div>
    }
  `
})
export class AdminMentorsComponent implements OnInit {
  private readonly api = inject(PlatformService);
  mentors: Mentor[] = [];
  form = this.empty();
  error = '';

  ngOnInit(): void { this.load(); }

  empty(): Mentor { return { name: '', jobTitle: '', company: '', expertise: '', experienceYears: null, bio: '', photoUrl: '', linkedinUrl: '', published: false }; }

  edit(m: Mentor): void {
    this.form = { ...m };
    window.scrollTo(0, 0);
  }

  async save(): Promise<void> {
    const id = this.form.id;
    if (await this.run(() => firstValueFrom(this.api.send(id ? 'PUT' : 'POST', '/admin/mentors' + (id ? `/${id}` : ''), this.form)))) {
      this.form = this.empty();
    }
  }

  async remove(m: Mentor): Promise<void> {
    if (confirm(`Delete ${m.name}?`)) {
      await this.run(() => firstValueFrom(this.api.send('DELETE', `/admin/mentors/${m.id}`)));
    }
  }

  private load(): void {
    this.api.get<Mentor[]>('/admin/mentors').subscribe({ next: m => (this.mentors = m), error: err => (this.error = errorText(err)) });
  }

  private async run(work: () => Promise<unknown>): Promise<boolean> {
    this.error = '';
    try {
      await work();
      this.load();
      return true;
    } catch (err) {
      this.error = errorText(err);
      return false;
    }
  }
}
