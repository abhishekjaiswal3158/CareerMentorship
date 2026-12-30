import { Component, OnInit, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { Program } from '../../core/models/program.model';
import { PlatformService, errorText } from '../../core/services/platform.service';
import { FooterComponent } from '../../shared/components/footer/footer.component';

@Component({
  standalone: true,
  imports: [FormsModule, RouterLink, FooterComponent],
  template: `
    <div class="page">
      <div class="container page-narrow">
        @if (sent) {
          <div class="panel stack" role="status">
            <h1>We have your request</h1>
            <p>Thank you, {{ form.name }}. Our team will contact you by {{ methodText }} about your request.</p>
            <div class="row">
              <a routerLink="/" fragment="resume-checker" class="btn btn-primary">Check my resume</a>
              <a routerLink="/" class="btn btn-outline">Go to homepage</a>
            </div>
          </div>
        } @else {
          <div class="page-head">
            <h1>Request a free counselling call</h1>
            <p>Tell us where you are and where you want to go. A counsellor will help you choose, with no pressure to buy.</p>
          </div>
          <form class="panel" (ngSubmit)="submit()">
            @if (error) { <p class="notice bad" role="alert">{{ error }}</p> }
            <div class="form-grid">
              <div class="field wide">
                <label for="name">Full name</label>
                <input id="name" name="name" [(ngModel)]="form.name" autocomplete="name" maxlength="150" required>
              </div>
              <div class="field">
                <label for="email">Email</label>
                <input id="email" name="email" type="email" [(ngModel)]="form.email" autocomplete="email" maxlength="150">
              </div>
              <div class="field">
                <label for="phone">Phone</label>
                <input id="phone" name="phone" type="tel" [(ngModel)]="form.phone" autocomplete="tel" maxlength="20">
              </div>
              <div class="field">
                <label for="method">How should we contact you?</label>
                <select id="method" name="method" [(ngModel)]="form.preferredMethod">
                  <option value="PHONE">Phone call</option>
                  <option value="WHATSAPP">WhatsApp</option>
                  <option value="EMAIL">Email</option>
                </select>
              </div>
              <div class="field">
                <label for="time">Best time (optional)</label>
                <input id="time" name="time" [(ngModel)]="form.preferredTime" maxlength="100" placeholder="Weekdays after 7 pm">
              </div>
              <div class="field">
                <label for="program">Program you are interested in</label>
                <select id="program" name="program" [(ngModel)]="form.programId">
                  <option [ngValue]="null">Not sure yet</option>
                  @for (p of programs; track p.id) { <option [ngValue]="p.id">{{ p.title }}</option> }
                </select>
              </div>
              <div class="field">
                <label for="experience">Your experience</label>
                <select id="experience" name="experience" [(ngModel)]="form.experienceLevel">
                  <option value="">Choose one (optional)</option>
                  <option>Student or fresher</option>
                  <option>Less than 1 year</option>
                  <option>1 to 5 years</option>
                  <option>5 to 10 years</option>
                  <option>More than 10 years</option>
                </select>
              </div>
              <div class="field wide">
                <label for="goal">Your career goal</label>
                <input id="goal" name="goal" [(ngModel)]="form.careerGoal" maxlength="1000" required
                       placeholder="Move from support to a developer job">
              </div>
              <div class="field wide">
                <label for="message">Anything else? (optional)</label>
                <textarea id="message" name="message" rows="3" [(ngModel)]="form.message" maxlength="2000"></textarea>
              </div>
              <label class="check wide">
                <input type="checkbox" name="consent" [(ngModel)]="form.contactConsent">
                <span>I agree to be contacted about this request. See our <a class="text-link" routerLink="/privacy">privacy notice</a>.</span>
              </label>
              <label class="check wide">
                <input type="checkbox" name="marketing" [(ngModel)]="form.marketingConsent">
                <span>Also send me career tips and offers (optional).</span>
              </label>
            </div>
            <button type="submit" class="btn btn-primary btn-lg" style="margin-top: 1.25rem" [disabled]="busy">
              {{ busy ? 'Sending' : 'Request my call' }}
            </button>
          </form>
        }
      </div>
    </div>
    <app-footer></app-footer>
  `
})
export class CounsellingComponent implements OnInit {
  private readonly api = inject(PlatformService);
  private readonly route = inject(ActivatedRoute);
  private readonly auth = inject(AuthService);

  programs: Program[] = [];
  sent = false;
  busy = false;
  error = '';
  form = {
    name: '', email: '', phone: '', preferredMethod: 'PHONE', preferredTime: '', programId: null as number | null,
    experienceLevel: '', careerGoal: '', message: '', contactConsent: false, marketingConsent: false, source: 'WEBSITE'
  };

  ngOnInit(): void {
    const query = this.route.snapshot.queryParamMap;
    this.form.source = query.get('source') ?? 'WEBSITE';
    this.form.careerGoal = query.get('goal') ?? '';
    const account = this.auth.getActiveAccount();
    if (account) {
      this.form.name = account.name ?? '';
      this.form.email = account.username ?? '';
    }
    this.api.get<Program[]>('/programs').subscribe({
      next: list => {
        this.programs = list;
        const id = Number(query.get('program'));
        this.form.programId = list.some(p => p.id === id) ? id : null;
      },
      error: () => {} // The form still works without the program list
    });
  }

  get methodText(): string {
    return { PHONE: 'phone', WHATSAPP: 'WhatsApp', EMAIL: 'email' }[this.form.preferredMethod] ?? 'email';
  }

  async submit(): Promise<void> {
    const f = this.form;
    if (!f.name.trim() || !f.careerGoal.trim()) {
      this.error = 'Please enter your name and career goal.';
    } else if (f.preferredMethod === 'EMAIL' ? !f.email.trim() : !f.phone.trim()) {
      this.error = f.preferredMethod === 'EMAIL' ? 'Please enter your email so we can reply.' : 'Please enter your phone number so we can reach you.';
    } else if (!f.contactConsent) {
      this.error = 'Please agree to be contacted, so we can reply to your request.';
    } else {
      this.error = '';
      this.busy = true;
      try {
        await firstValueFrom(this.api.send('POST', '/leads', { ...f, email: f.email.trim() || null }));
        this.sent = true;
        window.scrollTo(0, 0);
      } catch (err) {
        this.error = errorText(err);
      }
      this.busy = false;
    }
  }
}
